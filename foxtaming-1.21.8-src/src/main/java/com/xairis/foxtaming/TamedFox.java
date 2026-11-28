package com.xairis.foxtaming;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Ручная лиса: внутри — собака (весь ИИ, команды, характеристики, броня, лечение),
 * снаружи — лиса (модель, текстура, звуки).
 */
public class TamedFox extends Wolf {
    private static final EntityDataAccessor<Boolean> SNOW =
            SynchedEntityData.defineId(TamedFox.class, EntityDataSerializers.BOOLEAN);

    public TamedFox(EntityType<? extends TamedFox> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SNOW, false);
    }

    public boolean isSnow() {
        return this.entityData.get(SNOW);
    }

    public void setSnow(boolean snow) {
        this.entityData.set(SNOW, snow);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("SnowFox", isSnow());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setSnow(input.getBooleanOr("SnowFox", false));
    }

    /** Ест то же, что собака, плюс ягоды. */
    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ItemTags.FOX_FOOD) || super.isFood(stack);
    }

    /** Детёныши — тоже ручные лисы (с собаками не скрещиваются, см. WolfMixin). */
    @Override
    public Wolf getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        TamedFox baby = FoxTaming.TAMED_FOX.get().create(level, EntitySpawnReason.BREEDING);
        if (baby == null) return null;
        boolean otherSnow = otherParent instanceof TamedFox f && f.isSnow();
        baby.setSnow(level.random.nextBoolean() ? isSnow() : otherSnow);
        if (this.isTame() && this.getOwner() instanceof Player owner) {
            baby.tame(owner);
        }
        return baby;
    }

    // --- звуки лисы вместо собачьих ---

    @Override
    protected SoundEvent getAmbientSound() {
        if (this.isAngry()) return SoundEvents.FOX_AGGRO;
        return this.random.nextInt(3) == 0 ? SoundEvents.FOX_SNIFF : SoundEvents.FOX_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FOX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FOX_DEATH;
    }
}
