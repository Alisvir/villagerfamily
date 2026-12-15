package com.xairis.realmclasses;

import com.xairis.realmclasses.data.*;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Применение способностей на сервере: проверки уровня, перезарядки и ресурса, затем эффект. */
public final class Abilities {
    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> LAST_COMBAT = new HashMap<>();

    private Abilities() {}

    // ---------- служебное ----------

    public static void clearCooldowns(ServerPlayer p) {
        COOLDOWNS.remove(p.getUUID());
        LAST_COMBAT.remove(p.getUUID());
    }

    public static int[] cooldownsLeft(ServerPlayer p) {
        long[] cd = COOLDOWNS.get(p.getUUID());
        int[] out = new int[4];
        if (cd == null) return out;
        long now = p.level().getGameTime();
        for (int i = 0; i < 4; i++) out[i] = (int) Math.max(0, cd[i] - now);
        return out;
    }

    public static void markCombat(ServerPlayer p) {
        LAST_COMBAT.put(p.getUUID(), p.level().getGameTime());
    }

    public static boolean inCombat(ServerPlayer p) {
        Long t = LAST_COMBAT.get(p.getUUID());
        return t != null && p.level().getGameTime() - t < 100; // 5 секунд
    }

    private static void bar(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args), true);
    }

    // ---------- применение ----------

    public static void use(ServerPlayer p, int slot) {
        if (slot < 0 || slot > 3 || p.isSpectator() || !p.isAlive()) return;
        PlayerData d = Progression.data(p);
        ClassType c = d.classType();
        if (c == null) return;
        Ability a = Ability.of(c, slot);
        if (a == null) return;
        if (d.level < a.unlockLevel) {
            bar(p, "realmclasses.msg.locked", a.unlockLevel);
            return;
        }
        long now = p.level().getGameTime();
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[4]);
        if (cd[slot] > now) return;
        if (d.resource < a.cost) {
            bar(p, "realmclasses.msg.not_enough", Component.translatable(c.resource.key()));
            return;
        }
        if (!execute(p, d, a)) return; // например, нет цели — ресурс и перезарядку не тратим
        d.resource = Math.max(0, d.resource - a.cost);
        cd[slot] = now + a.cooldown;
        Progression.dirty(p);
        Progression.sync(p);
    }

    private static boolean execute(ServerPlayer p, PlayerData d, Ability a) {
        ServerLevel level = (ServerLevel) p.level();
        float lvl = d.level;
        switch (a) {
            // ===== Воин =====
            case HEROIC_STRIKE -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().playerAttack(p), 5 + lvl * 0.5F);
                particles(level, ParticleTypes.CRIT, t, 12);
                sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F);
                markCombat(p);
            }
            case CHARGE -> {
                LivingEntity t = target(p, 16, any(p));
                Vec3 dir = (t != null ? t.position().subtract(p.position()) : p.getViewVector(1F)).multiply(1, 0, 1).normalize();
                p.setDeltaMovement(dir.x * 2.2, 0.25, dir.z * 2.2);
                p.hurtMarked = true; // отправить скорость клиенту
                if (t != null) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
                d.resource = Math.min(d.maxResource(), d.resource + 15); // рывок даёт ярость
                particles(level, ParticleTypes.CLOUD, p, 10);
                sound(p, SoundEvents.RAVAGER_ROAR, 1.6F);
                markCombat(p);
            }
            case BATTLE_SHOUT -> {
                for (Player ally : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(10))) {
                    ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0));
                    particles(level, ParticleTypes.ANGRY_VILLAGER, ally, 3);
                }
                sound(p, SoundEvents.RAVAGER_ROAR, 1.0F);
            }
            case WHIRLWIND -> {
                List<LivingEntity> targets = around(p, 4.5);
                if (targets.isEmpty()) return noTarget(p);
                for (LivingEntity t : targets) hurt(level, t, p.damageSources().playerAttack(p), 4 + lvl * 0.4F);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 8, 1.5, 0.2, 1.5, 0);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F);
                markCombat(p);
            }
            // ===== Маг =====
            case FIREBALL -> {
                Vec3 look = p.getViewVector(1F);
                SmallFireball fb = new SmallFireball(level, p, look.scale(1.5));
                fb.setPos(p.getX() + look.x, p.getEyeY() - 0.1 + look.y, p.getZ() + look.z);
                level.addFreshEntity(fb);
                sound(p, SoundEvents.FIRECHARGE_USE, 1.0F);
            }
            case FROSTBOLT -> {
                LivingEntity t = target(p, 24, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 4 + lvl * 0.45F);
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
                beam(level, p, t, ParticleTypes.SNOWFLAKE);
                sound(p, SoundEvents.GLASS_BREAK, 1.4F);
            }
            case BLINK -> {
                Vec3 look = p.getViewVector(1F);
                Vec3 from = p.position();
                Vec3 dest = from;
                for (double dist = 8; dist >= 1; dist -= 0.5) { // самое дальнее свободное место по взгляду
                    Vec3 cand = from.add(look.multiply(1, 0, 1).normalize().scale(dist));
                    AABB box = p.getBoundingBox().move(cand.subtract(from));
                    if (level.noCollision(p, box)) {
                        dest = cand;
                        break;
                    }
                }
                if (dest == from) return false;
                particles(level, ParticleTypes.PORTAL, p, 20);
                p.teleportTo(dest.x, dest.y, dest.z);
                p.fallDistance = 0;
                particles(level, ParticleTypes.PORTAL, p, 20);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.3F);
            }
            case FROST_NOVA -> {
                List<LivingEntity> targets = around(p, 5);
                for (LivingEntity t : targets) {
                    hurt(level, t, p.damageSources().indirectMagic(p, p), 3 + lvl * 0.3F);
                    t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 4));
                }
                level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.5, p.getZ(), 60, 2.5, 0.3, 2.5, 0.02);
                sound(p, SoundEvents.GLASS_BREAK, 0.7F);
            }
            // ===== Разбойник =====
            case SINISTER_STRIKE -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().playerAttack(p), 4 + lvl * 0.45F);
                particles(level, ParticleTypes.DAMAGE_INDICATOR, t, 6);
                sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.2F);
            }
            case STEALTH -> {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 300, 0, false, false, true));
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16))) {
                    if (m.getTarget() == p) m.setTarget(null); // враги теряют разбойника из виду
                }
                particles(level, ParticleTypes.SMOKE, p, 25);
                sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 1.4F);
            }
            case BACKSTAB -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                Vec3 toPlayer = p.position().subtract(t.position()).normalize();
                boolean behind = toPlayer.dot(t.getLookAngle().normalize()) < -0.3;
                float dmg = (6 + lvl * 0.5F) * (behind ? 2.0F : 1.0F);
                hurt(level, t, p.damageSources().playerAttack(p), dmg);
                if (behind) bar(p, "realmclasses.msg.backstab");
                particles(level, behind ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT, t, 15);
                sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 0.8F);
            }
            case DEADLY_POISON -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                t.addEffect(new MobEffectInstance(MobEffects.POISON, 160, d.level >= 15 ? 2 : 1));
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
                hurt(level, t, p.damageSources().playerAttack(p), 2 + lvl * 0.2F);
                particles(level, ParticleTypes.ITEM_SLIME, t, 12);
                sound(p, SoundEvents.SPIDER_AMBIENT, 1.2F);
            }
            // ===== Жрец =====
            case WAND_SHOT -> {
                LivingEntity t = target(p, 20, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 3 + lvl * 0.3F);
                beam(level, p, t, ParticleTypes.WITCH);
                sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 1.8F);
            }
            case POWER_WORD_SHIELD -> {
                LivingEntity t = friendlyTargetOrSelf(p);
                float shield = 6 + lvl * 0.6F;
                t.setAbsorptionAmount(Math.max(t.getAbsorptionAmount(), shield));
                level.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + 1, t.getZ(), 25, 0.5, 0.8, 0.5, 0.02);
                sound(p, SoundEvents.BEACON_ACTIVATE, 1.8F);
            }
            case HEAL -> {
                LivingEntity t = friendlyTargetOrSelf(p);
                t.heal(6 + lvl * 0.7F);
                level.sendParticles(ParticleTypes.HEART, t.getX(), t.getY() + 1.2, t.getZ(), 6, 0.4, 0.4, 0.4, 0);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY() + 1, t.getZ(), 15, 0.5, 0.6, 0.5, 0);
                sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F);
            }
            case SHADOW_WORD_PAIN -> {
                LivingEntity t = target(p, 24, any(p));
                if (t == null) return noTarget(p);
                int amp = Math.min(4, d.level / 5); // урон в секунду растёт с уровнем
                t.addEffect(new MobEffectInstance(RealmClasses.SHADOW_WORD_PAIN, 240, amp));
                beam(level, p, t, ParticleTypes.SQUID_INK);
                sound(p, SoundEvents.WITHER_SHOOT, 1.6F);
            }
        }
        return true;
    }

    // ---------- цели ----------

    private static boolean noTarget(ServerPlayer p) {
        bar(p, "realmclasses.msg.no_target");
        return false;
    }

    private static boolean isOwnPet(ServerPlayer p, Entity e) {
        return e instanceof OwnableEntity o && p.equals(o.getOwner());
    }

    /** Любое существо, кроме себя и своих питомцев. */
    private static Predicate<LivingEntity> any(ServerPlayer p) {
        return e -> e != p && !isOwnPet(p, e);
    }

    /** Для ударов по площади — только враги (монстры и те, кто атакует вас). */
    private static List<LivingEntity> around(ServerPlayer p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e ->
                e != p && e.isAlive() && !(e instanceof Player) && !isOwnPet(p, e)
                        && (e instanceof Enemy || (e instanceof Mob m && m.getTarget() == p))
                        && e.distanceToSqr(p) <= r * r);
    }

    /** Цель под прицелом (с учётом стен). */
    private static LivingEntity target(ServerPlayer p, double range, Predicate<LivingEntity> filter) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getViewVector(1F);
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && filter.test(le),
                eye.distanceToSqr(end));
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }

    /** Союзный игрок под прицелом, иначе — сам жрец. */
    private static LivingEntity friendlyTargetOrSelf(ServerPlayer p) {
        LivingEntity t = target(p, 20, e -> e instanceof Player || isOwnPet(p, e));
        return t != null ? t : p;
    }

    // ---------- эффекты ----------

    private static void hurt(ServerLevel level, LivingEntity t, DamageSource src, float amount) {
        t.hurtServer(level, src, amount);
    }

    private static void particles(ServerLevel level, ParticleOptions type, Entity e, int count) {
        level.sendParticles(type, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), count, 0.3, 0.3, 0.3, 0.05);
    }

    private static void beam(ServerLevel level, ServerPlayer from, Entity to, ParticleOptions type) {
        Vec3 a = from.getEyePosition().add(from.getViewVector(1F).scale(0.6));
        Vec3 b = to.position().add(0, to.getBbHeight() * 0.6, 0);
        int steps = (int) Math.max(4, a.distanceTo(b) * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 v = a.lerp(b, i / (double) steps);
            level.sendParticles(type, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
    }

    private static void sound(ServerPlayer p, SoundEvent s, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, 1.0F, pitch);
    }
}
