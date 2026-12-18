package com.ponyrpg.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ponyrpg.client.ClientSetup;
import com.ponyrpg.data.WitchPotions;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

/** Круглое прозрачное меню зелий (облик ведьмы). Выбранное зелье можно бросить 3 раза на R. */
public class PotionWheelScreen extends Screen {
    private static final int N = WitchPotions.COUNT;
    private static final double TAU = Math.PI * 2.0;
    private static final float R_IN = 30f, R_OUT = 104f;
    private int hovered = -1;

    public PotionWheelScreen() {
        super(Component.translatable("screen.ponyrpg.potion_wheel"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientSetup.KEY_CAST.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hovered >= 0) {
            Net.sendToServer(new Packets.WitchPotion(hovered));
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void drawRing(GuiGraphics g, int cx, int cy) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder bb = tess.getBuilder();
        double half = TAU / (2.0 * N);
        for (int i = 0; i < N; i++) {
            double center = i * TAU / N - Math.PI / 2.0;
            double a0 = center - half + 0.03, a1 = center + half - 0.03;
            boolean hot = i == hovered;
            int r = hot ? 150 : 22, gr = hot ? 90 : 18, b = hot ? 240 : 44, a = hot ? 200 : 140;
            bb.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            int steps = 10;
            for (int s = 0; s <= steps; s++) {
                double ang = a0 + (a1 - a0) * s / steps;
                float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
                bb.vertex(m, cx + cos * R_OUT, cy + sin * R_OUT, 0).color(r, gr, b, a).endVertex();
                bb.vertex(m, cx + cos * R_IN, cy + sin * R_IN, 0).color(r, gr, b, a).endVertex();
            }
            tess.end();
        }
        RenderSystem.disableBlend();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int cx = width / 2, cy = height / 2;
        g.fill(0, 0, width, height, 0x28000000);   // лёгкое затемнение, меню прозрачное

        double dx = mx - cx, dy = my - cy;
        double dist = Math.sqrt(dx * dx + dy * dy);
        hovered = -1;
        if (dist > R_IN - 4 && dist < R_OUT + 30) {
            double ang = Math.atan2(dy, dx) + Math.PI / 2.0;
            if (ang < 0) ang += TAU;
            hovered = (int) Math.floor(ang / (TAU / N) + 0.5) % N;
        }

        drawRing(g, cx, cy);
        for (int i = 0; i < N; i++) {
            double ang = i * TAU / N - Math.PI / 2.0;
            int x = (int) Math.round(cx + Math.cos(ang) * (R_IN + R_OUT) / 2.0);
            int y = (int) Math.round(cy + Math.sin(ang) * (R_IN + R_OUT) / 2.0);
            g.renderItem(WitchPotions.stack(i), x - 8, y - 8);
        }
        Component label = hovered >= 0 ? WitchPotions.name(hovered) : Component.translatable("screen.ponyrpg.potion_wheel.hint");
        g.drawCenteredString(font, label, cx, cy - 4, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }
}
