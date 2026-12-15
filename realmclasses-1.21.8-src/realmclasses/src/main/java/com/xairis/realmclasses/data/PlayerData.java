package com.xairis.realmclasses.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Класс, уровень, опыт, ресурс и навыки профессий одного игрока. */
public class PlayerData {
    public static final int MAX_LEVEL = 20;

    public String cls = "";
    public int level = 1;
    public int xp = 0;
    public float resource = 0;
    public final int[] skills = new int[Profession.values().length];

    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("class", "").forGetter(d -> d.cls),
            Codec.INT.optionalFieldOf("level", 1).forGetter(d -> d.level),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(d -> d.xp),
            Codec.FLOAT.optionalFieldOf("resource", 0F).forGetter(d -> d.resource),
            Codec.INT.optionalFieldOf("mining", 0).forGetter(d -> d.skills[0]),
            Codec.INT.optionalFieldOf("blacksmithing", 0).forGetter(d -> d.skills[1]),
            Codec.INT.optionalFieldOf("leatherworking", 0).forGetter(d -> d.skills[2])
    ).apply(i, PlayerData::create));

    private static PlayerData create(String cls, int level, int xp, float resource, int mining, int smith, int leather) {
        PlayerData d = new PlayerData();
        d.cls = cls;
        d.level = level;
        d.xp = xp;
        d.resource = resource;
        d.skills[0] = mining;
        d.skills[1] = smith;
        d.skills[2] = leather;
        return d;
    }

    public ClassType classType() {
        return ClassType.byId(cls);
    }

    public int skill(Profession p) {
        return skills[p.ordinal()];
    }

    public static int xpNeeded(int level) {
        return 50 * level;
    }

    public float maxResource() {
        ClassType c = classType();
        if (c == null) return 0;
        return c.resource == Resource.MANA ? 100 + level * 10 : 100;
    }
}
