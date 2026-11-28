package com.xairis.villagerfamily;

import com.xairis.villagerfamily.network.Network;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(VillagerFamily.MODID)
public class VillagerFamily {
    public static final String MODID = "villagerfamily";

    public VillagerFamily(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modBus.addListener(Network::register);

        NeoForge.EVENT_BUS.addListener(FamilyEvents::onJoin);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onConversion);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onInteract);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onLevelTick);
        NeoForge.EVENT_BUS.addListener(FamilyEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(FamilyCommands::register);
    }
}
