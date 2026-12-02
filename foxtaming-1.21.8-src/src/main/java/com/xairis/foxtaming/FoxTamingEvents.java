package com.xairis.foxtaming;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class FoxTamingEvents {
    /** Шанс приручить за одну ягоду (как у собаки с костью — 1 к 3). */
    private static final int TAME_CHANCE = 3;

    private FoxTamingEvents() {}

    /**
     * Сладкие ягоды по взрослой дикой лисе — попытка приручить.
     * Светящиеся ягоды работают как в обычной игре (размножение диких лис).
     */
    /** Кто какую лису собрался подарить: игрок → лиса. */
    private static final Map<UUID, UUID> PENDING_GIFTS = new HashMap<>();

    /**
     * Палочка дарения: ПКМ по своей лисе — выбрать её, потом ПКМ по игроку — подарить.
     */
    public static void onGiftInteract(PlayerInteractEvent.EntityInteract e) {
        Player player = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().is(FoxTaming.FOX_GIFT_STICK.get())) return;

        if (e.getTarget() instanceof TamedFox fox) {
            e.setCanceled(true); // не даём лисе сесть/встать от клика
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (e.getLevel().isClientSide()) return;
            if (!fox.isOwnedBy(player)) {
                player.displayClientMessage(Component.translatable("foxtaming.gift.not_yours"), true);
                return;
            }
            if (player.isShiftKeyDown()) { // Shift + ПКМ — отпустить на волю (с подтверждением)
                askOrRelease((ServerLevel) e.getLevel(), player, fox);
                return;
            }
            PENDING_GIFTS.put(player.getUUID(), fox.getUUID());
            player.displayClientMessage(Component.translatable("foxtaming.gift.selected", fox.getName()), true);
            return;
        }

        if (e.getTarget() instanceof Player receiver) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            UUID foxId = PENDING_GIFTS.get(player.getUUID());
            if (foxId == null) {
                player.displayClientMessage(Component.translatable("foxtaming.gift.none_selected"), true);
                return;
            }
            if (receiver == player) {
                player.displayClientMessage(Component.translatable("foxtaming.gift.self"), true);
                return;
            }
            if (!(level.getEntity(foxId) instanceof TamedFox fox) || !fox.isOwnedBy(player)) {
                PENDING_GIFTS.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("foxtaming.gift.lost"), true);
                return;
            }
            PENDING_GIFTS.remove(player.getUUID());
            fox.tame(receiver);
            fox.setOrderedToSit(false);
            fox.setInSittingPose(false);
            fox.setTarget(null);
            level.sendParticles(ParticleTypes.HEART, fox.getX(), fox.getY() + 0.6, fox.getZ(), 7, 0.3, 0.3, 0.3, 0.02);
            player.displayClientMessage(Component.translatable("foxtaming.gift.given", fox.getName(), receiver.getName()), false);
            receiver.displayClientMessage(Component.translatable("foxtaming.gift.received", player.getName(), fox.getName()), false);
        }
    }

    /** Ожидающие подтверждения: игрок → (лиса, до какого тика действует подтверждение). */
    private record ReleaseRequest(UUID fox, long until) {}
    private static final Map<UUID, ReleaseRequest> PENDING_RELEASES = new HashMap<>();
    private static final int CONFIRM_TICKS = 100; // 5 секунд

    private static void askOrRelease(ServerLevel level, Player player, TamedFox fox) {
        long now = level.getGameTime();
        ReleaseRequest req = PENDING_RELEASES.get(player.getUUID());
        if (req != null && req.fox().equals(fox.getUUID()) && now <= req.until()) {
            PENDING_RELEASES.remove(player.getUUID());
            PENDING_GIFTS.remove(player.getUUID());
            Component name = fox.getName();
            release(level, fox);
            player.displayClientMessage(Component.translatable("foxtaming.release.done", name), false);
            return;
        }
        PENDING_RELEASES.put(player.getUUID(), new ReleaseRequest(fox.getUUID(), now + CONFIRM_TICKS));
        player.displayClientMessage(Component.translatable("foxtaming.release.confirm", fox.getName()), true);
    }

    /** Ручная лиса снова становится обычной дикой лисой — по возможности того же окраса. */
    private static void release(ServerLevel level, TamedFox tamed) {
        String skin = tamed.getSkin();
        boolean snow = tamed.isSnow() || skin.equals("polar") || skin.equals("blue");
        Fox wild = EntityType.FOX.create(level, EntitySpawnReason.CONVERSION);
        if (wild == null) return;

        // Окрас дикой лисы считается из её UUID — подбираем UUID с тем же окрасом
        for (int i = 0; i < 5000; i++) {
            UUID candidate = UUID.randomUUID();
            if (FoxSkins.forUuid(candidate, snow).equals(skin)) {
                wild.setUUID(candidate);
                break;
            }
        }
        wild.setComponent(DataComponents.FOX_VARIANT, snow ? Fox.Variant.SNOW : Fox.Variant.RED);
        wild.setPos(tamed.getX(), tamed.getY(), tamed.getZ());
        wild.setYRot(tamed.getYRot());
        wild.yBodyRot = tamed.yBodyRot;
        wild.yHeadRot = tamed.yHeadRot;
        wild.setAge(tamed.getAge());
        if (tamed.hasCustomName()) {
            wild.setCustomName(tamed.getCustomName());
            wild.setCustomNameVisible(tamed.isCustomNameVisible());
        }
        ItemStack armor = tamed.getItemBySlot(EquipmentSlot.BODY); // броню возвращаем на землю
        if (!armor.isEmpty()) tamed.spawnAtLocation(level, armor.copy());

        tamed.discard();
        level.addFreshEntity(wild);
        level.sendParticles(ParticleTypes.POOF, wild.getX(), wild.getY() + 0.4, wild.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Fox fox) || fox.isBaby()) return;
        ItemStack stack = e.getItemStack();
        if (!stack.is(Items.SWEET_BERRIES)) return;

        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getLevel() instanceof ServerLevel level)) return;

        Player player = e.getEntity();
        stack.consume(1, player);

        if (level.random.nextInt(TAME_CHANCE) == 0) {
            tame(level, fox, player);
        } else {
            level.sendParticles(ParticleTypes.SMOKE, fox.getX(), fox.getY() + 0.5, fox.getZ(),
                    7, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private static void tame(ServerLevel level, Fox fox, Player player) {
        TamedFox tamed = FoxTaming.TAMED_FOX.get().create(level, EntitySpawnReason.CONVERSION);
        if (tamed == null) return;

        tamed.setPos(fox.getX(), fox.getY(), fox.getZ());
        tamed.setYRot(fox.getYRot());
        tamed.setXRot(fox.getXRot());
        tamed.yBodyRot = fox.yBodyRot;
        tamed.yHeadRot = fox.yHeadRot;
        tamed.setSkin(FoxSkins.forFox(fox)); // окрас не меняется при приручении
        if (fox.hasCustomName()) {
            tamed.setCustomName(fox.getCustomName());
            tamed.setCustomNameVisible(fox.isCustomNameVisible());
        }

        // то, что лиса держала в зубах, падает на землю
        ItemStack held = fox.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!held.isEmpty()) fox.spawnAtLocation(level, held.copy());

        tamed.tame(player);
        tamed.setOrderedToSit(true);
        tamed.setHealth(tamed.getMaxHealth());

        level.addFreshEntity(tamed);
        fox.discard();

        level.sendParticles(ParticleTypes.HEART, tamed.getX(), tamed.getY() + 0.5, tamed.getZ(),
                7, 0.3, 0.3, 0.3, 0.02);
    }
}
