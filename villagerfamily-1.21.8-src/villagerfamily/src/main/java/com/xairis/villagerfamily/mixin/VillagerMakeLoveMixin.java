package com.xairis.villagerfamily.mixin;

import com.xairis.villagerfamily.Config;
import com.xairis.villagerfamily.FamilyLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ванильный житель берёт в партнёры ближайшего соседа любого пола.
 * Перед началом «свидания» подменяем цель на подходящего партнёра (М ↔ Ж, не родственник,
 * супруг в приоритете) или отменяем попытку, если такого рядом нет.
 */
@Mixin(VillagerMakeLove.class)
public abstract class VillagerMakeLoveMixin {

    @Inject(method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/Villager;)Z",
            at = @At("HEAD"), cancellable = true)
    private void villagerfamily$pickPartner(ServerLevel level, Villager owner, CallbackInfoReturnable<Boolean> cir) {
        if (!Config.REQUIRE_OPPOSITE_GENDER.get() && !Config.PREVENT_INCEST.get()) return;

        Brain<Villager> brain = owner.getBrain();
        Villager partner = FamilyLogic.choosePartner(level, owner);
        if (partner == null) {
            brain.eraseMemory(MemoryModuleType.BREED_TARGET);
            cir.setReturnValue(false);
            return;
        }
        brain.setMemory(MemoryModuleType.BREED_TARGET, partner);
        // дальше ванильная проверка продолжит работу уже с правильным партнёром
    }
}
