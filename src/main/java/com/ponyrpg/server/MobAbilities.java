package com.ponyrpg.server;

import com.ponyrpg.data.Balance;
import com.ponyrpg.data.FormRegistry;
import com.ponyrpg.data.MobAbility;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.Stat;
import com.ponyrpg.data.WitchPotions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Способности обликов чейнджлинга на клавишу R. */
public final class MobAbilities {
    private MobAbilities() {}

    public static void use(ServerPlayer p, PlayerRpgData d) {
        if (d.race != Race.CHANGELING || d.form.isEmpty()) return;
        MobAbility ab = MobAbility.forType(FormRegistry.typeOf(d.form));
        if (ab == null) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.form_no_ability"), true);
            return;
        }
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        if (now < d.mobCd) return;

        boolean ok = switch (ab) {
            case WITCH -> witch(p, level, d);
            case WARDEN -> sonicBoom(p, level);
            case BLAZE -> blaze(p, level);
            case GHAST -> ghast(p, level);
            case ARROW -> arrow(p, level, d.form.equals("minecraft:stray"));
            case TELEPORT -> SpellCaster.teleportAlongView(p, level, 20.0);
            case FANGS -> fangs(p, level);
            case SHULKER -> shulker(p, level);
            case SPIT -> spit(p, level);
            case SNOWBALL -> snowball(p, level);
            case EGG -> egg(p, level);
            case SKULL -> skull(p, level);
            case ROAR -> roar(p, level);
        };
        if (!ok) return;
        d.mobCd = now + ab.cooldown;
        d.castEnd = now + Balance.CAST_TICKS;
        ServerLogic.gainXp(p, d, Stat.MAGIC, 3);
        d.dirty = true;
    }

    private static Vec3 muzzle(ServerPlayer p) {
        return p.getEyePosition().add(p.getLookAngle().scale(0.9));
    }

    // ---------------------------------------------------------------- ведьма
    private static boolean witch(ServerPlayer p, ServerLevel level, PlayerRpgData d) {
        if (d.witchCharges <= 0) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.witch_choose"), true);
            return false;
        }
        ThrownPotion potion = new ThrownPotion(level, p);
        potion.setItem(WitchPotions.stack(d.witchPotion));
        potion.shootFromRotation(p, p.getXRot(), p.getYRot(), -20.0F, 0.5F, 1.0F);
        level.addFreshEntity(potion);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS,
                0.8F, 0.4F / (level.random.nextFloat() * 0.4F + 0.8F));
        d.witchCharges--;
        return true;
    }

    // ---------------------------------------------------------------- хранитель: звуковая волна
    private static boolean sonicBoom(ServerPlayer p, ServerLevel level) {
        SpellCaster.Hit h = SpellCaster.trace(p, 15.0);
        Vec3 from = p.getEyePosition().add(0, -0.2, 0);
        Vec3 dir = h.pos().subtract(from);
        double len = dir.length();
        if (len > 0.5) {
            Vec3 step = dir.scale(1.0 / len);
            for (double t = 1.0; t < len; t += 1.0) {
                Vec3 pt = from.add(step.scale(t));
                level.sendParticles(ParticleTypes.SONIC_BOOM, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
            }
        }
        if (h.entity() != null) {
            LivingEntity target = h.entity();
            target.hurt(p.damageSources().sonicBoom(p), 10.0F);
            Vec3 look = p.getLookAngle();
            target.setDeltaMovement(target.getDeltaMovement().add(look.x * 1.6, 0.5, look.z * 1.6));
            target.hurtMarked = true;
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.0F, 1.0F);
        return true;
    }

    // ---------------------------------------------------------------- снаряды
    private static boolean blaze(ServerPlayer p, ServerLevel level) {
        Vec3 look = p.getLookAngle();
        Vec3 pos = muzzle(p);
        SmallFireball fb = new SmallFireball(level, p, look.x, look.y, look.z);
        fb.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(fb);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean ghast(ServerPlayer p, ServerLevel level) {
        Vec3 look = p.getLookAngle();
        Vec3 pos = muzzle(p);
        LargeFireball fb = new LargeFireball(level, p, look.x, look.y, look.z, 1);
        fb.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(fb);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean arrow(ServerPlayer p, ServerLevel level, boolean stray) {
        Arrow arrow = new Arrow(level, p);
        arrow.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, 2.6F, 1.0F);
        arrow.setBaseDamage(2.5);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        if (stray) arrow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
        level.addFreshEntity(arrow);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SKELETON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean snowball(ServerPlayer p, ServerLevel level) {
        Snowball sb = new Snowball(level, p);
        sb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, 1.6F, 1.0F);
        level.addFreshEntity(sb);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean skull(ServerPlayer p, ServerLevel level) {
        Vec3 look = p.getLookAngle();
        Vec3 pos = muzzle(p);
        WitherSkull skull = new WitherSkull(level, p, look.x, look.y, look.z);
        skull.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(skull);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean spit(ServerPlayer p, ServerLevel level) {
        Vec3 look = p.getLookAngle();
        Vec3 pos = muzzle(p);
        LlamaSpit spit = new LlamaSpit(EntityType.LLAMA_SPIT, level);
        spit.setOwner(p);
        spit.setPos(pos.x, pos.y - 0.2, pos.z);
        spit.shoot(look.x, look.y + 0.1, look.z, 1.5F, 4.0F);
        level.addFreshEntity(spit);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean shulker(ServerPlayer p, ServerLevel level) {
        SpellCaster.Hit h = SpellCaster.trace(p, 30.0);
        if (h.entity() == null) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.need_target"), true);
            return false;
        }
        ShulkerBullet bullet = new ShulkerBullet(level, p, h.entity(), Direction.Axis.Y);
        level.addFreshEntity(bullet);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    // ---------------------------------------------------------------- призыватель: клыки
    private static boolean fangs(ServerPlayer p, ServerLevel level) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0E-4) return false;
        flat = flat.normalize();
        float rotation = (float) Mth.atan2(flat.z, flat.x);
        for (int i = 0; i < 12; i++) {
            double dist = 1.5 + i * 1.3;
            double x = p.getX() + flat.x * dist;
            double z = p.getZ() + flat.z * dist;
            double y = groundY(level, x, p.getY(), z);
            level.addFreshEntity(new EvokerFangs(level, x, y, z, rotation, i * 2, p));
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static double groundY(ServerLevel level, double x, double py, double z) {
        int top = Mth.floor(py) + 2;
        for (int y = top; y >= Mth.floor(py) - 4; y--) {
            BlockPos pos = new BlockPos(Mth.floor(x), y, Mth.floor(z));
            boolean air = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
            BlockPos below = pos.below();
            boolean solidBelow = !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
            if (air && solidBelow) return y;
        }
        return py;
    }

    // ---------------------------------------------------------------- прочее
    private static boolean egg(ServerPlayer p, ServerLevel level) {
        p.spawnAtLocation(Items.EGG);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    private static boolean roar(ServerPlayer p, ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6.0), x -> x != p && x.isAlive())) {
            Vec3 dir = e.position().subtract(p.position());
            dir = new Vec3(dir.x, 0, dir.z);
            if (dir.lengthSqr() < 1.0E-4) continue;
            dir = dir.normalize();
            e.hurt(p.damageSources().mobAttack(p), 3.0F);
            e.setDeltaMovement(dir.x * 1.6, 0.5, dir.z * 1.6);
            e.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 40, 1.5, 0.5, 1.5, 0.1);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5F, 1.0F);
        return true;
    }
}
