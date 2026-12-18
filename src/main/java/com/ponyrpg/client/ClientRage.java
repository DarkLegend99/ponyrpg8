package com.ponyrpg.client;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.PlayerRpgData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Ярость кирина: 10 секунд игрок не управляет персонажем —
 * тот сам бежит к ближайшему мобу или игроку и бьёт его.
 */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, value = Dist.CLIENT)
public final class ClientRage {
    private ClientRage() {}

    private static LivingEntity target;

    public static boolean isRaging(Player p, PlayerRpgData d) {
        return d != null && d.isRaging(p.level().getGameTime());
    }

    private static LivingEntity findTarget(Player p) {
        List<LivingEntity> list = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(14.0),
                e -> e != p && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand));
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : list) {
            double dist = e.distanceToSqr(p);
            if (dist < bestD) {
                bestD = dist;
                best = e;
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        Player p = e.getEntity();
        if (p != mc.player) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (!isRaging(p, d)) {
            target = null;
            return;
        }
        Input in = e.getInput();
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
        in.leftImpulse = 0;
        in.forwardImpulse = 0;

        if (target == null || !target.isAlive() || target.distanceToSqr(p) > 20 * 20 || p.tickCount % 10 == 0) {
            target = findTarget(p);
        }
        if (target == null) return;

        double dx = target.getX() - p.getX();
        double dz = target.getZ() - p.getZ();
        double dy = target.getEyeY() - p.getEyeY();
        double hd = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, hd) * (180.0 / Math.PI)));
        p.setYRot(Mth.rotLerp(0.6f, p.getYRot(), yaw));
        p.setXRot(Mth.rotLerp(0.6f, p.getXRot(), pitch));

        if (hd > 1.6) {
            in.forwardImpulse = 1.0F;
            in.up = true;
            if (p.horizontalCollision) in.jumping = true;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side != LogicalSide.CLIENT) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = e.player;
        if (p != mc.player || mc.gameMode == null) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (!isRaging(p, d) || target == null || !target.isAlive()) return;
        if (p.distanceTo(target) <= 3.2f && p.getAttackStrengthScale(0.0F) >= 1.0F) {
            mc.gameMode.attack(p, target);
            p.swing(InteractionHand.MAIN_HAND);
        }
    }
}
