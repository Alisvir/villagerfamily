package com.xairis.realmclasses;

import com.xairis.realmclasses.data.PlayerData;
import com.xairis.realmclasses.data.Profession;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Профессии с навыком 1–300 по правилам WoW:
 * рецепт/руда «оранжевая» (навык < сложность+25) — навык растёт всегда, «жёлтая» (+25..50) — часто,
 * «зелёная» (+50..100) — редко, «серая» (100+) — никогда.
 */
public final class Professions {
    private Professions() {}

    // ---------- рост навыка ----------

    /** Попробовать повысить навык за действие сложности req. */
    public static void tryGain(ServerPlayer p, Profession prof, int req) {
        PlayerData d = Progression.data(p);
        int skill = d.skill(prof);
        if (skill >= Profession.MAX_SKILL) return;
        int diff = skill - req;
        double chance = diff < 25 ? 1.0 : diff < 50 ? 0.75 : diff < 100 ? 0.25 : 0.0;
        if (p.getRandom().nextDouble() >= chance) return;
        d.skills[prof.ordinal()] = skill + 1;
        Progression.dirty(p);
        p.displayClientMessage(Component.translatable("realmclasses.msg.skill_up",
                Component.translatable(prof.key()), skill + 1).withStyle(ChatFormatting.AQUA), true);
        Progression.sync(p);
    }

    // ---------- горное дело ----------

    private static final Map<TagKey<Block>, Integer> ORE_REQ = Map.of(
            Tags.Blocks.ORES_COAL, 0,
            Tags.Blocks.ORES_COPPER, 0,
            Tags.Blocks.ORES_IRON, 50,
            Tags.Blocks.ORES_QUARTZ, 75,
            Tags.Blocks.ORES_GOLD, 100,
            Tags.Blocks.ORES_REDSTONE, 125,
            Tags.Blocks.ORES_LAPIS, 125,
            Tags.Blocks.ORES_DIAMOND, 175,
            Tags.Blocks.ORES_EMERALD, 175,
            Tags.Blocks.ORES_NETHERITE_SCRAP, 250
    );

    /** Добыча руды: навык растёт, а чем он выше, тем чаще выпадает лишняя руда (до 50% на 300). */
    public static void onBlockBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getState();
        Integer req = null;
        for (var entry : ORE_REQ.entrySet()) {
            if (state.is(entry.getKey())) {
                req = entry.getValue();
                break;
            }
        }
        if (req == null || !p.hasCorrectToolForDrops(state)) return;

        int skill = Progression.data(p).skill(Profession.MINING);
        if (p.getRandom().nextDouble() < skill / 600.0) {
            List<ItemStack> drops = Block.getDrops(state, level, e.getPos(), level.getBlockEntity(e.getPos()), p, p.getMainHandItem());
            boolean silk = drops.stream().anyMatch(s -> s.is(state.getBlock().asItem()));
            if (!drops.isEmpty() && !silk) {
                ItemStack extra = drops.get(p.getRandom().nextInt(drops.size())).copyWithCount(1);
                Block.popResource(level, e.getPos(), extra);
            }
        }
        tryGain(p, Profession.MINING, req);
    }

    // ---------- кузнечное дело и кожевничество ----------

    private record Recipe(Profession prof, int req) {}

    /** Сложность изделия: материал + вид предмета. */
    private static Recipe classify(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("minecraft")) return null;
        String path = id.getPath();

        switch (path) {
            case "bundle": return new Recipe(Profession.LEATHERWORKING, 25);
            case "leather_horse_armor": return new Recipe(Profession.LEATHERWORKING, 200);
            case "saddle": return new Recipe(Profession.LEATHERWORKING, 225);
            case "shield": return new Recipe(Profession.BLACKSMITHING, 40);
            default: break;
        }

        int piece = pieceOffset(path);
        if (piece < 0) return null;
        if (path.startsWith("leather_")) {
            int[] leather = {0, 0, 0, 0, 0, 50, 100, 150, 0}; // по индексам pieceIndex
            return new Recipe(Profession.LEATHERWORKING, leather[pieceIndex(path)]);
        }
        int material;
        if (path.startsWith("stone_")) material = 0;
        else if (path.startsWith("iron_")) material = 50;
        else if (path.startsWith("golden_")) material = 100;
        else if (path.startsWith("diamond_")) material = 175;
        else return null;
        return new Recipe(Profession.BLACKSMITHING, material + piece);
    }

    private static final String[] PIECES = {"_pickaxe", "_shovel", "_hoe", "_axe", "_sword", "_helmet", "_leggings", "_chestplate", "_boots"};
    private static final int[] PIECE_OFFSET = {0, 0, 0, 0, 10, 20, 30, 40, 15};

    private static int pieceIndex(String path) {
        for (int i = 0; i < PIECES.length; i++) if (path.endsWith(PIECES[i])) return i;
        return -1;
    }

    private static int pieceOffset(String path) {
        int i = pieceIndex(path);
        return i < 0 ? -1 : PIECE_OFFSET[i];
    }

    /** Создание предмета: навык растёт, а мастерство даёт шанс на изделие лучшего качества. */
    public static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getCrafting();
        Recipe r = classify(stack);
        if (r == null) return;
        int skill = Progression.data(p).skill(r.prof());
        applyQuality(stack, skill, r.req(), p);
        tryGain(p, r.prof(), r.req());
    }

    private record Quality(String key, int percent, Rarity rarity, ChatFormatting color) {}

    private static final Quality GOOD = new Quality("good", 10, Rarity.UNCOMMON, ChatFormatting.GREEN);
    private static final Quality EXCELLENT = new Quality("excellent", 20, Rarity.RARE, ChatFormatting.BLUE);
    private static final Quality MASTERPIECE = new Quality("masterpiece", 30, Rarity.EPIC, ChatFormatting.LIGHT_PURPLE);

    private static void applyQuality(ItemStack stack, int skill, int req, ServerPlayer crafter) {
        RandomSource r = crafter.getRandom();
        int score = r.nextInt(100) + (skill - req) / 2;
        Quality q = score >= 120 ? MASTERPIECE : score >= 90 ? EXCELLENT : score >= 60 ? GOOD : null;
        if (q == null) return;

        ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        ItemAttributeModifiers result = mods;
        boolean changed = false;
        for (Holder<Attribute> attr : List.of(Attributes.ATTACK_DAMAGE, Attributes.ARMOR)) {
            double base = 0;
            EquipmentSlotGroup slot = null;
            for (ItemAttributeModifiers.Entry entry : mods.modifiers()) {
                if (entry.attribute().equals(attr) && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                    base += entry.modifier().amount();
                    slot = entry.slot();
                }
            }
            if (slot == null || base <= 0) continue;
            double bonus = Math.max(0.5, base * q.percent() / 100.0);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "quality_" + attr.unwrapKey().map(k -> k.location().getPath()).orElse("x"));
            result = result.withModifierAdded(attr, new AttributeModifier(id, bonus, AttributeModifier.Operation.ADD_VALUE), slot);
            changed = true;
        }
        if (!changed) return;

        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, result);
        stack.set(DataComponents.RARITY, q.rarity());
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("realmclasses.quality." + q.key(), q.percent()).withStyle(q.color()));
        lore.add(Component.translatable("realmclasses.quality.crafted_by", crafter.getName()).withStyle(ChatFormatting.GRAY));
        stack.set(DataComponents.LORE, new ItemLore(lore));
    }
}
