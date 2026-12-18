package com.ponyrpg.client;

import com.ponyrpg.client.gui.CharacterEditorScreen;
import com.ponyrpg.client.gui.DialogScreen;
import com.ponyrpg.data.PlayerRpgData;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Точка входа для клиентского кода из общих классов и пакетов. */
public final class ClientHooks {
    private ClientHooks() {}

    /** Последние известные данные каждого игрока (применяются, когда сущность появляется в мире). */
    public static final Map<UUID, CompoundTag> LATEST = new HashMap<>();
    public static Map<UUID, String> seenPlayers = new LinkedHashMap<>();
    public static boolean selfSynced = false;

    public static void handleSync(UUID id, CompoundTag tag) {
        LATEST.put(id, tag);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Player p = mc.level.getPlayerByUUID(id);
        if (p != null) apply(p, tag);
        if (mc.player != null && id.equals(mc.player.getUUID())) selfSynced = true;
    }

    public static void apply(Player p, CompoundTag tag) {
        PlayerRpgData d = RpgCapabilityHelper.get(p);
        if (d == null) return;
        d.load(tag);
        p.refreshDimensions();
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.player && d.created && mc.screen instanceof CharacterEditorScreen) {
            mc.setScreen(null);
        }
    }

    /** id сущностей, которых хранитель «слышит», -> тик клиента, когда подсветка гаснет. */
    private static final Map<Integer, Integer> SENSED = new HashMap<>();

    public static void handleSoundSense(int[] ids) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        int until = mc.player.tickCount + 30;
        for (int id : ids) SENSED.put(id, until);
    }

    /** Каждый тик: «слышимые» существа подсвечиваются контуром сквозь слепоту и стены. */
    public static void tickSense(Minecraft mc) {
        if (mc.level == null || mc.player == null || SENSED.isEmpty()) return;
        int now = mc.player.tickCount;
        java.util.Iterator<Map.Entry<Integer, Integer>> it = SENSED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Integer> en = it.next();
            net.minecraft.world.entity.Entity e = mc.level.getEntity(en.getKey());
            boolean active = now < en.getValue();
            if (e != null) e.setGlowingTag(active);
            if (!active) it.remove();
        }
    }

    public static void handleSeenPlayers(Map<UUID, String> players) {
        seenPlayers = players;
    }

    public static void openDialog(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        net.minecraft.world.entity.Entity e = mc.level.getEntity(entityId);
        if (e != null) mc.setScreen(new DialogScreen(e));
    }

    public static void clearAll() {
        LATEST.clear();
        seenPlayers = new LinkedHashMap<>();
        selfSynced = false;
        SENSED.clear();
        DisguiseManager.clear();
        ClientFlight.reset();
    }
}
