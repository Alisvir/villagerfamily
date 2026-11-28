package com.xairis.desertweather;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер сообщает клиентам, идёт ли сейчас снегопад. */
public record SnowfallPayload(boolean snowfall) implements CustomPacketPayload {
    public static final Type<SnowfallPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DesertWeather.MODID, "snowfall"));

    public static final StreamCodec<FriendlyByteBuf, SnowfallPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(SnowfallPayload::new, SnowfallPayload::snowfall).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
