package com.xairis.foxtaming.client;

import com.xairis.foxtaming.FoxTaming;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = FoxTaming.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FoxTaming.TAMED_FOX.get(), TamedFoxRenderer::new);
        event.registerEntityRenderer(EntityType.FOX, WildFoxRenderer::new); // окрасы диких лис
    }
}
