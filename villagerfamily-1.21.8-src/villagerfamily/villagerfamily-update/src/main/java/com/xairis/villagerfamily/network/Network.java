package com.xairis.villagerfamily.network;

import com.xairis.villagerfamily.client.ClientPayloadHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Обработчик вызывается только на клиенте; на сервере класс клиента не загружается.
        registrar.playToClient(FamilyTreePayload.TYPE, FamilyTreePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.handle(payload)));
        registrar.playToClient(ChroniclePayload.TYPE, ChroniclePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.handleChronicle(payload)));
    }
}
