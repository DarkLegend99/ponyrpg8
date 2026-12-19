package com.ponyrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Рисует игрока как пони (вызывается из RenderPlayerEvent.Pre). */
public final class PonyRenderer {
    private PonyRenderer() {}

    /** Модель компактнее прежней (18 пикселей в высоту), поэтому слегка увеличиваем. */
    public static final float MODEL_SCALE = 1.2f;

    public static void render(Player player, PlayerRpgData d, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (player.isInvisible()) return;

        PonyModel model = PonyModel.of(d.race);
        boolean flying = player == mc.player ? ClientFlight.active : d.flying;
        boolean wingsOut = flying && d.race.canFly();

        PonyModel.Pose pose = pose(player, d, pt, flying, wingsOut);

        renderNameTag(player, ps, buf, light);

        ps.pushPose();
        applyRoot(player, d, pt, ps, flying);
        model.setupAnim(pose);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        model.render(ps, buf, light, overlay, d, wingsOut, pose.cast() >= 0f);
        renderHeldItem(player, model, ps, buf, light);
        ps.popPose();
    }

    public static PonyModel.Pose pose(Player player, PlayerRpgData d, float pt, boolean flying, boolean wingsOut) {
        Minecraft mc = Minecraft.getInstance();
        float bodyRot = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float headRot = Mth.rotLerp(pt, player.yHeadRotO, player.yHeadRot);
        float netYaw = Mth.clamp(Mth.wrapDegrees(headRot - bodyRot), -75f, 75f);
        float pitch = Mth.lerp(pt, player.xRotO, player.getXRot());
        float age = player.tickCount + pt;

        double mx = player.getX() - player.xo;
        double mz = player.getZ() - player.zo;
        float limbAmount = player.isPassenger() ? 0f : Math.min(1f, (float) Math.sqrt(mx * mx + mz * mz) * 4f);
        float limbSwing = Mth.lerp(pt, player.walkDistO, player.walkDist) * 6f;
        float attack = player.getAttackAnim(pt) > 0f ? player.getAttackAnim(pt) : -1f;
        boolean mining = player == mc.player && mc.gameMode != null && mc.gameMode.isDestroying();

        return new PonyModel.Pose(limbSwing, limbAmount, age, netYaw, pitch, flying, wingsOut,
                player.isSwimming(), player.isSprinting(), attack, mining, castTime(player,d,pt));
    }

    public static float castTime(Player player, PlayerRpgData d, float pt) {
        if (d.beamOn && d.race == com.ponyrpg.data.Race.UNICORN)
            return ((player.tickCount + pt) % Balance.CAST_TICKS) / 20f;
        long now = player.level().getGameTime();
        return d.castEnd > now ? (Balance.CAST_TICKS - (d.castEnd - now) + pt) / 20f : -1f;
    }

    public static void applyRoot(Player player, PlayerRpgData d, float pt, PoseStack ps, boolean flying) {
        float bodyRot = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
        float pitch = Mth.lerp(pt, player.xRotO, player.getXRot());
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - bodyRot));
        if (flying) {
            ps.translate(0.0, 0.85, 0.0);
            ps.mulPose(Axis.XP.rotationDegrees(-pitch * 0.6f));
            ps.translate(0.0, -0.85, 0.0);
        }
        float s = (d.gender == 1 ? 0.96f : 1.0f) * MODEL_SCALE;   // грифон крупнее за счёт самой модели
        ps.scale(-s, -s, s);
        ps.translate(0.0, -1.501, 0.0);

    }

    private static void renderHeldItem(Player player, PonyModel model, PoseStack ps, MultiBufferSource buf, int light) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        ItemDisplayContext ctx = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ps.pushPose();
        model.applyHoof(ps, left);
        ps.mulPose(Axis.XP.rotationDegrees(-90.0F));
        ps.mulPose(Axis.YP.rotationDegrees(180.0F));
        ps.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.45F);
        Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, ctx, left, ps, buf, player.level(),
                light, OverlayTexture.NO_OVERLAY, player.getId() + ctx.ordinal());
        ps.popPose();
    }

    /** Ник над головой (ванильный рендер игрока отменён, поэтому рисуем сами). */
    public static void renderNameTag(Player player, PoseStack ps, MultiBufferSource buf, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (!Minecraft.renderNames() || player == mc.getCameraEntity() || mc.player == null) return;
        if (player.isInvisibleTo(mc.player)) return;
        EntityRenderDispatcher disp = mc.getEntityRenderDispatcher();
        double distSq = disp.distanceToSqr(player);
        float maxDist = player.isDiscrete() ? 32.0F : 64.0F;
        if (distSq >= maxDist * maxDist) return;

        Component name = player.getDisplayName();
        boolean seeThrough = !player.isDiscrete();
        ps.pushPose();
        ps.translate(0.0F, player.getBbHeight() + 0.5F, 0.0F);
        ps.mulPose(disp.cameraOrientation());
        ps.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f m = ps.last().pose();
        int bg = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        Font font = mc.font;
        float x = -font.width(name) / 2.0F;
        font.drawInBatch(name, x, 0, 0x20FFFFFF, false, m, buf, seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, bg, light);
        if (seeThrough) {
            font.drawInBatch(name, x, 0, -1, false, m, buf, Font.DisplayMode.NORMAL, 0, light);
        }
        ps.popPose();
    }
}
