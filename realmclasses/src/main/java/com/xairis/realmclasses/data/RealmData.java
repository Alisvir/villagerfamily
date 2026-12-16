package com.xairis.realmclasses.data;

import com.mojang.serialization.Codec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Данные всех игроков мира (data/realmclasses.dat). */
public class RealmData extends SavedData {
    public static final Codec<RealmData> CODEC = Codec.unboundedMap(Codec.STRING, PlayerData.CODEC)
            .xmap(RealmData::fromMap, RealmData::toMap);

    public static final SavedDataType<RealmData> TYPE =
            new SavedDataType<>("realmclasses", () -> new RealmData(), CODEC, null);

    private final Map<UUID, PlayerData> players = new HashMap<>();

    public RealmData() {}

    private static RealmData fromMap(Map<String, PlayerData> map) {
        RealmData d = new RealmData();
        map.forEach((k, v) -> d.players.put(UUID.fromString(k), v));
        return d;
    }

    private Map<String, PlayerData> toMap() {
        Map<String, PlayerData> out = new HashMap<>();
        players.forEach((k, v) -> out.put(k.toString(), v));
        return out;
    }

    public static RealmData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public PlayerData of(UUID player) {
        return players.computeIfAbsent(player, k -> {
            setDirty();
            return new PlayerData();
        });
    }
}
