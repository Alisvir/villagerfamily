package com.xairis.realmclasses.data;

/**
 * Специализации пути — выбираются на алтаре с 10-го уровня, по две на путь.
 * Номер 1 или 2 хранится в PlayerData.spec (0 — не выбрана).
 *
 * Ловец Солнца: 1 Жар полудня (+20% урона способностей), 2 Свет рассвета (+40% лечения, +20 маны)
 * Клинок тени:  1 Убийца (удар из тени ×3 вместо ×1.5), 2 Мастер кистеня (оглушение 0.7 с, перезарядка 1.5 с)
 * Гримхал:      1 Берсерк (ярость +50%, урон способностей +15%, броня −2), 2 Защитник (+4 здоровья, +2 брони, стойкость)
 * Друид:        1 Страж (сильнее облик медведя), 2 Охотник (сильнее облик кошки, удар из тени ×1.5)
 * Чародей:      1 Звездопад (+20% урона способностей), 2 Хранитель звёзд (+30 маны, восстановление маны +50%)
 */
public final class Specs {
    public static final int LEVEL = 10;
    public static final int SWITCH_XP = 10;

    private Specs() {}

    public static boolean is(PlayerData d, ClassType c, int spec) {
        return d.classType() == c && d.spec == spec;
    }

    public static String nameKey(ClassType c, int spec) {
        return "realmclasses.spec." + c.id + "." + spec;
    }

    public static String descKey(ClassType c, int spec) {
        return nameKey(c, spec) + ".desc";
    }

    /** Прибавка к урону способностей от специализации. */
    public static float damageBonus(PlayerData d) {
        if (is(d, ClassType.SUN_CATCHER, 1) || is(d, ClassType.ENCHANTER, 1)) return 0.20F;
        if (is(d, ClassType.WARRIOR, 1)) return 0.15F;
        return 0F;
    }

    /** Множитель лечения способностями. */
    public static float healMultiplier(PlayerData d) {
        return is(d, ClassType.SUN_CATCHER, 2) ? 1.4F : 1F;
    }

    /** Прибавка к максимуму маны. */
    public static int bonusMana(PlayerData d) {
        if (is(d, ClassType.SUN_CATCHER, 2)) return 20;
        if (is(d, ClassType.ENCHANTER, 2)) return 30;
        return 0;
    }
}
