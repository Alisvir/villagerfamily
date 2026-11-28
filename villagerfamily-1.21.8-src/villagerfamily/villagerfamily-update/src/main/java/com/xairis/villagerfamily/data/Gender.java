package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;

public enum Gender {
    MALE, FEMALE;

    public static final Codec<Gender> CODEC = Codec.STRING.xmap(Gender::valueOf, Gender::name);
}
