package com.xairis.villageloot;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED = B
            .comment("Ограничивать лут в деревнях")
            .define("enabled", true);

    public static final ModConfigSpec.IntValue LOOT_CHESTS_PER_VILLAGE = B
            .comment("Сколько сундуков/бочек с лутом может быть в одной деревне (в ванилле обычно 2–5)")
            .defineInRange("lootChestsPerVillage", 4, 0, 1000);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}
