package com.ponyrpg.client;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.FormTraits;
import com.ponyrpg.data.PlayerRpgData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/** Клиентская часть плюсов и минусов обликов: водные не ходят по суше, пауки лазают по стенам. */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, value = Dist.CLIENT)
public final class ClientFormEffects {
    private ClientFormEffects() {}

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        Player p = e.getEntity();
        if (p != mc.player) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (d == null || !d.created || d.form.isEmpty() || !FormTraits.isAquaticId(d.form)) return;
        boolean wet = p.isInWater() || p.isEyeInFluid(FluidTags.WATER);
        if (wet) return;
        // рыба/спрут на суше: управление отключено
        Input in = e.getInput();
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.leftImpulse = 0;
        in.forwardImpulse = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side != LogicalSide.CLIENT) return;
        Minecraft mc = Minecraft.getInstance();
        if (!(e.player instanceof LocalPlayer p) || p != mc.player) return;
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (d == null || !d.created || d.form.isEmpty()) return;
        FormTraits.Traits t = FormTraits.forPlayer(d);
        if (t.climber() && p.horizontalCollision && p.input.up && !p.isShiftKeyDown()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.2, v.z);     // паук карабкается по стене
            p.fallDistance = 0;
        }
    }
}
