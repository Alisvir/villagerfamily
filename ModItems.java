package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, RealmClasses.MODID);

    /** Осколок лазурита — «стрелы» для заклинаний. */
    public static final DeferredHolder<Item, Item> LAPIS_SHARD = ITEMS.register("lapis_shard",
            id -> new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))));

    /** Книга забвения — сбросить путь. */
    public static final DeferredHolder<Item, OblivionBookItem> OBLIVION_BOOK = ITEMS.register("oblivion_book",
            id -> new OblivionBookItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))
                    .stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** Книги Пути — по одной на класс. */
    public static final Map<ClassType, DeferredHolder<Item, ClassBookItem>> BOOKS = new EnumMap<>(ClassType.class);

    static {
        for (ClassType c : ClassType.values()) {
            BOOKS.put(c, ITEMS.register("path_book_" + c.id, id -> new ClassBookItem(new Item.Properties()
                    .setId(ResourceKey.create(Registries.ITEM, id))
                    .stacksTo(1)
                    .rarity(Rarity.RARE)
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true), c)));
        }
    }

    /** Предметы-алтари. */
    public static final Map<ClassType, DeferredHolder<Item, BlockItem>> ALTARS = new EnumMap<>(ClassType.class);

    static {
        for (ClassType c : ClassType.values()) {
            ALTARS.put(c, ITEMS.register("altar_" + c.id, id -> new BlockItem(ModBlocks.ALTARS.get(c).get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
    }

    static {
        ModArmor.registerItems();
    }

    private ModItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::onCreativeTabs);
    }

    private static void onCreativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(LAPIS_SHARD.get());
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            for (var book : BOOKS.values()) e.accept(book.get());
            e.accept(OBLIVION_BOOK.get());
        }
        if (e.getTabKey() == CreativeModeTabs.COMBAT) {
            for (var set : ModArmor.ARMOR.values()) for (var piece : set.values()) e.accept(piece.get());
            for (var list : ModArmor.WEAPONS.values()) for (var weapon : list) e.accept(weapon.get());
        }
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            for (var altar : ALTARS.values()) e.accept(altar.get());
        }
    }
}
