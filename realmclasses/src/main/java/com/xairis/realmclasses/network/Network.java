package com.xairis.realmclasses.network;

import com.xairis.realmclasses.Abilities;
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
        r.playToClient(FormPayload.TYPE, FormPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.xairis.realmclasses.client.ClientForms.set(p.player(), p.form())));
        r.playToClient(OpenAltarPayload.TYPE, OpenAltarPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.xairis.realmclasses.client.AltarScreen.open(p)));
        // клиент → сервер
        r.playToServer(AltarActionPayload.TYPE, AltarActionPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) com.xairis.realmclasses.Progression.altarAction(sp, p.pos(), p.action());
                }));
        r.playToServer(SkinPayload.TYPE, SkinPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) com.xairis.realmclasses.Forms.setSkin(sp, p.form(), p.skin());
                }));
        r.playToServer(ModePayload.TYPE, ModePayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) Abilities.setMode(sp, p.on());
                }));
        r.playToServer(UseAbilityPayload.TYPE, UseAbilityPayload.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) Abilities.use(sp, p.slot(), p.power());
                }));
    }
}
