package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер → клиент: открыть окно выбора класса. */
public record OpenClassSelectPayload() implements CustomPacketPayload {
    public static final OpenClassSelectPayload INSTANCE = new OpenClassSelectPayload();
    public static final Type<OpenClassSelectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "open_class_select"));
    public static final StreamCodec<FriendlyByteBuf, OpenClassSelectPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
