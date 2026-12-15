package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент → сервер: нажата клавиша способности (слот 0–3). */
public record UseAbilityPayload(int slot) implements CustomPacketPayload {
    public static final Type<UseAbilityPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "use_ability"));
    public static final StreamCodec<FriendlyByteBuf, UseAbilityPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> buf.writeVarInt(p.slot), buf -> new UseAbilityPayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
