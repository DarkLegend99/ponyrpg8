package com.ponyrpg.server;

import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Активная способность кирина: «Нирик». */
public final class KirinAbility {
    private KirinAbility() {}

    public static void addGauge(ServerPlayer p, PlayerRpgData d, float amount) {
        if (d.race != Race.KIRIN || !d.created) return;
        long now = p.level().getGameTime();
        if (d.isRaging(now) || amount <= 0) return;
        d.rageGauge = Math.min(Balance.RAGE_MAX, d.rageGauge + amount);
        if (d.rageGauge >= Balance.RAGE_MAX && !d.rageReadyNotified) {
            d.rageReadyNotified = true;
            p.displayClientMessage(Component.translatable("msg.ponyrpg.rage_ready").withStyle(ChatFormatting.RED), true);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 1.0f, 0.8f);
        }
        d.dirty = true;
    }

    public static void activate(ServerPlayer p, PlayerRpgData d) {
        if (d.race != Race.KIRIN) return;
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        if (d.isRaging(now)) return;
        if (d.rageGauge < Balance.RAGE_MAX) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.rage_not_ready"), true);
            return;
        }
        d.rageGauge = 0f;
        d.rageReadyNotified = false;
        d.rageEnd = now + Balance.RAGE_TICKS;
        d.immortalEnd = now + Balance.IMMORTAL_TICKS;      // 2 секунды бессмертия
        d.flying = false;
        // огнеупорность, чтобы не сгореть в собственном пожаре
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Balance.RAGE_TICKS + 100, 0, false, false));

        Vec3 c = p.position();
        double r = Balance.RAGE_RADIUS;
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2f, 1.1f);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2f, 0.6f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.6, c.z, 120, 1.4, 0.5, 1.4, 0.15);
        level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.6, c.z, 30, 1.6, 0.3, 1.6, 0.0);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 1.0, c.z, 40, 0.5, 0.8, 0.5, 0.4);

        // отбрасывание без урона
        for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(r), x -> x instanceof LivingEntity && x.isAlive())) {
            double dist = e.distanceTo(p);
            if (dist > r) continue;
            Vec3 dir = e.position().subtract(c);
            dir = new Vec3(dir.x, 0, dir.z);
            if (dir.lengthSqr() < 1.0E-4) {
                double a = level.random.nextDouble() * Math.PI * 2;
                dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            }
            dir = dir.normalize();
            double strength = 1.9 - dist * 0.25;
            e.setDeltaMovement(dir.x * strength, 0.45, dir.z * strength);
            e.hurtMarked = true;
        }

        // поджог земли вокруг
        BlockPos base = p.blockPosition();
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                if (level.random.nextFloat() > 0.75f) continue;
                for (int dy = 1; dy >= -2; dy--) {
                    BlockPos pos = base.offset(dx, dy, dz);
                    if (!level.isEmptyBlock(pos)) continue;
                    if (!level.mayInteract(p, pos)) break;
                    BlockState fire = BaseFireBlock.getState(level, pos);
                    if (fire.canSurvive(level, pos)) {
                        level.setBlockAndUpdate(pos, fire);
                        break;
                    }
                }
            }
        }
        p.displayClientMessage(Component.translatable("msg.ponyrpg.rage_started").withStyle(ChatFormatting.DARK_RED), true);
        d.dirty = true;
    }
}
