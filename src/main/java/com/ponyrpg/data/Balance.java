package com.ponyrpg.data;

/** Все числа баланса в одном месте. */
public final class Balance {
    private Balance() {}

    public static final int BEAM_HIT_TICKS = 10;
    public static double beamRange(int mag) { return 16.0 + 0.5 * mag; }
    public static double beamDamage(int mag) { return 3.0 * spellPower(mag); }

    public static final int MAX_LEVEL = 25;
    public static final float RAGE_MAX = 100f;
    public static final int RAGE_TICKS = 200;          // 10 секунд
    public static final double RAGE_RADIUS = 3.0;
    public static final int CAST_TICKS = 36;             // длина анимации колдовства (1.8 с)
    public static final int IMMORTAL_TICKS = 40;         // 2 секунды бессмертия при вспышке ярости

    /** Опыт, нужный для перехода с уровня level на level+1. */
    public static int xpToNext(int level) {
        return 30 + 22 * level + 2 * level * level;
    }

    /** Бонус к урону (добавляется к атрибуту ATTACK_DAMAGE). */
    public static double attackBonus(int str) { return 0.25 * (str - 1); }

    /** Множитель скорости добычи блоков. */
    public static double mineSpeedMult(int str) { return 1.0 + 0.05 * (str - 1); }

    /** Бонус к скорости бега (MULTIPLY_BASE, только при беге). */
    public static double sprintBonus(int agi) { return 0.0125 * (agi - 1); }

    /** Множитель скорости полёта от ловкости. */
    public static double flightMult(int agi) { return 1.0 + 0.04 * (agi - 1); }

    /** Множитель силы заклинаний. */
    public static double spellPower(int mag) { return 1.0 + 0.07 * (mag - 1); }

    public static final int SHOT_MAX_CHARGES = 2;        // зарядов у выстрела
    public static final int SHOT_RECHARGE_TICKS = 50;    // один заряд за 2.5 с
    public static final int SHOT_SPAM_TICKS = 5;         // антиспам между выстрелами
    public static final float SHOT_SPEED = 2.2f;

    /** Урон магического выстрела (за один заряд). */
    public static double shotDamage(int mag) { return 5.0 * spellPower(mag); }

    /** Множитель перезарядки заклинаний (меньше = быстрее). */
    public static double spellCdMult(int mag) { return Math.max(0.5, 1.0 - 0.02 * (mag - 1)); }

    /** Доля скидки у торговцев. */
    public static double tradeDiscount(int cha) { return 0.016 * (cha - 1); }

    /** Максимум выносливости полёта. */
    public static float maxStamina(int agi) { return 400f + 16f * (agi - 1); }
}
