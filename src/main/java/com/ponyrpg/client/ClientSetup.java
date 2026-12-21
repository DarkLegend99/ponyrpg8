package com.ponyrpg.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.client.gui.Hud;
import com.ponyrpg.entity.PonyEntities;
import com.ponyrpg.client.MagicShotRenderer;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Регистрации на шине мода (только клиент): клавиши, слой модели, HUD. */
@Mod.EventBusSubscriber(modid = PonyRpgMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    private static final String CATEGORY = "key.categories.ponyrpg";
    public static final KeyMapping KEY_STATS = new KeyMapping("key.ponyrpg.stats", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);
    public static final KeyMapping KEY_ABILITY = new KeyMapping("key.ponyrpg.ability", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);
    public static final KeyMapping KEY_FORMS = new KeyMapping("key.ponyrpg.forms", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);
    public static final KeyMapping KEY_CAST = new KeyMapping("key.ponyrpg.cast", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping KEY_NEXT_SPELL = new KeyMapping("key.ponyrpg.next_spell", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_STATS);
        event.register(KEY_ABILITY);
        event.register(KEY_FORMS);
        event.register(KEY_CAST);
        event.register(KEY_NEXT_SPELL);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PonyEntities.MAGIC_SHOT.get(), MagicShotRenderer::new);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("hud", Hud::render);
    }
}
