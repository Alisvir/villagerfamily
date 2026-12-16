package com.xairis.realmclasses;

import com.xairis.realmclasses.client.ClientSetup;
import com.xairis.realmclasses.network.Network;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(RealmClasses.MODID)
public class RealmClasses {
    public static final String MODID = "realmclasses";

    public RealmClasses(IEventBus modBus, Dist dist) {
        ModBlocks.register(modBus);
        ModItems.register(modBus);
        modBus.addListener(Network::register);

        NeoForge.EVENT_BUS.addListener(CraftGuard::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(CraftGuard::onCrafted);
        NeoForge.EVENT_BUS.addListener(PathWeaponItem::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(Progression::onTame);
        NeoForge.EVENT_BUS.addListener(Progression::onBaby);
        NeoForge.EVENT_BUS.addListener(Progression::onLogoutMode);
        NeoForge.EVENT_BUS.addListener(Progression::onLogin);
        NeoForge.EVENT_BUS.addListener(Progression::onLogout);
        NeoForge.EVENT_BUS.addListener(Progression::onRespawn);
        NeoForge.EVENT_BUS.addListener(Progression::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Progression::onDamage);
        NeoForge.EVENT_BUS.addListener(Progression::onKill);
        NeoForge.EVENT_BUS.addListener(RealmCommands::register);

        if (dist.isClient()) ClientSetup.init(modBus);
    }
}
