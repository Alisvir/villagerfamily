package com.xairis.desertweather.client;

import com.xairis.desertweather.DesertWeather;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Зацикленный вой ветра, громкость зависит от силы бури. */
public class WindSound extends AbstractTickableSoundInstance {
    public WindSound() {
        super(DesertWeather.SANDSTORM_SOUND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.volume = 0.01F;
        this.pitch = 0.6F;
    }

    @Override
    public void tick() {
        float i = ClientWeather.intensity();
        if (i <= 0.01F) {
            this.stop();
            return;
        }
        this.volume = i * 0.5F;
        this.pitch = 0.55F + i * 0.15F;
    }
}
