package com.xairis.desertweather.mixin;

import com.xairis.desertweather.DesertState;
import net.minecraft.world.level.biome.Biome;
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
    @Inject(method = "hasPrecipitation", at = @At("HEAD"), cancellable = true)
    private void desertweather$rain(CallbackInfoReturnable<Boolean> cir) {
        if (DesertState.desertRain && DesertState.isDesert((Biome) (Object) this)) cir.setReturnValue(true);
    }
}
