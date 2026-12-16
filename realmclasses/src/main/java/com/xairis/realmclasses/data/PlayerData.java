package com.xairis.realmclasses.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Класс, уровень, опыт и ресурс одного игрока. */
public class PlayerData {
    public static final int MAX_LEVEL = 20;

    public String cls = "";
    public int level = 1;
    public int xp = 0;
    public float resource = 0;
    /** Сколько способностей пути открыто (1 — после книги, до 4 — через алтарь). */
    public int unlocked = 1;
    /** Путеводитель уже выдан. */
    public boolean guideGiven = false;
    /** Специализация пути: 0 — не выбрана, 1 или 2 (см. Specs). */
    public int spec = 0;

    /** Окрас для облика ("fox"/"cat"), иначе пусто. */
    public String skinFor(String form) {
        return "fox".equals(form) ? foxSkin : "cat".equals(form) ? catSkin : "";
    }
    /** Испытание друида на 20-м уровне — приручённые звери (биты: кошка, попугай, волк, лиса). */
    public int trial = 0;

    public static final int TRIAL_DONE = 0b1111;
    /** Выбранные окрасы обликов друида. */
    public String foxSkin = Skins.DEFAULT_FOX;
    public String catSkin = Skins.DEFAULT_CAT;

    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("class", "").forGetter(d -> d.cls),
            Codec.INT.optionalFieldOf("level", 1).forGetter(d -> d.level),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(d -> d.xp),
            Codec.FLOAT.optionalFieldOf("resource", 0F).forGetter(d -> d.resource),
            Codec.BOOL.optionalFieldOf("guide", false).forGetter(d -> d.guideGiven),
            Codec.INT.optionalFieldOf("unlocked", 1).forGetter(d -> d.unlocked),
            Codec.INT.optionalFieldOf("spec", 0).forGetter(d -> d.spec),
            Codec.INT.optionalFieldOf("trial", 0).forGetter(d -> d.trial),
            Codec.STRING.optionalFieldOf("fox_skin", Skins.DEFAULT_FOX).forGetter(d -> d.foxSkin),
            Codec.STRING.optionalFieldOf("cat_skin", Skins.DEFAULT_CAT).forGetter(d -> d.catSkin)
    ).apply(i, PlayerData::create));

    private static PlayerData create(String cls, int level, int xp, float resource,
                                     boolean guide, int unlocked, int spec, int trial,
                                     String foxSkin, String catSkin) {
        PlayerData d = new PlayerData();
        d.cls = cls;
        d.level = level;
        d.xp = xp;
        d.resource = resource;
        d.guideGiven = guide;
        d.unlocked = unlocked;
        d.spec = spec;
        d.trial = trial;
        d.foxSkin = foxSkin;
        d.catSkin = catSkin;
        return d;
    }

    public ClassType classType() {
        return ClassType.byId(cls);
    }

    public static int xpNeeded(int level) {
        return 50 * level;
    }

    public float maxResource() {
        ClassType c = classType();
        if (c == null) return 0;
        return c.resource == Resource.MANA ? 60 + level * 5 + Specs.bonusMana(this) : 100;
    }

    /** Максимальная сила заклинаний: 1 (ур. 1–4), 2 (5–9), 3 (10–14), 4 (15–20). */
    public static int maxPower(int level) {
        return Math.min(4, 1 + level / 5);
    }
}
