package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;

public enum LifeStatus {
    ALIVE, DEAD, ZOMBIE;

    public static final Codec<LifeStatus> CODEC = Codec.STRING.xmap(LifeStatus::valueOf, LifeStatus::name);
}
