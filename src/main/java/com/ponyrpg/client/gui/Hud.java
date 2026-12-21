package com.ponyrpg.client.gui;

import com.ponyrpg.client.ClientFlight;
import com.ponyrpg.client.ClientSetup;
import com.ponyrpg.client.RpgCapabilityHelper;
import com.ponyrpg.data.Balance;
import com.ponyrpg.data.FormRegistry;
import com.ponyrpg.data.MobAbility;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.Spell;
import com.ponyrpg.data.Stat;
import com.ponyrpg.data.WitchPotions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Шкалы: ярость кирина, выносливость полёта, текущее заклинание. */
public final class Hud {
    private Hud() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) return;
        PlayerRpgData d = RpgCapabilityHelper.get(mc.player);
        if (d == null || !d.created) return;

        Font font = mc.font;
        long now = mc.level.getGameTime();
        int x = 8, y = 8;

        // ---- Кирин: шкала зелёная -> красная
        if (d.race == Race.KIRIN) {
            boolean raging = d.isRaging(now);
            float frac = raging
                    ? Mth.clamp((d.rageEnd - now) / (float) Balance.RAGE_TICKS, 0f, 1f)
                    : Mth.clamp(d.rageGauge / Balance.RAGE_MAX, 0f, 1f);
            int r = (int) Mth.lerp(frac, 30f, 235f);
            int gr = (int) Mth.lerp(frac, 205f, 25f);
            int color = 0xFF000000 | (r << 16) | (gr << 8) | 30;
            boolean full = !raging && frac >= 1f;
            int border = full && (now / 5) % 2 == 0 ? 0xFFFFFFFF : 0xFF000000;
            g.fill(x - 1, y - 1, x + 101, y + 9, border);
            g.fill(x, y, x + 100, y + 8, 0xFF2A2A2A);
            g.fill(x, y, x + (int) (100 * frac), y + 8, color);
            Component label = raging
                    ? Component.translatable("hud.ponyrpg.rage_active")
                    : full ? Component.translatable("hud.ponyrpg.rage_ready", ClientSetup.KEY_ABILITY.getTranslatedKeyMessage())
                    : Component.translatable("hud.ponyrpg.rage");
            g.drawString(font, label, x + 104, y, 0xFFFFFF, true);
            y += 14;
        }

        // ---- Выносливость полёта
        if (d.canFly()) {
            float max = Balance.maxStamina(d.level(Stat.AGILITY));
            float st = ClientFlight.stamina < 0 ? max : ClientFlight.stamina;
            if (ClientFlight.active || st < max - 1) {
                float frac = Mth.clamp(st / max, 0f, 1f);
                int color = frac > 0.25f ? 0xFF4FC3F7 : 0xFFE05A3C;
                g.fill(x - 1, y - 1, x + 101, y + 7, 0xFF000000);
                g.fill(x, y, x + 100, y + 6, 0xFF2A2A2A);
                g.fill(x, y, x + (int) (100 * frac), y + 6, color);
                g.drawString(font, Component.translatable("hud.ponyrpg.stamina"), x + 104, y - 1, 0xFFFFFF, true);
                y += 12;
            }
        }

        // ---- Способность облика чейнджлинга (R)
        if (d.race == Race.CHANGELING && !d.form.isEmpty()) {
            MobAbility ab = MobAbility.forType(FormRegistry.typeOf(d.form));
            if (ab != null) {
                long cd = d.mobCd - now;
                Component key = ClientSetup.KEY_CAST.getTranslatedKeyMessage();
                Component line;
                if (ab == MobAbility.WITCH) {
                    line = d.witchCharges > 0
                            ? Component.translatable("hud.ponyrpg.witch", key, WitchPotions.name(d.witchPotion), d.witchCharges)
                            : Component.translatable("hud.ponyrpg.witch_choose", key);
                } else if (cd > 0) {
                    line = Component.translatable("hud.ponyrpg.spell_cd", ab.displayName(), String.format(java.util.Locale.ROOT, "%.1f", cd / 20.0));
                } else {
                    line = Component.translatable("hud.ponyrpg.spell_ready", key, ab.displayName());
                }
                g.drawString(font, line, x, y, Stat.MAGIC.color, true);
                y += 12;
            }
        }

        // ---- Текущее заклинание (только единороги)
        if (!d.knownSpells().isEmpty()) {
            Spell s = d.selected();
            if (s == Spell.SHOT) {
                Component line = Component.translatable("hud.ponyrpg.shot_charges",
                        ClientSetup.KEY_CAST.getTranslatedKeyMessage(), s.displayName(), d.shotCharges, Balance.SHOT_MAX_CHARGES);
                g.drawString(font, line, x, y, d.shotCharges > 0 ? Stat.MAGIC.color : 0xAAAAAA, true);
            } else if (s == Spell.BEAM && d.beamOn) {
                g.drawString(font, Component.translatable("hud.ponyrpg.beam_on", ClientSetup.KEY_CAST.getTranslatedKeyMessage()),
                        x, y, 0xFF000000 | d.magicColor(), true);
            } else {
                long cd = d.spellCd[s.ordinal()] - now;
                Component line = cd > 0
                        ? Component.translatable("hud.ponyrpg.spell_cd", s.displayName(), String.format(java.util.Locale.ROOT, "%.1f", cd / 20.0))
                        : Component.translatable("hud.ponyrpg.spell_ready", ClientSetup.KEY_CAST.getTranslatedKeyMessage(), s.displayName());
                g.drawString(font, line, x, y, cd > 0 ? 0xAAAAAA : Stat.MAGIC.color, true);
            }
        }
    }
}
