package com.xairis.realmclasses;

import com.xairis.realmclasses.data.ClassType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Алтарь пути (у Клинка тени — Чёрный рынок): ПКМ открывает следующую способность за опыт и ресурс пути. */
public class AltarBlock extends Block {
    public final ClassType cls;

    public AltarBlock(Properties properties, ClassType cls) {
        super(properties);
        this.cls = cls;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) Progression.openAltar(sp, cls, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (cls == ClassType.TRICKSTER) {
            // чёрный рынок: тлеющая свеча и дымок
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4,
                    pos.getY() + 1.05, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
            if (random.nextInt(10) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.2, pos.getY() + 1.1, pos.getZ() + 0.2, 0, 0.01, 0);
            return;
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.ENCHANT, pos.getX() + random.nextDouble(), pos.getY() + 1.2,
                    pos.getZ() + random.nextDouble(), 0, -0.3, 0);
        }
    }
}
