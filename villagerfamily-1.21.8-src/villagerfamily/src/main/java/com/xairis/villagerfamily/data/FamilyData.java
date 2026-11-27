package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.*;

/** Глобальная база родословной мира (хранится в data/villagerfamily.dat верхнего мира). */
public class FamilyData extends SavedData {
    public static final Codec<FamilyData> CODEC = RecordCodecBuilder.create(i -> i.group(
            VillagerRecord.CODEC.listOf().fieldOf("records").forGetter(d -> new ArrayList<>(d.records.values()))
    ).apply(i, FamilyData::fromList));

    public static final SavedDataType<FamilyData> TYPE =
            new SavedDataType<>("villagerfamily", () -> new FamilyData(), CODEC, null);

    private final Map<UUID, VillagerRecord> records = new LinkedHashMap<>();
    private final Map<UUID, UUID> entityToRecord = new HashMap<>();

    public FamilyData() {}

    private static FamilyData fromList(List<VillagerRecord> list) {
        FamilyData d = new FamilyData();
        for (VillagerRecord r : list) d.put(r);
        return d;
    }

    public static FamilyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private void put(VillagerRecord r) {
        records.put(r.id, r);
        if (r.entityId != null) entityToRecord.put(r.entityId, r.id);
    }

    public void add(VillagerRecord r) {
        put(r);
        setDirty();
    }

    public void remove(VillagerRecord r) {
        records.remove(r.id);
        if (r.entityId != null) entityToRecord.remove(r.entityId);
        setDirty();
    }

    public VillagerRecord byId(UUID id) {
        return id == null ? null : records.get(id);
    }

    public VillagerRecord byEntity(UUID entityId) {
        UUID id = entityToRecord.get(entityId);
        return id == null ? null : records.get(id);
    }

    public void relink(VillagerRecord r, UUID newEntity) {
        if (r.entityId != null) entityToRecord.remove(r.entityId);
        r.entityId = newEntity;
        if (newEntity != null) entityToRecord.put(newEntity, r.id);
        setDirty();
    }

    public Collection<VillagerRecord> all() {
        return records.values();
    }
}
