package com.xairis.realmclasses.data;

/** Ресурс класса: мана (маг, жрец), ярость (воин), энергия (разбойник). */
public enum Resource {
    MANA(0xFF3A6BFF), RAGE(0xFFC41E3A), ENERGY(0xFFFFD100);

    public final int color;

    Resource(int color) {
        this.color = color;
    }

    public String key() {
        return "realmclasses.resource." + name().toLowerCase();
    }
}
