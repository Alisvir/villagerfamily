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

    public static final ModConfigSpec.BooleanValue SNOWFALL = B
            .comment("Иногда вместо дождя в зелёных (умеренных) биомах идёт снег")
            .define("snowfall", true);

    public static final ModConfigSpec.DoubleValue SNOWFALL_CHANCE = B
            .comment("Шанс, что начавшийся дождь (не гроза) окажется снегопадом")
            .defineInRange("snowfallChance", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue SNOWFALL_MAX_TEMPERATURE = B
            .comment("Снег идёт в биомах с температурой до этого значения (равнины 0.8, лес 0.7, джунгли 0.95)")
            .defineInRange("snowfallMaxTemperature", 0.9, 0.2, 2.0);

    public static final ModConfigSpec.BooleanValue SNOW_SETTLES = B
            .comment("Во время снегопада на земле появляется снег")
            .define("snowSettles", true);

    public static final ModConfigSpec.BooleanValue SNOW_MELTS = B
            .comment("После снегопада снег в тёплых биомах постепенно тает")
            .define("snowMelts", true);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
