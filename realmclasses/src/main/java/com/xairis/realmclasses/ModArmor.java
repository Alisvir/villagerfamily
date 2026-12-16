package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.EnumMap;
import java.util.Map;

/** Броня путей: по комплекту из 4 предметов на каждый путь. Рецепты покупаются на алтаре. */
public final class ModArmor {
    public enum Piece {
        HELMET("helmet", ArmorType.HELMET, 4, 3),
        CHESTPLATE("chestplate", ArmorType.CHESTPLATE, 7, 12),
        LEGGINGS("leggings", ArmorType.LEGGINGS, 6, 8),
        BOOTS("boots", ArmorType.BOOTS, 4, 3);

        public final String id;
        public final ArmorType type;
        /** Цена рецепта на алтаре в уровнях опыта. */
        public final int xpCost;
        /** Уровень пути, с которого рецепт продаётся. */
        public final int minLevel;

        Piece(String id, ArmorType type, int xpCost, int minLevel) {
            this.id = id;
            this.type = type;
            this.xpCost = xpCost;
            this.minLevel = minLevel;
        }

        /** Множитель дани пути за рецепт (от цены первой способности алтаря). */
        public int tributeFactor() {
            return this == CHESTPLATE || this == LEGGINGS ? 2 : 1;
        }
    }

    public static final Map<ClassType, Map<Piece, DeferredHolder<Item, PathArmorItem>>> ARMOR = new EnumMap<>(ClassType.class);
    /** Оружие путей (у Друида оружия нет — его оружие звериные облики; у Клинка тени — кинжал и кистень). */
    public static final Map<ClassType, java.util.List<DeferredHolder<Item, PathWeaponItem>>> WEAPONS = new EnumMap<>(ClassType.class);

    public static final int WEAPON_XP_COST = 6;
    public static final int WEAPON_TRIBUTE_FACTOR = 2;
    public static final int WEAPON_MIN_LEVEL = 5;

    // улучшение брони на алтаре: ступень II с 15-го уровня пути, III — с 20-го
    public static final int[] UPGRADE_LEVEL = {0, 0, 15, 20};
    public static final int[] UPGRADE_XP = {0, 0, 6, 10};
    public static final int[] UPGRADE_TRIBUTE = {0, 0, 2, 3};
    public static final int[] UPGRADE_EXTRA_COUNT = {0, 0, 2, 1};

    /** Редкий материал для улучшения до ступени tier: II — алмазы, III — незеритовый слиток. */
    public static Item upgradeExtra(int tier) {
        return tier >= 3 ? net.minecraft.world.item.Items.NETHERITE_INGOT : net.minecraft.world.item.Items.DIAMOND;
    }

    public static java.util.List<PathWeaponItem.Kind> weaponKinds(ClassType c) {
        return switch (c) {
            case SUN_CATCHER -> java.util.List.of(PathWeaponItem.Kind.STAFF);
            case TRICKSTER -> java.util.List.of(PathWeaponItem.Kind.DAGGER, PathWeaponItem.Kind.FLAIL);
            case WARRIOR -> java.util.List.of(PathWeaponItem.Kind.GREATAXE);
            case ENCHANTER -> java.util.List.of(PathWeaponItem.Kind.WAND);
            case DRUID -> java.util.List.of();
        };
    }

    public static java.util.List<DeferredHolder<Item, PathWeaponItem>> weapons(ClassType c) {
        return WEAPONS.getOrDefault(c, java.util.List.of());
    }

    public static String weaponId(ClassType c, PathWeaponItem.Kind k) {
        return c.id + "_" + k.name().toLowerCase();
    }

    public static ResourceKey<Recipe<?>> weaponRecipeKey(ClassType c, PathWeaponItem.Kind k) {
        return ResourceKey.create(Registries.RECIPE, rl("weapon_" + weaponId(c, k)));
    }

    /** Рецепт, который нужно купить, чтобы скрафтить этот предмет (null — свободный предмет). */
    public static ResourceKey<Recipe<?>> requiredRecipe(Item item) {
        if (item instanceof PathArmorItem a) {
            for (Piece p : Piece.values()) if (ARMOR.get(a.cls).get(p).get() == item) return recipeKey(a.cls, p);
        }
        if (item instanceof PathWeaponItem w) return weaponRecipeKey(w.cls, w.kind);
        return null;
    }

    private ModArmor() {}

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, path);
    }

    public static String itemId(ClassType c, Piece p) {
        return c.id + "_" + p.id;
    }

    /** Ключ рецепта, который покупается на алтаре. */
    public static ResourceKey<Recipe<?>> recipeKey(ClassType c, Piece p) {
        return ResourceKey.create(Registries.RECIPE, rl("armor_" + itemId(c, p)));
    }

    private static Map<ArmorType, Integer> defense(int helmet, int chest, int legs, int boots) {
        return Map.of(ArmorType.HELMET, helmet, ArmorType.CHESTPLATE, chest, ArmorType.LEGGINGS, legs,
                ArmorType.BOOTS, boots, ArmorType.BODY, chest);
    }

    private static ArmorMaterial material(ClassType c) {
        ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, rl(c.id));
        TagKey<Item> repair = TagKey.create(Registries.ITEM, rl("repairs_" + c.id + "_armor"));
        // не сильнее железа: броня пути ценна бонусами, а не защитой
        return switch (c) {
            case SUN_CATCHER -> new ArmorMaterial(15, defense(2, 5, 4, 1), 22, SoundEvents.ARMOR_EQUIP_GOLD, 0F, 0F, repair, asset);
            case TRICKSTER -> new ArmorMaterial(13, defense(1, 4, 3, 1), 15, SoundEvents.ARMOR_EQUIP_LEATHER, 0F, 0F, repair, asset);
            case WARRIOR -> new ArmorMaterial(16, defense(2, 6, 5, 2), 9, SoundEvents.ARMOR_EQUIP_IRON, 0F, 0F, repair, asset);
            case DRUID -> new ArmorMaterial(13, defense(1, 4, 3, 1), 15, SoundEvents.ARMOR_EQUIP_LEATHER, 0F, 0F, repair, asset);
            case ENCHANTER -> new ArmorMaterial(11, defense(1, 3, 2, 1), 25, SoundEvents.ARMOR_EQUIP_CHAIN, 0F, 0F, repair, asset);
        };
    }

    /** Регистрирует предметы брони; вызывается из ModItems. */
    static void registerItems() {
        for (ClassType c : ClassType.values()) {
            ArmorMaterial mat = material(c);
            Map<Piece, DeferredHolder<Item, PathArmorItem>> set = new EnumMap<>(Piece.class);
            for (Piece p : Piece.values()) {
                set.put(p, ModItems.ITEMS.register(itemId(c, p), id -> new PathArmorItem(new Item.Properties()
                        .setId(ResourceKey.create(Registries.ITEM, id))
                        .humanoidArmor(mat, p.type)
                        .rarity(Rarity.UNCOMMON), c)));
            }
            ARMOR.put(c, set);

            java.util.List<DeferredHolder<Item, PathWeaponItem>> list = new java.util.ArrayList<>();
            for (PathWeaponItem.Kind kind : weaponKinds(c)) {
                list.add(ModItems.ITEMS.register(weaponId(c, kind), id -> {
                    Item.Properties props = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.UNCOMMON);
                    props = switch (kind) {
                        // быстрый лёгкий клинок: 4.5 урона, 2.0 удара/с
                        case DAGGER -> props.sword(ToolMaterial.IRON, 1.5F, -2.0F);
                        // кистень: 6 урона, 1.2 удара/с, оглушает
                        case FLAIL -> props.sword(ToolMaterial.IRON, 3.0F, -2.8F);
                        // двуручный топор: 11 урона, медленный (0.7 удара/с)
                        case GREATAXE -> props.axe(ToolMaterial.IRON, 8.0F, -3.3F);
                        // солнечный посох: 5 урона, средняя скорость
                        case STAFF -> props.sword(ToolMaterial.WOOD, 3.0F, -2.6F);
                        // жезл: в ближнем бою слаб, сила — в разряде (ПКМ)
                        case WAND -> props.sword(ToolMaterial.GOLD, -1.0F, -2.0F);
                    };
                    return new PathWeaponItem(props, c, kind);
                }));
            }
            WEAPONS.put(c, list);
        }
    }

}
