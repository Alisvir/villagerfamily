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

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.xairis.villagerfamily.network.ChroniclePayload;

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
        if (r.traits.isEmpty() && Config.TRAITS.get()) { // и старым жителям, у которых черт ещё нет
            r.traits.addAll(Traits.random(level.random));
            data.setDirty();
        }
        return r;
    }

    public static boolean hasTrait(VillagerRecord r, String trait) {
        return r != null && Config.TRAITS.get() && r.traits.contains(trait);
    }

    static String g(VillagerRecord r) {
        return r.gender == Gender.MALE ? "m" : "f";
    }

    /** Добавить запись в летопись. */
    public static void chronicle(ServerLevel level, BlockPos pos, VillagerRecord subject, String key, String... args) {
        FamilyData.get(level.getServer()).addEvent(new ChronicleEvent(currentDay(level.getServer()),
                "villagerfamily.chronicle." + key, List.of(args), pos.immutable(),
                Optional.ofNullable(subject).map(r -> r.id)));
    }

    // ---------- черты характера ----------

    private static final ResourceLocation HP_MOD = ResourceLocation.fromNamespaceAndPath(VillagerFamily.MODID, "trait_health");
    private static final ResourceLocation SPEED_MOD = ResourceLocation.fromNamespaceAndPath(VillagerFamily.MODID, "trait_speed");

    /** Применить черты к сущности (здоровье, скорость). Модификаторы временные — ставятся при каждой загрузке. */
    public static void applyTraits(Villager v, VillagerRecord r) {
        double hp = hasTrait(r, Traits.STURDY) ? 10 : hasTrait(r, Traits.FRAIL) ? -6 : 0;
        double speed = hasTrait(r, Traits.SWIFT) ? 0.2 : hasTrait(r, Traits.SLOW) ? -0.15 : 0;
        boolean wasFull = v.getHealth() >= v.getMaxHealth();
        setModifier(v, Attributes.MAX_HEALTH, HP_MOD, hp, AttributeModifier.Operation.ADD_VALUE);
        setModifier(v, Attributes.MOVEMENT_SPEED, SPEED_MOD, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (wasFull || v.getHealth() > v.getMaxHealth()) v.setHealth(v.getMaxHealth());
    }

    private static void setModifier(Villager v, Holder<Attribute> attr, ResourceLocation id, double amount,
                                    AttributeModifier.Operation op) {
        AttributeInstance inst = v.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        if (amount != 0) inst.addTransientModifier(new AttributeModifier(id, amount, op));
    }

    /** Наценка/скидка от характера: Щедрый −20%, Жадный +20% (минимум 1 изумруд). */
    public static int priceShift(ServerLevel level, Villager v, int basePrice) {
        VillagerRecord r = FamilyData.get(level.getServer()).byEntity(v.getUUID());
        int d = Math.max(1, Math.round(basePrice * 0.2F));
        if (hasTrait(r, Traits.GENEROUS)) return -d;
        if (hasTrait(r, Traits.GREEDY)) return d;
        return 0;
    }

    /** Однолюб с живым супругом не заводит детей с другими. */
    private static boolean wouldCheat(FamilyData data, VillagerRecord who, VillagerRecord partner) {
        if (!hasTrait(who, Traits.FAITHFUL)) return false;
        for (UUID s : who.spouses) {
            if (s.equals(partner.id) || data.isSeparated(who.id, s)) continue;
            VillagerRecord sp = data.byId(s);
            if (sp != null && sp.status == LifeStatus.ALIVE) return true;
        }
        return false;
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
        FamilyData data = FamilyData.get(level.getServer());
        if (data.isSeparated(ra.id, rb.id)) return false; // расстались навсегда
        if (wouldCheat(data, ra, rb) || wouldCheat(data, rb, ra)) return false;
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
            return r != null && me.spouses.contains(r.id) && !data.isSeparated(me.id, r.id);
        };

        Optional<LivingEntity> found = hasTrait(me, Traits.FICKLE)
                ? Optional.empty() : visible.get().findClosest(suitable.and(spouse));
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
        boolean tookSurname = false;
        if (couple && newPair && !father.surname.equals(mother.surname)
                && level.random.nextDouble() < Config.WIFE_TAKES_SURNAME_CHANCE.get()) {
            if (mother.maidenSurname == null) mother.maidenSurname = mother.surname;
            mother.surname = father.surname;
            tookSurname = true;
            refreshName(server, mother);
        }
        if (newPair) {
            if (tookSurname) chronicle(level, a.blockPosition(), father, "couple_surname",
                    fullName(father), mother.firstName + " " + NameGenerator.displaySurname(mother.maidenSurname, mother.gender),
                    fullName(mother));
            else chronicle(level, a.blockPosition(), father, "couple", fullName(father), fullName(mother));
        }
        Villager fatherEntityTmp = father == ra ? a : b;
        Villager motherEntityTmp = father == ra ? b : a;
        catchCheater(level, data, father, mother, fatherEntityTmp);
        catchCheater(level, data, mother, father, motherEntityTmp);

        if (!father.spouses.contains(mother.id)) father.spouses.add(mother.id);
        if (!mother.spouses.contains(father.id)) mother.spouses.add(father.id);

        Villager fatherEntity = father == ra ? a : b;
        Villager motherEntity = father == ra ? b : a;
        VillagerRecord c = newChild(level, father, mother, fatherEntity, motherEntity, child);

        // Близнецы у «Плодовитых»
        if ((hasTrait(father, Traits.FERTILE) || hasTrait(mother, Traits.FERTILE))
                && level.random.nextDouble() < Config.TWIN_CHANCE.get()) {
            Villager twin = EntityType.VILLAGER.create(level, EntitySpawnReason.BREEDING);
            if (twin != null) {
                twin.setAge(-24000);
                twin.setPos(a.getX(), a.getY(), a.getZ());
                VillagerRecord t = newChild(level, father, mother, fatherEntity, motherEntity, twin);
                t.surname = c.surname; // у близнецов одна фамилия
                applyName(twin, t);
                level.addFreshEntityWithPassengers(twin);
                chronicle(level, a.blockPosition(), c, "twins", fullName(father), fullName(mother), fullName(c), fullName(t));
                return;
            }
        }
        chronicle(level, a.blockPosition(), c, "birth." + g(c), fullName(father), fullName(mother), fullName(c));
    }

    /** Радиус, в котором верный супруг «застаёт» измену. */
    private static final double WITNESS_RADIUS = 64;

    /**
     * Житель заводит ребёнка не с супругом. Если его супруг — Однолюб, жив и рядом,
     * он застаёт измену и уходит навсегда: больше детей у этой пары не будет.
     */
    private static void catchCheater(ServerLevel level, FamilyData data, VillagerRecord cheater,
                                     VillagerRecord lover, Villager cheaterEntity) {
        for (UUID sid : List.copyOf(cheater.spouses)) {
            if (sid.equals(lover.id) || data.isSeparated(cheater.id, sid)) continue;
            VillagerRecord spouse = data.byId(sid);
            if (spouse == null || spouse.status != LifeStatus.ALIVE || !hasTrait(spouse, Traits.FAITHFUL)) continue;
            Entity witness = findEntity(level.getServer(), spouse.entityId);
            if (witness == null || witness.level() != cheaterEntity.level()
                    || witness.distanceToSqr(cheaterEntity) > WITNESS_RADIUS * WITNESS_RADIUS) continue;
            data.separate(cheater.id, spouse.id);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER,
                    witness.getX(), witness.getY() + 2, witness.getZ(), 5, 0.3, 0.2, 0.3, 0);
            chronicle(level, witness.blockPosition(), spouse, "caught." + g(spouse),
                    fullName(spouse), fullName(cheater), fullName(lover));
        }
    }

    /** Запись ребёнка: имя, фамилия отца или матери, черты, внешность одного из родителей. */
    private static VillagerRecord newChild(ServerLevel level, VillagerRecord father, VillagerRecord mother,
                                           Villager fatherEntity, Villager motherEntity, Villager child) {
        VillagerRecord c = new VillagerRecord(UUID.randomUUID());
        c.gender = NameGenerator.randomGender(level.random);
        c.firstName = NameGenerator.firstName(c.gender, level.random);
        // фамилия отца или матери (если мать взяла фамилию мужа — они совпадают)
        c.surname = level.random.nextDouble() < Config.CHILD_FATHER_SURNAME_CHANCE.get()
                ? father.surname : mother.surname;
        c.father = father.id;
        c.mother = mother.id;
        c.bornDay = currentDay(level.getServer());
        c.entityId = child.getUUID();
        if (Config.TRAITS.get()) c.traits.addAll(Traits.inherit(father, mother, level.random));
        father.children.add(c.id);
        mother.children.add(c.id);
        FamilyData.get(level.getServer()).add(c);

        // Внешность (тип жителя) — как у отца или у матери, а не по биому
        if (Config.INHERIT_TYPE.get()) {
            Villager source = level.random.nextBoolean() ? fatherEntity : motherEntity;
            child.setVillagerData(child.getVillagerData().withType(source.getVillagerData().type()));
        }
        applyName(child, c);
        return c;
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
        chronicle(level, e.blockPosition(), r, "death." + g(r), fullName(r), r.deathCause);
    }

    public static void onConversion(ServerLevel level, LivingEntity from, LivingEntity to) {
        FamilyData data = FamilyData.get(level.getServer());
        if (from instanceof Villager && to instanceof ZombieVillager) {
            VillagerRecord r = data.byEntity(from.getUUID());
            if (r == null) return;
            r.status = LifeStatus.ZOMBIE;
            r.deathDay = currentDay(level.getServer());
            data.relink(r, to.getUUID());
            data.removeLastEventOf(r.id, "villagerfamily.chronicle.death"); // убит зомби → не «умер», а обращён
            chronicle(level, to.blockPosition(), r, "zombie." + g(r), fullName(r));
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
            applyTraits(v, r);
            chronicle(level, v.blockPosition(), r, "cured." + g(r), fullName(r));
        }
    }

    // ---------- летопись ----------

    public static void sendChronicle(ServerLevel level, ServerPlayer player, BlockPos pos) {
        FamilyData data = FamilyData.get(level.getServer());
        List<ChroniclePayload.Entry> entries = new ArrayList<>();
        for (ChronicleEvent e : data.eventsNear(pos, Config.CHRONICLE_RADIUS.get(), 300)) {
            entries.add(new ChroniclePayload.Entry(e.day(), e.key(), e.args(), e.subject().orElse(null)));
        }
        PacketDistributor.sendToPlayer(player, new ChroniclePayload(entries));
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

        // 0 — родной, 1 — сводный по отцу, 2 — сводный по матери
        List<TreeNode> siblings = nodes(server, data, sibIds);
        List<Integer> kinds = new ArrayList<>();
        for (TreeNode n : siblings) {
            VillagerRecord sr = data.byId(n.id());
            boolean sameFather = r.father != null && r.father.equals(sr.father);
            boolean sameMother = r.mother != null && r.mother.equals(sr.mother);
            kinds.add(sameFather && sameMother ? 0 : sameFather ? 1 : 2);
        }

        // супруги: сначала те, с кем вместе, потом бывшие
        List<TreeNode> spouses = new ArrayList<>();
        List<Boolean> separated = new ArrayList<>();
        for (boolean ex : new boolean[]{false, true}) {
            for (UUID sid : r.spouses) {
                if (data.isSeparated(r.id, sid) != ex) continue;
                TreeNode n = node(server, data.byId(sid));
                if (n == null) continue;
                spouses.add(n);
                separated.add(ex);
            }
        }

        FamilyTreePayload payload = new FamilyTreePayload(
                node(server, r), grand, node(server, f), node(server, m),
                siblings, kinds, spouses, separated, nodes(server, data, r.children),
                currentDay(server), f != null && m != null && data.isSeparated(f.id, m.id));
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
                r.bornDay, r.deathDay, r.deathCause == null ? "" : r.deathCause, r.children.size(), baby,
                Config.TRAITS.get() ? List.copyOf(r.traits) : List.of());
    }
}
