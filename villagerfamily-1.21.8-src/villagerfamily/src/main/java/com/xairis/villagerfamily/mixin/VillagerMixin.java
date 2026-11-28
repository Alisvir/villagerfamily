package com.xairis.villagerfamily.mixin;

import com.xairis.villagerfamily.FamilyLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
public abstract class VillagerMixin {
    private static final String BREED =
            "getBreedOffspring(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/AgeableMob;)Lnet/minecraft/world/entity/npc/Villager;";

    /** Проверка пола / родства. null = ребёнка не будет (ванильный код это обрабатывает). */
    @Inject(method = BREED, at = @At("HEAD"), cancellable = true)
    private void villagerfamily$checkCouple(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<Villager> cir) {
        if (partner instanceof Villager other && !FamilyLogic.canBreed(level, (Villager) (Object) this, other)) {
            cir.setReturnValue(null);
        }
    }

    /** Щедрые торгуют дешевле, жадные — дороже. */
    @Inject(method = "updateSpecialPrices(Lnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"))
    private void villagerfamily$traitPrices(Player player, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) return;
        for (MerchantOffer offer : self.getOffers()) {
            int shift = FamilyLogic.priceShift(level, self, offer.getBaseCostA().getCount());
            if (shift != 0) offer.addToSpecialPriceDiff(shift);
        }
    }

    @Inject(method = BREED, at = @At("RETURN"))
    private void villagerfamily$onBirth(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<Villager> cir) {
        Villager child = cir.getReturnValue();
        if (child != null && partner instanceof Villager other) {
            FamilyLogic.onBirth(level, (Villager) (Object) this, other, child);
        }
    }
}
