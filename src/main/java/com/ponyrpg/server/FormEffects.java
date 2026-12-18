package com.ponyrpg.server;

import com.ponyrpg.data.FormTraits;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Плюсы и минусы мобов, в которых превратился чейнджлинг (серверная часть, каждый тик). */
public final class FormEffects {
    private FormEffects() {}

    private static final UUID LAND_UUID = UUID.fromString("5f1b0c1e-0c9a-4b0a-9a53-0a2d6f3d0010");

    public static FormTraits.Traits traitsOf(PlayerRpgData d) {
        return FormTraits.forPlayer(d);
    }

    private static void setLandModifier(AttributeInstance speed, boolean on) {
        if (speed == null) return;
        AttributeModifier cur = speed.getModifier(LAND_UUID);
        if (on && cur == null) {
            // скорость × 0: на суше водный облик не может двигаться
            speed.addTransientModifier(new AttributeModifier(LAND_UUID, "ponyrpg_land", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        } else if (!on && cur != null) {
            speed.removeModifier(LAND_UUID);
        }
    }

    public static void tick(ServerPlayer p, PlayerRpgData d, long now) {
        FormTraits.Traits t = traitsOf(d);
        ServerLevel level = (ServerLevel) p.level();

        // ---- водные облики: дышат только в воде, на суше не двигаются
        boolean onLand = false;
        if (t.aquatic()) {
            boolean wet = p.isInWater() || p.isEyeInFluid(FluidTags.WATER);
            onLand = !wet;
            if (wet) {
                d.aquaAir = p.getMaxAirSupply();
                if (now % 20 == 0) {
                    p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, false));
                }
            } else {
                d.aquaAir = Math.max(-20, d.aquaAir - 1);
                p.setAirSupply(Math.max(d.aquaAir, 0));
                if (d.aquaAir <= 0 && now % 20 == 0) {
                    p.hurt(p.damageSources().dryOut(), 2.0F);
                }
            }
        }
        setLandModifier(p.getAttribute(Attributes.MOVEMENT_SPEED), onLand);

        // ---- хранитель: слепота + «слух»
        if (t.blind()) {
            MobEffectInstance cur = p.getEffect(MobEffects.BLINDNESS);
            if (cur == null || cur.getDuration() < 200) {
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 260, 0, true, false, false));
            }
            d.blindApplied = true;
            if (now % 5 == 0) senseTick(p, d, level);
        } else if (d.blindApplied) {
            clear(p, d);
        }

        // ---- огнеупорные
        if (t.fireImmune() && now % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, false));
        }
        // ---- горят на солнце (без шлема)
        if (t.sunBurn() && now % 20 == 0 && level.isDay() && !p.isInWaterRainOrBubble()
                && level.canSeeSky(p.blockPosition()) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            p.setSecondsOnFire(6);
        }
        // ---- боятся воды
        if (t.waterSensitive() && now % 10 == 0 && p.isInWaterRainOrBubble()) {
            p.hurt(p.damageSources().generic(), 1.0F);
        }
    }

    /** Кто из окружающих «шумит» — хранитель «видит» только их. */
    private static void senseTick(ServerPlayer p, PlayerRpgData d, ServerLevel level) {
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32.0),
                e -> e != p && e.isAlive());
        List<Integer> ids = new ArrayList<>();
        for (LivingEntity e : near) {
            boolean moved = Math.abs(e.getX() - e.xo) + Math.abs(e.getZ() - e.zo) > 0.08;
            boolean noisy = e.hurtTime > 0
                    || (e instanceof Player pl && pl.swinging)
                    || e.isSprinting()
                    || (moved && !e.isCrouching());
            if (noisy) ids.add(e.getId());
        }
        if (!ids.isEmpty() || d.senseActive) {
            int[] arr = new int[ids.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ids.get(i);
            Net.sendTo(p, new Packets.SoundSense(arr));
            d.senseActive = !ids.isEmpty();
        }
    }

    /** Сбрасывает временные эффекты облика (смена облика, смена расы). */
    public static void clear(ServerPlayer p, PlayerRpgData d) {
        setLandModifier(p.getAttribute(Attributes.MOVEMENT_SPEED), false);
        if (d.blindApplied) {
            p.removeEffect(MobEffects.BLINDNESS);
            d.blindApplied = false;
        }
        if (d.senseActive) {
            Net.sendTo(p, new Packets.SoundSense(new int[0]));
            d.senseActive = false;
        }
        d.aquaAir = p.getMaxAirSupply();
        p.setAirSupply(p.getMaxAirSupply());
    }
}
