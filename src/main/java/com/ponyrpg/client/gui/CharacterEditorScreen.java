package com.ponyrpg.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ponyrpg.client.RpgCapabilityHelper;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.Stat;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Редактор персонажа: раса, пол, цвета, стили гривы/хвоста/глаз, метка, аксессуар. */
public class CharacterEditorScreen extends Screen {
    private static final int TAB_COUNT = 4;   // шерсть, грива, полосы, глаза

    private Race race = Race.EARTH_PONY;
    private int gender = 0;
    private final int[] colors = {race.defCoat, race.defMane, race.defMane, race.defEyes};
    private int maneStyle = 0, tailStyle = 0, eyeStyle = 0, mark = 0, accessory = 0, tab = 0;
    private boolean customized = false;

    private final List<Button> raceButtons = new ArrayList<>();
    private final Button[] tabButtons = new Button[TAB_COUNT];
    private final ColorSlider[] sliders = new ColorSlider[3];
    private Button maneBtn, tailBtn, eyeBtn, markBtn, accBtn, genderBtn, confirmBtn;
    private final Random rnd = new Random();
    /** Поворот предпросмотра: тяните ЛКМ по модели, колесо — масштаб. */
    private float previewYaw = -25f;
    private float previewZoom = 1f;
    private boolean draggingPreview;

    public CharacterEditorScreen() {
        super(Component.translatable("screen.ponyrpg.editor.title"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;   // нельзя выйти без создания персонажа
    }

    @Override
    protected void init() {
        raceButtons.clear();
        int lx = 12, ty = 34;
        Race[] rs = Race.values();
        for (int i = 0; i < rs.length; i++) {
            final Race r = rs[i];
            Button b = Button.builder(r.displayName(), btn -> selectRace(r)).bounds(lx, ty + i * 22, 100, 20).build();
            b.setTooltip(Tooltip.create(r.description()));
            raceButtons.add(addRenderableWidget(b));
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.ponyrpg.editor.random"), b -> randomize())
                .bounds(lx, height - 28, 100, 20).build());

        int rx = width - 176, w = 164;
        int tw = w / TAB_COUNT;
        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            tabButtons[i] = addRenderableWidget(Button.builder(Component.translatable("screen.ponyrpg.editor.tab." + i), b -> selectTab(idx))
                    .bounds(rx + i * tw, 34, tw - 1, 20).build());
        }
        for (int c = 0; c < 3; c++) {
            sliders[c] = addRenderableWidget(new ColorSlider(rx, 62 + c * 22, w, 20, c));
        }
        int bw = (w - 4) / 2;
        int x2 = rx + bw + 4;
        maneBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { maneStyle = (maneStyle + 1) % PlayerRpgData.MANE_STYLES; refresh(); })
                .bounds(rx, 132, bw, 20).build());
        tailBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { tailStyle = (tailStyle + 1) % PlayerRpgData.TAIL_STYLES; refresh(); })
                .bounds(x2, 132, bw, 20).build());
        eyeBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { eyeStyle = (eyeStyle + 1) % PlayerRpgData.EYE_STYLES; refresh(); })
                .bounds(rx, 154, bw, 20).build());
        markBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { mark = (mark + 1) % PlayerRpgData.MARKS; refresh(); })
                .bounds(x2, 154, bw, 20).build());
        accBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { accessory = (accessory + 1) % PlayerRpgData.ACCESSORIES; refresh(); })
                .bounds(rx, 176, bw, 20).build());
        genderBtn = addRenderableWidget(Button.builder(Component.empty(), b -> { gender = 1 - gender; refresh(); })
                .bounds(x2, 176, bw, 20).build());
        confirmBtn = addRenderableWidget(Button.builder(Component.translatable("screen.ponyrpg.editor.confirm"), b -> confirm())
                .bounds(rx, height - 28, w, 20).build());
        refresh();
    }

    private void selectRace(Race r) {
        race = r;
        if (!customized) {
            colors[0] = r.defCoat;
            colors[1] = r.defMane;
            colors[2] = r.defMane;
            colors[3] = r.defEyes;
        }
        refresh();
    }

    private void selectTab(int t) {
        tab = t;
        refresh();
    }

    private int randomColor() {
        return Mth.hsvToRgb(rnd.nextFloat(), 0.25f + rnd.nextFloat() * 0.6f, 0.45f + rnd.nextFloat() * 0.55f);
    }

    private void randomize() {
        colors[0] = randomColor();
        colors[1] = randomColor();
        colors[2] = rnd.nextBoolean() ? colors[1] : randomColor();   // без полос или с полосами
        colors[3] = randomColor();
        maneStyle = rnd.nextInt(PlayerRpgData.MANE_STYLES);
        tailStyle = rnd.nextInt(PlayerRpgData.TAIL_STYLES);
        eyeStyle = rnd.nextInt(PlayerRpgData.EYE_STYLES);
        mark = rnd.nextInt(PlayerRpgData.MARKS);
        accessory = rnd.nextInt(PlayerRpgData.ACCESSORIES);
        customized = true;
        refresh();
    }

    private void confirm() {
        confirmBtn.active = false;
        Net.sendToServer(new Packets.CreateCharacter(race.ordinal(), gender, colors[0], colors[1], colors[2], colors[3],
                maneStyle, tailStyle, eyeStyle, mark, accessory));
    }

    private void refresh() {
        for (int i = 0; i < raceButtons.size(); i++) raceButtons.get(i).active = Race.byIndex(i) != race;
        for (int i = 0; i < TAB_COUNT; i++) tabButtons[i].active = i != tab;
        for (ColorSlider s : sliders) {
            if (s != null) s.syncFromColor();
        }
        maneBtn.setMessage(Component.translatable("screen.ponyrpg.editor.mane_style", maneStyle + 1));
        tailBtn.setMessage(Component.translatable("screen.ponyrpg.editor.tail_style", tailStyle + 1));
        eyeBtn.setMessage(Component.translatable("screen.ponyrpg.editor.eye_style", eyeStyle + 1));
        markBtn.setMessage(Component.translatable("screen.ponyrpg.editor.mark",
                mark == 0 ? Component.translatable("screen.ponyrpg.editor.none") : Component.literal(String.valueOf(mark))));
        accBtn.setMessage(Component.translatable("screen.ponyrpg.editor.accessory", Component.translatable("screen.ponyrpg.editor.accessory." + accessory)));
        genderBtn.setMessage(Component.translatable("gender.ponyrpg." + (gender == 0 ? "male" : "female")));
        applyDraft();
    }

    /** Записываем черновик в данные локального игрока — рендер рисует предпросмотр. */
    private void applyDraft() {
        Minecraft mc = Minecraft.getInstance();
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        if (d == null) return;
        d.race = race;
        d.gender = gender;
        d.coat = colors[0];
        d.mane = colors[1];
        d.maneAccent = colors[2];
        d.eyes = colors[3];
        d.maneStyle = maneStyle;
        d.tailStyle = tailStyle;
        d.eyeStyle = eyeStyle;
        d.mark = mark;
        d.accessory = accessory;
    }

    private boolean inPreview(double mx, double my) {
        int left = 118, right = width - 176 - 6, top = 30, bottom = height - 108;
        return mx >= left && mx <= right && my >= top && my <= bottom;
    }

    private void renderPreview(GuiGraphics g, int cx, int feet) {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity e = mc.player;
        if (e == null) return;
        int scale = Math.max(30, Math.round(Math.max(40, (feet - 40) * 100 / 145) * previewZoom));
        float bodyRot = e.yBodyRot, yRot = e.getYRot(), xRot = e.getXRot(), headRotO = e.yHeadRotO, headRot = e.yHeadRot;
        float bodyRotO = e.yBodyRotO, yRotO = e.yRotO, xRotO = e.xRotO;
        float yaw = 180.0F + previewYaw;
        e.yBodyRot = yaw;
        e.yBodyRotO = yaw;
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.setXRot(0f);
        e.xRotO = 0f;
        e.yHeadRot = yaw;
        e.yHeadRotO = yaw;
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        InventoryScreen.renderEntityInInventory(g, cx, feet, scale, pose, new Quaternionf(), e);
        e.yBodyRot = bodyRot;
        e.yBodyRotO = bodyRotO;
        e.setYRot(yRot);
        e.yRotO = yRotO;
        e.setXRot(xRot);
        e.xRotO = xRotO;
        e.yHeadRot = headRot;
        e.yHeadRotO = headRotO;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        boolean handled = super.mouseClicked(mx, my, button);
        if (!handled && button == 0 && inPreview(mx, my)) {
            draggingPreview = true;
            return true;
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingPreview) {
            previewYaw = Mth.wrapDegrees(previewYaw + (float) dx * 1.3f);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingPreview = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (inPreview(mx, my)) {
            previewZoom = Mth.clamp(previewZoom + (float) delta * 0.08f, 0.6f, 1.8f);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public void tick() {
        applyDraft();   // сервер мог прислать синхронизацию — возвращаем черновик
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.ponyrpg.editor.subtitle"), width / 2, 21, 0xB0B0C8);

        int cx = width / 2 - 6;
        int feet = height - 112;
        renderPreview(g, cx, feet);
        g.drawCenteredString(font, Component.translatable("screen.ponyrpg.editor.rotate_hint"), cx, feet + 6, 0x9A9AB8);

        // цветовые образцы под вкладками
        int rx = width - 176;
        int tw = 164 / TAB_COUNT;
        for (int i = 0; i < TAB_COUNT; i++) {
            g.fill(rx + i * tw + 1, 56, rx + (i + 1) * tw - 1, 60, 0xFF000000 | colors[i]);
        }

        // информация о расе
        int iy = height - 106;
        int cw = Math.max(110, width - 176 - 120 - 8);
        int ix = 118;
        StringBuilder sb = new StringBuilder();
        for (Stat s : Stat.values()) {
            sb.append(s.displayName().getString().charAt(0)).append(' ').append(race.base(s));
            if (race.isCapped(s)) sb.append('*');
            sb.append("   ");
        }
        g.drawString(font, race.displayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), ix, iy, 0xFFFFFF, false);
        g.drawString(font, sb.toString(), ix, iy + 11, 0xFFFFFF, false);
        // полное описание расы; если не помещается — уплотняем строки
        List<FormattedCharSequence> lines = font.split(race.description(), cw);
        int areaH = height - 8 - (iy + 24);
        float lineH = Math.min(9f, areaH / (float) Math.max(1, lines.size()));
        float sc = lineH / 9f;
        for (int i = 0; i < lines.size(); i++) {
            PoseStack ps = g.pose();
            ps.pushPose();
            ps.translate(ix, iy + 24 + i * lineH, 0);
            ps.scale(sc, sc, 1f);
            g.drawString(font, lines.get(i), 0, 0, 0xC8C0E0, false);
            ps.popPose();
        }
        super.render(g, mx, my, pt);
    }

    /** Ползунок одного канала (R/G/B) выбранного цвета. */
    private class ColorSlider extends AbstractSliderButton {
        private final int channel;

        ColorSlider(int x, int y, int w, int h, int channel) {
            super(x, y, w, h, Component.empty(), 0);
            this.channel = channel;
            syncFromColor();
        }

        private int shift() {
            return 16 - channel * 8;
        }

        void syncFromColor() {
            this.value = ((colors[tab] >> shift()) & 255) / 255.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("screen.ponyrpg.editor.channel." + channel, (int) Math.round(value * 255)));
        }

        @Override
        protected void applyValue() {
            int v = (int) Math.round(value * 255);
            colors[tab] = (colors[tab] & ~(255 << shift())) | (v << shift());
            customized = true;
            applyDraft();
        }
    }
}
