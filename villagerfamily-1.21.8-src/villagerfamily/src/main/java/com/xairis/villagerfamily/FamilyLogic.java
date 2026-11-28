package com.xairis.villagerfamily;

import com.xairis.villagerfamily.data.*;
import com.xairis.villagerfamily.network.FamilyTreePayload;
import com.xairis.villagerfamily.network.TreeNode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;

import java.util.*;
import java.util.function.Predicate;

public final class FamilyLogic {
    private FamilyLogic() {}

    public static long currentDay(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** Возвращает запись жителя, при необходимости создаёт нового «основателя» со случайным именем. */
    public static VillagerRecord ensureRecord(ServerLevel level, Villager v) {
        FamilyData data = FamilyData.get(level.getServer());
        VillagerRecord r = data.byEntity(v.getUUID());
        if (r == null) {
            r = new VillagerRecord(UUID.randomUUID());
            r.gender = NameGenerator.randomGender(level.random);
            r.firstName = NameGenerator.firstName(r.gender, level.random);
            r.surname = NameGenerator.surname(level.random);
            r.bornDay = v.isBaby() ? currentDay(level.getServer()) : -1;
            r.entityId = v.getUUID();
            updateProfession(r, v);
            data.add(r);
        }
        return r;
    }

    public static void updateProfession(VillagerRecord r, Villager v) {
        v.getVillagerData().profession().unwrapKey()
                .ifPresent(k -> r.profession = k.location().toString());
    }

    /** Житель, с которым нельзя торговать: ребёнок, без профессии или нитвит. */
    public static boolean hasNoTrades(Villager v) {
        if (v.isBaby()) return true;
        String key = v.getVillagerData().profession().unwrapKey()
                .map(k -> k.location().toString()).orElse("minecraft:none");
        return key.equals("minecraft:none") || key.equals("minecraft:nitwit");
    }

    public static String fullName(VillagerRecord r) {
        return r.firstName + " " + NameGenerator.displaySurname(r.surname, r.gender);
    }

    public static Component nameComponent(VillagerRecord r) {
        MutableComponent c = Component.literal(fullName(r));
        boolean male = r.gender == Gender.MALE;
        c.append(Component.literal(male ? " ♂" : " ♀")
                .withStyle(male ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE));
        return c;
    }

    public static void applyName(LivingEntity e, VillagerRecord r) {
        if (!Config.SHOW_NAMES.get()) return;
        e.setCustomName(nameComponent(r));
        e.setCustomNameVisible(Config.NAMES_ALWAYS_VISIBLE.get());
    }

    public static Entity findEntity(MinecraftServer server, UUID id) {
        if (id == null) return null;
        for (ServerLevel l : server.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e != null) return e;
        }
        return null;
    }

    private static void refreshName(MinecraftServer server, VillagerRecord r) {
        if (findEntity(server, r.entityId) instanceof LivingEntity le) applyName(le, r);
    }

    // ---------- размножение ----------

    public static boolean canBreed(ServerLevel level, Villager a, Villager b) {
        VillagerRecord ra = ensureRecord(level, a);
        VillagerRecord rb = ensureRecord(level, b);
        if (Config.REQUIRE_OPPOSITE_GENDER.get() && ra.gender == rb.gender) return false;
        if (Config.PREVENT_INCEST.get() && closeKin(ra, rb)) return false;
        return true;
    }

    /**
     * Выбирает партнёра из видимых жителей: сначала свой супруг(а), иначе ближайший
     * подходящий житель противоположного пола (не близкий родственник). null — подходящих нет.
     */
    public static Villager choosePartner(ServerLevel level, Villager self) {
        Brain<Villager> brain = self.getBrain();
        Optional<NearestVisibleLivingEntities> visible = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
        if (visible.isEmpty()) return null;

        FamilyData data = FamilyData.get(level.getServer());
        VillagerRecord me = ensureRecord(level, self);
        Predicate<LivingEntity> suitable = e -> e instanceof Villager o && o != self && o.canBreed()
                && canBreed(level, self, o);
        Predicate<LivingEntity> spouse = e -> {
            VillagerRecord r = data.byEntity(e.getUUID());
            return r != null && me.spouses.contains(r.id);
        };

        Optional<LivingEntity> found = visible.get().findClosest(suitable.and(spouse));
        if (found.isEmpty()) found = visible.get().findClosest(suitable);
        return (Villager) found.orElse(null);
    }

    private static boolean closeKin(VillagerRecord a, VillagerRecord b) {
        if (a.id.equals(b.father) || a.id.equals(b.mother)) return true;
        if (b.id.equals(a.father) || b.id.equals(a.mother)) return true;
        if (a.father != null && a.father.equals(b.father)) return true;
        return a.mother != null && a.mother.equals(b.mother);
    }

    public static void onBirth(ServerLevel level, Villager a, Villager b, Villager child) {
        MinecraftServer server = level.getServer();
        FamilyData data = FamilyData.get(server);
        VillagerRecord ra = ensureRecord(level, a);
        VillagerRecord rb = ensureRecord(level, b);

        VillagerRecord father = ra, mother = rb;
        if (ra.gender == Gender.FEMALE && rb.gender == Gender.MALE) {
            father = rb;
            mother = ra;
        }
        boolean couple = father.gender == Gender.MALE && mother.gender == Gender.FEMALE;

        // Новая пара: один раз решаем, возьмёт ли жена фамилию мужа (по умолчанию 50 на 50)
        boolean newPair = !father.spouses.contains(mother.id);
        if (couple && newPair && !father.surname.equals(mother.surname)
                && level.random.nextDouble() < Config.WIFE_TAKES_SURNAME_CHANCE.get()) {
            if (mother.maidenSurname == null) mother.maidenSurname = mother.surname;
            mother.surname = father.surname;
            refreshName(server, mother);
        }
        if (!father.spouses.contains(mother.id)) father.spouses.add(mother.id);
        if (!mother.spouses.contains(father.id)) mother.spouses.add(father.id);

        VillagerRecord c = new VillagerRecord(UUID.randomUUID());
        c.gender = NameGenerator.randomGender(level.random);
        c.firstName = NameGenerator.firstName(c.gender, level.random);
        // фамилия отца или матери (если мать взяла фамилию мужа — они совпадают)
        c.surname = level.random.nextDouble() < Config.CHILD_FATHER_SURNAME_CHANCE.get()
                ? father.surname : mother.surname;
        c.father = father.id;
        c.mother = mother.id;
        c.bornDay = currentDay(server);
        c.entityId = child.getUUID();
        father.children.add(c.id);
        mother.children.add(c.id);
        data.add(c);
        applyName(child, c);
    }

    // ---------- смерть и превращения ----------

    public static void onDeath(ServerLevel level, LivingEntity e, DamageSource source) {
        FamilyData data = FamilyData.get(level.getServer());
        VillagerRecord r = data.byEntity(e.getUUID());
        if (r == null && e instanceof Villager v) r = ensureRecord(level, v);
        if (r == null) return;
        r.status = LifeStatus.DEAD;
        r.deathDay = currentDay(level.getServer());
        r.deathCause = source.getLocalizedDeathMessage(e).getString();
        data.setDirty();
    }

    public static void onConversion(ServerLevel level, LivingEntity from, LivingEntity to) {
        FamilyData data = FamilyData.get(level.getServer());
        if (from instanceof Villager && to instanceof ZombieVillager) {
            VillagerRecord r = data.byEntity(from.getUUID());
            if (r == null) return;
            r.status = LifeStatus.ZOMBIE;
            r.deathDay = currentDay(level.getServer());
            data.relink(r, to.getUUID());
        } else if (from instanceof ZombieVillager && to instanceof Villager v) {
            VillagerRecord r = data.byEntity(from.getUUID());
            if (r == null) return;
            // При появлении вылеченного жителя мог создаться пустой «основатель» — убираем его
            VillagerRecord fresh = data.byEntity(to.getUUID());
            if (fresh != null && fresh != r && !fresh.hasRelations()) data.remove(fresh);
            data.relink(r, to.getUUID());
            r.status = LifeStatus.ALIVE;
            r.deathDay = -1;
            r.deathCause = null;
            updateProfession(r, v);
            applyName(v, r);
        }
    }

    // ---------- древо ----------

    public static void sendTree(MinecraftServer server, ServerPlayer player, VillagerRecord r) {
        FamilyData data = FamilyData.get(server);
        VillagerRecord f = data.byId(r.father), m = data.byId(r.mother);

        TreeNode[] grand = new TreeNode[4];
        if (f != null) {
            grand[0] = node(server, data.byId(f.father));
            grand[1] = node(server, data.byId(f.mother));
        }
        if (m != null) {
            grand[2] = node(server, data.byId(m.father));
            grand[3] = node(server, data.byId(m.mother));
        }

        LinkedHashSet<UUID> sibIds = new LinkedHashSet<>();
        if (f != null) sibIds.addAll(f.children);
        if (m != null) sibIds.addAll(m.children);
        sibIds.remove(r.id);

        FamilyTreePayload payload = new FamilyTreePayload(
                node(server, r), grand, node(server, f), node(server, m),
                nodes(server, data, sibIds), nodes(server, data, r.spouses), nodes(server, data, r.children),
                currentDay(server));
        data.setDirty();
        PacketDistributor.sendToPlayer(player, payload);
    }

    private static List<TreeNode> nodes(MinecraftServer server, FamilyData data, Collection<UUID> ids) {
        List<TreeNode> out = new ArrayList<>();
        for (UUID id : ids) {
            TreeNode n = node(server, data.byId(id));
            if (n != null) out.add(n);
        }
        out.sort(Comparator.comparingLong(TreeNode::born));
        return out;
    }

    /** Девичья фамилия замужней женщины (даже если она её не меняла), иначе пусто. */
    private static String maidenFor(VillagerRecord r) {
        if (r.gender != Gender.FEMALE || (r.spouses.isEmpty() && r.maidenSurname == null)) return "";
        return NameGenerator.displaySurname(r.maidenSurname != null ? r.maidenSurname : r.surname, r.gender);
    }

    private static TreeNode node(MinecraftServer server, VillagerRecord r) {
        if (r == null) return null;
        boolean baby = false;
        if (r.status == LifeStatus.ALIVE && findEntity(server, r.entityId) instanceof Villager v) {
            updateProfession(r, v);
            baby = v.isBaby();
        }
        return new TreeNode(r.id, fullName(r),
                maidenFor(r),
                r.gender == Gender.MALE, r.status, r.profession == null ? "" : r.profession,
                r.bornDay, r.deathDay, r.deathCause == null ? "" : r.deathCause, r.children.size(), baby);
    }
}
