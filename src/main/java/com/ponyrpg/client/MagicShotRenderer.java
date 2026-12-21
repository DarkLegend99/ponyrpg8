package com.ponyrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.entity.MagicShot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Магический выстрел: текстура-шар, повёрнутая к камере, тонируется в цвет магии стрелка. Без частиц. */
public class MagicShotRenderer extends EntityRenderer<MagicShot> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(PonyRpgMod.MODID, "textures/entity/magic_shot.png");

    public MagicShotRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicShot e) {
        return TEXTURE;
    }

    @Override
    public void render(MagicShot e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int c = e.magicColor();
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        // ядро высветляем, как у луча
        float cr = r + (1f - r) * 0.75f, cg = g + (1f - g) * 0.75f, cb = b + (1f - b) * 0.75f;
        float age = e.tickCount + pt;
        float size = 0.5f * (1f + 0.08f * Mth.sin(age * 0.9f));   // лёгкая пульсация

        ps.pushPose();
        ps.translate(0.0, e.getBbHeight() * 0.5, 0.0);
        ps.mulPose(entityRenderDispatcher.cameraOrientation());   // billboard — всегда к камере
        ps.mulPose(Axis.ZP.rotationDegrees(age * 7f));            // лучи текстуры медленно вращаются
        ps.scale(size, size, size);
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(TEXTURE));
        quad(ps, vc, r, g, b, 1f);                                // ореол в цвете магии
        ps.scale(0.55f, 0.55f, 1f);
        quad(ps, vc, cr, cg, cb, 0.9f);                           // светлое ядро
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    private static void quad(PoseStack ps, VertexConsumer vc, float r, float g, float b, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int full = 0xF000F0;   // полная яркость — магия светится и в темноте
        v(vc, m, n, -0.5f, -0.5f, 0f, 1f, r, g, b, a, full);
        v(vc, m, n, 0.5f, -0.5f, 1f, 1f, r, g, b, a, full);
        v(vc, m, n, 0.5f, 0.5f, 1f, 0f, r, g, b, a, full);
        v(vc, m, n, -0.5f, 0.5f, 0f, 0f, r, g, b, a, full);
        // обратная намотка — видно с любой стороны
        v(vc, m, n, -0.5f, 0.5f, 0f, 0f, r, g, b, a, full);
        v(vc, m, n, 0.5f, 0.5f, 1f, 0f, r, g, b, a, full);
        v(vc, m, n, 0.5f, -0.5f, 1f, 1f, r, g, b, a, full);
        v(vc, m, n, -0.5f, -0.5f, 0f, 1f, r, g, b, a, full);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float vv,
                          float r, float g, float b, float a, int light) {
        vc.vertex(m, x, y, 0f).color(r, g, b, a).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(n, 0f, 0f, 1f).endVertex();
    }
}
