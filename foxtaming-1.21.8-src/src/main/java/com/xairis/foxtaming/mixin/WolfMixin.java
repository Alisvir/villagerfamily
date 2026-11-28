package com.xairis.foxtaming.mixin;

import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Собаки размножаются только с собаками, лисы — только с лисами. */
@Mixin(Wolf.class)
public abstract class WolfMixin {
    @Inject(method = "canMate", at = @At("HEAD"), cancellable = true)
    private void foxtaming$sameSpecies(Animal other, CallbackInfoReturnable<Boolean> cir) {
        if (other.getClass() != ((Object) this).getClass()) cir.setReturnValue(false);
    }
}
