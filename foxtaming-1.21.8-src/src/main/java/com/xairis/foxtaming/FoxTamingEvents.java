package com.xairis.foxtaming;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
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
