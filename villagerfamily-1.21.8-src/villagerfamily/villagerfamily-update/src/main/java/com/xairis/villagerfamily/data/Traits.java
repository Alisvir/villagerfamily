package com.xairis.villagerfamily.data;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Черты характера жителей. У каждого 1–2 черты, часть передаётся детям. */
public final class Traits {
    public static final String STURDY = "sturdy";       // Крепкий: +10 здоровья
    public static final String FRAIL = "frail";         // Хилый: −6 здоровья
    public static final String SWIFT = "swift";         // Шустрый: +20% скорости
    public static final String SLOW = "slow";           // Неторопливый: −15% скорости
    public static final String GENEROUS = "generous";   // Щедрый: цены ниже на ~20%
    public static final String GREEDY = "greedy";       // Жадный: цены выше на ~20%
    public static final String FERTILE = "fertile";     // Плодовитый: шанс близнецов
    public static final String FAITHFUL = "faithful";   // Однолюб: только с супругом, пока тот жив
    public static final String FICKLE = "fickle";       // Ветреный: не держится за супруга
    public static final String CHEERFUL = "cheerful";   // Весельчак: иногда радуется

    public static final List<String> ALL = List.of(STURDY, FRAIL, SWIFT, SLOW, GENEROUS, GREEDY,
            FERTILE, FAITHFUL, FICKLE, CHEERFUL);

    private static final Map<String, String> OPPOSITE = Map.of(
            STURDY, FRAIL, FRAIL, STURDY, SWIFT, SLOW, SLOW, SWIFT,
            GENEROUS, GREEDY, GREEDY, GENEROUS, FAITHFUL, FICKLE, FICKLE, FAITHFUL);

    /** Шанс, что ребёнок унаследует конкретную черту родителя. */
    private static final float INHERIT_CHANCE = 0.4F;

    private Traits() {}

    private static boolean fits(List<String> have, String t) {
        return have.size() < 2 && !have.contains(t) && !have.contains(OPPOSITE.get(t));
    }

    private static void addRandom(List<String> out, RandomSource r) {
        for (int i = 0; i < 20; i++) {
            String t = ALL.get(r.nextInt(ALL.size()));
            if (fits(out, t)) {
                out.add(t);
                return;
            }
        }
    }

    public static List<String> random(RandomSource r) {
        List<String> out = new ArrayList<>();
        addRandom(out, r);
        if (r.nextBoolean()) addRandom(out, r);
        return out;
    }

    public static List<String> inherit(VillagerRecord father, VillagerRecord mother, RandomSource r) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        if (father != null) set.addAll(father.traits);
        if (mother != null) set.addAll(mother.traits);
        List<String> pool = new ArrayList<>(set);
        for (int i = pool.size() - 1; i > 0; i--) { // перемешать
            int j = r.nextInt(i + 1);
            String tmp = pool.get(i);
            pool.set(i, pool.get(j));
            pool.set(j, tmp);
        }
        List<String> out = new ArrayList<>();
        for (String t : pool) if (r.nextFloat() < INHERIT_CHANCE && fits(out, t)) out.add(t);
        if (out.isEmpty()) addRandom(out, r);
        if (out.size() < 2 && r.nextFloat() < 0.3F) addRandom(out, r);
        return out;
    }
}
