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
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Применение способностей на сервере: проверки уровня, перезарядки и ресурса, затем эффект. */
public final class Abilities {
    /** Слотов способностей (клавиши 1–9 в режиме способностей). */
    public static final int SLOTS = 10;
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
        int[] out = new int[SLOTS];
        if (cd == null) return out;
        long now = p.level().getGameTime();
        for (int i = 0; i < SLOTS; i++) out[i] = (int) Math.max(0, cd[i] - now);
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

    /** Осколков лазурита в инвентаре. */
    private static int shards(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(ModItems.LAPIS_SHARD.get())) n += s.getCount();
        }
        return n;
    }

    private static void takeShards(ServerPlayer p, int count) {
        for (int i = 0; i < p.getInventory().getContainerSize() && count > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(ModItems.LAPIS_SHARD.get())) {
                int take = Math.min(count, s.getCount());
                s.shrink(take);
                count -= take;
            }
        }
    }

    public static void use(ServerPlayer p, int slot, int requestedPower) {
        if (slot < 0 || slot >= SLOTS || p.isSpectator() || !p.isAlive()) return;
        PlayerData d = Progression.data(p);
        ClassType c = d.classType();
        if (c == null) return;
        Ability a = Ability.of(c, slot);
        if (a == null) return;
        if (slot >= d.unlocked) {
            bar(p, "realmclasses.msg.need_altar");
            return;
        }
        if (d.level < a.unlockLevel) {
            bar(p, "realmclasses.msg.locked", a.unlockLevel);
            return;
        }
        if (a == Ability.SHAPESHIFT && (requestedPower <= 0
                || (Forms.current(p) != null && Forms.current(p).ordinal() + 1 == requestedPower))) {
            Forms.clear(p); // «свой облик» — бесплатно и без перезарядки
            return;
        }
        long now = p.level().getGameTime();
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[SLOTS]);
        if (cd[slot] > now) return;

        int power = a.spell ? Math.max(1, Math.min(requestedPower, PlayerData.maxPower(d.level))) : 1;
        int pieces = PathArmorItem.piecesWorn(p, c);
        int cost = Math.round(a.costAt(power) * (1F - PathArmorItem.bonus(p, c)));
        boolean free = p.isCreative();
        if (a.spell && !free && shards(p) < power) {
            bar(p, "realmclasses.msg.no_shards", power);
            return;
        }
        if (d.resource < cost) {
            bar(p, "realmclasses.msg.not_enough", Component.translatable(c.resource.key()));
            return;
        }
        if (!execute(p, d, a, a == Ability.SHAPESHIFT ? requestedPower : power)) return; // например, нет цели — ничего не тратим
        d.resource = Math.max(0, d.resource - cost);
        if (a.spell && !free) takeShards(p, power);
        cd[slot] = now + (pieces == 4 ? Math.round(a.cooldown * PathArmorItem.FULL_SET_COOLDOWN) : a.cooldown);
        if (a.spell) bar(p, "realmclasses.msg.cast", Component.translatable(a.nameKey()), ROMAN[power]);
        Progression.dirty(p);
        Progression.sync(p);
    }

    // ---- режим способностей (R) — сервер знает о нём ради тени Клинка тени ----
    private static final java.util.Set<java.util.UUID> MODE = new java.util.HashSet<>();

    public static void setMode(ServerPlayer p, boolean on) {
        if (on) MODE.add(p.getUUID());
        else MODE.remove(p.getUUID());
    }

    public static boolean modeOn(ServerPlayer p) {
        return MODE.contains(p.getUUID());
    }

    /** Бонус снаряжения пути: +5% к силе способностей за предмет брони, +10% за оружие в руке. */
    private static float armorPower(ServerPlayer p) {
        ClassType c = Progression.data(p).classType();
        return 1F + PathArmorItem.bonus(p, c)
                + (PathWeaponItem.holding(p, c, null) ? PathWeaponItem.POWER_BONUS : 0F)
                + com.xairis.realmclasses.data.Specs.damageBonus(Progression.data(p));
    }

    private static final String[] ROMAN = {"", "I", "II", "III", "IV"};

    private static boolean execute(ServerPlayer p, PlayerData d, Ability a, int pw) {
        ServerLevel level = (ServerLevel) p.level();
        float lvl = d.level;
        switch (a) {
            // ===== Ловец Солнца =====
            case SUN_SPARK -> {
                LivingEntity t = target(p, 20, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 2 + 2 * pw);
                t.igniteForSeconds(1 + pw);
                beam(level, p, t, ParticleTypes.FLAME);
                sound(p, SoundEvents.FIRECHARGE_USE, 1.2F);
            }
            case SUN_RADIANCE -> {
                float heal = 1 + 2 * pw;
                for (LivingEntity ally : allies(p, 6)) {
                    ally.heal(heal * armorPower(p) * com.xairis.realmclasses.data.Specs.healMultiplier(d));
                    level.sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY() + 1, ally.getZ(), 8, 0.4, 0.6, 0.4, 0.02);
                }
                sound(p, SoundEvents.BEACON_ACTIVATE, 1.6F);
            }
            case SUNBLADE -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().playerAttack(p), 4 + lvl * 0.25F);
                t.igniteForSeconds(3);
                Vec3 push = t.position().subtract(p.position()).normalize();
                t.knockback(0.8, -push.x, -push.z);
                particles(level, ParticleTypes.FLAME, t, 15);
                sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.2F);
                markCombat(p);
            }
            case MIRAGE -> {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40 * pw, 0, false, false, true));
                for (LivingEntity e : around(p, 3 + 1.5 * pw)) {
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40 * pw, 1));
                    if (e instanceof Mob m && m.getTarget() == p) m.setTarget(null);
                }
                level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 1.5, 0.5, 1.5, 0.05);
                sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.9F);
            }
            // ===== Клинок тени =====
            case TWIN_STRIKE -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().playerAttack(p), 2 * (2 + lvl * 0.15F)); // два быстрых удара
                particles(level, ParticleTypes.CRIT, t, 10);
                particles(level, ParticleTypes.SWEEP_ATTACK, t, 1);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F);
            }
            case AMBUSH -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                Vec3 toPlayer = p.position().subtract(t.position()).normalize();
                boolean behind = toPlayer.dot(t.getLookAngle().normalize()) < -0.3;
                boolean hidden = Forms.inShadow(p);
                boolean crit = behind || hidden;
                hurt(level, t, p.damageSources().playerAttack(p), (4 + lvl * 0.3F) * (crit ? 2F : 1F));
                if (hidden) Forms.breakShadow(p); // удар из тени раскрывает
                if (crit) bar(p, "realmclasses.msg.ambush");
                particles(level, crit ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT, t, 15);
                sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 0.8F);
            }
            case TUMBLE -> {
                Vec3 dir = p.getViewVector(1F).multiply(1, 0, 1).normalize();
                p.setDeltaMovement(dir.x * 1.6, 0.3, dir.z * 1.6);
                p.hurtMarked = true;
                p.removeEffect(MobEffects.SLOWNESS);
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20, 1, false, false, true));
                particles(level, ParticleTypes.CLOUD, p, 8);
                sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1.4F);
            }
            // ===== Воин =====
            case HEAVY_BLOW -> {
                LivingEntity t = target(p, 4.5, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().playerAttack(p), 4 + lvl * 0.35F);
                particles(level, ParticleTypes.CRIT, t, 12);
                sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F);
                markCombat(p);
            }
            case CHARGE -> {
                LivingEntity t = target(p, 14, any(p));
                Vec3 dir = (t != null ? t.position().subtract(p.position()) : p.getViewVector(1F)).multiply(1, 0, 1).normalize();
                p.setDeltaMovement(dir.x * 2.0, 0.25, dir.z * 2.0);
                p.hurtMarked = true;
                if (t != null) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
                d.resource = Math.min(d.maxResource(), d.resource + 15);
                particles(level, ParticleTypes.CLOUD, p, 10);
                sound(p, SoundEvents.RAVAGER_ROAR, 1.6F);
                markCombat(p);
            }
            case WAR_CRY -> {
                for (Player ally : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(10))) {
                    ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 0));
                    particles(level, ParticleTypes.ANGRY_VILLAGER, ally, 3);
                }
                sound(p, SoundEvents.RAVAGER_ROAR, 1.0F);
            }
            case WHIRLWIND -> {
                List<LivingEntity> targets = around(p, 4.5);
                if (targets.isEmpty()) return noTarget(p);
                for (LivingEntity t : targets) hurt(level, t, p.damageSources().playerAttack(p), 3 + lvl * 0.3F);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 8, 1.5, 0.2, 1.5, 0);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F);
                markCombat(p);
            }
            // ===== Друид =====
            case THORN -> {
                LivingEntity t = target(p, 20, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 1.5F + 1.5F * pw);
                t.addEffect(new MobEffectInstance(MobEffects.POISON, 40 * pw, 0));
                beam(level, p, t, ParticleTypes.COMPOSTER);
                sound(p, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.2F);
            }
            case REGROWTH -> {
                LivingEntity t = friendlyTargetOrSelf(p);
                t.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80 + 40 * pw, pw >= 3 ? 1 : 0));
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY() + 1, t.getZ(), 15, 0.5, 0.6, 0.5, 0);
                sound(p, SoundEvents.AZALEA_LEAVES_PLACE, 1.0F);
            }
            case ROOTS -> {
                LivingEntity t = target(p, 20, any(p));
                if (t == null) return noTarget(p);
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 + 20 * pw, 6));
                level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, t.getX(), t.getY() + 0.3, t.getZ(), 20, 0.4, 0.2, 0.4, 0);
                sound(p, SoundEvents.ROOTED_DIRT_PLACE, 0.8F);
            }
            case BLOOM -> {
                int r = 2 + pw;
                int grown = 0;
                for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-r, -1, -r), p.blockPosition().offset(r, 1, r))) {
                    if (grown >= 4 * pw) break;
                    if (level.random.nextInt(3) != 0) continue;
                    if (BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, pos.immutable())) {
                        level.levelEvent(1505, pos.immutable(), 15); // частицы костной муки
                        grown++;
                    }
                }
                for (LivingEntity ally : allies(p, r)) ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                sound(p, SoundEvents.FLOWERING_AZALEA_PLACE, 1.0F);
            }
            case SHAPESHIFT -> {
                // pw = номер облика из меню выбора (1 — кошка, 2 — лиса, 3 — волк, 4 — медведь, 5 — птица)
                if (pw < 1 || pw > Forms.Form.values().length) return false;
                Forms.Form f = Forms.Form.values()[pw - 1];
                if (d.level < f.level) {
                    bar(p, "realmclasses.msg.locked", f.level);
                    return false;
                }
                if (f == Forms.Form.BIRD && d.trial != PlayerData.TRIAL_DONE) {
                    bar(p, "realmclasses.trial.need");
                    return false;
                }
                Forms.set(p, f);
            }
            // ===== Чародей =====
            case STAR_SPARK -> {
                LivingEntity t = target(p, 24, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 2 + 2 * pw);
                beam(level, p, t, ParticleTypes.END_ROD);
                sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F);
            }
            case RIME -> {
                LivingEntity t = target(p, 24, any(p));
                if (t == null) return noTarget(p);
                hurt(level, t, p.damageSources().indirectMagic(p, p), 1 + 1.5F * pw);
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, pw - 1));
                beam(level, p, t, ParticleTypes.SNOWFLAKE);
                sound(p, SoundEvents.GLASS_BREAK, 1.4F);
            }
            case STARSTEP -> {
                Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
                Vec3 from = p.position(), dest = from;
                for (double dist = 3 + 2 * pw; dist >= 1; dist -= 0.5) {
                    Vec3 cand = from.add(look.scale(dist));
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
                particles(level, ParticleTypes.END_ROD, p, 15);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 1.4F);
            }
            case STARDUST_WARD -> {
                p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 2 + 2 * pw));
                level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 40, 0.6, 0.8, 0.6, 0.5);
                sound(p, SoundEvents.ENCHANTMENT_TABLE_USE, 1.2F);
            }
        }
        return true;
    }

    /** Союзники рядом: сам игрок, другие игроки и свои питомцы. */
    private static List<LivingEntity> allies(ServerPlayer p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e ->
                e.isAlive() && (e == p || e instanceof Player || isOwnPet(p, e)));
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
        if (src.getEntity() instanceof ServerPlayer sp) amount *= armorPower(sp);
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
