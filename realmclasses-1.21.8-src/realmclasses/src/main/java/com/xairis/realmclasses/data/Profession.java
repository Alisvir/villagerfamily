package com.xairis.realmclasses.data;

public enum Profession {
    MINING, BLACKSMITHING, LEATHERWORKING;

    public static final int MAX_SKILL = 300;

    public String key() {
        return "realmclasses.profession." + name().toLowerCase();
    }

    public static Profession byName(String s) {
        for (Profession p : values()) if (p.name().equalsIgnoreCase(s)) return p;
        return null;
    }
}
