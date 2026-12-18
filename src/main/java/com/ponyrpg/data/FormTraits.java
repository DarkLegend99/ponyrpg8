package com.ponyrpg.data;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.Set;

/**
 * Плюсы и минусы моба, в которого превратился чейнджлинг.
 * Числа берутся из характеристик моба (здоровье, скорость, урон), плюс особые черты.
 */
public final class FormTraits {
    private FormTraits() {}

    public record Traits(boolean aquatic, boolean blind, boolean sunBurn, boolean waterSensitive,
                         boolean fireImmune, boolean climber,
                         double healthDelta, double speedMult, double attackBonus) {}

    public static final Traits NONE = new Traits(false, false, false, false, false, false, 0, 1, 0);

    private static final Set<EntityType<?>> AQUATIC = Set.of(EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH,
            EntityType.PUFFERFISH, EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.DOLPHIN, EntityType.TADPOLE);
    private static final Set<EntityType<?>> SUN_BURN = Set.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.STRAY,
            EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.PHANTOM);
    private static final Set<EntityType<?>> WATER_SENSITIVE = Set.of(EntityType.ENDERMAN, EntityType.BLAZE,
            EntityType.STRIDER, EntityType.SNOW_GOLEM);
    private static final Set<EntityType<?>> FIRE_IMMUNE = Set.of(EntityType.BLAZE, EntityType.GHAST, EntityType.MAGMA_CUBE,
            EntityType.STRIDER, EntityType.ZOMBIFIED_PIGLIN, EntityType.WITHER_SKELETON, EntityType.WITHER);
    private static final Set<EntityType<?>> CLIMBERS = Set.of(EntityType.SPIDER, EntityType.CAVE_SPIDER);

    private static final Set<String> AQUATIC_IDS = Set.of("minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish",
            "minecraft:pufferfish", "minecraft:squid", "minecraft:glow_squid", "minecraft:dolphin", "minecraft:tadpole");

    /** Дёшево: водный ли облик (без обращения к атрибутам). */
    public static boolean isAquaticId(String form) {
        return form != null && AQUATIC_IDS.contains(form);
    }

    /** Особенности текущего облика игрока (для чейнджлинга), иначе NONE. */
    public static Traits forPlayer(PlayerRpgData d) {
        if (d.race != Race.CHANGELING || d.form.isEmpty()) return NONE;
        return of(FormRegistry.typeOf(d.form));
    }

    @SuppressWarnings("unchecked")
    public static Traits of(EntityType<?> type) {
        if (type == null) return NONE;
        double hp = 20, spd = 0.23, atk = 0;
        try {
            AttributeSupplier sup = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            if (sup.hasAttribute(Attributes.MAX_HEALTH)) hp = sup.getBaseValue(Attributes.MAX_HEALTH);
            if (sup.hasAttribute(Attributes.MOVEMENT_SPEED)) spd = sup.getBaseValue(Attributes.MOVEMENT_SPEED);
            if (sup.hasAttribute(Attributes.ATTACK_DAMAGE)) atk = sup.getBaseValue(Attributes.ATTACK_DAMAGE);
        } catch (Throwable ignored) {
            // модовый моб без атрибутов — остаются значения по умолчанию
        }
        double healthDelta = Math.max(-8.0, Math.min(30.0, (hp - 20.0) * 0.5));
        double speedMult = Math.max(0.6, Math.min(1.5, spd / 0.23));
        double attackBonus = Math.max(0.0, Math.min(12.0, atk * 0.5));
        return new Traits(AQUATIC.contains(type), type == EntityType.WARDEN, SUN_BURN.contains(type),
                WATER_SENSITIVE.contains(type), FIRE_IMMUNE.contains(type), CLIMBERS.contains(type),
                healthDelta, speedMult, attackBonus);
    }
}
