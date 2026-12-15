package com.xairis.realmclasses.network;

import com.xairis.realmclasses.Abilities;
import com.xairis.realmclasses.Progression;
import com.xairis.realmclasses.client.ClientState;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        // сервер → клиент (обработчики вызываются только на клиенте)
        r.playToClient(SyncPayload.TYPE, SyncPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> ClientState.onSync(p)));
        r.playToClient(OpenClassSelectPayload.TYPE, OpenClassSelectPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> ClientState.openClassSelect()));
        // клиент → сервер
        r.playToServer(ChooseClassPayload.TYPE, ChooseClassPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) Progression.chooseClass(sp, p.cls());
                }));
        r.playToServer(UseAbilityPayload.TYPE, UseAbilityPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) Abilities.use(sp, p.slot());
                }));
    }
}
