package com.ponyrpg.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Модель из JSON, запечённого tools/bake_models.py из файла Blockbench: иерархия групп, кубы с произвольными UV граней,
 * анимации (повороты, смещения, масштаб). Все координаты уже в системе модели Minecraft (пиксели, y вниз).
 */
public final class BbModel {
    private static final String[] FACES = {"N", "S", "W", "E", "U", "D"};
    /** Углы граней (левый-верхний, правый-верхний, правый-нижний, левый-нижний): 0 = min, 1 = max по x, y, z. */
    private static final int[][][] CORNERS = {
            {{0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0}},      // N  (-z)
            {{1, 0, 1}, {0, 0, 1}, {0, 1, 1}, {1, 1, 1}},      // S  (+z)
            {{0, 0, 1}, {0, 0, 0}, {0, 1, 0}, {0, 1, 1}},      // W  (-x)
            {{1, 0, 0}, {1, 0, 1}, {1, 1, 1}, {1, 1, 0}},      // E  (+x)
            {{1, 0, 0}, {0, 0, 0}, {0, 0, 1}, {1, 0, 1}},      // U  (-y, верх)
            {{1, 1, 0}, {0, 1, 0}, {0, 1, 1}, {1, 1, 1}},      // D  (+y, низ)
    };
    private static final float[][] NORMALS = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
    private static final float DEG = (float) (Math.PI / 180.0);

    public static final class Group {
        public final String name;
        public final int parent;
        final float ox, oy, oz;                 // начало координат группы
        final float rx, ry, rz;                 // поворот в покое (рад)
        float relX, relY, relZ;                 // смещение относительно родителя
        final List<Cube> cubes = new ArrayList<>();
        final List<Integer> children = new ArrayList<>();
        // состояние анимации
        float arx, ary, arz, apx, apy, apz, sx = 1f, sy = 1f, sz = 1f;

        Group(String name, int parent, float[] o, float[] r) {
            this.name = name;
            this.parent = parent;
            ox = o[0];
            oy = o[1];
            oz = o[2];
            rx = r[0] * DEG;
            ry = r[1] * DEG;
            rz = r[2] * DEG;
        }
    }

    public static final class Cube {
        public final String name;
        final int group;
        final float[] min, max, origin;
        final float rx, ry, rz;
        final float[][] uv = new float[6][];    // u1, v1, u2, v2 по граням N, S, W, E, U, D
        final int[] frot = new int[6];
        /** Класс раскраски (задаёт PonyModel). */
        public int tint;

        Cube(String name, int group, float[] min, float[] max, float[] origin, float[] r) {
            this.name = name;
            this.group = group;
            this.min = min;
            this.max = max;
            this.origin = origin;
            rx = r[0] * DEG;
            ry = r[1] * DEG;
            rz = r[2] * DEG;
        }
    }

    public static final class Channel {
        final float[] t;
        final float[][] v;
        final int[] mode;

        Channel(float[] t, float[][] v, int[] mode) {
            this.t = t;
            this.v = v;
            this.mode = mode;
        }
    }

    public static final class Anim {
        public final float length;
        public final boolean loop;
        /** группа -> [rot, pos, scl] (элементы могут быть null) */
        final Map<Integer, Channel[]> groups = new HashMap<>();

        Anim(float length, boolean loop) {
            this.length = length;
            this.loop = loop;
        }

        public boolean hasGroup(int g) {
            return groups.containsKey(g);
        }
    }

    public interface Painter {
        /** Заполняет rgba и возвращает true, если куб нужно рисовать. */
        boolean paint(Cube cube, float[] rgba);
    }

    public final String name;
    public final int texW, texH;
    public final Group[] groups;
    public final List<Cube> cubes = new ArrayList<>();
    public final Map<String, Anim> anims = new HashMap<>();
    private final Map<String, Integer> groupIndex = new HashMap<>();

    private BbModel(JsonObject o) {
        name = o.get("name").getAsString();
        JsonArray tex = o.getAsJsonArray("tex");
        texW = tex.get(0).getAsInt();
        texH = tex.get(1).getAsInt();
        JsonArray gs = o.getAsJsonArray("groups");
        groups = new Group[gs.size()];
        for (int i = 0; i < groups.length; i++) {
            JsonObject g = gs.get(i).getAsJsonObject();
            groups[i] = new Group(g.get("name").getAsString(), g.get("parent").getAsInt(), floats(g.getAsJsonArray("o")), floats(g.getAsJsonArray("r")));
            groupIndex.put(groups[i].name, i);
        }
        for (int i = 0; i < groups.length; i++) {
            Group g = groups[i];
            if (g.parent >= 0) {
                Group p = groups[g.parent];
                g.relX = g.ox - p.ox;
                g.relY = g.oy - p.oy;
                g.relZ = g.oz - p.oz;
                p.children.add(i);
            } else {
                g.relX = g.ox;
                g.relY = g.oy;
                g.relZ = g.oz;
            }
        }
        for (JsonElement ce : o.getAsJsonArray("cubes")) {
            JsonObject c = ce.getAsJsonObject();
            Cube cube = new Cube(c.get("n").getAsString(), c.get("g").getAsInt(), floats(c.getAsJsonArray("min")),
                    floats(c.getAsJsonArray("max")), floats(c.getAsJsonArray("o")), floats(c.getAsJsonArray("r")));
            JsonObject uv = c.getAsJsonObject("uv");
            for (int f = 0; f < 6; f++) {
                if (uv.has(FACES[f])) {
                    float[] a = floats(uv.getAsJsonArray(FACES[f]));
                    cube.uv[f] = new float[]{a[0], a[1], a[2], a[3]};
                    cube.frot[f] = (int) a[4];
                }
            }
            cubes.add(cube);
            groups[cube.group].cubes.add(cube);
        }
        JsonObject an = o.getAsJsonObject("anims");
        for (Map.Entry<String, JsonElement> e : an.entrySet()) {
            JsonObject a = e.getValue().getAsJsonObject();
            Anim anim = new Anim(a.get("len").getAsFloat(), a.get("loop").getAsBoolean());
            for (Map.Entry<String, JsonElement> ge : a.getAsJsonObject("ch").entrySet()) {
                JsonObject ch = ge.getValue().getAsJsonObject();
                Channel[] arr = new Channel[3];
                String[] keys = {"rot", "pos", "scl"};
                for (int k = 0; k < 3; k++) {
                    if (!ch.has(keys[k])) continue;
                    JsonArray kf = ch.getAsJsonArray(keys[k]);
                    float[] t = new float[kf.size()];
                    float[][] v = new float[kf.size()][3];
                    int[] mode = new int[kf.size()];
                    for (int i = 0; i < t.length; i++) {
                        JsonArray row = kf.get(i).getAsJsonArray();
                        t[i] = row.get(0).getAsFloat();
                        for (int c = 0; c < 3; c++) v[i][c] = row.get(c + 1).getAsFloat();
                        mode[i] = row.get(4).getAsInt();
                    }
                    arr[k] = new Channel(t, v, mode);
                }
                anim.groups.put(Integer.parseInt(ge.getKey()), arr);
            }
            anims.put(e.getKey(), anim);
        }
    }

    private static float[] floats(JsonArray a) {
        float[] r = new float[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsFloat();
        return r;
    }

    public static BbModel load(ResourceLocation location) {
        try (BufferedReader reader = Minecraft.getInstance().getResourceManager().getResource(location).orElseThrow().openAsReader()) {
            return new BbModel(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception e) {
            throw new RuntimeException("Не удалось загрузить модель " + location, e);
        }
    }

    /** Индекс группы по имени (root, body, neck, head, spell_fx, leg_fl, ..., tail, wing_l, wing_r) или -1. */
    public int group(String name) {
        Integer i = groupIndex.get(name);
        return i == null ? -1 : i;
    }

    // ================================================================== анимация
    public void reset() {
        for (Group g : groups) {
            g.arx = g.ary = g.arz = 0f;
            g.apx = g.apy = g.apz = 0f;
            g.sx = g.sy = g.sz = 1f;
        }
    }

    private static void sample(Channel c, float t, boolean loop, float[] out) {
        int n = c.t.length;
        if (n == 1 || t <= c.t[0]) {
            System.arraycopy(c.v[0], 0, out, 0, 3);
            return;
        }
        if (t >= c.t[n - 1]) {
            System.arraycopy(c.v[n - 1], 0, out, 0, 3);
            return;
        }
        int i = 0;
        while (i < n - 2 && c.t[i + 1] <= t) i++;
        float u = Mth.clamp((t - c.t[i]) / (c.t[i + 1] - c.t[i]), 0f, 1f);
        int mode = c.mode[i + 1];
        if (mode == 2) {
            System.arraycopy(c.v[i], 0, out, 0, 3);
            return;
        }
        if (mode == 1 && n >= 3) {
            int i0 = i == 0 ? (loop ? n - 2 : 0) : i - 1;
            int i3 = i + 2 >= n ? (loop ? 1 : n - 1) : i + 2;
            float u2 = u * u, u3 = u2 * u;
            for (int k = 0; k < 3; k++) {
                float p0 = c.v[i0][k], p1 = c.v[i][k], p2 = c.v[i + 1][k], p3 = c.v[i3][k];
                out[k] = 0.5f * ((2f * p1) + (-p0 + p2) * u + (2f * p0 - 5f * p1 + 4f * p2 - p3) * u2 + (-p0 + 3f * p1 - 3f * p2 + p3) * u3);
            }
            return;
        }
        for (int k = 0; k < 3; k++) out[k] = Mth.lerp(u, c.v[i][k], c.v[i + 1][k]);
    }

    private final float[] tmp = new float[3];

    /** Накладывает анимацию на группы (повороты и смещения складываются, масштаб перемножается). */
    public void apply(Anim a, float time, float weight) {
        if (a == null || weight <= 0f) return;
        float t = a.loop ? time - a.length * (float) Math.floor(time / a.length) : Mth.clamp(time, 0f, a.length);
        for (Map.Entry<Integer, Channel[]> e : a.groups.entrySet()) {
            Group g = groups[e.getKey()];
            Channel[] ch = e.getValue();
            if (ch[0] != null) {
                sample(ch[0], t, a.loop, tmp);
                g.arx += tmp[0] * DEG * weight;
                g.ary += tmp[1] * DEG * weight;
                g.arz += tmp[2] * DEG * weight;
            }
            if (ch[1] != null) {
                sample(ch[1], t, a.loop, tmp);
                g.apx += tmp[0] * weight;
                g.apy += tmp[1] * weight;
                g.apz += tmp[2] * weight;
            }
            if (ch[2] != null) {
                sample(ch[2], t, a.loop, tmp);
                g.sx *= Mth.lerp(weight, 1f, tmp[0]);
                g.sy *= Mth.lerp(weight, 1f, tmp[1]);
                g.sz *= Mth.lerp(weight, 1f, tmp[2]);
            }
        }
    }

    // ================================================================== рисование
    private final float[] rgba = new float[4];

    public void render(PoseStack ps, VertexConsumer vc, int light, int overlay, Painter painter) {
        if (groups.length > 0) renderGroup(ps, vc, light, overlay, painter, 0);
    }

    private void applyGroup(PoseStack ps, Group g) {
        ps.translate((g.relX + g.apx) / 16f, (g.relY + g.apy) / 16f, (g.relZ + g.apz) / 16f);
        float rx = g.rx + g.arx, ry = g.ry + g.ary, rz = g.rz + g.arz;
        if (rx != 0f || ry != 0f || rz != 0f) ps.mulPose(new Quaternionf().rotationZYX(rz, ry, rx));
        if (g.sx != 1f || g.sy != 1f || g.sz != 1f) ps.scale(g.sx, g.sy, g.sz);
    }

    /** Применяет к PoseStack преобразования от корня до группы (для предмета в копыте). */
    public void applyChain(PoseStack ps, int gi) {
        if (gi < 0) return;
        Group g = groups[gi];
        if (g.parent >= 0) applyChain(ps, g.parent);
        applyGroup(ps, g);
    }

    private void renderGroup(PoseStack ps, VertexConsumer vc, int light, int overlay, Painter painter, int gi) {
        Group g = groups[gi];
        if (g.sx == 0f || g.sy == 0f || g.sz == 0f) return;       // группа «выключена» масштабом
        ps.pushPose();
        applyGroup(ps, g);
        for (Cube c : g.cubes) {
            if (painter.paint(c, rgba)) drawCube(ps, vc, light, overlay, g, c);
        }
        for (int child : g.children) renderGroup(ps, vc, light, overlay, painter, child);
        ps.popPose();
    }

    private void drawCube(PoseStack ps, VertexConsumer vc, int light, int overlay, Group g, Cube c) {
        ps.pushPose();
        ps.translate((c.origin[0] - g.ox) / 16f, (c.origin[1] - g.oy) / 16f, (c.origin[2] - g.oz) / 16f);
        if (c.rx != 0f || c.ry != 0f || c.rz != 0f) ps.mulPose(new Quaternionf().rotationZYX(c.rz, c.ry, c.rx));
        PoseStack.Pose pose = ps.last();
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        for (int f = 0; f < 6; f++) {
            float[] uv = c.uv[f];
            if (uv == null) continue;
            float[][] uvs = {{uv[0], uv[1]}, {uv[2], uv[1]}, {uv[2], uv[3]}, {uv[0], uv[3]}};
            int shift = (c.frot[f] / 90) & 3;
            float[] n = NORMALS[f];
            for (int k = 0; k < 4; k++) {
                int[] cn = CORNERS[f][k];
                float[] t = uvs[(k + shift) & 3];
                float x = ((cn[0] == 1 ? c.max[0] : c.min[0]) - c.origin[0]) / 16f;
                float y = ((cn[1] == 1 ? c.max[1] : c.min[1]) - c.origin[1]) / 16f;
                float z = ((cn[2] == 1 ? c.max[2] : c.min[2]) - c.origin[2]) / 16f;
                vc.vertex(m, x, y, z).color(rgba[0], rgba[1], rgba[2], rgba[3]).uv(t[0] / texW, t[1] / texH)
                        .overlayCoords(overlay).uv2(light).normal(nm, n[0], n[1], n[2]).endVertex();
            }
        }
        ps.popPose();
    }
}
