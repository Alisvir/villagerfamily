package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.data.PlayerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.function.Consumer;

/**
 * Оружие пути. В руке у своего пути: +10% к силе способностей.
 * Теневой кинжал: удар из невидимости — критический урон 300%.
 * Двуручный топор Гримхала: вторая рука должна быть пустой.
 * Жезл Чародея: ПКМ — звёздный разряд за ману.
 * Посох Ловца Солнца: боевой посох, несущий свет Шеруру.
 */
public class PathWeaponItem extends Item {
    public enum Kind { DAGGER, FLAIL, GREATAXE, STAFF, WAND }

    public static final float POWER_BONUS = 0.10F;
    /** Удар из тени у Клинка тени: ×1.5, со специализацией «Убийца» — ×3. Охотник-друид в облике кошки — ×1.5. */
    public static final float SHADOW_CRIT = 1.5F, ASSASSIN_CRIT = 3.0F;
    /** Кистень: оглушение 0.5 с / перезарядка 3 с; с «Мастером кистеня» — 0.7 с / 1.5 с. */
    private static final int STUN = 10, STUN_SPEC = 14, STUN_CD = 60, STUN_CD_SPEC = 30;
    private static final java.util.Map<java.util.UUID, Long> FLAIL_READY = new java.util.HashMap<>();
    private static final int WAND_COOLDOWN = 16;
    private static final float WAND_MANA = 3F;

    public final ClassType cls;
    public final Kind kind;

    public PathWeaponItem(Properties properties, ClassType cls, Kind kind) {
        super(properties);
        this.cls = cls;
        this.kind = kind;
    }

    /** Держит ли игрок в основной руке оружие пути c. */
    public static boolean holding(Player p, ClassType c, Kind kind) {
        return c != null && p.getMainHandItem().getItem() instanceof PathWeaponItem w && w.cls == c
                && (kind == null || w.kind == kind);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (kind != Kind.WAND) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        PlayerData d = Progression.data(sp);
        if (d.classType() != cls) {
            sp.displayClientMessage(Component.translatable("realmclasses.weapon.not_yours"), true);
            return InteractionResult.FAIL;
        }
        if (!sp.isCreative() && d.resource < WAND_MANA) {
            sp.displayClientMessage(Component.translatable("realmclasses.msg.not_enough",
                    Component.translatable(cls.resource.key())), true);
            return InteractionResult.FAIL;
        }
        // луч на 16 блоков до первого врага
        Vec3 from = sp.getEyePosition();
        Vec3 to = from.add(sp.getLookAngle().scale(16));
        AABB box = sp.getBoundingBox().expandTowards(sp.getLookAngle().scale(16)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp, from, to, box,
                e -> e instanceof LivingEntity && e != sp && e.isAlive() && !e.isSpectator(), 256);
        Vec3 end = hit != null ? hit.getLocation() : to;
        Vec3 step = end.subtract(from).scale(1 / 12.0);
        for (int i = 1; i <= 12; i++) {
            Vec3 pt = from.add(step.scale(i));
            sl.sendParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
        }
        if (hit != null && hit.getEntity() instanceof LivingEntity t) {
            float dmg = 3F + d.level * 0.15F;
            dmg *= 1F + PathArmorItem.bonus(sp, cls) + com.xairis.realmclasses.data.Specs.damageBonus(d);
            t.hurtServer(sl, sp.damageSources().indirectMagic(sp, sp), dmg);
        }
        if (!sp.isCreative()) {
            d.resource -= WAND_MANA;
            Progression.dirty(sp);
            Progression.sync(sp);
        }
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.6F);
        sp.getCooldowns().addCooldown(stack, WAND_COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("realmclasses.armor.path", Component.translatable(cls.nameKey()).withColor(cls.color)));
        tooltip.accept(Component.translatable("realmclasses.weapon.bonus").withStyle(ChatFormatting.DARK_AQUA));
        tooltip.accept(Component.translatable("realmclasses.weapon." + kind.name().toLowerCase()).withStyle(ChatFormatting.GOLD));
    }

    /** Удар из тени, оглушение кистенем; оглушённые не наносят урон. */
    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        if (e.getSource().getEntity() instanceof LivingEntity src && Stun.stunned(src)) {
            e.setCanceled(true);
            return;
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p) return;
        PlayerData d = Progression.data(p);
        ClassType c = d.classType();
        LivingEntity t = e.getEntity();
        if (c == null || t == p) return;

        // удар из тени
        if (Forms.inShadow(p)) {
            float mult = 1F;
            if (c == ClassType.TRICKSTER) mult = d.spec == 1 ? ASSASSIN_CRIT : SHADOW_CRIT;
            else if (c == ClassType.DRUID && d.spec == 2) mult = SHADOW_CRIT; // Охотник в облике кошки
            if (mult > 1F) {
                e.setAmount(e.getAmount() * mult);
                if (p.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 30, 0.3, 0.4, 0.3, 0.3);
                    sl.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
                }
                p.level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.7F);
                p.displayClientMessage(Component.translatable("realmclasses.weapon.shadow_crit", Math.round(mult * 100))
                        .withStyle(ChatFormatting.DARK_PURPLE), true);
            }
            Forms.breakShadow(p);
        }

        // кистень
        if (c == ClassType.TRICKSTER && holding(p, c, Kind.FLAIL)) {
            long now = p.level().getGameTime();
            if (now >= FLAIL_READY.getOrDefault(p.getUUID(), 0L)) {
                boolean master = d.spec == 2;
                int cd = master ? STUN_CD_SPEC : STUN_CD;
                Stun.apply(t, master ? STUN_SPEC : STUN);
                FLAIL_READY.put(p.getUUID(), now + cd);
                p.getCooldowns().addCooldown(p.getMainHandItem(), cd);
                p.level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.6F);
            }
        }
    }

    /** Двуручный топор: вещь из второй руки уходит в инвентарь (или падает). Раз в 10 тиков. */
    public static void tickTwoHanded(ServerPlayer p) {
        if (!(p.getMainHandItem().getItem() instanceof PathWeaponItem w) || w.kind != Kind.GREATAXE) return;
        ItemStack off = p.getOffhandItem();
        if (off.isEmpty()) return;
        p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        if (!p.getInventory().add(off)) p.drop(off, false);
        p.displayClientMessage(Component.translatable("realmclasses.weapon.two_handed"), true);
    }
}
