package com.xairis.realmclasses;

import com.xairis.realmclasses.data.*;
import com.xairis.realmclasses.network.OpenClassSelectPayload;
import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Выбор класса, опыт и уровни, ресурсы (мана/ярость/энергия), синхронизация с клиентом. */
public final class Progression {
    private static final ResourceLocation LEVEL_HEALTH =
            ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "level_health");

    private Progression() {}

    public static PlayerData data(ServerPlayer p) {
        return RealmData.get(p.level().getServer()).of(p.getUUID());
    }

    public static void dirty(ServerPlayer p) {
        RealmData.get(p.level().getServer()).setDirty();
    }

    // ---------- класс ----------

    public static void chooseClass(ServerPlayer p, String id) {
        PlayerData d = data(p);
        ClassType c = ClassType.byId(id);
        if (c == null || !d.cls.isEmpty()) return; // класс выбирается один раз (сброс — командой)
        d.cls = c.id;
        d.level = 1;
        d.xp = 0;
        d.resource = c.resource == Resource.RAGE ? 0 : d.maxResource();
        dirty(p);
        applyStats(p, d);
        p.sendSystemMessage(Component.translatable("realmclasses.msg.chosen",
                Component.translatable(c.nameKey()).withColor(c.color)).withStyle(ChatFormatting.GOLD));
        sync(p);
    }

    public static void resetClass(ServerPlayer p) {
        PlayerData d = data(p);
        d.cls = "";
        d.level = 1;
        d.xp = 0;
        d.resource = 0;
        dirty(p);
        Abilities.clearCooldowns(p);
        applyStats(p, d);
        sync(p);
        PacketDistributor.sendToPlayer(p, OpenClassSelectPayload.INSTANCE);
    }

    /** +0.5 здоровья за каждый уровень после первого (до +9.5 на 20-м). */
    public static void applyStats(ServerPlayer p, PlayerData d) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        hp.removeModifier(LEVEL_HEALTH);
        if (!d.cls.isEmpty() && d.level > 1) {
            hp.addTransientModifier(new AttributeModifier(LEVEL_HEALTH, (d.level - 1) * 0.5,
                    AttributeModifier.Operation.ADD_VALUE));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    // ---------- опыт ----------

    public static void addXp(ServerPlayer p, int amount) {
        PlayerData d = data(p);
        ClassType c = d.classType();
        if (c == null || d.level >= PlayerData.MAX_LEVEL || amount <= 0) return;
        d.xp += amount;
        boolean leveled = false;
        while (d.level < PlayerData.MAX_LEVEL && d.xp >= PlayerData.xpNeeded(d.level)) {
            d.xp -= PlayerData.xpNeeded(d.level);
            d.level++;
            leveled = true;
            p.sendSystemMessage(Component.translatable("realmclasses.msg.level_up", d.level).withStyle(ChatFormatting.GOLD));
            for (Ability a : Ability.values()) {
                if (a.cls == c && a.unlockLevel == d.level) {
                    p.sendSystemMessage(Component.translatable("realmclasses.msg.new_ability",
                            Component.translatable(a.nameKey()).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        if (d.level >= PlayerData.MAX_LEVEL) d.xp = 0;
        if (leveled) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 1.2F);
            applyStats(p, d);
            if (c.resource == Resource.MANA) d.resource = d.maxResource();
        }
        dirty(p);
        sync(p);
    }

    /** Опыт за убийство: враги — по их максимальному здоровью, остальные — пятая часть. */
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity victim = e.getEntity();
        if (victim instanceof ServerPlayer) return;
        float hp = victim.getMaxHealth();
        int xp = Math.round(victim instanceof Enemy ? hp : hp * 0.2F);
        addXp(p, Math.max(1, xp));
    }

    // ---------- ресурсы ----------

    /** Ярость: воин получает её, нанося и получая урон. */
    public static void onDamage(LivingDamageEvent.Post e) {
        float dmg = e.getNewDamage();
        if (dmg <= 0) return;
        if (e.getSource().getEntity() instanceof ServerPlayer attacker) gainRage(attacker, 5 + dmg * 2);
        if (e.getEntity() instanceof ServerPlayer victim) gainRage(victim, dmg * 2.5F);
    }

    private static void gainRage(ServerPlayer p, float amount) {
        PlayerData d = data(p);
        if (d.classType() != ClassType.WARRIOR) return;
        d.resource = Math.min(d.maxResource(), d.resource + amount);
        Abilities.markCombat(p);
        sync(p);
    }

    /** Раз в полсекунды: мана и энергия восстанавливаются, ярость вне боя угасает. */
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        PlayerData d = data(p);
        ClassType c = d.classType();
        if (c == null) return;
        float before = d.resource, max = d.maxResource();
        switch (c.resource) {
            case MANA -> d.resource = Math.min(max, d.resource + 1.5F + d.level * 0.1F);
            case ENERGY -> d.resource = Math.min(max, d.resource + 5F);
            case RAGE -> {
                if (!Abilities.inCombat(p)) d.resource = Math.max(0, d.resource - 1.5F);
            }
        }
        if (d.resource != before) {
            dirty(p);
            sync(p);
        }
    }

    // ---------- вход/выход/возрождение ----------

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerData d = data(p);
        applyStats(p, d);
        sync(p);
        if (d.cls.isEmpty()) PacketDistributor.sendToPlayer(p, OpenClassSelectPayload.INSTANCE);
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Abilities.clearCooldowns(p);
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerData d = data(p);
        applyStats(p, d);
        p.setHealth(p.getMaxHealth());
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        PlayerData d = data(p);
        PacketDistributor.sendToPlayer(p, new SyncPayload(d.cls, d.level, d.xp, PlayerData.xpNeeded(d.level),
                d.resource, d.maxResource(), d.skills.clone(), Abilities.cooldownsLeft(p)));
    }
}
