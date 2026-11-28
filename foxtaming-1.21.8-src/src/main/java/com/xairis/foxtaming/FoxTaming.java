package com.xairis.foxtaming;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(FoxTaming.MODID)
public class FoxTaming {
    public static final String MODID = "foxtaming";

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<TamedFox>> TAMED_FOX =
            ENTITY_TYPES.register("tamed_fox", () -> EntityType.Builder.<TamedFox>of(TamedFox::new, MobCategory.CREATURE)
                    .sized(0.6F, 0.7F)
                    .eyeHeight(0.4F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE,
                            ResourceLocation.fromNamespaceAndPath(MODID, "tamed_fox"))));

    public FoxTaming(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(FoxTaming::onAttributes);
        NeoForge.EVENT_BUS.addListener(FoxTamingEvents::onInteract);
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        // те же характеристики, что у собаки
        event.put(TAMED_FOX.get(), Wolf.createAttributes().build());
    }
}
