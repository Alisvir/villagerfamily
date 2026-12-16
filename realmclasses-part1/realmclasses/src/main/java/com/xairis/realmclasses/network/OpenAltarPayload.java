package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер → клиент: открыть (или обновить) окно алтаря. owned — биты купленных рецептов: 1–4 броня, 5 оружие. */
public record OpenAltarPayload(String cls, BlockPos pos, int owned) implements CustomPacketPayload {
    public static final Type<OpenAltarPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "open_altar"));
    public static final StreamCodec<FriendlyByteBuf, OpenAltarPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUtf(p.cls);
        buf.writeBlockPos(p.pos);
        buf.writeVarInt(p.owned);
    }, buf -> new OpenAltarPayload(buf.readUtf(), buf.readBlockPos(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
