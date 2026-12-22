package com.ponyrpg.entity;

import com.ponyrpg.PonyRpgMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Сущности мода. */
public final class PonyEntities {
    private PonyEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PonyRpgMod.MODID);

    public static final RegistryObject<EntityType<MagicShot>> MAGIC_SHOT = ENTITIES.register("magic_shot",
            () -> EntityType.Builder.<MagicShot>of(MagicShot::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("magic_shot"));
}
