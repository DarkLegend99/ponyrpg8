package com.ponyrpg.client.gui;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.client.ClientHooks;
import com.ponyrpg.client.ClientSetup;
import com.ponyrpg.client.RpgCapabilityHelper;
import com.ponyrpg.data.FormRegistry;
import com.ponyrpg.data.FormRegistry.FormEntry;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Таблица обликов чейнджлинга (клавиша M) в оформлении «ночной замок» (по макету). */
public class FormsScreen extends Screen {
    private static final ResourceLocation BG = new ResourceLocation(PonyRpgMod.MODID, "textures/gui/forms.png");
    private static final int SRC_W = 1585, SRC_H = 992, TEX_W = 1120, TEX_H = 701;
    private static final int PER_PAGE = 7;
    /** Вертикальные центры строк-«пилюль» в координатах макета. */
    private static final int[] ROW_CY = {277, 355, 432, 510, 587, 666, 746};
    private static final int ROW_X0 = 400, ROW_X1 = 1190, ROW_HALF = 30;
    // нижние кнопки: x0, y0, x1, y1
    private static final int[] BTN_PREV = {395, 862, 488, 935};
    private static final int[] BTN_NEXT = {510, 862, 600, 935};
    private static final int[] BTN_OWN = {620, 860, 975, 935};
    private static final int[] BTN_CLOSE = {990, 860, 1200, 935};

    private List<FormEntry> all = new ArrayList<>();
    private final List<FormEntry> filtered = new ArrayList<>();
    private EditBox search;
    private int page = 0;
    private int unlockedCount = 0;
    private float f, ox, oy, drawW, drawH;

    public FormsScreen() {
        super(Component.translatable("screen.ponyrpg.forms.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void layout() {
        drawW = Mth.clamp(width - 16, 280, 600);
        drawW = Math.min(drawW, (height - 8) * SRC_W / (float) SRC_H);
        f = drawW / SRC_W;
        drawH = SRC_H * f;
        ox = (width - drawW) / 2f;
        oy = (height - drawH) / 2f;
    }

    @Override
    protected void init() {
        layout();
        Minecraft mc = Minecraft.getInstance();
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        all = FormRegistry.listForms(ClientHooks.seenPlayers, mc.player.getUUID());
        unlockedCount = 0;
        if (d != null) {
            for (FormEntry e : all) {
                if (FormRegistry.unlocked(d, e.req())) unlockedCount++;
            }
        }
        String old = search == null ? "" : search.getValue();
        int sx = Math.round(ox + 452 * f), sy = Math.round(oy + 172 * f);
        int sw = Math.round(738 * f), sh = Math.max(12, Math.round(46 * f));
        search = new EditBox(font, sx, sy, sw, sh, Component.translatable("screen.ponyrpg.forms.search"));
        search.setBordered(false);
        search.setTextColor(0xFFFFFF);
        search.setMaxLength(40);
        search.setHint(Component.translatable("screen.ponyrpg.forms.search").withStyle(ChatFormatting.GRAY));
        search.setValue(old);
        search.setResponder(s -> {
            page = 0;
            applyFilter();
        });
        addRenderableWidget(search);
        applyFilter();
    }

    private void applyFilter() {
        filtered.clear();
        String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT).trim();
        for (FormEntry e : all) {
            if (q.isEmpty() || e.name().getString().toLowerCase(Locale.ROOT).contains(q)) filtered.add(e);
        }
        page = Math.max(0, Math.min(page, pages() - 1));
    }

    private int pages() {
        return Math.max(1, (filtered.size() + PER_PAGE - 1) / PER_PAGE);
    }

    // ---------------------------------------------------------------- геометрия
    private float gx(float px) { return ox + px * f; }

    private float gy(float py) { return oy + py * f; }

    private boolean inside(double mx, double my, float x0, float y0, float x1, float y1) {
        return mx >= gx(x0) && mx <= gx(x1) && my >= gy(y0) && my <= gy(y1);
    }

    private boolean inside(double mx, double my, int[] r) {
        return inside(mx, my, r[0], r[1], r[2], r[3]);
    }

    private void highlight(GuiGraphics g, float x0, float y0, float x1, float y1) {
        g.fill(Math.round(gx(x0)), Math.round(gy(y0)), Math.round(gx(x1)), Math.round(gy(y1)), 0x3A9FFFF0);
    }

    // ---------------------------------------------------------------- ввод
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            Minecraft mc = Minecraft.getInstance();
            PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
            for (int i = 0; i < PER_PAGE; i++) {
                int idx = page * PER_PAGE + i;
                if (idx >= filtered.size()) break;
                if (inside(mx, my, ROW_X0, ROW_CY[i] - ROW_HALF, ROW_X1, ROW_CY[i] + ROW_HALF)) {
                    FormEntry e = filtered.get(idx);
                    if (d != null && FormRegistry.unlocked(d, e.req())) {
                        Net.sendToServer(new Packets.ChangeForm(e.id()));
                        onClose();
                    }
                    return true;
                }
            }
            if (inside(mx, my, BTN_PREV)) { page = Math.max(0, page - 1); return true; }
            if (inside(mx, my, BTN_NEXT)) { page = Math.min(pages() - 1, page + 1); return true; }
            if (inside(mx, my, BTN_OWN)) {
                Net.sendToServer(new Packets.ChangeForm(""));
                onClose();
                return true;
            }
            if (inside(mx, my, BTN_CLOSE)) { onClose(); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta != 0) {
            page = Math.max(0, Math.min(pages() - 1, page + (delta < 0 ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!search.isFocused()) {
            if (ClientSetup.KEY_FORMS.matches(keyCode, scanCode)) {
                onClose();
                return true;
            }
            if (keyCode == 263) { page = Math.max(0, page - 1); return true; }                 // ←
            if (keyCode == 262) { page = Math.min(pages() - 1, page + 1); return true; }       // →
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ---------------------------------------------------------------- рисование
    private Component rowLabel(FormEntry e, boolean unlocked, boolean current) {
        int dim = 0x7C8E8E;
        MutableComponent label = Component.empty();
        if (current) label.append(Component.literal("\u2714 ").withStyle(st -> st.withColor(0x55FF55)));
        label.append(e.name().copy().withStyle(st -> st.withColor(unlocked ? 0xFFFFFF : dim)));
        label.append(Component.literal("  [").withStyle(st -> st.withColor(unlocked ? 0xFFFFFF : dim)));
        int statColor = unlocked ? e.req().stat().color : dim;
        label.append(e.req().stat().displayName().copy().withStyle(st -> st.withColor(statColor)));
        label.append(Component.literal(" " + e.req().level() + "]").withStyle(st -> st.withColor(unlocked ? 0xFFFFFF : dim)));
        return label;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Minecraft mc = Minecraft.getInstance();
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        Font font = mc.font;
        g.blit(BG, Math.round(ox), Math.round(oy), Math.round(drawW), Math.round(drawH), 0, 0, TEX_W, TEX_H, TEX_W, TEX_H);

        // заголовок
        Component title = Component.translatable("screen.ponyrpg.forms.title");
        float ts = UiText.fit(font, title, Math.max(0.8f, 62 * f / 8f), 520 * f);
        UiText.draw(g, font, title, gx(795), gy(88), ts, 0xE9DEFF, UiText.CENTER, true);
        Component count = Component.translatable("screen.ponyrpg.forms.count", unlockedCount, all.size());
        UiText.draw(g, font, count, gx(795), gy(134), Math.max(0.6f, 34 * f / 8f), 0xE2F7F7, UiText.CENTER, true);

        // строки списка
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= filtered.size()) break;
            FormEntry e = filtered.get(idx);
            boolean unlocked = d != null && FormRegistry.unlocked(d, e.req());
            boolean current = d != null && e.id().equals(d.form);
            if (unlocked && inside(mx, my, ROW_X0, ROW_CY[i] - ROW_HALF, ROW_X1, ROW_CY[i] + ROW_HALF)) {
                highlight(g, ROW_X0, ROW_CY[i] - ROW_HALF + 2, ROW_X1, ROW_CY[i] + ROW_HALF - 2);
            }
            Component label = rowLabel(e, unlocked, current);
            float ls = UiText.fit(font, label, Math.max(0.7f, 44 * f / 8f), 740 * f);
            UiText.draw(g, font, label, gx(795), gy(ROW_CY[i]), ls, 0xFFFFFF, UiText.CENTER, true);
        }

        // нижние кнопки
        int[][] btns = {BTN_PREV, BTN_NEXT, BTN_OWN, BTN_CLOSE};
        for (int[] b : btns) {
            if (inside(mx, my, b)) highlight(g, b[0] + 10, b[1] + 10, b[2] - 10, b[3] - 10);
        }
        boolean hasPrev = page > 0, hasNext = page < pages() - 1;
        float arrow = Math.max(0.9f, 60 * f / 8f);
        UiText.draw(g, font, Component.literal("<"), gx(441), gy(898), arrow, hasPrev ? 0xFFFFFF : 0x5C7070, UiText.CENTER, true);
        UiText.draw(g, font, Component.literal(">"), gx(555), gy(898), arrow, hasNext ? 0xFFFFFF : 0x5C7070, UiText.CENTER, true);
        Component own = Component.translatable("screen.ponyrpg.forms.revert");
        UiText.draw(g, font, own, gx(798), gy(896), UiText.fit(font, own, Math.max(0.7f, 44 * f / 8f), 300 * f), 0xFFFFFF, UiText.CENTER, true);
        Component close = Component.translatable("screen.ponyrpg.close");
        UiText.draw(g, font, close, gx(1095), gy(897), UiText.fit(font, close, Math.max(0.7f, 44 * f / 8f), 170 * f), 0xFFFFFF, UiText.CENTER, true);
        UiText.draw(g, font, Component.literal((page + 1) + "/" + pages()), gx(1378), gy(918), Math.max(0.7f, 46 * f / 8f), 0x9BE6E6, UiText.CENTER, true);

        super.render(g, mx, my, pt);
    }
}
