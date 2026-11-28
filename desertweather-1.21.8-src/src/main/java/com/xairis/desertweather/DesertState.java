package com.xairis.desertweather;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class DesertState {
    /** Биомы-пустыни (объекты биомов с сервера и клиента). */
    private static final Set<Biome> DESERTS = ConcurrentHashMap.newKeySet();
    /** Идёт ли сейчас «пустынный дождь» (обновляется и сервером, и клиентом). */
    public static volatile boolean desertRain;
    /** Идёт ли сейчас снегопад в зелёных биомах (решает сервер, клиенту приходит пакетом). */
    public static volatile boolean snowfall;

    private DesertState() {}

    public static void collectBiomes(Level level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
        for (String raw : Config.BIOMES.get().split(",")) {
            ResourceLocation id = ResourceLocation.tryParse(raw.trim());
            if (id == null) continue;
            Biome biome = registry.getValue(ResourceKey.create(Registries.BIOME, id));
            if (biome != null) DESERTS.add(biome);
        }
    }

    public static boolean isDesert(Biome biome) {
        return DESERTS.contains(biome);
    }

    /** Зелёный биом, где может пойти «внезапный» снег: с осадками, не холодный, не пустыня. */
    public static boolean isSnowfallBiome(Biome biome) {
        if (!Config.SNOWFALL.get() || isDesert(biome) || !biome.hasPrecipitation()) return false;
        float t = biome.getBaseTemperature();
        return t > 0.15F && t <= Config.SNOWFALL_MAX_TEMPERATURE.get();
    }

    public static boolean isSandstorm(Level level, BlockPos pos) {
        return Config.SANDSTORMS.get() && level.isRaining() && !level.isThundering()
                && isDesert(level.getBiome(pos).value());
    }
}
