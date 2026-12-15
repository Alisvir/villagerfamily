package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент → сервер: игрок выбрал класс. */
public record ChooseClassPayload(String cls) implements CustomPacketPayload {
    public static final Type<ChooseClassPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "choose_class"));
    public static final StreamCodec<FriendlyByteBuf, ChooseClassPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> buf.writeUtf(p.cls), buf -> new ChooseClassPayload(buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
