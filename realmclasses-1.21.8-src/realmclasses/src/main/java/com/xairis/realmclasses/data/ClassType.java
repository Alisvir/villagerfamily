package com.xairis.realmclasses.data;

public enum ClassType {
    WARRIOR("warrior", Resource.RAGE, 0xFFC79C6E),
    MAGE("mage", Resource.MANA, 0xFF69CCF0),
    ROGUE("rogue", Resource.ENERGY, 0xFFFFF569),
    PRIEST("priest", Resource.MANA, 0xFFFFFFFF);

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
