package com.xairis.realmclasses;

import com.xairis.realmclasses.client.ClientSetup;
import com.xairis.realmclasses.network.Network;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RealmClasses.MODID)
public class RealmClasses {
    public static final String MODID = "realmclasses";

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);

    /** «Слово Тьмы: Боль» — урон тьмой раз в секунду. */
    public static final DeferredHolder<MobEffect, ShadowWordPainEffect> SHADOW_WORD_PAIN =
            EFFECTS.register("shadow_word_pain", () -> new ShadowWordPainEffect());

    public RealmClasses(IEventBus modBus, Dist dist) {
        EFFECTS.register(modBus);
        modBus.addListener(Network::register);

        NeoForge.EVENT_BUS.addListener(Progression::onLogin);
        NeoForge.EVENT_BUS.addListener(Progression::onLogout);
        NeoForge.EVENT_BUS.addListener(Progression::onRespawn);
        NeoForge.EVENT_BUS.addListener(Progression::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Progression::onDamage);
        NeoForge.EVENT_BUS.addListener(Progression::onKill);
        NeoForge.EVENT_BUS.addListener(Professions::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(Professions::onCraft);
        NeoForge.EVENT_BUS.addListener(RealmCommands::register);

        if (dist.isClient()) ClientSetup.init(modBus);
    }
}
