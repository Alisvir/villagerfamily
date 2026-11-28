package com.xairis.foxtaming.client;

import com.xairis.foxtaming.FoxSkins;
import com.xairis.foxtaming.FoxTaming;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class FoxTextures {
    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    private FoxTextures() {}

    public static ResourceLocation get(String skin, boolean sleeping) {
        String key = skin + (sleeping ? "_sleep" : "");
        return CACHE.computeIfAbsent(key, k -> {
            if (FoxSkins.RED.equals(skin))
                return ResourceLocation.withDefaultNamespace(sleeping ? "textures/entity/fox/fox_sleep.png" : "textures/entity/fox/fox.png");
            if (FoxSkins.SNOW.equals(skin))
                return ResourceLocation.withDefaultNamespace(sleeping ? "textures/entity/fox/snow_fox_sleep.png" : "textures/entity/fox/snow_fox.png");
            return ResourceLocation.fromNamespaceAndPath(FoxTaming.MODID, "textures/entity/fox/" + k + ".png");
        });
    }
}
