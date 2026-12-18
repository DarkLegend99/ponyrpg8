package com.ponyrpg.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Все игроки, хоть раз заходившие в этот мир (для превращений чейнджлинга). */
public class SeenPlayers extends SavedData {
    public final Map<UUID, String> players = new LinkedHashMap<>();

    public static SeenPlayers get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SeenPlayers::load, SeenPlayers::new, "ponyrpg_seen_players");
    }

    public static SeenPlayers load(CompoundTag tag) {
        SeenPlayers sp = new SeenPlayers();
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            sp.players.put(e.getUUID("id"), e.getString("name"));
        }
        return sp;
    }

    /** true, если запись новая или имя изменилось. */
    public boolean add(UUID id, String name) {
        String old = players.put(id, name);
        if (!name.equals(old)) {
            setDirty();
            return true;
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, String> e : players.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", e.getKey());
            c.putString("name", e.getValue());
            list.add(c);
        }
        tag.put("players", list);
        return tag;
    }
}
