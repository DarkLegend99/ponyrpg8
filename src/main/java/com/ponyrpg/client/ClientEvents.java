package com.ponyrpg.client;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.client.gui.CharacterEditorScreen;
import com.ponyrpg.client.gui.FormsScreen;
import com.ponyrpg.client.gui.PotionWheelScreen;
import com.ponyrpg.client.gui.StatsScreen;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Клиентские события на шине Forge: клавиши, подмена рендера игрока, применение синхронизации. */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    /** true, пока открыт редактор: тогда рисуем «черновик» внешности, даже если персонаж ещё не создан. */
    public static boolean previewing = false;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        DisguiseManager.tick(mc);
        ClientHooks.tickSense(mc);
        previewing = mc.screen instanceof CharacterEditorScreen;
        if (d == null) return;

        // Первый заход: персонаж не создан — открываем редактор
        if (!d.created && ClientHooks.selfSynced && mc.screen == null && mc.player.tickCount > 20) {
            mc.setScreen(new CharacterEditorScreen());
            return;
        }
        if (!d.created) return;

        boolean raging = ClientRage.isRaging(mc.player, d);

        while (ClientSetup.KEY_STATS.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new StatsScreen());
        }
        while (ClientSetup.KEY_ABILITY.consumeClick()) {
            if (mc.screen != null) continue;
            if (d.race == Race.KIRIN) {
                Net.sendToServer(new Packets.Action(Packets.Action.KIRIN_RAGE));
            } else {
                mc.player.displayClientMessage(Component.translatable("msg.ponyrpg.no_ability"), true);
            }
        }
        while (ClientSetup.KEY_FORMS.consumeClick()) {
            if (mc.screen != null || raging) continue;
            if (d.race == Race.CHANGELING) {
                mc.setScreen(new FormsScreen());
            } else {
                mc.player.displayClientMessage(Component.translatable("msg.ponyrpg.not_changeling"), true);
            }
        }
        while (ClientSetup.KEY_CAST.consumeClick()) {
            if (mc.screen != null || raging) continue;
            // ведьма: R — бросок выбранного зелья; Shift+R или пустые заряды — круговое меню зелий
            if (d.race == Race.CHANGELING && "minecraft:witch".equals(d.form)
                    && (d.witchCharges <= 0 || Screen.hasShiftDown())) {
                mc.setScreen(new PotionWheelScreen());
            } else {
                Net.sendToServer(new Packets.Action(Packets.Action.CAST));
            }
        }
        while (ClientSetup.KEY_NEXT_SPELL.consumeClick()) {
            if (mc.screen == null) Net.sendToServer(new Packets.Action(Packets.Action.CYCLE_SPELL));
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        // Если загружен Mine Little Pony (например через Sinytra Connector) — не мешаем его рендеру.
        if (ModList.get().isLoaded("minelp")) return;
        Player player = e.getEntity();
        if (DisguiseManager.isDummy(player)) return;
        PlayerRpgData d = RpgCapabilityHelper.get(player);
        if (d == null) return;
        boolean preview = previewing && player == Minecraft.getInstance().player;
        if (!d.created && !preview) return;

        if (d.created && d.race == Race.CHANGELING && !d.form.isEmpty()) {
            Entity dummy = DisguiseManager.get(player, d.form);
            if (dummy != null) {
                e.setCanceled(true);
                DisguiseManager.render(player, dummy, e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
                return;
            }
        }
        e.setCanceled(true);
        PonyRenderer.render(player, d, e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
    }

    /** Сущность игрока появилась в мире — применяем последние известные данные. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide || !(e.getEntity() instanceof Player p)) return;
        CompoundTag tag = ClientHooks.LATEST.get(p.getUUID());
        if (tag != null) ClientHooks.apply(p, tag);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientHooks.clearAll();
    }
}
