package com.xairis.realmclasses;

import com.xairis.realmclasses.network.FormPayload;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Облики друида. Характеристики — через временные модификаторы, внешний вид рисует клиент. */
public final class Forms {
    public enum Form {
        // уровень пути друида, с которого облик доступен в выборе
        CAT("cat", 5), FOX("fox", 8), WOLF("wolf", 12), BEAR("bear", 14),
        // птица — награда за испытание друида на 20-м уровне (приручить кошку, попугая, волка, лису)
        BIRD("bird", 20);

        public final String id;
        public final int level;

        Form(String id, int level) {
            this.id = id;
            this.level = level;
        }

        public static Form byId(String id) {
            for (Form f : values()) if (f.id.equals(id)) return f;
            return null;
        }
    }

    private record Mod(Holder<Attribute> attr, String id, double amount, AttributeModifier.Operation op) {}

    private static final AttributeModifier.Operation ADD = AttributeModifier.Operation.ADD_VALUE;
    private static final AttributeModifier.Operation MUL = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;

    private static final Map<Form, List<Mod>> STATS = Map.of(
            // лиса: быстрая, прыгучая, мягко падает
            Form.FOX, List.of(
                    new Mod(Attributes.MOVEMENT_SPEED, "form_speed", 0.35, MUL),
                    new Mod(Attributes.JUMP_STRENGTH, "form_jump", 0.15, ADD),
                    new Mod(Attributes.SAFE_FALL_DISTANCE, "form_fall", 5, ADD)),
            // волк: быстрый и кусачий
            Form.WOLF, List.of(
                    new Mod(Attributes.MOVEMENT_SPEED, "form_speed", 0.2, MUL),
                    new Mod(Attributes.ATTACK_DAMAGE, "form_damage", 3, ADD),
                    new Mod(Attributes.MAX_HEALTH, "form_health", 4, ADD)),
            // медведь: крепкий, бронированный, неповоротливый
            Form.BEAR, List.of(
                    new Mod(Attributes.MOVEMENT_SPEED, "form_speed", -0.1, MUL),
                    new Mod(Attributes.ATTACK_DAMAGE, "form_damage", 2, ADD),
                    new Mod(Attributes.MAX_HEALTH, "form_health", 10, ADD),
                    new Mod(Attributes.ARMOR, "form_armor", 6, ADD),
                    new Mod(Attributes.KNOCKBACK_RESISTANCE, "form_knockback", 0.6, ADD)),
            // большая кошка: быстрая, с когтями, мягко приземляется; присед — уход в тень
            Form.CAT, List.of(
                    new Mod(Attributes.MOVEMENT_SPEED, "form_speed", 0.3, MUL),
                    new Mod(Attributes.ATTACK_DAMAGE, "form_damage", 2, ADD),
                    new Mod(Attributes.SAFE_FALL_DISTANCE, "form_fall", 3, ADD)),
            // птица: лёгкая, умеет летать (полёт тратит ману), хрупкая
            Form.BIRD, List.of(
                    new Mod(Attributes.MAX_HEALTH, "form_health", -4, ADD),
                    new Mod(Attributes.SAFE_FALL_DISTANCE, "form_fall", 20, ADD))
    );

    /** Специализации друида усиливают один облик: Страж — медведя, Охотник — кошку. */
    private static List<Mod> specMods(ServerPlayer p, Form form) {
        var d = Progression.data(p);
        if (form == Form.BEAR && com.xairis.realmclasses.data.Specs.is(d, com.xairis.realmclasses.data.ClassType.DRUID, 1))
            return List.of(new Mod(Attributes.MAX_HEALTH, "form_spec_health", 6, ADD),
                    new Mod(Attributes.ARMOR, "form_spec_armor", 3, ADD),
                    new Mod(Attributes.ATTACK_DAMAGE, "form_spec_damage", 1, ADD));
        if (form == Form.CAT && com.xairis.realmclasses.data.Specs.is(d, com.xairis.realmclasses.data.ClassType.DRUID, 2))
            return List.of(new Mod(Attributes.ATTACK_DAMAGE, "form_spec_damage", 2, ADD),
                    new Mod(Attributes.MOVEMENT_SPEED, "form_spec_speed", 0.1, MUL));
        return List.of();
    }

    // ---- уход в тень: кошка в облике или Клинок тени с активной панелью способностей (R), присед ----
    private static final java.util.Set<UUID> SHADOWED = new java.util.HashSet<>();
    private static final Map<UUID, Long> SHADOW_BLOCKED_UNTIL = new HashMap<>();
    private static final int CAT_LOCK_TICKS = 100;   // 5 с после удара или раны
    private static final int BLADE_LOCK_TICKS = 60;  // 3 с
    /** Клинок тени платит энергией за каждые полсекунды в тени. */
    private static final float BLADE_ENERGY_PER_HALF_SEC = 3F;
    /** Полёт птицы стоит маны за каждые полсекунды в воздухе. */
    private static final float BIRD_MANA_PER_HALF_SEC = 2F;

    public static boolean flyingBird(ServerPlayer p) {
        return ACTIVE.get(p.getUUID()) == Form.BIRD && p.getAbilities().flying && !p.isCreative();
    }

    public static boolean inShadow(ServerPlayer p) {
        return SHADOWED.contains(p.getUUID());
    }

    private static boolean isBlade(ServerPlayer p) {
        return Progression.data(p).classType() == com.xairis.realmclasses.data.ClassType.TRICKSTER;
    }

    /** Вызывается раз в 10 тиков: тень, полёт птицы. */
    public static void tickShadow(ServerPlayer p) {
        UUID u = p.getUUID();
        var d = Progression.data(p);
        boolean blade = isBlade(p) && Abilities.modeOn(p);
        boolean can = (ACTIVE.get(u) == Form.CAT || blade) && p.isCrouching()
                && p.level().getGameTime() >= SHADOW_BLOCKED_UNTIL.getOrDefault(u, 0L);
        if (can && blade && !p.isCreative()) {
            if (d.resource < BLADE_ENERGY_PER_HALF_SEC) can = false;
            else {
                d.resource -= BLADE_ENERGY_PER_HALF_SEC;
                Progression.dirty(p);
            }
        }
        if (can) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.INVISIBILITY, 25, 0, false, false, true));
            if (SHADOWED.add(u)) {
                if (p.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.5, p.getZ(), 12, 0.4, 0.3, 0.4, 0.01);
                    // враги теряют из виду
                    for (var m : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(16)))
                        if (m.getTarget() == p) m.setTarget(null);
                }
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                        blade ? SoundEvents.ILLUSIONER_CAST_SPELL : SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.4F, blade ? 1.4F : 0.6F);
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realmclasses.msg.shadow_on"), true);
            }
        } else if (SHADOWED.remove(u)) {
            p.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
        }
        tickBird(p, d);
    }

    /** Удар или ранение выбивает из тени на несколько секунд. */
    public static void breakShadow(ServerPlayer p) {
        UUID u = p.getUUID();
        boolean cat = ACTIVE.get(u) == Form.CAT;
        if (!cat && !isBlade(p)) return;
        SHADOW_BLOCKED_UNTIL.put(u, p.level().getGameTime() + (cat ? CAT_LOCK_TICKS : BLADE_LOCK_TICKS));
        if (SHADOWED.remove(u)) {
            p.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realmclasses.msg.shadow_off"), true);
        }
    }

    // ---- полёт птицы ----
    private static void setFlight(ServerPlayer p, boolean allow) {
        if (p.isCreative() || p.isSpectator()) return;
        var ab = p.getAbilities();
        if (ab.mayfly == allow) return;
        ab.mayfly = allow;
        if (!allow) {
            ab.flying = false;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOW_FALLING, 100, 0, false, false, true));
        }
        p.onUpdateAbilities();
    }

    private static void tickBird(ServerPlayer p, com.xairis.realmclasses.data.PlayerData d) {
        if (ACTIVE.get(p.getUUID()) != Form.BIRD || p.isCreative() || p.isSpectator()) return;
        if (p.getAbilities().flying) {
            d.resource = Math.max(0, d.resource - BIRD_MANA_PER_HALF_SEC);
            Progression.dirty(p);
            if (d.resource < BIRD_MANA_PER_HALF_SEC) {
                setFlight(p, false);
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realmclasses.msg.bird_tired"), true);
            }
        } else if (!p.getAbilities().mayfly && d.resource >= 10) {
            setFlight(p, true);
        }
    }

    private static final String[] ALL_IDS = {"form_speed", "form_jump", "form_fall", "form_damage", "form_health", "form_armor", "form_knockback",
            "form_spec_health", "form_spec_armor", "form_spec_damage", "form_spec_speed"};
    private static final List<Holder<Attribute>> ALL_ATTRS = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH,
            Attributes.SAFE_FALL_DISTANCE, Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.KNOCKBACK_RESISTANCE);

    private static final Map<UUID, Form> ACTIVE = new HashMap<>();

    private Forms() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, path);
    }

    public static Form current(ServerPlayer p) {
        return ACTIVE.get(p.getUUID());
    }

    /** Принять облик; тот же облик ещё раз — вернуться в свой. */
    public static void toggle(ServerPlayer p, Form form) {
        if (ACTIVE.get(p.getUUID()) == form) set(p, null);
        else set(p, form);
    }

    public static void set(ServerPlayer p, Form form) {
        float healthFrac = p.getHealth() / p.getMaxHealth();
        if (SHADOWED.remove(p.getUUID())) p.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
        for (Holder<Attribute> attr : ALL_ATTRS) {
            AttributeInstance inst = p.getAttribute(attr);
            if (inst == null) continue;
            for (String mid : ALL_IDS) inst.removeModifier(id(mid));
        }
        Form before = ACTIVE.get(p.getUUID());
        if (before == Form.BIRD && form != Form.BIRD) setFlight(p, false);
        if (form != null) {
            List<Mod> mods = new java.util.ArrayList<>(STATS.get(form));
            mods.addAll(specMods(p, form));
            for (Mod m : mods) {
                AttributeInstance inst = p.getAttribute(m.attr());
                if (inst != null) inst.addTransientModifier(new AttributeModifier(id(m.id()), m.amount(), m.op()));
            }
            ACTIVE.put(p.getUUID(), form);
            if (form == Form.BIRD) setFlight(p, true);
        } else {
            ACTIVE.remove(p.getUUID());
        }
        p.setHealth(Math.max(1F, Math.min(p.getMaxHealth(), healthFrac * p.getMaxHealth())));

        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.8, p.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.8, p.getZ(), 10, 0.5, 0.6, 0.5, 0);
        }
        SoundEvent s = form == Form.BEAR ? SoundEvents.POLAR_BEAR_WARNING
                : form == Form.WOLF ? SoundEvents.FOX_AGGRO
                : form == Form.FOX ? SoundEvents.FOX_AMBIENT
                : form == Form.CAT ? SoundEvents.OCELOT_AMBIENT
                : form == Form.BIRD ? SoundEvents.PARROT_AMBIENT : SoundEvents.AZALEA_LEAVES_PLACE;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, 1F, form == Form.WOLF ? 0.6F : 1F);
        PacketDistributor.sendToAllPlayers(new FormPayload(p.getUUID(), wire(p, form)));
    }

    /** Новому игроку — облики всех, кто сейчас в зверином облике. */
    public static void sendAllTo(ServerPlayer p) {
        ACTIVE.forEach((uuid, form) -> {
            ServerPlayer other = p.level().getServer().getPlayerList().getPlayer(uuid);
            PacketDistributor.sendToPlayer(p, new FormPayload(uuid, other != null ? wire(other, form) : form.id));
        });
    }

    /** Облик для клиентов: "fox:silver", "cat:siamese", "wolf"… ("" — свой облик). */
    private static String wire(ServerPlayer p, Form form) {
        if (form == null) return "";
        String skin = Progression.data(p).skinFor(form.id);
        return skin.isEmpty() ? form.id : form.id + ":" + skin;
    }

    /** Выбор окраса облика (лиса, кошка). Если друид сейчас в этом облике — все сразу увидят новый окрас. */
    public static void setSkin(ServerPlayer p, String form, String skin) {
        var d = Progression.data(p);
        if (d.classType() != com.xairis.realmclasses.data.ClassType.DRUID) return;
        if (!com.xairis.realmclasses.data.Skins.CAT.contains(skin) && !com.xairis.realmclasses.data.Skins.FOX.contains(skin)) return;
        if ("fox".equals(form) && com.xairis.realmclasses.data.Skins.FOX.contains(skin)) d.foxSkin = skin;
        else if ("cat".equals(form) && com.xairis.realmclasses.data.Skins.CAT.contains(skin)) d.catSkin = skin;
        else return;
        Progression.dirty(p);
        Progression.sync(p);
        Form active = ACTIVE.get(p.getUUID());
        if (active != null && active.id.equals(form))
            PacketDistributor.sendToAllPlayers(new FormPayload(p.getUUID(), wire(p, active)));
    }

    /** Пересчитать характеристики текущего облика (после смены специализации). */
    public static void refresh(ServerPlayer p) {
        Form f = ACTIVE.get(p.getUUID());
        if (f != null) set(p, f);
    }

    /** Смерть, выход, смена пути — облик спадает. */
    public static void clear(ServerPlayer p) {
        if (ACTIVE.containsKey(p.getUUID())) set(p, null);
    }
}
