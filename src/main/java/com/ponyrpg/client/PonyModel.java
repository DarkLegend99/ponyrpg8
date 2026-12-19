package com.ponyrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.Race;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.Map;

/**
 * Модель пони расы: геометрия, иерархия групп и анимации берутся из JSON (assets/ponyrpg/models/<раса>.json),
 * который делает tools/bake_models.py из файлов Blockbench. Здесь — выбор анимаций по состоянию игрока,
 * правила видимости частей (стили гривы/хвоста, метки, аксессуары) и раскраска по группам.
 */
public final class PonyModel {
    public static final ResourceLocation TEXTURE = new ResourceLocation(PonyRpgMod.MODID, "textures/entity/pony.png");
    /** Вторая текстура с той же раскладкой: полосы второго цвета гривы и хвоста. */
    public static final ResourceLocation TEXTURE_B = new ResourceLocation(PonyRpgMod.MODID, "textures/entity/pony_b.png");

    private static final Map<Race, PonyModel> CACHE = new EnumMap<>(Race.class);

    public static PonyModel of(Race race) {
        PonyModel m = CACHE.get(race);
        if (m == null) {
            m = new PonyModel(race);
            CACHE.put(race, m);
        }
        return m;
    }

    // классы раскраски
    private static final int COAT = 0, HOOF = 1, MANE = 2, EYE_BASE = 3, EYE_IRIS = 4, HORN = 5, WING = 6, BUG = 7,
            ACCENT = 8, NEUTRAL = 9, TALON = 10, FX = 11;

    /** Состояние для анимации. attack, cast < 0 — не бьёт / не колдует (cast — секунды с начала колдовства). */
    public record Pose(float limbSwing, float limbAmount, float age, float headYawDeg, float pitchDeg,
                       boolean flying, boolean wingsOut, boolean swimming, boolean sprinting,
                       float attack, boolean mining, float cast) {}

    private final Race race;
    private final BbModel model;
    private final int gHead, gWingL, gWingR, gSpell, gLegFR, gLegFL;

    private PonyModel(Race race) {
        this.race = race;
        this.model = BbModel.load(new ResourceLocation(PonyRpgMod.MODID, "models/" + race.id + ".json"));
        gHead = model.group("head");
        gWingL = model.group("wing_l");
        gWingR = model.group("wing_r");
        gSpell = model.group("spell_fx");
        gLegFR = model.group("leg_fr");
        gLegFL = model.group("leg_fl");
        for (BbModel.Cube c : model.cubes) c.tint = classify(c.name);
    }

    private static boolean isMane(String n) {
        return n.startsWith("mane_") || n.startsWith("forelock") || n.startsWith("tail_strand") || n.startsWith("kirin_mane")
                || n.startsWith("kirin_cheek") || n.startsWith("kirin_tail") || n.startsWith("tail0") || n.equals("tail1")
                || n.equals("tail2") || n.startsWith("tail3") || n.startsWith("tail4") || n.equals("tail_lion_tuft");
    }

    private static int classify(String n) {
        if (n.endsWith("_hoof")) return HOOF;
        if (n.startsWith("eye_")) return n.endsWith("iris") ? EYE_IRIS : EYE_BASE;
        if (n.startsWith("horn") || n.startsWith("kirin_crest")) return HORN;
        if (isMane(n)) return MANE;
        if (n.startsWith("wing_")) return WING;
        if (n.startsWith("bug_")) return BUG;
        if (n.startsWith("bow_")) return ACCENT;
        if (n.startsWith("spell_")) return FX;
        if (n.contains("_talon_")) return TALON;
        if (n.startsWith("beak") || n.startsWith("hat") || n.startsWith("mark_") || n.startsWith("lash")) return NEUTRAL;
        return COAT;
    }

    // ================================================================== анимация
    public void setupAnim(Pose p) {
        final float deg = (float) (Math.PI / 180.0);
        model.reset();
        BbModel.Anim fly = model.anims.get("fly");
        boolean moving = p.limbAmount() > 0.04f;
        boolean casting = p.cast() >= 0f;

        if (p.flying() && fly != null) {
            model.apply(fly, p.age() / 20f, 1f);
        } else {
            model.apply(model.anims.get("idle"), p.age() / 20f, 1f - Mth.clamp(p.limbAmount() * 2f, 0f, 1f));
            if (p.swimming()) {
                model.apply(model.anims.get("swim"), p.age() / 20f, 1f);
            } else if (moving) {
                BbModel.Anim a = model.anims.get(p.sprinting() ? "run" : "walk");
                if (a != null) {
                    float cycle = p.limbSwing() / 9.42f;                   // один шаг-цикл ≈ 9.42 ед. limbSwing
                    model.apply(a, (cycle - (float) Math.floor(cycle)) * a.length, Mth.clamp(p.limbAmount() * 1.5f, 0f, 1f));
                }
            }
        }
        if (casting) {
            BbModel.Anim c = moving && model.anims.containsKey("spellcastmove") ? model.anims.get("spellcastmove") : model.anims.get("spellcast");
            model.apply(c, p.cast(), 1f);
        }
        if (p.attack() >= 0f) {
            BbModel.Anim a = model.anims.get("attack");
            if (a != null) model.apply(a, p.attack() * a.length, 1f);
        }
        if (p.mining()) model.apply(model.anims.get("mine"), p.age() / 20f, 1f);

        // взгляд игрока поверх анимации
        if (gHead >= 0) {
            model.groups[gHead].arx += Mth.clamp(p.pitchDeg(), -60f, 60f) * deg;
            model.groups[gHead].ary += p.headYawDeg() * deg;
        }
        // крылья в полёте, если анимация полёта их не двигает
        if (p.wingsOut() && gWingL >= 0 && gWingR >= 0 && !(fly != null && fly.hasGroup(gWingL))) {
            float flap = Mth.sin(p.age() * 0.9f) * 0.65f;
            model.groups[gWingL].arz += -0.15f - flap;
            model.groups[gWingR].arz += 0.15f + flap;
        }
        // эффект заклинания виден только во время колдовства
        if (gSpell >= 0 && !casting) {
            BbModel.Group fx = model.groups[gSpell];
            fx.sx = fx.sy = fx.sz = 0f;
        }
    }

    /** Преобразования от корня до копыта (для предмета в руке). */
    public void applyHornTip(PoseStack ps) {
        model.applyChain(ps, gSpell >= 0 ? gSpell : gHead);
    }

    public void applyHoof(PoseStack ps, boolean left) {
        model.applyChain(ps, left ? gLegFL : gLegFR);
    }

    // ================================================================== правила видимости
    private boolean visible(String n, PlayerRpgData d, boolean wingsOut, boolean casting) {
        Race r = d.race;
        boolean griffon = r == Race.GRIFFON, kirin = r == Race.KIRIN;
        int ms = d.maneStyle, ts = d.tailStyle;
        if (n.startsWith("mark_")) return d.mark == Integer.parseInt(n.substring(5));
        if (n.startsWith("spell_")) return casting;
        if (n.startsWith("kirin_")) {
            if (!kirin) return false;
            if (n.startsWith("kirin_crest")) return true;
            if (n.startsWith("kirin_tail")) return ts == 0;
            return ms == 0;
        }
        if (n.contains("_talon_")) return griffon;
        if (n.endsWith("_hoof")) return !griffon;
        if (n.startsWith("wing_f")) return (r == Race.PEGASUS || griffon) && !wingsOut;
        if (n.startsWith("wing_s")) return (r == Race.PEGASUS || griffon) && wingsOut;
        if (n.startsWith("bug_f")) return r == Race.CHANGELING && !wingsOut;
        if (n.startsWith("bug_s")) return r == Race.CHANGELING && wingsOut;
        if (n.startsWith("mane_spike")) return ms == 4;
        if (n.startsWith("tail3_")) return ts == 3 && !griffon && !kirin;
        if (n.startsWith("tail4_")) return ts == 4 && !griffon && !kirin;
        boolean plain = !griffon && !kirin;
        switch (n) {
            case "muzzle", "jaw": return !griffon;
            case "eye_l_base", "eye_r_base": return d.eyeStyle != 1;
            case "lash_l", "lash_r": return d.gender == 1;
            case "lid_l", "lid_r": return d.eyeStyle == 2;
            case "forelock", "forelock_side":
                return ms != 4;
            case "forelock_curl_r", "forelock_tip", "mane_neck_ridge", "mane_neck_flow_l", "mane_neck_flow_r", "mane_shoulder_tuft":
                return ms == 0;
            case "mane_back": return ms != 4;
            case "mane_cap", "mane_side_l", "mane_side_r": return ms == 1;
            case "mane_lock_l": return ms == 2 || ms == 3;
            case "mane_curl_l", "mane_lock_r", "mane_curl_r": return ms == 3;
            case "mane_flow": return ms == 5;
            case "horn_base": return r == Race.UNICORN || r == Race.CHANGELING || kirin;
            case "horn_tip": return r == Race.UNICORN || r == Race.CHANGELING;
            case "horn_small": return false;
            case "beak_up", "beak_low": return griffon;
            case "hat_brim", "hat_crown": return d.accessory == 1;
            case "bow_c", "bow_l", "bow_r": return d.accessory == 2;
            case "tail0_a", "tail0_b", "tail0_c", "tail0_d", "tail_strand_l", "tail_strand_r": return ts == 0 && plain;
            case "tail1": return ts == 1 && plain;
            case "tail2": return ts == 2 && plain;
            case "tail_lion_rope": return griffon || kirin;
            case "tail_lion_tuft": return griffon;
            default: return true;
        }
    }

    // ================================================================== рисование
    public static int hornColor(Race r) {
        return switch (r) {
            case KIRIN -> 0xC93642;
            case CHANGELING -> 0x2A2A30;
            default -> 0xF0E0A8;
        };
    }

    private static float[] rgb(int c) {
        return new float[]{((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f};
    }

    public void render(PoseStack ps, MultiBufferSource buf, int light, int overlay, PlayerRpgData d, boolean wingsOut, boolean casting) {
        final float[] coat = rgb(d.coat), mane = rgb(d.mane), accent = rgb(d.maneAccent), eyes = rgb(d.eyes);
        final float[] horn = rgb(hornColor(d.race)), white = {1f, 1f, 1f}, talon = {0.96f, 0.72f, 0.2f};
        final float[] hoof = {coat[0] * 0.55f, coat[1] * 0.55f, coat[2] * 0.55f};
        final float[] wing = d.race == Race.PEGASUS ? coat : mane;

        // 1) основной проход
        VertexConsumer solid = buf.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        model.render(ps, solid, light, overlay, (c, out) -> {
            if (c.tint == BUG || !visible(c.name, d, wingsOut, casting)) return false;
            float[] col = switch (c.tint) {
                case HOOF -> hoof;
                case MANE -> mane;
                case EYE_IRIS, FX -> eyes;
                case HORN -> horn;
                case ACCENT -> accent;
                case WING -> wing;
                case TALON -> talon;
                case EYE_BASE, NEUTRAL -> white;
                default -> coat;
            };
            out[0] = col[0];
            out[1] = col[1];
            out[2] = col[2];
            out[3] = 1f;
            return true;
        });
        // 2) полосы гривы и хвоста вторым цветом (текстура B заполняет «дырки» текстуры A)
        VertexConsumer stripes = buf.getBuffer(RenderType.entityCutoutNoCull(TEXTURE_B));
        model.render(ps, stripes, light, overlay, (c, out) -> {
            if (c.tint != MANE || !visible(c.name, d, wingsOut, casting)) return false;
            out[0] = accent[0];
            out[1] = accent[1];
            out[2] = accent[2];
            out[3] = 1f;
            return true;
        });
        // 3) полупрозрачные крылья чейнджлинга
        if (d.race == Race.CHANGELING) {
            VertexConsumer trans = buf.getBuffer(RenderType.entityTranslucent(TEXTURE));
            model.render(ps, trans, light, overlay, (c, out) -> {
                if (c.tint != BUG || !visible(c.name, d, wingsOut, casting)) return false;
                out[0] = mane[0];
                out[1] = mane[1];
                out[2] = mane[2];
                out[3] = 0.7f;
                return true;
            });
        }
    }
}
