package com.xairis.villageloot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Ограничивает лут в деревнях: у каждой деревни есть «бюджет» сундуков (по умолчанию 4).
 * Первые открытые сундуки с лутом наполняются как обычно, остальные оказываются пустыми.
 * Работает с любыми деревнями, в т.ч. из Better Villages, — по тегу структуры minecraft:village.
 */
@Mod(VillageLoot.MODID)
public class VillageLoot {
    public static final String MODID = "villageloot";

    public VillageLoot(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        NeoForge.EVENT_BUS.addListener(VillageLoot::onRightClick);
        NeoForge.EVENT_BUS.addListener(VillageLoot::onBreak);
    }

    /** Открытие сундука/бочки: лут создаётся именно сейчас — до этого решаем, будет ли он. */
    private static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        Player p = e.getEntity();
        // Shift + предмет в руке — блок не открывается, бюджет не тратим
        if (p.isSecondaryUseActive() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty())) return;
        check(level, e.getPos());
    }

    /** Сломанный нетронутый сундук тоже высыпал бы лут. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level) check(level, e.getPos());
    }

    private static void check(ServerLevel level, BlockPos pos) {
        if (!Config.ENABLED.get()) return;

        // Двойной сундук — это один сундук: решаем сразу за обе половины
        List<BlockPos> parts = new ArrayList<>();
        parts.add(pos);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            parts.add(pos.relative(ChestBlock.getConnectedDirection(state)));
        }

        List<RandomizableContainer> withLoot = new ArrayList<>();
        for (BlockPos p : parts) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof RandomizableContainer rc && rc.getLootTable() != null) withLoot.add(rc);
        }
        if (withLoot.isEmpty()) return; // сундук без лута (поставлен игроком или уже открыт)

        StructureStart village = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        if (!village.isValid()) return; // не в деревне — не трогаем

        LootBudget budget = LootBudget.get(level);
        if (budget.tryUse(village.getChunkPos().toLong(), Config.LOOT_CHESTS_PER_VILLAGE.get())) return;

        // Бюджет деревни исчерпан — сундук пустой
        for (RandomizableContainer rc : withLoot) {
            rc.setLootTable(null);
            if (rc instanceof BlockEntity be) be.setChanged();
        }
    }
}
