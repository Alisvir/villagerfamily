package com.xairis.villagerfamily;

import com.xairis.villagerfamily.data.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Переселенцы: иногда к деревне (колокол + жители + свободные кровати) приходит семья —
 * муж, жена и 0–2 малыша, все одного «народа» (типа жителя), со своими фамилиями и чертами.
 */
public final class Settlers {
    private static final String EVENT_PREFIX = "villagerfamily.chronicle.settlers";

    private Settlers() {}

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || !Config.SETTLERS.get()) return;
        if (level.getGameTime() % 1200 != 0) return; // раз в минуту
        for (ServerPlayer p : List.copyOf(level.players())) {
            if (level.random.nextDouble() < Config.SETTLER_CHANCE.get()) trySpawn(level, p.blockPosition(), false);
        }
    }

    /** Попытаться привести переселенцев к ближайшей деревне. force — без учёта паузы между приходами. */
    public static boolean trySpawn(ServerLevel level, BlockPos near, boolean force) {
        PoiManager poi = level.getPoiManager();
        Optional<BlockPos> bell = poi.findClosest(h -> h.is(PoiTypes.MEETING), near, 64, PoiManager.Occupancy.ANY);
        if (bell.isEmpty()) return false;
        BlockPos center = bell.get();

        if (level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(64)).size() < 2) return false;
        long freeBeds = poi.getCountInRange(h -> h.is(PoiTypes.HOME), center, 48, PoiManager.Occupancy.HAS_SPACE);
        if (freeBeds < 2) return false;

        FamilyData data = FamilyData.get(level.getServer());
        long today = FamilyLogic.currentDay(level.getServer());
        long last = data.lastEventDay(EVENT_PREFIX, center, 96);
        if (!force && last != Long.MIN_VALUE && today - last < Config.SETTLER_MIN_DAYS.get()) return false;

        BlockPos spot = findSpot(level, center);
        if (spot == null) return false;
        spawnFamily(level, spot, (int) Math.min(2, freeBeds - 2));
        return true;
    }

    private static BlockPos findSpot(ServerLevel level, BlockPos center) {
        RandomSource r = level.random;
        for (int i = 0; i < 20; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            int dist = 20 + r.nextInt(16);
            BlockPos column = new BlockPos(center.getX() + (int) (Math.cos(angle) * dist), 0,
                    center.getZ() + (int) (Math.sin(angle) * dist));
            if (!level.hasChunkAt(column)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.below()).isEmpty()) continue;
            if (Math.abs(top.getY() - center.getY()) > 12) continue;
            return top;
        }
        return null;
    }

    private static void spawnFamily(ServerLevel level, BlockPos pos, int maxKids) {
        RandomSource r = level.random;
        FamilyData data = FamilyData.get(level.getServer());
        long today = FamilyLogic.currentDay(level.getServer());
        Holder<VillagerType> people = BuiltInRegistries.VILLAGER_TYPE.getRandom(r).orElse(null);

        VillagerRecord father = person(Gender.MALE, r);
        VillagerRecord mother = person(Gender.FEMALE, r);
        if (!father.surname.equals(mother.surname)
                && r.nextDouble() < Config.WIFE_TAKES_SURNAME_CHANCE.get()) {
            mother.maidenSurname = mother.surname;
            mother.surname = father.surname;
        }
        father.spouses.add(mother.id);
        mother.spouses.add(father.id);

        List<VillagerRecord> kids = new ArrayList<>();
        int kidCount = maxKids <= 0 ? 0 : r.nextInt(maxKids + 1);
        for (int i = 0; i < kidCount; i++) {
            VillagerRecord k = person(NameGenerator.randomGender(r), r);
            k.surname = r.nextDouble() < Config.CHILD_FATHER_SURNAME_CHANCE.get() ? father.surname : mother.surname;
            k.father = father.id;
            k.mother = mother.id;
            k.bornDay = today;
            k.traits.clear();
            if (Config.TRAITS.get()) k.traits.addAll(Traits.inherit(father, mother, r));
            father.children.add(k.id);
            mother.children.add(k.id);
            kids.add(k);
        }

        spawn(level, pos, people, false, father, data);
        spawn(level, pos, people, false, mother, data);
        for (VillagerRecord k : kids) spawn(level, pos, people, true, k, data);

        List<String> names = new ArrayList<>();
        names.add(FamilyLogic.fullName(father));
        names.add(FamilyLogic.fullName(mother));
        for (VillagerRecord k : kids) names.add(FamilyLogic.fullName(k));
        String list = String.join(", ", names);

        FamilyLogic.chronicle(level, pos, father, "settlers", list);
        Component msg = Component.translatable("villagerfamily.settlers.arrived", list).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) < 128 * 128) p.sendSystemMessage(msg);
        }
    }

    private static VillagerRecord person(Gender gender, RandomSource r) {
        VillagerRecord v = new VillagerRecord(UUID.randomUUID());
        v.gender = gender;
        v.firstName = NameGenerator.firstName(gender, r);
        v.surname = NameGenerator.surname(r);
        v.bornDay = -1;
        if (Config.TRAITS.get()) v.traits.addAll(Traits.random(r));
        return v;
    }

    private static void spawn(ServerLevel level, BlockPos pos, Holder<VillagerType> people, boolean baby,
                              VillagerRecord record, FamilyData data) {
        Villager v = EntityType.VILLAGER.create(level, EntitySpawnReason.EVENT);
        if (v == null) return;
        RandomSource r = level.random;
        v.setPos(pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 2, pos.getY(), pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 2);
        if (people != null) v.setVillagerData(v.getVillagerData().withType(people));
        if (baby) v.setAge(-24000);
        record.entityId = v.getUUID();
        data.add(record); // запись готова до появления — onJoin подхватит имя и черты
        level.addFreshEntity(v);
    }
}
