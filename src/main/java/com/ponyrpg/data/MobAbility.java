package com.ponyrpg.data;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/** Активные способности обликов чейнджлинга (клавиша R). */
public enum MobAbility {
    WITCH("witch", 10),
    WARDEN("warden", 100),
    BLAZE("blaze", 30),
    GHAST("ghast", 100),
    ARROW("arrow", 20),
    TELEPORT("teleport", 80),
    FANGS("fangs", 100),
    SHULKER("shulker", 80),
    SPIT("spit", 40),
    SNOWBALL("snowball", 10),
    EGG("egg", 400),
    SKULL("skull", 60),
    ROAR("roar", 160);

    public final String id;
    /** Перезарядка в тиках. */
    public final int cooldown;

    MobAbility(String id, int cooldown) {
        this.id = id;
        this.cooldown = cooldown;
    }

    public Component displayName() { return Component.translatable("ability.ponyrpg." + id); }

    /** Способность для типа моба или null, если у него её нет. */
    public static MobAbility forType(EntityType<?> t) {
        if (t == null) return null;
        if (t == EntityType.WITCH) return WITCH;
        if (t == EntityType.WARDEN) return WARDEN;
        if (t == EntityType.BLAZE) return BLAZE;
        if (t == EntityType.GHAST) return GHAST;
        if (t == EntityType.SKELETON || t == EntityType.STRAY || t == EntityType.PILLAGER) return ARROW;
        if (t == EntityType.ENDERMAN) return TELEPORT;
        if (t == EntityType.EVOKER) return FANGS;
        if (t == EntityType.SHULKER) return SHULKER;
        if (t == EntityType.LLAMA || t == EntityType.TRADER_LLAMA) return SPIT;
        if (t == EntityType.SNOW_GOLEM) return SNOWBALL;
        if (t == EntityType.CHICKEN) return EGG;
        if (t == EntityType.WITHER) return SKULL;
        if (t == EntityType.RAVAGER) return ROAR;
        return null;
    }
}
