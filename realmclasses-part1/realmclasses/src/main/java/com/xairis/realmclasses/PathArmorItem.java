package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

import java.util.function.Consumer;

/**
 * Броня пути. Носить может кто угодно, но усиливает способности только своего пути:
 * за каждый предмет +5% / +8% / +10% (ступень I / II / III) к силе способностей и столько же скидки к их цене,
 * полный комплект — ещё и перезарядка способностей −20%. Ступень улучшается на алтаре.
 */
public class PathArmorItem extends Item {
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    public static final float[] TIER_BONUS = {0F, 0.05F, 0.08F, 0.10F};
    public static final int MAX_TIER = 3;
    public static final float FULL_SET_COOLDOWN = 0.8F;
    private static final String TIER_TAG = "realmclasses_tier";

    public final ClassType cls;

    public PathArmorItem(Properties properties, ClassType cls) {
        super(properties);
        this.cls = cls;
    }

    /** Сколько предметов брони пути c надето на игроке. */
    public static int piecesWorn(Player p, ClassType c) {
        if (p == null || c == null) return 0;
        int n = 0;
        for (EquipmentSlot s : SLOTS) {
            if (p.getItemBySlot(s).getItem() instanceof PathArmorItem a && a.cls == c) n++;
        }
        return n;
    }

    /** Ступень предмета: 1–3 (хранится в custom_data предмета). */
    public static int tier(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return Math.max(1, Math.min(MAX_TIER, data.copyTag().getIntOr(TIER_TAG, 1)));
    }

    public static void setTier(ItemStack stack, int tier) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(TIER_TAG, tier));
        if (tier >= MAX_TIER) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    /** Суммарный бонус брони пути c: сила способностей и скидка к их цене (0.0–0.4). */
    public static float bonus(Player p, ClassType c) {
        if (p == null || c == null) return 0F;
        float b = 0F;
        for (EquipmentSlot s : SLOTS) {
            ItemStack st = p.getItemBySlot(s);
            if (st.getItem() instanceof PathArmorItem a && a.cls == c) b += TIER_BONUS[tier(st)];
        }
        return b;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("realmclasses.armor.path", Component.translatable(cls.nameKey()).withColor(cls.color)));
        int t = tier(stack);
        tooltip.accept(Component.translatable("realmclasses.armor.tier", new String[]{"", "I", "II", "III"}[t],
                Math.round(TIER_BONUS[t] * 100)).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.accept(Component.translatable("realmclasses.armor.full").withStyle(ChatFormatting.DARK_AQUA));
    }
}
