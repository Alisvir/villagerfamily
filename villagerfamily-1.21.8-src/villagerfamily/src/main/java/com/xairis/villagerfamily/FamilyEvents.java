package com.xairis.villagerfamily;

import com.xairis.villagerfamily.data.FamilyData;
import com.xairis.villagerfamily.data.Traits;
import com.xairis.villagerfamily.data.VillagerRecord;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class FamilyEvents {
    private FamilyEvents() {}

    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel sl && e.getEntity() instanceof Villager v) {
            VillagerRecord r = FamilyLogic.ensureRecord(sl, v);
            FamilyLogic.applyName(v, r);
            FamilyLogic.applyTraits(v, r);
        }
    }

    /** Весельчаки иногда радуются без повода. */
    public static void onEntityTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Villager v) || v.tickCount % 200 != 0) return;
        if (!(v.level() instanceof ServerLevel sl) || sl.random.nextInt(3) != 0) return;
        VillagerRecord r = FamilyData.get(sl.getServer()).byEntity(v.getUUID());
        if (FamilyLogic.hasTrait(r, Traits.CHEERFUL)) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.8, v.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
        }
    }

    public static void onLevelTick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel sl) Settlers.tick(sl);
    }

    /** ПКМ пустой рукой по пустой кафедре (или Shift+ПКМ по любой) — летопись деревни. */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !Config.CHRONICLE_ON_LECTERN.get()) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(Blocks.LECTERN)) return;
        Player p = e.getEntity();
        if (!p.getMainHandItem().isEmpty()) return;
        if (state.getValue(LecternBlock.HAS_BOOK) && !p.isShiftKeyDown()) return; // обычная книга на кафедре

        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p instanceof ServerPlayer sp && e.getLevel() instanceof ServerLevel sl) {
            FamilyLogic.sendChronicle(sl, sp, e.getPos());
        }
    }

    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity().level() instanceof ServerLevel sl
                && (e.getEntity() instanceof Villager || e.getEntity() instanceof ZombieVillager)) {
            FamilyLogic.onDeath(sl, e.getEntity(), e.getSource());
        }
    }

    public static void onConversion(LivingConversionEvent.Post e) {
        if (e.getEntity().level() instanceof ServerLevel sl) {
            FamilyLogic.onConversion(sl, e.getEntity(), e.getOutcome());
        }
    }

    /**
     * Shift + ПКМ пустой рукой по любому жителю — древо.
     * Обычный ПКМ по жителю без профессии / нитвиту / ребёнку — тоже древо (вместо качания головой).
     */
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Villager v) || e.getHand() != InteractionHand.MAIN_HAND) return;
        Player p = e.getEntity();
        ItemStack held = p.getMainHandItem();

        boolean sneakOpen = p.isShiftKeyDown() && held.isEmpty();
        boolean joblessOpen = Config.JOBLESS_OPENS_TREE.get() && FamilyLogic.hasNoTrades(v) && !keepsVanilla(held);
        if (!sneakOpen && !joblessOpen) return;

        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (p instanceof ServerPlayer sp && e.getLevel() instanceof ServerLevel sl) {
            FamilyLogic.sendTree(sl.getServer(), sp, FamilyLogic.ensureRecord(sl, v));
        }
    }

    /** Предметы, которыми игрок явно хочет сделать что-то своё. */
    private static boolean keepsVanilla(ItemStack stack) {
        return stack.is(Items.NAME_TAG) || stack.is(Items.LEAD) || stack.getItem() instanceof SpawnEggItem;
    }
}
