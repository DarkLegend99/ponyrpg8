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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Магический выстрел: короткий летящий луч с текстурой, в цвете магии стрелка. Без частиц. */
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
        float cr = r + (1f - r) * 0.75f, cg = g + (1f - g) * 0.75f, cb = b + (1f - b) * 0.75f;

        Vec3 vel = e.getDeltaMovement();
        Vec3 dir = vel.lengthSqr() > 1.0E-6 ? vel.normalize() : new Vec3(0, 0, 1);
        float age = e.tickCount + pt;
        float len = 2.6f;                                                        // заметно длиннее
        float w = BeamModel.BASE_RADIUS * 5f * (1f + 0.1f * Mth.sin(age * 1.3f)); // значительно толще основного луча

        ps.pushPose();
        ps.translate(0.0, e.getBbHeight() * 0.5, 0.0);
        ps.mulPose(new Quaternionf().rotationTo(0f, 0f, 1f, (float) dir.x, (float) dir.y, (float) dir.z));
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(TEXTURE));
        // два скрещённых квада — луч виден с любой стороны
        beamQuad(ps, vc, len, w, r, g, b, 0.9f);
        ps.mulPose(Axis.ZP.rotationDegrees(90));
        beamQuad(ps, vc, len, w, r, g, b, 0.9f);
        ps.mulPose(Axis.ZP.rotationDegrees(-90));
        // высветленное ядро, как у основного луча
        beamQuad(ps, vc, len, w * 0.38f, cr, cg, cb, 1f);
        ps.mulPose(Axis.ZP.rotationDegrees(90));
        beamQuad(ps, vc, len, w * 0.38f, cr, cg, cb, 1f);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, light);
    }

    /** Квад в плоскости XZ: длина по Z (u), ширина по X (v), обе намотки. */
    private static void beamQuad(PoseStack ps, VertexConsumer vc, float len, float w,
                                 float r, float g, float b, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float z0 = -len / 2f, z1 = len / 2f, x0 = -w / 2f, x1 = w / 2f;
        int full = 0xF000F0;
        v(vc, m, n, x0, z0, 0f, 0f, r, g, b, a, full);
        v(vc, m, n, x1, z0, 0f, 1f, r, g, b, a, full);
        v(vc, m, n, x1, z1, 1f, 1f, r, g, b, a, full);
        v(vc, m, n, x0, z1, 1f, 0f, r, g, b, a, full);
        v(vc, m, n, x0, z1, 1f, 0f, r, g, b, a, full);
        v(vc, m, n, x1, z1, 1f, 1f, r, g, b, a, full);
        v(vc, m, n, x1, z0, 0f, 1f, r, g, b, a, full);
        v(vc, m, n, x0, z0, 0f, 0f, r, g, b, a, full);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float z, float u, float vv,
                          float r, float g, float b, float a, int light) {
        vc.vertex(m, x, 0f, z).color(r, g, b, a).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(n, 0f, 1f, 0f).endVertex();
    }
}
