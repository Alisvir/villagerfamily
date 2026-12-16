package com.xairis.realmclasses;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Оглушение: цель не двигается и не может наносить урон. */
public final class Stun {
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private Stun() {}

    public static void apply(LivingEntity t, int ticks) {
        if (!(t.level() instanceof ServerLevel sl)) return;
        UNTIL.put(t.getUUID(), sl.getGameTime() + ticks);
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false, false));
        t.setDeltaMovement(Vec3.ZERO);
        if (t instanceof Mob m) m.getNavigation().stop();
        sl.sendParticles(ParticleTypes.ENCHANTED_HIT, t.getX(), t.getY() + t.getBbHeight() + 0.2, t.getZ(), 12, 0.3, 0.1, 0.3, 0.05);
        if (UNTIL.size() > 256) UNTIL.values().removeIf(v -> v < sl.getGameTime());
    }

    public static boolean stunned(LivingEntity e) {
        Long until = UNTIL.get(e.getUUID());
        return until != null && e.level().getGameTime() < until;
    }
}
