package com.ponyrpg.client.gui;

import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.Race;
import com.ponyrpg.data.Stat;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/**
 * Оформление таблицы характеристик для каждой расы. Все координаты — в пикселях исходного макета
 * (srcW × srcH); фон (stats_<раса>.png) и иконки (icon_<раса>_<хар>.png) делает tools/make_ui_assets.py.
 * bottomX0..bottomY1 — свободная нижняя панель (зона «bottom» из make_ui_assets.py) под описание расы.
 */
public record StatsTheme(String raceId, int srcW, int srcH, int texH,
                         int iconCx, int iconR, int[] iconCy,
                         int nameX, int dyName, int dyBar, int dyDesc,
                         int barX1, int barX2, int barH, int numX, int descMaxX,
                         int titleCx, int titleCy,
                         int titleColor, int levelColor, int descColor, int numColor, int trackColor,
                         int bottomX0, int bottomY0, int bottomX1, int bottomY1) {

    public static final int TEX_W = 1120;

    public ResourceLocation bg() {
        return new ResourceLocation(PonyRpgMod.MODID, "textures/gui/stats_" + raceId + ".png");
    }

    public ResourceLocation icon(Stat s) {
        return new ResourceLocation(PonyRpgMod.MODID, "textures/gui/icon_" + raceId + "_" + s.id + ".png");
    }

    private static final Map<Race, StatsTheme> THEMES = new EnumMap<>(Race.class);

    static {
        THEMES.put(Race.CHANGELING, new StatsTheme("changeling", 1678, 937, 625,
                242, 70, new int[]{190, 333, 472, 612},
                350, -42, 0, 41, 350, 928, 24, 958, 1100,
                808, 55, 0x79E8FF, 0xFFFFFF, 0xCFF3F3, 0xE0F0F0, 0x0A2A33,
                150, 718, 1570, 885));
        THEMES.put(Race.PEGASUS, new StatsTheme("pegasus", 1677, 938, 626,
                181, 75, new int[]{187, 340, 484, 626},
                285, -43, -1, 42, 283, 930, 26, 950, 1092,
                790, 50, 0xFFFFFF, 0xFFFFFF, 0xDCEBFF, 0xE8F2FF, 0x1B3560,
                215, 735, 1500, 888));
        THEMES.put(Race.KIRIN, new StatsTheme("kirin", 1678, 937, 625,
                185, 68, new int[]{194, 339, 483, 627},
                288, -40, -1, 42, 287, 900, 26, 915, 1050,
                828, 58, 0xFFFFFF, 0xFFFFFF, 0xE6DAFF, 0xE9E0FF, 0x2A2050,
                150, 740, 1520, 905));
        THEMES.put(Race.GRIFFON, new StatsTheme("griffon", 1678, 937, 625,
                181, 78, new int[]{181, 335, 490, 640},
                302, -34, 8, 48, 296, 940, 26, 955, 1100,
                813, 48, 0xFFFFFF, 0xFFFFFF, 0xEADCFF, 0xEFE6FF, 0x2D1E5A,
                140, 742, 1530, 905));
        THEMES.put(Race.UNICORN, new StatsTheme("unicorn", 1677, 938, 626,
                264, 66, new int[]{185, 323, 461, 598},
                352, -41, -3, 37, 350, 943, 24, 955, 1112,
                830, 55, 0xFFFFFF, 0xFFFFFF, 0xE9DFFF, 0xEFE8FF, 0x2A2250,
                195, 696, 1510, 862));
        THEMES.put(Race.EARTH_PONY, new StatsTheme("earth_pony", 1678, 937, 625,
                254, 72, new int[]{183, 332, 475, 616},
                358, -35, 3, 48, 356, 935, 26, 955, 1090,
                808, 58, 0xFFF3D6, 0x5A3416, 0x5A3416, 0x5A3416, 0x4A2A12,
                195, 712, 1450, 888));
    }

    public static StatsTheme of(Race race) { return THEMES.get(race); }
}
