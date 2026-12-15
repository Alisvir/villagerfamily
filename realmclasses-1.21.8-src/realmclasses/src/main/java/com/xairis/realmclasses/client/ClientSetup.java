package com.xairis.realmclasses.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.xairis.realmclasses.RealmClasses;
import com.xairis.realmclasses.network.UseAbilityPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    private static final String CATEGORY = "key.categories.realmclasses";

    /** Способности 1–4: по умолчанию Z, X, C, V (меняются в «Управлении»). */
    public static final KeyMapping[] ABILITY_KEYS = {
            new KeyMapping("key.realmclasses.ability1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY),
            new KeyMapping("key.realmclasses.ability2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY),
            new KeyMapping("key.realmclasses.ability3", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY),
            new KeyMapping("key.realmclasses.ability4", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY),
    };
    /** Окно персонажа: класс, способности, профессии. */
    public static final KeyMapping CHARACTER_KEY =
            new KeyMapping("key.realmclasses.character", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::onKeys);
        modBus.addListener(ClientSetup::onGuiLayers);
        NeoForge.EVENT_BUS.addListener(ClientSetup::onTick);
    }

    private static void onKeys(RegisterKeyMappingsEvent e) {
        for (KeyMapping k : ABILITY_KEYS) e.register(k);
        e.register(CHARACTER_KEY);
    }

    private static void onGuiLayers(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "ability_bar"), AbilityHud::render);
    }

    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        for (int i = 0; i < ABILITY_KEYS.length; i++) {
            while (ABILITY_KEYS[i].consumeClick()) send(new UseAbilityPayload(i));
        }
        while (CHARACTER_KEY.consumeClick()) {
            if (ClientState.data == null || ClientState.data.cls().isEmpty()) mc.setScreen(new ClassSelectScreen());
            else mc.setScreen(new CharacterScreen());
        }
    }

    public static void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) mc.getConnection().send(new ServerboundCustomPayloadPacket(payload));
    }
}
