package com.ponyrpg.data;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Облики чейнджлинга и требования для их открытия. */
public final class FormRegistry {
    private FormRegistry() {}

    public record Req(Stat stat, int level) {}

    public record FormEntry(String id, Component name, Req req) {}

    public static final Req PLAYER_REQ = new Req(Stat.MAGIC, 5);
    public static final String PLAYER_PREFIX = "player:";

    private static final Map<String, Req> VANILLA = new HashMap<>();

    private static void put(String path, Stat stat, int lvl) {
        VANILLA.put("minecraft:" + path, new Req(stat, lvl));
    }

    static {
        // мирные
        put("chicken", Stat.AGILITY, 1); put("rabbit", Stat.AGILITY, 1); put("cat", Stat.AGILITY, 1);
        put("cow", Stat.STRENGTH, 1); put("pig", Stat.STRENGTH, 1); put("sheep", Stat.STRENGTH, 1);
        put("mooshroom", Stat.STRENGTH, 1); put("turtle", Stat.STRENGTH, 1); put("villager", Stat.STRENGTH, 1);
        put("wandering_trader", Stat.STRENGTH, 1); put("cod", Stat.AGILITY, 1); put("salmon", Stat.AGILITY, 1);
        put("tropical_fish", Stat.AGILITY, 1); put("pufferfish", Stat.AGILITY, 2); put("squid", Stat.AGILITY, 1);
        put("glow_squid", Stat.AGILITY, 1); put("tadpole", Stat.AGILITY, 1);
        put("ocelot", Stat.AGILITY, 2); put("fox", Stat.AGILITY, 2); put("horse", Stat.AGILITY, 2);
        put("parrot", Stat.AGILITY, 2); put("bat", Stat.AGILITY, 2); put("frog", Stat.AGILITY, 2);
        put("axolotl", Stat.AGILITY, 2); put("silverfish", Stat.AGILITY, 2); put("phantom", Stat.AGILITY, 2);
        put("wolf", Stat.STRENGTH, 2); put("donkey", Stat.STRENGTH, 2); put("mule", Stat.STRENGTH, 2);
        put("zombie_villager", Stat.STRENGTH, 2); put("slime", Stat.STRENGTH, 2);
        put("creeper", Stat.MAGIC, 2); put("snow_golem", Stat.MAGIC, 2);
        put("bee", Stat.AGILITY, 3); put("camel", Stat.AGILITY, 3); put("skeleton", Stat.AGILITY, 3);
        put("endermite", Stat.AGILITY, 3);
        put("llama", Stat.STRENGTH, 3); put("trader_llama", Stat.STRENGTH, 3); put("goat", Stat.STRENGTH, 3);
        put("zombie", Stat.STRENGTH, 3); put("zombie_horse", Stat.STRENGTH, 3); put("piglin", Stat.STRENGTH, 3);
        put("witch", Stat.MAGIC, 3); put("skeleton_horse", Stat.MAGIC, 3); put("strider", Stat.MAGIC, 3);
        put("dolphin", Stat.AGILITY, 4); put("stray", Stat.AGILITY, 4); put("spider", Stat.AGILITY, 4);
        put("panda", Stat.STRENGTH, 4); put("husk", Stat.STRENGTH, 4); put("drowned", Stat.STRENGTH, 4);
        put("zombified_piglin", Stat.STRENGTH, 4); put("magma_cube", Stat.STRENGTH, 4);
        put("allay", Stat.MAGIC, 4); put("guardian", Stat.MAGIC, 4);
        put("cave_spider", Stat.AGILITY, 5); put("sniffer", Stat.STRENGTH, 5); put("pillager", Stat.STRENGTH, 5);
        put("vex", Stat.MAGIC, 5); put("blaze", Stat.MAGIC, 5);
        put("polar_bear", Stat.STRENGTH, 6); put("vindicator", Stat.STRENGTH, 6);
        put("evoker", Stat.MAGIC, 6); put("shulker", Stat.MAGIC, 6);
        put("hoglin", Stat.STRENGTH, 7); put("ghast", Stat.MAGIC, 7);
        put("enderman", Stat.AGILITY, 8); put("zoglin", Stat.STRENGTH, 8); put("wither_skeleton", Stat.STRENGTH, 8);
        put("illusioner", Stat.MAGIC, 8);
        put("piglin_brute", Stat.STRENGTH, 9);
        put("iron_golem", Stat.STRENGTH, 10); put("ravager", Stat.STRENGTH, 10);
        put("elder_guardian", Stat.MAGIC, 12);
        put("warden", Stat.STRENGTH, 20); put("wither", Stat.MAGIC, 22);
    }

    /** Типы, в которые превращаться нельзя (многочастные/технические). */
    public static boolean isAllowedType(EntityType<?> type) {
        if (type == null || type == EntityType.PLAYER || type == EntityType.ENDER_DRAGON || type == EntityType.GIANT) {
            return false;
        }
        if (type.getCategory() == MobCategory.MISC) return false;
        return hasAttributes(type);
    }

    @SuppressWarnings("unchecked")
    private static boolean hasAttributes(EntityType<?> type) {
        try {
            return DefaultAttributes.hasSupplier((EntityType<? extends LivingEntity>) type);
        } catch (Throwable t) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public static Req requirement(EntityType<?> type) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (key != null) {
            Req r = VANILLA.get(key.toString());
            if (r != null) return r;
        }
        // эвристика для модовых мобов: по здоровью, урону и способности летать
        try {
            AttributeSupplier sup = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            double hp = sup.hasAttribute(Attributes.MAX_HEALTH) ? sup.getBaseValue(Attributes.MAX_HEALTH) : 10;
            double atk = sup.hasAttribute(Attributes.ATTACK_DAMAGE) ? sup.getBaseValue(Attributes.ATTACK_DAMAGE) : 0;
            boolean flyer = sup.hasAttribute(Attributes.FLYING_SPEED);
            int lvl = (int) Math.max(1, Math.min(Balance.MAX_LEVEL, Math.round(hp / 5.0 + atk)));
            return new Req(flyer ? Stat.AGILITY : Stat.STRENGTH, lvl);
        } catch (Throwable t) {
            return new Req(Stat.STRENGTH, 5);
        }
    }

    public static boolean unlocked(PlayerRpgData d, Req r) {
        return d.level(r.stat()) >= r.level();
    }

    @Nullable
    public static EntityType<?> typeOf(String form) {
        if (form == null || form.isEmpty() || form.startsWith(PLAYER_PREFIX)) return null;
        ResourceLocation id = ResourceLocation.tryParse(form);
        // у реестра сущностей есть значение по умолчанию (свинья) — проверяем наличие ключа явно
        if (id == null || !ForgeRegistries.ENTITY_TYPES.containsKey(id)) return null;
        EntityType<?> t = ForgeRegistries.ENTITY_TYPES.getValue(id);
        return isAllowedType(t) ? t : null;
    }

    /** Требование для произвольной формы; null — форма недопустима. */
    @Nullable
    public static Req requirementFor(String form, Map<UUID, String> seenPlayers) {
        if (form.startsWith(PLAYER_PREFIX)) {
            String[] parts = form.split(":", 3);
            if (parts.length < 3) return null;
            try {
                UUID id = UUID.fromString(parts[1]);
                return seenPlayers.containsKey(id) ? PLAYER_REQ : null;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        EntityType<?> t = typeOf(form);
        return t == null ? null : requirement(t);
    }

    public static String playerForm(UUID id, String name) {
        return PLAYER_PREFIX + id + ":" + name;
    }

    /** Полный список форм для экрана (мобы + игроки, бывшие в мире). */
    public static List<FormEntry> listForms(Map<UUID, String> players, @Nullable UUID self) {
        List<FormEntry> list = new ArrayList<>();
        for (EntityType<?> type : ForgeRegistries.ENTITY_TYPES) {
            if (!isAllowedType(type)) continue;
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
            if (key == null) continue;
            list.add(new FormEntry(key.toString(), type.getDescription(), requirement(type)));
        }
        for (Map.Entry<UUID, String> e : players.entrySet()) {
            if (e.getKey().equals(self)) continue;
            list.add(new FormEntry(playerForm(e.getKey(), e.getValue()), Component.literal(e.getValue()), PLAYER_REQ));
        }
        list.sort(Comparator.<FormEntry>comparingInt(f -> f.req().level())
                .thenComparingInt(f -> f.req().stat().ordinal())
                .thenComparing(f -> f.name().getString()));
        return list;
    }
}
