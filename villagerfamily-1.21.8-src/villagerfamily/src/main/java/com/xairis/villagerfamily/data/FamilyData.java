package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.*;

/** Глобальная база родословной мира (хранится в data/villagerfamily.dat верхнего мира). */
public class FamilyData extends SavedData {
    public static final Codec<FamilyData> CODEC = RecordCodecBuilder.create(i -> i.group(
            VillagerRecord.CODEC.listOf().fieldOf("records").forGetter(d -> new ArrayList<>(d.records.values())),
            ChronicleEvent.CODEC.listOf().optionalFieldOf("chronicle", List.of()).forGetter(d -> d.events),
            Codec.STRING.listOf().optionalFieldOf("separations", List.of()).forGetter(d -> new ArrayList<>(d.separations))
    ).apply(i, FamilyData::fromLists));

    private static final int MAX_EVENTS = 3000;

    public static final SavedDataType<FamilyData> TYPE =
            new SavedDataType<>("villagerfamily", () -> new FamilyData(), CODEC, null);

    private final Map<UUID, VillagerRecord> records = new LinkedHashMap<>();
    private final Map<UUID, UUID> entityToRecord = new HashMap<>();
    private final List<ChronicleEvent> events = new ArrayList<>();
    /** Пары, которые расстались навсегда (ключ — два UUID записей). */
    private final Set<String> separations = new HashSet<>();

    public FamilyData() {}

    private static FamilyData fromLists(List<VillagerRecord> list, List<ChronicleEvent> events, List<String> separations) {
        FamilyData d = new FamilyData();
        for (VillagerRecord r : list) d.put(r);
        d.events.addAll(events);
        d.separations.addAll(separations);
        return d;
    }

    // ---------- расставания ----------

    private static String pairKey(UUID a, UUID b) {
        String x = a.toString(), y = b.toString();
        return x.compareTo(y) < 0 ? x + "|" + y : y + "|" + x;
    }

    public boolean isSeparated(UUID a, UUID b) {
        return a != null && b != null && separations.contains(pairKey(a, b));
    }

    public void separate(UUID a, UUID b) {
        separations.add(pairKey(a, b));
        setDirty();
    }

    // ---------- летопись ----------

    public void addEvent(ChronicleEvent e) {
        events.add(e);
        while (events.size() > MAX_EVENTS) events.remove(0);
        setDirty();
    }

    /** События в радиусе от точки, новые сверху. */
    public List<ChronicleEvent> eventsNear(BlockPos pos, int radius, int limit) {
        List<ChronicleEvent> out = new ArrayList<>();
        long r2 = (long) radius * radius;
        for (int i = events.size() - 1; i >= 0 && out.size() < limit; i--) {
            ChronicleEvent e = events.get(i);
            if (e.pos().distSqr(pos) <= r2) out.add(e);
        }
        return out;
    }

    /** День последнего события с ключом, начинающимся с prefix, рядом с точкой (или Long.MIN_VALUE). */
    public long lastEventDay(String prefix, BlockPos pos, int radius) {
        long r2 = (long) radius * radius;
        for (int i = events.size() - 1; i >= 0; i--) {
            ChronicleEvent e = events.get(i);
            if (e.key().startsWith(prefix) && e.pos().distSqr(pos) <= r2) return e.day();
        }
        return Long.MIN_VALUE;
    }

    /** Убрать последнее событие о персонаже, если оно с этим префиксом (смерть → зомби). */
    public void removeLastEventOf(UUID subject, String prefix) {
        for (int i = events.size() - 1; i >= 0; i--) {
            ChronicleEvent e = events.get(i);
            if (e.subject().isPresent() && e.subject().get().equals(subject)) {
                if (e.key().startsWith(prefix)) {
                    events.remove(i);
                    setDirty();
                }
                return;
            }
        }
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
