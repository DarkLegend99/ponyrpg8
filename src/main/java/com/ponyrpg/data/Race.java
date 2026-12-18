package com.ponyrpg.data;

import net.minecraft.network.chat.Component;

/**
 * Расы. Порядок характеристик в массивах: сила, ловкость, магия, харизма.
 * cap — максимум, выше которого характеристика у расы не растёт.
 */
public enum Race {
    //            id            база {С,Л,М,Х}        потолок               полёт  размер здоровье+ заклин.  шерсть    грива     глаза
    EARTH_PONY("earth_pony", new int[]{3, 1, 2, 1}, new int[]{25, 25, 2, 25}, 0f,    1.00f, 0.0,  false, 0xD9A066, 0x5B3A29, 0x3E7D32),
    PEGASUS("pegasus",       new int[]{2, 3, 2, 1}, new int[]{25, 25, 2, 25}, 1.0f,  1.00f, 0.0,  false, 0x8EC5F0, 0x2D5DA8, 0xC2185B),
    UNICORN("unicorn",       new int[]{1, 2, 3, 1}, new int[]{1, 25, 25, 25}, 0f,    1.00f, 0.0,  true,  0xC9A8E8, 0x5B3A8C, 0x7E57C2),
    GRIFFON("griffon",       new int[]{3, 2, 2, 1}, new int[]{25, 25, 2, 25}, 0.85f, 1.15f, 10.0, false, 0xC8A165, 0xF2F2F2, 0xF2A900),
    KIRIN("kirin",           new int[]{1, 2, 2, 1}, new int[]{25, 25, 25, 25}, 0f,   1.00f, 0.0,  false, 0x6C8FA3, 0xD9B88A, 0x3AA8D8),
    CHANGELING("changeling", new int[]{1, 1, 3, 1}, new int[]{25, 25, 25, 25}, 0.65f, 1.00f, 0.0, false, 0x1B1B22, 0x2FD5C8, 0x4FD0FF);

    public final String id;
    private final int[] base;
    private final int[] cap;
    /** 0 = летать не умеет; иначе множитель скорости полёта (пегас = 1.0). */
    public final float flight;
    /** Множитель размера модели и хитбокса (грифон крупнее). */
    public final float scale;
    /** Дополнительное здоровье со старта (10.0 = 5 сердец). */
    public final double bonusHealth;
    /** Только единороги владеют заклинаниями. */
    public final boolean canCast;
    public final int defCoat, defMane, defEyes;

    Race(String id, int[] base, int[] cap, float flight, float scale, double bonusHealth, boolean canCast,
         int defCoat, int defMane, int defEyes) {
        this.id = id;
        this.base = base;
        this.cap = cap;
        this.flight = flight;
        this.scale = scale;
        this.bonusHealth = bonusHealth;
        this.canCast = canCast;
        this.defCoat = defCoat;
        this.defMane = defMane;
        this.defEyes = defEyes;
    }

    public int base(Stat s) { return base[s.ordinal()]; }

    public int cap(Stat s) { return Math.min(Balance.MAX_LEVEL, cap[s.ordinal()]); }

    public boolean canFly() { return flight > 0f; }

    public boolean isCapped(Stat s) { return cap[s.ordinal()] < Balance.MAX_LEVEL; }

    public Component displayName() { return Component.translatable("race.ponyrpg." + id); }

    public Component description() { return Component.translatable("race.ponyrpg." + id + ".desc"); }

    public Component shortDescription() { return Component.translatable("race.ponyrpg." + id + ".short"); }

    public static Race byIndex(int i) {
        Race[] v = values();
        return v[Math.floorMod(i, v.length)];
    }

    public static Race byId(String id) {
        for (Race r : values()) {
            if (r.id.equalsIgnoreCase(id)) return r;
        }
        return null;
    }
}
