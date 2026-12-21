package com.ponyrpg.server;

import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.entity.MagicShot;
import com.ponyrpg.data.Spell;
import com.ponyrpg.data.Stat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Реализация заклинаний. Сила и перезарядка зависят от уровня магии. */
public final class SpellCaster {
    private SpellCaster() {}

    public record Hit(LivingEntity entity, Vec3 pos) {}

    public static void cast(ServerPlayer p, PlayerRpgData d) {
        if (!d.race.canCast) return;
        List<Spell> known = d.knownSpells();
        if (known.isEmpty()) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.no_spells"), true);
            return;
        }
        Spell s = d.selected();
        if (s == Spell.BEAM) {
            if (d.beamOn) { setBeam(p, d, false); return; }
            long now = p.level().getGameTime();
            if (now < d.spellCd[s.ordinal()]) return;
            d.spellCd[s.ordinal()] = now + s.cooldown;
            setBeam(p, d, true);
            d.castEnd = now + Balance.CAST_TICKS;
            return;
        }
        if (s == Spell.SHOT) {          // выстрел тратит заряд, а не обычный КД
            castShot(p, d);
            return;
        }
        long now = p.level().getGameTime();
        if (now < d.spellCd[s.ordinal()]) return;

        int mag = d.level(Stat.MAGIC);
        double power = Balance.spellPower(mag);
        ServerLevel level = (ServerLevel) p.level();

        boolean ok = switch (s) {
            case BEAM -> false;
            case HEAL -> heal(p, level, power);
            case SHOT -> false;
            case BLINK -> blink(p, level, mag);
            case FROST -> frost(p, level, power, mag);
            case LIGHTNING -> lightning(p, level);
            case SHIELD -> shield(p, level, mag);
            case METEOR -> meteor(p, level, power, mag);
        };
        if (!ok) return;

        d.spellCd[s.ordinal()] = now + Math.round(s.cooldown * Balance.spellCdMult(mag));
        d.castEnd = now + Balance.CAST_TICKS;
        ServerLogic.gainXp(p, d, Stat.MAGIC, 3 + s.ordinal() * 2);
        d.dirty = true;
    }

    // ------------------------------------------------------------------ вспомогательное
    static Hit trace(ServerPlayer p, double range) {
        return trace(p, p.getEyePosition(), p.getLookAngle(), range);
    }

    public static Hit trace(Entity p, Vec3 eye, Vec3 look, double range) {
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult bhr = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        boolean blockHit = bhr.getType() != HitResult.Type.MISS;
        double maxDist = blockHit ? bhr.getLocation().distanceTo(eye) : range;
        Vec3 realEnd = eye.add(look.scale(maxDist));
        AABB box = p.getBoundingBox().expandTowards(look.scale(maxDist)).inflate(1.0);
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, eye, realEnd, box,
                e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity, maxDist * maxDist);
        if (ehr != null && ehr.getEntity() instanceof LivingEntity le) return new Hit(le, ehr.getLocation());
        return new Hit(null, blockHit ? bhr.getLocation() : end);
    }

    public static void setBeam(ServerPlayer p, PlayerRpgData d, boolean on) {
        if (d.beamOn == on) return;
        d.beamOn = on;
        d.dirty = true;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6f, 1.7f);
    }

    public static void tickBeam(ServerPlayer p, PlayerRpgData d, long now) {
        int mag = d.level(Stat.MAGIC);
        Hit h = trace(p, Balance.beamRange(mag));
        if (h.entity() != null && now % Balance.BEAM_HIT_TICKS == 0L) {
            h.entity().hurt(magic(p), (float) Balance.beamDamage(mag));
            ServerLogic.gainXp(p, d, Stat.MAGIC, 1);
        }
        if (now % 30 == 0L)
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.2f, 1.9f);
    }

    private static DamageSource magic(ServerPlayer p) {
        return p.damageSources().indirectMagic(p, p);
    }

    // ------------------------------------------------------------------ заклинания
    private static boolean heal(ServerPlayer p, ServerLevel level, double power) {
        p.heal((float) (4.0 * power));
        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.2, p.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
        return true;
    }

    // ------------------------------------------------------------------ магический выстрел (2 заряда, короткий луч, без частиц)
    private static void castShot(ServerPlayer p, PlayerRpgData d) {
        long now = p.level().getGameTime();
        if (now < d.spellCd[Spell.SHOT.ordinal()]) return;
        if (d.shotCharges <= 0) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.no_charges"), true);
            return;
        }
        d.shotCharges--;
        if (d.shotRechargeEnd <= now) d.shotRechargeEnd = now + Balance.SHOT_RECHARGE_TICKS;
        d.spellCd[Spell.SHOT.ordinal()] = now + Balance.SHOT_SPAM_TICKS;
        d.castEnd = now + Balance.CAST_TICKS;

        ServerLevel level = (ServerLevel) p.level();
        int mag = d.level(Stat.MAGIC);
        MagicShot s = new MagicShot(level, p, (float) Balance.shotDamage(mag));
        s.setMagicColor(d.magicColor());
        Vec3 look = p.getLookAngle();
        s.setPos(p.getX() + look.x * 0.5, p.getEyeY() + 0.3 + look.y * 0.5, p.getZ() + look.z * 0.5);
        s.shoot(look.x, look.y, look.z, Balance.SHOT_SPEED, 0.0f);
        level.addFreshEntity(s);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.7f);
        ServerLogic.gainXp(p, d, Stat.MAGIC, 3);
        d.dirty = true;
    }

    private static boolean blink(ServerPlayer p, ServerLevel level, int mag) {
        return teleportAlongView(p, level, 8 + 0.6 * mag);
    }

    /** Телепорт по линии взгляда (заклинание единорога и способность эндермена). */
    static boolean teleportAlongView(ServerPlayer p, ServerLevel level, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 dest = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(range)) : hit.getLocation().subtract(look.scale(0.6));
        Vec3 feet = new Vec3(dest.x, dest.y - p.getEyeHeight(), dest.z);
        AABB bb = p.getBoundingBox();
        boolean found = false;
        for (int i = 0; i < 10; i++) {
            AABB moved = bb.move(feet.subtract(p.position()));
            if (level.noCollision(p, moved)) {
                found = true;
                break;
            }
            feet = feet.subtract(look.scale(0.5));
        }
        if (!found) return false;
        level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.5, 0.3, 0.4);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.2f);
        p.teleportTo(feet.x, feet.y, feet.z);
        p.fallDistance = 0;
        level.sendParticles(ParticleTypes.PORTAL, feet.x, feet.y + 1, feet.z, 30, 0.3, 0.5, 0.3, 0.4);
        return true;
    }

    private static boolean frost(ServerPlayer p, ServerLevel level, double power, int mag) {
        double r = 5.0;
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e != p && e.isAlive());
        for (LivingEntity e : list) {
            if (e.distanceTo(p) > r) continue;
            e.hurt(p.damageSources().freeze(), (float) (3.0 * power));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60 + mag * 4, 2));
            e.setTicksFrozen(e.getTicksRequiredToFreeze() + 40);
        }
        for (int i = 0; i < 60; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double rr = level.random.nextDouble() * r;
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() + Math.cos(a) * rr, p.getY() + 0.3 + level.random.nextDouble(), p.getZ() + Math.sin(a) * rr, 1, 0, 0.05, 0, 0.01);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
        return true;
    }

    private static boolean lightning(ServerPlayer p, ServerLevel level) {
        Hit h = trace(p, 36);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return false;
        bolt.moveTo(h.pos().x, h.pos().y, h.pos().z);
        bolt.setCause(p);
        level.addFreshEntity(bolt);
        return true;
    }

    private static boolean shield(ServerPlayer p, ServerLevel level, int mag) {
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1 + mag / 8));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 40, 0.6, 0.8, 0.6, 0.5);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.5f);
        return true;
    }

    private static boolean meteor(ServerPlayer p, ServerLevel level, double power, int mag) {
        Hit h = trace(p, 40);
        Vec3 c = h.pos();
        int count = 6;
        for (int i = 0; i < count; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double rr = level.random.nextDouble() * 5.0;
            double x = c.x + Math.cos(a) * rr;
            double z = c.z + Math.sin(a) * rr;
            double y = c.y;
            level.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.FLAME, x, y + 0.5, z, 20, 0.5, 0.5, 0.5, 0.1);
            level.sendParticles(ParticleTypes.LAVA, x, y + 0.5, z, 6, 0.4, 0.4, 0.4, 0.0);
            level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7f, 1.0f);
            AABB area = new AABB(x - 3.0, y - 2.0, z - 3.0, x + 3.0, y + 3.0, z + 3.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != p && e.isAlive())) {
                e.hurt(magic(p), (float) (6.0 * power));
                e.setSecondsOnFire(3);
            }
        }
        return true;
    }
}
