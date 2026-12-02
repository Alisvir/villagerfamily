package com.xairis.foxtaming;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Деревянный свисток: ваши ручные лисы, которые не сидят, прибегают к вам (этот мир, прогруженные чанки). */
public class FoxWhistleItem extends Item {
    public FoxWhistleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_FLUTE, SoundSource.PLAYERS, 1.0F, 1.6F);
        if (level instanceof ServerLevel server) {
            int count = 0;
            for (TamedFox fox : server.getEntities(FoxTaming.TAMED_FOX.get(), f -> f.isOwnedBy(player) && !f.isOrderedToSit())) {
                // сидящих (оставленных «ждать») свисток не трогает
                fox.getNavigation().stop();
                fox.tryToTeleportToOwner();
                if (fox.distanceToSqr(player) > 16) { // не нашлось места рядом — прямо к ногам
                    fox.teleportTo(player.getX(), player.getY(), player.getZ());
                }
                count++;
            }
            player.displayClientMessage(count > 0
                    ? Component.translatable("foxtaming.whistle.called", count)
                    : Component.translatable("foxtaming.whistle.none"), true);
            player.getCooldowns().addCooldown(stack, 40);
        }
        return InteractionResult.SUCCESS;
    }
}
