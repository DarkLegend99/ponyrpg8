package com.ponyrpg.data;

import net.minecraft.network.chat.Component;

/** Заклинания. Открываются по уровню магии. */
public enum Spell {
    BOLT("bolt", 1, 30),
    HEAL("heal", 2, 120),
    FIREBALL("fireball", 3, 50),
    BLINK("blink", 5, 80),
    FROST("frost", 8, 140),
    LIGHTNING("lightning", 12, 160),
    SHIELD("shield", 16, 400),
    METEOR("meteor", 20, 400);

    public final String id;
    public final int requiredMagic;
    /** Базовая перезарядка в тиках. */
    public final int cooldown;

    Spell(String id, int requiredMagic, int cooldown) {
        this.id = id;
        this.requiredMagic = requiredMagic;
        this.cooldown = cooldown;
    }

    public Component displayName() { return Component.translatable("spell.ponyrpg." + id); }

    public Component description() { return Component.translatable("spell.ponyrpg." + id + ".desc"); }

    public static Spell byIndex(int i) {
        Spell[] v = values();
        return v[Math.floorMod(i, v.length)];
    }
}
