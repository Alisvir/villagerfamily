package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Сервер → всем клиентам: игрок принял облик зверя ("" — вернулся в свой облик). */
public record FormPayload(UUID player, String form) implements CustomPacketPayload {
    public static final Type<FormPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "form"));

    public static final StreamCodec<FriendlyByteBuf, FormPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUUID(p.player);
        buf.writeUtf(p.form);
    }, buf -> new FormPayload(buf.readUUID(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
