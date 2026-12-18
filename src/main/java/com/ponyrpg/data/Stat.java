package com.ponyrpg.data;

import net.minecraft.network.chat.Component;

/** Четыре характеристики персонажа. */
public enum Stat {
    STRENGTH("strength", 0xE05A3C),
    AGILITY("agility", 0x4FC3F7),
    MAGIC("magic", 0xB45CF0),
    CHARISMA("charisma", 0xFFC947);

    public final String id;
    public final int color;

    Stat(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public Component displayName() {
        return Component.translatable("stat.ponyrpg." + id);
    }

    public static Stat byIndex(int i) {
        Stat[] v = values();
        return v[Math.floorMod(i, v.length)];
    }

    public static Stat byId(String id) {
        for (Stat s : values()) {
            if (s.id.equalsIgnoreCase(id)) return s;
        }
        return null;
    }
}
