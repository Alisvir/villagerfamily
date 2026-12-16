package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Книга Пути: прочитать (ПКМ) — встать на путь этого класса. Одноразовая. */
public class ClassBookItem extends Item {
    public final ClassType cls;

    public ClassBookItem(Properties properties, ClassType cls) {
        super(properties);
        this.cls = cls;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && Progression.useBook(sp, cls)) {
            if (!player.isCreative()) stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable(cls.descKey()).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("realmclasses.book.hint").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
