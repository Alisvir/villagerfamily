package com.xairis.villageloot;

import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

/** Сколько сундуков с лутом уже «выдала» каждая деревня (ключ — чанк начала структуры). */
public class LootBudget extends SavedData {
    public static final Codec<LootBudget> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
            .xmap(LootBudget::fromMap, LootBudget::toMap);

    public static final SavedDataType<LootBudget> TYPE =
            new SavedDataType<>("village_loot_budget", () -> new LootBudget(), CODEC, null);

    private final Map<Long, Integer> used = new HashMap<>();

    public LootBudget() {}

    private static LootBudget fromMap(Map<String, Integer> map) {
        LootBudget b = new LootBudget();
        map.forEach((k, v) -> b.used.put(Long.parseLong(k), v));
        return b;
    }

    private Map<String, Integer> toMap() {
        Map<String, Integer> out = new HashMap<>();
        used.forEach((k, v) -> out.put(Long.toString(k), v));
        return out;
    }

    public static LootBudget get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** true — у деревни ещё есть бюджет (и он уменьшен на 1), false — лута больше нет. */
    public boolean tryUse(long village, int limit) {
        int n = used.getOrDefault(village, 0);
        if (n >= limit) return false;
        used.put(village, n + 1);
        setDirty();
        return true;
    }
}
