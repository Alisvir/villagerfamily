package com.xairis.realmclasses.network;

import com.xairis.realmclasses.RealmClasses;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер → клиент: всё, что нужно панели способностей и окну персонажа. */
public record SyncPayload(String cls, int level, int xp, int xpNeeded, float resource, float maxResource,
                          int[] cooldowns, int unlocked, int spec, int trial,
                          String foxSkin, String catSkin) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "sync"));

    public static final StreamCodec<FriendlyByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUtf(p.cls);
        buf.writeVarInt(p.level);
        buf.writeVarInt(p.xp);
        buf.writeVarInt(p.xpNeeded);
        buf.writeFloat(p.resource);
        buf.writeFloat(p.maxResource);
        buf.writeVarIntArray(p.cooldowns);
        buf.writeVarInt(p.unlocked);
        buf.writeVarInt(p.spec);
        buf.writeVarInt(p.trial);
        buf.writeUtf(p.foxSkin);
        buf.writeUtf(p.catSkin);
    }, buf -> new SyncPayload(buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readFloat(), buf.readFloat(), buf.readVarIntArray(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
