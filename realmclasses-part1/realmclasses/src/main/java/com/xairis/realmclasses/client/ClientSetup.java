package com.xairis.realmclasses.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.xairis.realmclasses.RealmClasses;
import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.data.PlayerData;
import com.xairis.realmclasses.network.UseAbilityPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.EventPriority;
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
    /** Режим способностей: цифры 1–0 — способности, хотбар уезжает вверх и тускнеет. */
    public static final KeyMapping MODE_KEY =
            new KeyMapping("key.realmclasses.mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static boolean abilityMode = false;
    /** Слотов на панели в режиме способностей. */
    public static final int MODE_SLOTS = 10;

    /** Окно персонажа: класс, способности, профессии. */
    public static final KeyMapping CHARACTER_KEY =
            new KeyMapping("key.realmclasses.character", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientSetup::onKeys);
        modBus.addListener(ClientSetup::onGuiLayers);
        // Pre — раньше ванильной обработки клавиш, чтобы в режиме способностей цифры не переключали хотбар
        NeoForge.EVENT_BUS.addListener(ClientSetup::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HotbarShift::onLayerPre);
        NeoForge.EVENT_BUS.addListener(HotbarShift::onLayerPost);
        NeoForge.EVENT_BUS.addListener(ClientForms::onTick);
        NeoForge.EVENT_BUS.addListener(ClientForms::onRenderPlayer);
    }

    private static void onKeys(RegisterKeyMappingsEvent e) {
        for (KeyMapping k : ABILITY_KEYS) e.register(k);
        e.register(CHARACTER_KEY);
        e.register(MODE_KEY);
    }

    private static void onGuiLayers(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "ability_bar"), AbilityHud::render);
    }

    /** Слот заклинания, которое сейчас заряжается (-1 — нет), и сколько тиков держат клавишу. */
    public static int chargingSlot = -1;
    public static int chargeTicks = 0;
    /** Тиков на одну ступень силы. */
    public static final int TICKS_PER_POWER = 10;

    public static int currentPower() {
        if (ClientState.data == null) return 1;
        int max = PlayerData.maxPower(ClientState.data.level());
        return Math.min(max, 1 + chargeTicks / TICKS_PER_POWER);
    }

    private static void onTick(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        if (mc.screen != null) { // открыт экран — заряд сбрасывается
            chargingSlot = -1;
            return;
        }
        while (MODE_KEY.consumeClick()) {
            abilityMode = !abilityMode;
            send(new com.xairis.realmclasses.network.ModePayload(abilityMode));
            mc.player.displayClientMessage(Component.translatable(abilityMode
                    ? "realmclasses.msg.mode_on" : "realmclasses.msg.mode_off"), true);
        }
        // после входа в мир сервер ничего не знает о режиме — напомнить
        if (abilityMode && mc.player.tickCount == 20) send(new com.xairis.realmclasses.network.ModePayload(true));
        ClassType cls = ClientState.data != null ? ClassType.byId(ClientState.data.cls()) : null;
        for (int i = 0; i < MODE_SLOTS; i++) {
            boolean clicked = false, down = false;
            if (i < ABILITY_KEYS.length) {
                while (ABILITY_KEYS[i].consumeClick()) clicked = true;
                down = ABILITY_KEYS[i].isDown();
            }
            if (abilityMode) { // цифры хотбара забираем себе
                KeyMapping hk = mc.options.keyHotbarSlots[i];
                while (hk.consumeClick()) clicked = true;
                down |= hk.isDown();
            }
            Ability a = cls != null ? Ability.of(cls, i) : null;
            if (a == null) continue;
            if (!a.spell) { // приём — сразу по нажатию
                if (clicked) {
                    if (a == Ability.SHAPESHIFT) mc.setScreen(new FormSelectScreen(i)); // облики — меню выбора
                    else send(new UseAbilityPayload(i, 1));
                }
                continue;
            }
            // заклинание — заряд, пока клавиша зажата; применение при отпускании
            if (down) {
                if (chargingSlot == -1) {
                    chargingSlot = i;
                    chargeTicks = 0;
                } else if (chargingSlot == i) {
                    chargeTicks++;
                }
            } else if (chargingSlot == i) {
                send(new UseAbilityPayload(i, currentPower()));
                chargingSlot = -1;
            }
        }
        while (CHARACTER_KEY.consumeClick()) mc.setScreen(new CharacterScreen());
    }

    public static void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) mc.getConnection().send(new ServerboundCustomPayloadPacket(payload));
    }
}
