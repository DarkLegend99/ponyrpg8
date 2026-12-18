package com.ponyrpg.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Рисование текста с масштабом и выравниванием (макеты рассчитаны на крупный шрифт). */
final class UiText {
    private UiText() {}

    static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    /** (x, y) — точка выравнивания; y — вертикальный центр строки. */
    static void draw(GuiGraphics g, Font font, Component text, float x, float y, float scale, int color, int align, boolean shadow) {
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, 0);
        ps.scale(scale, scale, 1f);
        int w = font.width(text);
        int ox = align == CENTER ? -w / 2 : align == RIGHT ? -w : 0;
        g.drawString(font, text, ox, -4, color, shadow);
        ps.popPose();
    }

    /** Ширина текста в GUI-пикселях при данном масштабе. */
    static float width(Font font, Component text, float scale) {
        return font.width(text) * scale;
    }

    /** Масштаб, при котором текст не шире maxWidth (но не больше scale). */
    static float fit(Font font, Component text, float scale, float maxWidth) {
        float w = font.width(text) * scale;
        return w <= maxWidth || w <= 0 ? scale : scale * maxWidth / w;
    }
}
