package com.xairis.desertweather;

import com.xairis.desertweather.client.ClientWeather;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(DesertWeather.MODID)
public class DesertWeather {
    public static final String MODID = "desertweather";

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);

    /** Песчинка, которую несёт ветер. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAND =
            PARTICLES.register("sand", () -> new SimpleParticleType(false) {});

    public static final DeferredHolder<SoundEvent, SoundEvent> SANDSTORM_SOUND =
            SOUNDS.register("sandstorm", () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(MODID, "sandstorm")));

    public DesertWeather(IEventBus modBus, ModContainer container, Dist dist) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        PARTICLES.register(modBus);
        SOUNDS.register(modBus);

        NeoForge.EVENT_BUS.addListener(DesertWeather::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(DesertWeather::onLevelTick);
        NeoForge.EVENT_BUS.addListener(DesertWeather::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DesertWeather::onLogin);
        modBus.addListener(DesertWeather::onRegisterPayloads);

        if (dist.isClient()) ClientWeather.init(modBus);
    }

    private static void onLevelLoad(LevelEvent.Load e) {
        if (e.getLevel() instanceof Level level) DesertState.collectBiomes(level);
    }

    /** Сервер: в пустыне идёт настоящий дождь, только пока в мире гроза. */
    private static boolean wasRaining;

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            DesertState.desertRain = Config.DESERT_RAIN.get() && level.isThundering();

            // Снегопад: решается один раз в начале каждого дождя. Гроза — всегда дождь.
            boolean raining = level.isRaining();
            boolean snow = DesertState.snowfall;
            if (raining && !wasRaining) {
                snow = Config.SNOWFALL.get() && !level.isThundering()
                        && level.random.nextDouble() < Config.SNOWFALL_CHANCE.get();
            }
            if (!raining || level.isThundering()) snow = false;
            wasRaining = raining;
            if (snow != DesertState.snowfall) {
                DesertState.snowfall = snow;
                PacketDistributor.sendToAllPlayers(new SnowfallPayload(snow));
            }
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new SnowfallPayload(DesertState.snowfall));
        }
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(SnowfallPayload.TYPE, SnowfallPayload.STREAM_CODEC,
                (payload, ctx) -> DesertState.snowfall = payload.snowfall());
    }

    /** Без шлема в бурю идти тяжело — лёгкое замедление. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.tickCount % 40 != 0 || !Config.STORM_SLOWNESS.get()) return;
        if (!(p.level() instanceof ServerLevel level)) return;
        if (!DesertState.isSandstorm(level, p.blockPosition())) return;
        if (!level.canSeeSky(p.blockPosition().above())) return;
        if (!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false, true));
    }
}
