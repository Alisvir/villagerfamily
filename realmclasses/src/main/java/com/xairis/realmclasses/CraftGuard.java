package com.xairis.realmclasses;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Броню и оружие путей можно скрафтить на обычном верстаке, но только зная рецепт,
 * купленный на алтаре. Без рецепта результат крафта просто не появляется.
 */
public final class CraftGuard {
    private CraftGuard() {}

    private static boolean locked(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty() || p.isCreative()) return false;
        ResourceKey<Recipe<?>> key = ModArmor.requiredRecipe(stack.getItem());
        return key != null && !p.getRecipeBook().contains(key);
    }

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        AbstractContainerMenu menu = p.containerMenu;
        if (!(menu instanceof CraftingMenu) && !(menu instanceof InventoryMenu)) return;
        Slot result = menu.getSlot(0); // в обоих меню слот 0 — результат крафта
        if (!locked(p, result.getItem())) return;
        result.set(ItemStack.EMPTY);
        menu.broadcastChanges();
        if (p.tickCount % 40 == 0)
            p.displayClientMessage(Component.translatable("realmclasses.msg.recipe_locked"), true);
    }

    /** Подстраховка: если вещь всё же успели забрать — она рассыпается. */
    public static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getCrafting();
        if (!locked(p, stack)) return;
        stack.setCount(0);
        p.displayClientMessage(Component.translatable("realmclasses.msg.recipe_locked"), true);
    }
}
