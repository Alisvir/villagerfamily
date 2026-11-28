package com.xairis.desertweather.mixin;

import com.xairis.desertweather.Config;
import com.xairis.desertweather.DesertState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** После снегопада снег в тёплых зелёных биомах постепенно тает (по слою). */
@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerBlockMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void desertweather$melt(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!Config.SNOW_MELTS.get() || DesertState.snowfall) return;
        Biome biome = level.getBiome(pos).value();
        if (!DesertState.isSnowfallBiome(biome) || biome.coldEnoughToSnow(pos, level.getSeaLevel())) return;
        if (random.nextInt(3) != 0) return;
        int layers = state.getValue(SnowLayerBlock.LAYERS);
        if (layers > 1) level.setBlock(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1), 2);
        else level.removeBlock(pos, false);
        ci.cancel();
    }
}
