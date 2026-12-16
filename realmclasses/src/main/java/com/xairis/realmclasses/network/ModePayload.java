package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент → сервер: режим способностей (R) включён/выключен — нужен для тени Клинка тени. */
public record ModePayload(boolean on) implements CustomPacketPayload {
    public static final Type<ModePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "mode"));
    public static final StreamCodec<FriendlyByteBuf, ModePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeBoolean(p.on), buf -> new ModePayload(buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
