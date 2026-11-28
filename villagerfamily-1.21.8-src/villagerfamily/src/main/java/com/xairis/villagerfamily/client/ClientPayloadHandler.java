package com.xairis.villagerfamily.client;

import com.xairis.villagerfamily.network.ChroniclePayload;
import com.xairis.villagerfamily.network.FamilyTreePayload;
import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

public final class ClientPayloadHandler {
    private static final Deque<UUID> HISTORY = new ArrayDeque<>();

    private ClientPayloadHandler() {}

    public static void handle(FamilyTreePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof FamilyTreeScreen)) HISTORY.clear();
        mc.setScreen(new FamilyTreeScreen(payload));
    }

    public static void handleChronicle(ChroniclePayload payload) {
        Minecraft.getInstance().setScreen(new ChronicleScreen(payload));
    }

    /** Открыть древо жителя (например, из летописи). */
    public static void openTree(UUID id) {
        HISTORY.clear();
        request(id);
    }

    public static void navigate(UUID from, UUID to) {
        HISTORY.push(from);
        request(to);
    }

    public static boolean canGoBack() {
        return !HISTORY.isEmpty();
    }

    public static void back() {
        if (!HISTORY.isEmpty()) request(HISTORY.pop());
    }

    private static void request(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand("villagerfamily tree " + id);
    }
}
