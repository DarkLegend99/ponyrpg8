package com.ponyrpg.client.gui;

import com.ponyrpg.client.RpgCapabilityHelper;
import com.ponyrpg.data.DialogOption;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Stat;
import com.ponyrpg.net.Net;
import com.ponyrpg.net.Packets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Диалог с жителем / странствующим торговцем (Shift + ПКМ). Реплики открываются харизмой. */
public class DialogScreen extends Screen {
    private final Entity npc;

    public DialogScreen(Entity npc) {
        super(Component.translatable("screen.ponyrpg.dialog.title"));
        this.npc = npc;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        int cha = d == null ? 1 : d.level(Stat.CHARISMA);
        DialogOption[] opts = DialogOption.values();
        int w = 260;
        int x = (width - w) / 2;
        int y = height / 2 - 20;
        for (int i = 0; i < opts.length; i++) {
            final int idx = i;
            DialogOption o = opts[i];
            boolean ok = cha >= o.minCharisma;
            Component text = ok ? o.text()
                    : Component.empty().append(o.text().copy().withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("  ")).append(Component.translatable("screen.ponyrpg.dialog.need", o.minCharisma).withStyle(ChatFormatting.RED));
            Button b = Button.builder(text, btn -> {
                Net.sendToServer(new Packets.Dialog(npc.getId(), idx));
                onClose();
            }).bounds(x, y + i * 22, w, 20).build();
            b.active = ok;
            if (!ok) b.setTooltip(Tooltip.create(Component.translatable("screen.ponyrpg.dialog.locked", Stat.CHARISMA.displayName(), o.minCharisma)));
            addRenderableWidget(b);
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.ponyrpg.dialog.leave"), b -> onClose())
                .bounds(x, y + opts.length * 22 + 4, w, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int w = 280;
        int x = (width - w) / 2;
        int top = height / 2 - 70;
        g.fill(x - 2, top - 2, x + w + 2, top + 44, 0xFF120D24);
        g.fill(x, top, x + w, top + 42, 0xF0261E3F);
        g.drawCenteredString(font, npc.getDisplayName(), width / 2, top + 6, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("dialog.ponyrpg.greeting"), width / 2, top + 18, 0xD8D0F0);
        PlayerRpgData d = RpgCapabilityHelper.get(Minecraft.getInstance().player);
        int cha = d == null ? 1 : d.level(Stat.CHARISMA);
        g.drawCenteredString(font, Component.translatable("screen.ponyrpg.dialog.charisma", cha), width / 2, top + 30, Stat.CHARISMA.color);
        super.render(g, mx, my, pt);
    }
}
