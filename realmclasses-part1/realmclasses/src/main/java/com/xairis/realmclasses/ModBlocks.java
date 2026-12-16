package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, RealmClasses.MODID);

    /** Алтари путей — по одному на класс. */
    public static final Map<ClassType, DeferredHolder<Block, AltarBlock>> ALTARS = new EnumMap<>(ClassType.class);

    static {
        for (ClassType c : ClassType.values()) {
            ALTARS.put(c, BLOCKS.register("altar_" + c.id, id -> new AltarBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(c == ClassType.TRICKSTER ? MapColor.COLOR_BROWN : MapColor.COLOR_BLACK)
                    .strength(c == ClassType.TRICKSTER ? 4F : 15F, c == ClassType.TRICKSTER ? 6F : 1200F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> c == ClassType.TRICKSTER ? 5 : 9)
                    .sound(c == ClassType.TRICKSTER ? SoundType.WOOD : SoundType.STONE), c)));
        }
    }

    private ModBlocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
