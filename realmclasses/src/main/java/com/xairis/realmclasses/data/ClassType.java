package com.xairis.realmclasses.data;

/** Пути (классы) из летописи Киарнелла. */
public enum ClassType {
    SUN_CATCHER("sun_catcher", Resource.MANA, 0xFFFFC94D),   // Ловец Солнца — Шеруру
    TRICKSTER("trickster", Resource.ENERGY, 0xFFA97BE0),      // Клинок тени
    WARRIOR("warrior", Resource.RAGE, 0xFFC79C6E),            // Воин — Гримхал
    DRUID("druid", Resource.MANA, 0xFF6FBF4A),                // Друид — Хамнори
    ENCHANTER("enchanter", Resource.MANA, 0xFF7FD4FF);        // Чародей — Звёздная Пыль

    public final String id;
    public final Resource resource;
    public final int color;

    ClassType(String id, Resource resource, int color) {
        this.id = id;
        this.resource = resource;
        this.color = color;
    }

    public String nameKey() {
        return "realmclasses.class." + id;
    }

    public String descKey() {
        return "realmclasses.class." + id + ".desc";
    }

    public static ClassType byId(String id) {
        for (ClassType c : values()) if (c.id.equals(id)) return c;
        return null;
    }
}
