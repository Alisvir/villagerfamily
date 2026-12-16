package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент → сервер: выбран окрас облика ("fox" или "cat"). */
public record SkinPayload(String form, String skin) implements CustomPacketPayload {
    public static final Type<SkinPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "skin"));
    public static final StreamCodec<FriendlyByteBuf, SkinPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUtf(p.form);
        buf.writeUtf(p.skin);
    }, buf -> new SkinPayload(buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
