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
    private static final EntityDataAccessor<String> SKIN =
            SynchedEntityData.defineId(TamedFox.class, EntityDataSerializers.STRING);

    public TamedFox(EntityType<? extends TamedFox> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN, FoxSkins.RED);
    }

    /** Природный окрас (red, snow, silver, cross, ...). */
    public String getSkin() {
        return this.entityData.get(SKIN);
    }

    public void setSkin(String skin) {
        this.entityData.set(SKIN, skin);
    }

    public boolean isSnow() {
        return FoxSkins.SNOW.equals(getSkin());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("FoxSkin", getSkin());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setSkin(input.getStringOr("FoxSkin", FoxSkins.RED));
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
        String otherSkin = otherParent instanceof TamedFox f ? f.getSkin() : getSkin();
        if (level.random.nextInt(10) == 0) baby.setSkin(FoxSkins.random(level.random.nextBoolean(), level.random));
        else baby.setSkin(level.random.nextBoolean() ? getSkin() : otherSkin);
        // Лисёнок достаётся хозяину того родителя, которого покормили первым.
        // Покормленный раньше «остывает» дольше, поэтому у него меньше оставшееся время влюблённости.
        TamedFox first = this;
        if (otherParent instanceof TamedFox o && o.isTame()
                && (!this.isTame() || o.getInLoveTime() < this.getInLoveTime())) {
            first = o;
        }
        if (first.isTame()) {
            baby.setOwnerReference(first.getOwnerReference()); // работает, даже если хозяин не в сети
            baby.setTame(true, true);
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
