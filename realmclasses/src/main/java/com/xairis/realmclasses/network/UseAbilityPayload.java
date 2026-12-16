package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент → сервер: применить способность (слот 0–3) с силой 1–4. */
public record UseAbilityPayload(int slot, int power) implements CustomPacketPayload {
    public static final Type<UseAbilityPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "use_ability"));
    public static final StreamCodec<FriendlyByteBuf, UseAbilityPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> {
                buf.writeVarInt(p.slot);
                buf.writeVarInt(p.power);
            }, buf -> new UseAbilityPayload(buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
