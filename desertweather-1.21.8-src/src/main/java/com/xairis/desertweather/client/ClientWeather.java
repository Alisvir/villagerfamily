package com.xairis.desertweather.client;

import com.xairis.desertweather.Config;
import com.xairis.desertweather.DesertState;
import com.xairis.desertweather.DesertWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientWeather {
    private static final float SAND_R = 0.84F, SAND_G = 0.70F, SAND_B = 0.48F;

    /** Сила бури вокруг игрока: 0 — нет, 1 — разгар. Меняется плавно. */
    private static float intensity;
    private static boolean stormBefore;
    private static float windAngle;
    private static WindSound sound;

    private ClientWeather() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientWeather::onParticles);
        NeoForge.EVENT_BUS.addListener(ClientWeather::onTick);
        NeoForge.EVENT_BUS.addListener(ClientWeather::onFogColor);
        NeoForge.EVENT_BUS.addListener(ClientWeather::onFog);
    }

    public static float intensity() {
        return intensity;
    }

    private static void onParticles(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(DesertWeather.SAND.get(), SandParticle.Provider::new);
    }

    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player player = mc.player;
        if (level == null || player == null || mc.isPaused()) {
            if (level == null) intensity = 0;
            return;
        }
        DesertState.desertRain = Config.DESERT_RAIN.get() && level.isThundering();

        BlockPos eye = BlockPos.containing(player.getEyePosition());
        boolean storm = DesertState.isSandstorm(level, player.blockPosition());
        if (storm && !stormBefore) windAngle = level.random.nextFloat() * Mth.TWO_PI;
        stormBefore = storm;

        float sky = level.getBrightness(LightLayer.SKY, eye) / 15.0F; // в помещении буря слабее
        float target = storm ? level.getRainLevel(1.0F) * sky : 0.0F;
        intensity += Mth.clamp(target - intensity, -0.02F, 0.02F);
        windAngle += (level.random.nextFloat() - 0.5F) * 0.02F;

        if (intensity > 0.01F) spawnSand(level, player);
        updateSound(mc);
    }

    private static void spawnSand(ClientLevel level, Player player) {
        int count = Math.round(Config.PARTICLE_AMOUNT.get() * intensity);
        RandomSource r = level.random;
        float wx = Mth.cos(windAngle), wz = Mth.sin(windAngle);
        for (int i = 0; i < count; i++) {
            // появляются с наветренной стороны и пролетают мимо игрока
            double side = (r.nextDouble() - 0.5) * 32;
            double back = -8 - r.nextDouble() * 10;
            double x = player.getX() + wx * back - wz * side;
            double z = player.getZ() + wz * back + wx * side;
            double y = player.getY() - 1 + r.nextDouble() * 8;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) > y) continue;
            double speed = 0.5 + r.nextDouble() * 0.5;
            level.addParticle(DesertWeather.SAND.get(), x, y, z,
                    wx * speed, (r.nextDouble() - 0.4) * 0.05, wz * speed);
        }
    }

    private static void updateSound(Minecraft mc) {
        if (intensity > 0.02F && (sound == null || !mc.getSoundManager().isActive(sound))) {
            sound = new WindSound();
            mc.getSoundManager().play(sound);
        }
    }

    /** Цвет тумана — песочный. */
    private static void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (intensity <= 0 || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        float k = intensity * 0.85F;
        e.setRed(Mth.lerp(k, e.getRed(), SAND_R));
        e.setGreen(Mth.lerp(k, e.getGreen(), SAND_G));
        e.setBlue(Mth.lerp(k, e.getBlue(), SAND_B));
    }

    /** Видимость падает до stormVisibility блоков. */
    private static void onFog(ViewportEvent.RenderFog e) {
        if (intensity <= 0 || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        float far = Mth.lerp(intensity, e.getFarPlaneDistance(), (float) Config.STORM_VISIBILITY.get());
        e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(), far));
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far * 0.05F));
    }
}
