package com.ponyrpg.data;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

/** Зелья, которые может бросать чейнджлинг в облике ведьмы (3 броска на выбор). */
public final class WitchPotions {
    private WitchPotions() {}

    public static final int COUNT = 8;
    public static final int CHARGES = 3;

    public static Potion potion(int index) {
        return switch (Math.floorMod(index, COUNT)) {
            case 0 -> Potions.HARMING;
            case 1 -> Potions.POISON;
            case 2 -> Potions.SLOWNESS;
            case 3 -> Potions.WEAKNESS;
            case 4 -> Potions.HEALING;
            case 5 -> Potions.REGENERATION;
            case 6 -> Potions.SWIFTNESS;
            default -> Potions.FIRE_RESISTANCE;
        };
    }

    public static ItemStack stack(int index) {
        return PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potion(index));
    }

    public static Component name(int index) {
        return Component.translatable("witch.ponyrpg.potion." + Math.floorMod(index, COUNT));
    }
}
