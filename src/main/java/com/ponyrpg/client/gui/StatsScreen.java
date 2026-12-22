package com.ponyrpg.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ponyrpg.client.ClientSetup;
import com.ponyrpg.client.RpgCapabilityHelper;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.Stat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

import java.util.Locale;

/** Таблица прокачки (клавиша P) в оформлении выбранной расы. */
public class StatsScreen extends Screen {
    public StatsScreen() {
        super(Component.translatable("screen.ponyrpg.stats.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientSetup.KEY_STATS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static int darken(int rgb, float k) {
        int r = (int) (((rgb >> 16) & 255) * k), g = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
        return (r << 16) | (g << 8) | b;
    }

    private static String f1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String pct(double v) {
        return String.format(Locale.ROOT, "%.0f%%", v * 100.0);
    }

    /** Строка «что даёт характеристика». */
    private Component bonusText(Stat s, PlayerRpgData d) {
        int lvl = d.level(s);
        return switch (s) {
            case STRENGTH -> Component.translatable("stat.ponyrpg.strength.bonus", f1(Balance.attackBonus(lvl)), pct(Balance.mineSpeedMult(lvl) - 1));
            case AGILITY -> d.race.canFly()
                    ? Component.translatable("stat.ponyrpg.agility.bonus_fly", pct(Balance.sprintBonus(lvl)), pct(Balance.flightMult(lvl) * d.race.flight))
                    : Component.translatable("stat.ponyrpg.agility.bonus", pct(Balance.sprintBonus(lvl)));
            case MAGIC -> d.race.canCast
                    ? Component.translatable("stat.ponyrpg.magic.bonus", pct(Balance.spellPower(lvl) - 1), pct(1 - Balance.spellCdMult(lvl)))
                    : Component.translatable(d.race == Race.CHANGELING ? "stat.ponyrpg.magic.forms" : "stat.ponyrpg.magic.none");
            case CHARISMA -> Component.translatable("stat.ponyrpg.charisma.bonus", pct(Balance.tradeDiscount(lvl)));
        };
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Minecraft mc = Minecraft.getInstance();
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        if (d == null) return;
        StatsTheme th = StatsTheme.of(d.race);
        Font font = mc.font;

        // размер и положение таблицы
        float drawW = Mth.clamp(width - 16, 260, 560);
        drawW = Math.min(drawW, (height - 8) * th.srcW() / (float) th.srcH());
        float f = drawW / th.srcW();
        float drawH = th.srcH() * f;
        float ox = (width - drawW) / 2f, oy = (height - drawH) / 2f;
        g.blit(th.bg(), Math.round(ox), Math.round(oy), Math.round(drawW), Math.round(drawH),
                0, 0, StatsTheme.TEX_W, th.texH(), StatsTheme.TEX_W, th.texH());

        // заголовок
        Component head = Component.empty().append(title).append(Component.literal(" — ")).append(d.race.displayName());
        float ts = UiText.fit(font, head, Math.max(0.7f, 44 * f / 8f), (th.srcW() - 2 * 200) * f);
        UiText.draw(g, font, head, ox + th.titleCx() * f, oy + th.titleCy() * f, ts, th.titleColor(), UiText.CENTER, true);

        for (int i = 0; i < 4; i++) {
            Stat s = Stat.byIndex(i);
            int cy = th.iconCy()[i];
            int lvl = d.level(s);
            int cap = d.race.cap(s);

            // иконка
            int isz = Math.max(16, Math.round((th.iconR() * 2 + 6) * f));
            int ix = Math.round(ox + th.iconCx() * f - isz / 2f), iy = Math.round(oy + cy * f - isz / 2f);
            g.blit(th.icon(s), ix, iy, isz, isz, 0, 0, 128, 128, 128, 128);

            // название и уровень
            int nameColor = th.raceId().equals("earth_pony") ? darken(s.color, 0.72f) : s.color;   // читаемость на пергаменте
            Component name = s.displayName().copy().withStyle(st -> st.withColor(nameColor).withBold(true));
            float ns = Math.max(0.6f, 36 * f / 8f);
            float nx = ox + th.nameX() * f, ny = oy + (cy + th.dyName()) * f;
            UiText.draw(g, font, name, nx, ny, ns, 0xFFFFFF, UiText.LEFT, true);
            Component level = Component.translatable("screen.ponyrpg.stats.level", lvl, cap);
            float ls = Math.max(0.6f, 32 * f / 8f);
            float lx = nx + UiText.width(font, name, ns) + 26 * f;
            UiText.draw(g, font, level, lx, ny, ls, th.levelColor(), UiText.LEFT, true);

            // шкала опыта
            float bx1 = ox + th.barX1() * f, bx2 = ox + th.barX2() * f;
            float bh = Math.max(4f, th.barH() * f);
            float bcy = oy + (cy + th.dyBar()) * f;
            int x1 = Math.round(bx1), x2 = Math.round(bx2), y1 = Math.round(bcy - bh / 2f), y2 = Math.round(bcy + bh / 2f);
            float frac = lvl >= cap ? 1f : d.xp(s) / (float) Balance.xpToNext(lvl);
            g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
            g.fill(x1, y1, x2, y2, 0xFF000000 | th.trackColor());
            g.fill(x1, y1, x1 + Math.round((x2 - x1) * frac), y2, 0xFF000000 | s.color);

            // «опыт / до следующего» справа от шкалы
            Component nums = lvl >= cap
                    ? Component.translatable("screen.ponyrpg.stats.maxed")
                    : Component.literal(d.xp(s) + " / " + Balance.xpToNext(lvl));
            float numScale = Math.max(0.6f, 30 * f / 8f);
            UiText.draw(g, font, nums, ox + th.numX() * f, bcy, numScale, th.numColor(), UiText.LEFT, true);

            // что даёт характеристика
            Component desc = bonusText(s, d);
            float dsc = UiText.fit(font, desc, Math.max(0.6f, 28 * f / 8f), (th.descMaxX() - th.nameX()) * f);
            UiText.draw(g, font, desc, nx, oy + (cy + th.dyDesc()) * f, dsc, th.descColor(), UiText.LEFT, false);
        }
        // описание расы на свободной нижней панели пергамента
        float bx0 = ox + th.bottomX0() * f, bx1 = ox + th.bottomX1() * f;
        float by0 = oy + th.bottomY0() * f, by1 = oy + th.bottomY1() * f;
        float availW = bx1 - bx0 - 16 * f;
        float availH = by1 - by0 - 6 * f;
        float ds = Math.max(0.5f, 30 * f / 8f);
        List<FormattedCharSequence> desc = font.split(d.race.description(), Math.max(40, (int) (availW / ds)));
        while (desc.size() * 9f * ds > availH && ds > 0.45f) {   // не влезает — уменьшаем шрифт
            ds *= 0.9f;
            desc = font.split(d.race.description(), Math.max(40, (int) (availW / ds)));
        }
        float textH = desc.size() * 9f * ds;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(bx0 + 8 * f, by0 + ((by1 - by0) - textH) / 2f, 0);
        ps.scale(ds, ds, 1f);
        for (int i = 0; i < desc.size(); i++) {
            g.drawString(font, desc.get(i), 0, i * 9, th.descColor(), false);
        }
        ps.popPose();
        super.render(g, mx, my, pt);
    }
}
