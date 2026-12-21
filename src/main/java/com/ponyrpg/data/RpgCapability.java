package com.ponyrpg.data;

import com.ponyrpg.PonyRpgMod;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class RpgCapability {
    private RpgCapability() {}

    public static final Capability<PlayerRpgData> RPG = CapabilityManager.get(new CapabilityToken<>() {});
    private static final ResourceLocation ID = new ResourceLocation(PonyRpgMod.MODID, "rpg");

    /** Данные игрока или null (если capability ещё не прикреплена). */
    @Nullable
    public static PlayerRpgData get(@Nullable Player player) {
        if (player == null) return null;
        return player.getCapability(RPG).resolve().orElse(null);
    }

    @Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterCapabilitiesEvent event) {
            event.register(PlayerRpgData.class);
        }
    }

    @Mod.EventBusSubscriber(modid = PonyRpgMod.MODID)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void attach(AttachCapabilitiesEvent<Entity> event) {
            if (event.getObject() instanceof Player) {
                event.addCapability(ID, new Provider());
            }
        }

        @SubscribeEvent
        public static void clone(PlayerEvent.Clone event) {
            event.getOriginal().reviveCaps();
            PlayerRpgData from = get(event.getOriginal());
            PlayerRpgData to = get(event.getEntity());
            if (from != null && to != null) {
                to.copyFrom(from);
                if (event.isWasDeath()) {
                    to.flying = false;
                    to.beamOn = false;
                    to.shotCharges = Balance.SHOT_MAX_CHARGES;
                    to.shotRechargeEnd = 0L;
                    to.rageEnd = 0L;
                    to.rageGauge = 0f;
                }
            }
            event.getOriginal().invalidateCaps();
        }
    }

    private static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerRpgData data = new PlayerRpgData();
        private final LazyOptional<PlayerRpgData> optional = LazyOptional.of(() -> data);

        @NotNull
        @Override
        public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            return cap == RPG ? optional.cast() : LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.save(false);
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            data.load(nbt);
        }
    }
}
