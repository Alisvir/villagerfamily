package com.xairis.desertweather;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<String> BIOMES = B
            .comment("Биомы с пустынной погодой, через запятую")
            .define("biomes", "minecraft:desert");

    public static final ModConfigSpec.BooleanValue SANDSTORMS = B
            .comment("Песчаные бури в пустыне, когда в мире идёт дождь")
            .define("sandstorms", true);

    public static final ModConfigSpec.BooleanValue DESERT_RAIN = B
            .comment("Настоящий ливень с молниями в пустыне во время грозы")
            .define("desertRainDuringThunder", true);

    public static final ModConfigSpec.BooleanValue STORM_SLOWNESS = B
            .comment("Замедление I для игроков без шлема под открытым небом в бурю")
            .define("stormSlowness", true);

    public static final ModConfigSpec.IntValue STORM_VISIBILITY = B
            .comment("Дальность видимости в самый разгар бури (в блоках)")
            .defineInRange("stormVisibility", 20, 6, 128);

    public static final ModConfigSpec.IntValue PARTICLE_AMOUNT = B
            .comment("Песчинок за тик в разгар бури (0 — выключить)")
            .defineInRange("particleAmount", 30, 0, 200);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
