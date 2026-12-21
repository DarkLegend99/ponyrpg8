package com.ponyrpg;

import com.ponyrpg.entity.PonyEntities;
import com.ponyrpg.net.Net;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(PonyRpgMod.MODID)
public class PonyRpgMod {
    public static final String MODID = "ponyrpg";

    public PonyRpgMod() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
        PonyEntities.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::init);
    }
}
