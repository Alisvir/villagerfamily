package com.xairis.villagerfamily;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue REQUIRE_OPPOSITE_GENDER = B
            .comment("Дети рождаются только у пары М + Ж")
            .define("requireOppositeGender", true);

    public static final ModConfigSpec.BooleanValue PREVENT_INCEST = B
            .comment("Запретить детей у родителей с детьми и у братьев/сестёр")
            .define("preventIncest", true);

    public static final ModConfigSpec.DoubleValue WIFE_TAKES_SURNAME_CHANCE = B
            .comment("Шанс, что жена возьмёт фамилию мужа (0.0 — никогда, 1.0 — всегда). Решается один раз на пару")
            .defineInRange("wifeTakesSurnameChance", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CHILD_FATHER_SURNAME_CHANCE = B
            .comment("Шанс, что ребёнок получит фамилию отца (иначе — текущую фамилию матери)")
            .defineInRange("childFatherSurnameChance", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue INHERIT_TYPE = B
            .comment("Ребёнок наследует тип жителя (внешность/окрас, в т.ч. для We Don't Bite) от отца или матери 50 на 50")
            .define("inheritAppearance", true);

    public static final ModConfigSpec.BooleanValue TRAITS = B
            .comment("Черты характера жителей")
            .define("traits", true);

    public static final ModConfigSpec.DoubleValue TWIN_CHANCE = B
            .comment("Шанс близнецов, если у кого-то из родителей черта «Плодовитый»")
            .defineInRange("twinChance", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue SETTLERS = B
            .comment("Иногда в деревню приходит семья переселенцев")
            .define("settlers", true);

    public static final ModConfigSpec.IntValue SETTLER_MIN_DAYS = B
            .comment("Минимум игровых дней между переселенцами в одну деревню")
            .defineInRange("settlerMinDays", 5, 1, 1000);

    public static final ModConfigSpec.DoubleValue SETTLER_CHANCE = B
            .comment("Шанс прихода переселенцев за одну проверку (раз в минуту, когда игрок у деревни)")
            .defineInRange("settlerChance", 0.03, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue CHRONICLE_ON_LECTERN = B
            .comment("ПКМ пустой рукой по пустой кафедре (или Shift+ПКМ по любой) открывает летопись")
            .define("chronicleOnLectern", true);

    public static final ModConfigSpec.IntValue CHRONICLE_RADIUS = B
            .comment("Радиус (блоков) вокруг кафедры, события из которого попадают в летопись")
            .defineInRange("chronicleRadius", 128, 16, 1024);

    public static final ModConfigSpec.BooleanValue SHOW_NAMES = B
            .comment("Показывать имя жителя (как с биркой)")
            .define("showNames", true);

    public static final ModConfigSpec.BooleanValue NAMES_ALWAYS_VISIBLE = B
            .comment("Имя видно всегда, а не только при наведении")
            .define("namesAlwaysVisible", false);

    public static final ModConfigSpec.BooleanValue JOBLESS_OPENS_TREE = B
            .comment("ПКМ по жителю без профессии, по нитвиту или ребёнку открывает древо")
            .define("joblessOpensTree", true);

    public static final ModConfigSpec.BooleanValue TRADE_BUTTON = B
            .comment("Кнопка родословной в окне торговли (клиент)")
            .define("tradeButton", true);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
