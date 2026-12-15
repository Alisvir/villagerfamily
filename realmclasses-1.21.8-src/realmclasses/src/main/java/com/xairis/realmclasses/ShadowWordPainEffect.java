package com.xairis.realmclasses;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public class ShadowWordPainEffect extends MobEffect {
    public ShadowWordPainEffect() {
        super(MobEffectCategory.HARMFUL, 0x5A2D82);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        entity.hurtServer(level, level.damageSources().magic(), 1.0F + amplifier);
        return true;
    }
}
