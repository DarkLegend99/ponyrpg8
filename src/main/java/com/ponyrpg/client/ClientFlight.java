package com.ponyrpg.client;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Stat;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/**
 * Динамический полёт пегасов и чейнджлингов.
 * Включается двойным нажатием прыжка. Есть инерция, подъёмная сила от скорости,
 * взмахи (Пробел) и выносливость. W — тяга по направлению взгляда, Shift — пикирование.
 */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, value = Dist.CLIENT)
public final class ClientFlight {
    private ClientFlight() {}

    public static boolean active = false;
    public static float stamina = -1f;

    private static boolean wasJumpRaw;
    private static int lastJumpTick = -100;
    private static int grace;
    private static boolean kFwd, kBack, kLeft, kRight, kUp, kDown;
    private static Vec3 vel = Vec3.ZERO;

    public static boolean canUse(Player p, PlayerRpgData d) {
        return d != null && d.canFly() && !p.isCreative() && !p.isSpectator() && !p.isPassenger();
    }

    private static void setActive(boolean value) {
        if (active == value) return;
        active = value;
        Net.sendToServer(new Packets.Flight(value));
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        Player p = e.getEntity();
        if (p != mc.player) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (d == null) return;
        Input in = e.getInput();
        boolean raw = in.jumping;

        // Двойной прыжок перехватываем всегда (в том числе в воде), иначе его подхватит ванильная
        // логика и включит обычный «творческий» полёт, ведь серверу нужен флаг mayfly.
        if (canUse(p, d) && !ClientRage.isRaging(p, d)) {
            if (raw && !wasJumpRaw) {
                if (p.tickCount - lastJumpTick <= 7) {
                    if (!p.isInWater() && !p.isInLava()) toggle(p, d);
                    in.jumping = false;
                    lastJumpTick = -100;
                } else {
                    lastJumpTick = p.tickCount;
                }
            }
        }
        wasJumpRaw = raw;

        if (active) {
            kFwd = in.up;
            kBack = in.down;
            kLeft = in.left;
            kRight = in.right;
            kUp = raw;
            kDown = in.shiftKeyDown;
            in.forwardImpulse = 0;
            in.leftImpulse = 0;
            in.up = in.down = in.left = in.right = false;
            in.jumping = false;
            in.shiftKeyDown = false;
        }
    }

    private static void toggle(Player p, PlayerRpgData d) {
        if (active) {
            setActive(false);
            return;
        }
        if (stamina < 0) stamina = Balance.maxStamina(d.level(Stat.AGILITY));
        if (stamina < 25f) {
            p.displayClientMessage(Component.translatable("msg.ponyrpg.too_tired"), true);
            return;
        }
        vel = p.getDeltaMovement().add(0, 0.45, 0);
        grace = 10;
        setActive(true);
    }

    /** Страховка: в выживании ванильный (творческий) полёт для летающих рас запрещён. */
    private static void killVanillaFlight(Player p, PlayerRpgData d) {
        if (d != null && d.race.canFly() && !p.isCreative() && !p.isSpectator() && p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.side != LogicalSide.CLIENT) return;
        if (e.player == Minecraft.getInstance().player) killVanillaFlight(e.player, RpgCapabilityHelper.get(e.player));
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = e.player;
        if (p != mc.player) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (d == null) return;

        float max = Balance.maxStamina(d.level(Stat.AGILITY));
        if (stamina < 0) stamina = max;
        stamina = Math.min(stamina, max);

        if (!active) {
            stamina = Math.min(max, stamina + 2.5f);
            return;
        }
        if (!canUse(p, d) || p.isInWater() || p.isInLava() || ClientRage.isRaging(p, d)) {
            setActive(false);
            return;
        }
        if (grace > 0) grace--;
        else if (p.onGround()) {
            setActive(false);
            return;
        }

        double mult = Balance.flightMult(d.level(Stat.AGILITY)) * d.race.flight;
        double maxSpeed = 0.85 * mult;
        double accel = 0.07 * mult;
        boolean tired = stamina <= 0f;

        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() > 1.0E-6 ? flat.normalize() : Vec3.ZERO;
        Vec3 right = new Vec3(-flat.z, 0, flat.x);

        // столкновения
        if (p.horizontalCollision) vel = new Vec3(vel.x * 0.3, vel.y, vel.z * 0.3);
        if (p.verticalCollision && vel.y > 0) vel = new Vec3(vel.x, 0, vel.z);

        double ax = 0, ay = 0, az = 0;
        if (!tired) {
            if (kFwd) {
                ax += look.x * accel;
                ay += look.y * accel * 0.9;
                az += look.z * accel;
            }
            if (kBack) {
                ax -= flat.x * accel * 0.7;
                az -= flat.z * accel * 0.7;
            }
            if (kRight) {
                ax += right.x * accel * 0.6;
                az += right.z * accel * 0.6;
            }
            if (kLeft) {
                ax -= right.x * accel * 0.6;
                az -= right.z * accel * 0.6;
            }
            if (kUp) ay += 0.03 * mult;
        }
        if (kDown) ay -= 0.04 * mult;

        double hSpeed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        double sink = tired ? 0.05 : 0.011;
        double lift = Math.min(0.012, hSpeed * 0.025);
        ay += lift - sink;

        vel = vel.add(ax, ay, az);
        vel = new Vec3(vel.x * 0.97, vel.y * 0.9, vel.z * 0.97);

        double h = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (h > maxSpeed) vel = new Vec3(vel.x * maxSpeed / h, vel.y, vel.z * maxSpeed / h);
        double vy = Math.max(-maxSpeed * 1.3, Math.min(maxSpeed * 0.8, vel.y));
        vel = new Vec3(vel.x, vy, vel.z);

        p.setDeltaMovement(vel);
        p.fallDistance = 0;

        float drain = 0.3f + (kFwd ? 0.3f : 0f) + (kUp ? 0.6f : 0f);
        if (!tired) stamina = Math.max(0f, stamina - drain);
        else stamina = Math.min(max, stamina + 0.2f);
    }

    public static void reset() {
        active = false;
        stamina = -1f;
        vel = Vec3.ZERO;
    }
}
