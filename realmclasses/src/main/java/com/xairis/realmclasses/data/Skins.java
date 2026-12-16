package com.xairis.realmclasses.data;

import java.util.List;

/**
 * Окрасы обликов друида.
 * Лиса: окрасы мода Fox Taming (если он установлен; иначе только рыжая и снежная).
 * Кошка: оцелот или ванильные окрасы кошек.
 */
public final class Skins {
    public static final String FOXTAMING = "foxtaming";

    public static final List<String> FOX = List.of(
            "red", "red2", "cross", "silver", "gray", "gray2", "black", "fennec",
            "snow", "polar", "blue",
            "albino", "pink", "talon", "nether", "soul", "sculk", "ender", "skeleton", "zombie", "zombified");
    public static final List<String> FOX_VANILLA = List.of("red", "snow");

    public static final List<String> CAT = List.of(
            "ocelot", "tabby", "black", "red", "siamese", "british_shorthair", "calico",
            "persian", "ragdoll", "white", "jellie", "all_black");

    public static final String DEFAULT_FOX = "red";
    public static final String DEFAULT_CAT = "ocelot";

    private Skins() {}

    public static boolean foxTamingLoaded() {
        return net.neoforged.fml.ModList.get().isLoaded(FOXTAMING);
    }

    /** Окрасы, которые можно выбрать для облика ("fox" или "cat"). */
    public static List<String> available(String form) {
        if ("cat".equals(form)) return CAT;
        if ("fox".equals(form)) return foxTamingLoaded() ? FOX : FOX_VANILLA;
        return List.of();
    }

    public static boolean valid(String form, String skin) {
        return available(form).contains(skin);
    }
}
