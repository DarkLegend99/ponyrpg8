package com.ponyrpg.data;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/** Все данные RPG одного игрока (хранятся как capability). */
public class PlayerRpgData {
    public static final int MANE_STYLES = 6, TAIL_STYLES = 5, EYE_STYLES = 3, MARKS = 10, ACCESSORIES = 3;

    // --- сохраняемые данные ---
    public boolean created = false;
    public Race race = Race.EARTH_PONY;
    public int gender = 0;                 // 0 = жеребец, 1 = кобылка
    public int coat = Race.EARTH_PONY.defCoat;
    public int mane = Race.EARTH_PONY.defMane;
    public int eyes = Race.EARTH_PONY.defEyes;
    public int maneAccent = Race.EARTH_PONY.defMane;   // второй цвет гривы/хвоста (полосы, бант)
    public int maneStyle = 0;              // 0..MANE_STYLES-1
    public int tailStyle = 0;              // 0..TAIL_STYLES-1
    public int eyeStyle = 0;               // 0..EYE_STYLES-1
    public int mark = 0;                   // метка на боку: 0 = нет, 1..9
    public int accessory = 0;              // 0 = нет, 1 = шляпа, 2 = бант
    public int witchPotion = 0;            // выбранное зелье (облик ведьмы)
    public int witchCharges = 0;           // сколько бросков осталось
    public final int[] level = {1, 1, 1, 1};
    public final int[] xp = {0, 0, 0, 0};
    public int selectedSpell = 0;          // ordinal Spell
    public float rageGauge = 0f;           // 0..100 (кирин)
    public String form = "";               // "" = свой облик; "minecraft:witch"; "player:<uuid>:<имя>"

    // --- синхронизируемые, но не сохраняемые ---
    public long rageEnd = 0L;              // игровое время окончания ярости
    public boolean flying = false;
    public boolean beamOn = false;
    public int shotCharges = 2;          // заряды магического выстрела
    public long shotRechargeEnd = 0L;    // когда восстановится следующий заряд
    public long mobCd = 0L;                // перезарядка способности облика (R)
    public long castEnd = 0L;              // игровое время конца анимации колдовства
    public final long[] spellCd = new long[Spell.values().length];

    // --- только сервер, не передаётся ---
    public transient boolean dirty = false;
    public transient boolean grantedFly = false;
    public transient boolean hasLast = false;
    public transient double lastX, lastY, lastZ;
    public transient double sprintDist, flyDist;
    public transient int jumpCount;
    public transient boolean rageReadyNotified = false;
    public transient long immortalEnd = 0L;     // бессмертие кирина после вспышки
    public transient int aquaAir = 300;         // «кислород» водных обликов
    public transient boolean blindApplied = false;
    public transient boolean senseActive = false;

    public int level(Stat s) { return level[s.ordinal()]; }

    public int xp(Stat s) { return xp[s.ordinal()]; }

    public boolean canFly() { return created && race.canFly() && !(race == Race.CHANGELING && FormTraits.isAquaticId(form)); }

    public int magicColor() {
        float r=((coat>>16)&255)/255f, g=((coat>>8)&255)/255f, b=(coat&255)/255f;
        float m=Math.max(r,Math.max(g,b));
        if(m<0.04f) return 0xFFFFFF;
        return (Math.round(r/m*255)<<16)|(Math.round(g/m*255)<<8)|Math.round(b/m*255);
    }

    public boolean isRaging(long gameTime) { return rageEnd > gameTime; }

    /** Начальные значения при создании персонажа. */
    public void createCharacter(Race race, int gender, int coat, int mane, int accent, int eyes,
                                int maneStyle, int tailStyle, int eyeStyle, int mark, int accessory) {
        this.race = race;
        this.gender = gender == 1 ? 1 : 0;
        this.coat = coat & 0xFFFFFF;
        this.mane = mane & 0xFFFFFF;
        this.maneAccent = accent & 0xFFFFFF;
        this.eyes = eyes & 0xFFFFFF;
        this.maneStyle = Math.floorMod(maneStyle, MANE_STYLES);
        this.tailStyle = Math.floorMod(tailStyle, TAIL_STYLES);
        this.eyeStyle = Math.floorMod(eyeStyle, EYE_STYLES);
        this.mark = Math.floorMod(mark, MARKS);
        this.accessory = Math.floorMod(accessory, ACCESSORIES);
        for (Stat s : Stat.values()) {
            level[s.ordinal()] = race.base(s);
            xp[s.ordinal()] = 0;
        }
        form = "";
        rageGauge = 0f;
        rageEnd = 0L;
        flying = false;
        beamOn = false;
        shotCharges = Balance.SHOT_MAX_CHARGES;
        shotRechargeEnd = 0L;
        witchCharges = 0;
        mobCd = 0L;
        selectedSpell = 0;
        java.util.Arrays.fill(spellCd, 0L);
        created = true;
        ensureSpellSelection();
        dirty = true;
    }

    public void resetCharacter() {
        created = false;
        form = "";
        flying = false;
        beamOn = false;
        shotCharges = Balance.SHOT_MAX_CHARGES;
        shotRechargeEnd = 0L;
        rageEnd = 0L;
        rageGauge = 0f;
        dirty = true;
    }

    /** Добавляет опыт; возвращает, сколько уровней получено. */
    public int addXp(Stat s, int amount) {
        int i = s.ordinal();
        int cap = race.cap(s);
        if (level[i] >= cap) {
            xp[i] = 0;
            return 0;
        }
        xp[i] += Math.max(0, amount);
        int gained = 0;
        while (level[i] < cap && xp[i] >= Balance.xpToNext(level[i])) {
            xp[i] -= Balance.xpToNext(level[i]);
            level[i]++;
            gained++;
        }
        if (level[i] >= cap) xp[i] = 0;
        dirty = true;
        return gained;
    }

    /** Принудительно задать уровень (команда). */
    public void setLevel(Stat s, int lvl) {
        int i = s.ordinal();
        level[i] = Math.max(1, Math.min(race.cap(s), lvl));
        xp[i] = 0;
        ensureSpellSelection();
        dirty = true;
    }

    public List<Spell> knownSpells() {
        List<Spell> list = new ArrayList<>();
        if (!created || !race.canCast) return list;
        int mag = level(Stat.MAGIC);
        for (Spell sp : Spell.values()) {
            if (sp.requiredMagic <= mag) list.add(sp);
        }
        return list;
    }

    public void ensureSpellSelection() {
        List<Spell> known = knownSpells();
        if (known.isEmpty()) return;
        Spell cur = Spell.byIndex(selectedSpell);
        if (!known.contains(cur)) selectedSpell = known.get(0).ordinal();
    }

    public Spell selected() {
        ensureSpellSelection();
        return Spell.byIndex(selectedSpell);
    }

    public void cycleSpell() {
        List<Spell> known = knownSpells();
        if (known.isEmpty()) return;
        int idx = known.indexOf(Spell.byIndex(selectedSpell));
        selectedSpell = known.get((idx + 1) % known.size()).ordinal();
        dirty = true;
    }

    // ---------------- NBT ----------------
    public CompoundTag save(boolean network) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("created", created);
        t.putString("race", race.id);
        t.putInt("gender", gender);
        t.putInt("coat", coat);
        t.putInt("mane", mane);
        t.putInt("eyes", eyes);
        t.putInt("accent", maneAccent);
        t.putInt("maneStyle", maneStyle);
        t.putInt("tailStyle", tailStyle);
        t.putInt("eyeStyle", eyeStyle);
        t.putInt("mark", mark);
        t.putInt("accessory", accessory);
        t.putInt("witchPotion", witchPotion);
        t.putInt("witchCharges", witchCharges);
        t.putIntArray("level", level);
        t.putIntArray("xp", xp);
        t.putInt("spell", selectedSpell);
        t.putFloat("gauge", rageGauge);
        t.putString("form", form);
        if (network) {
            t.putLong("rageEnd", rageEnd);
            t.putLong("mobCd", mobCd);
            t.putLong("castEnd", castEnd);
            t.putBoolean("flying", flying);
            t.putBoolean("beam", beamOn);
            t.putInt("shotCharges", shotCharges);
            t.putLong("shotRecharge", shotRechargeEnd);
            t.putLongArray("cd", spellCd);
        }
        return t;
    }

    public void load(CompoundTag t) {
        created = t.getBoolean("created");
        Race r = Race.byId(t.getString("race"));
        race = r != null ? r : Race.EARTH_PONY;
        gender = t.getInt("gender");
        coat = t.getInt("coat");
        mane = t.getInt("mane");
        eyes = t.getInt("eyes");
        maneAccent = t.contains("accent") ? t.getInt("accent") : mane;
        maneStyle = Math.floorMod(t.getInt("maneStyle"), MANE_STYLES);
        tailStyle = Math.floorMod(t.getInt("tailStyle"), TAIL_STYLES);
        eyeStyle = Math.floorMod(t.getInt("eyeStyle"), EYE_STYLES);
        mark = Math.floorMod(t.getInt("mark"), MARKS);
        accessory = Math.floorMod(t.getInt("accessory"), ACCESSORIES);
        witchPotion = Math.floorMod(t.getInt("witchPotion"), WitchPotions.COUNT);
        witchCharges = Math.max(0, Math.min(3, t.getInt("witchCharges")));
        int[] lv = t.getIntArray("level");
        int[] x = t.getIntArray("xp");
        for (int i = 0; i < 4; i++) {
            level[i] = i < lv.length ? Math.max(1, Math.min(Balance.MAX_LEVEL, lv[i])) : 1;
            xp[i] = i < x.length ? x[i] : 0;
        }
        selectedSpell = t.getInt("spell");
        rageGauge = t.getFloat("gauge");
        form = t.getString("form");
        if (t.contains("rageEnd")) {
            rageEnd = t.getLong("rageEnd");
            mobCd = t.getLong("mobCd");
            castEnd = t.getLong("castEnd");
            flying = t.getBoolean("flying");
            beamOn = t.getBoolean("beam");
            shotCharges = Math.max(0, Math.min(Balance.SHOT_MAX_CHARGES, t.getInt("shotCharges")));
            shotRechargeEnd = t.getLong("shotRecharge");
            long[] cd = t.getLongArray("cd");
            for (int i = 0; i < spellCd.length; i++) spellCd[i] = i < cd.length ? cd[i] : 0L;
        }
    }

    public void copyFrom(PlayerRpgData o) {
        load(o.save(true));
        dirty = true;
    }
}
