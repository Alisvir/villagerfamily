package com.xairis.desertweather.mixin;

import com.xairis.desertweather.DesertState;
import com.xairis.desertweather.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * В пустыне в обычной игре осадков нет совсем. Во время грозы разрешаем дождь:
 * он рисуется, наполняет котлы, тушит огонь, в пустыню бьют молнии.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    /** Во время снегопада в зелёных биомах вместо дождя идёт снег. */
    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void desertweather$snowfall(BlockPos pos, int seaLevel, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (DesertState.snowfall && DesertState.isSnowfallBiome((Biome) (Object) this)) {
            cir.setReturnValue(Biome.Precipitation.SNOW);
        }
    }

    /** Снег ложится на землю (как в холодных биомах, но без проверки температуры). */
    @Inject(method = "shouldSnow", at = @At("HEAD"), cancellable = true)
    private void desertweather$settle(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!DesertState.snowfall || !Config.SNOW_SETTLES.get()) return;
        if (!DesertState.isSnowfallBiome((Biome) (Object) this)) return;
        boolean ok = false;
        if (level.isInsideBuildHeight(pos.getY()) && level.getBrightness(LightLayer.BLOCK, pos) < 10) {
            BlockState state = level.getBlockState(pos);
            ok = (state.isAir() || state.is(Blocks.SNOW)) && Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
        }
        cir.setReturnValue(ok);
    }

    @Inject(method = "hasPrecipitation", at = @At("HEAD"), cancellable = true)
    private void desertweather$rain(CallbackInfoReturnable<Boolean> cir) {
        if (DesertState.desertRain && DesertState.isDesert((Biome) (Object) this)) cir.setReturnValue(true);
    }
}
