package com.xairis.realmclasses;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.xairis.realmclasses.data.PlayerData;
import com.xairis.realmclasses.data.Profession;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class RealmCommands {
    private RealmCommands() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("realmclasses")
                // сменить класс (уровень класса сбрасывается, профессии остаются)
                .then(Commands.literal("reset").executes(ctx -> {
                    Progression.resetClass(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                // для тестов (оператор)
                .then(Commands.literal("level").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, PlayerData.MAX_LEVEL)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            PlayerData d = Progression.data(p);
                            d.level = IntegerArgumentType.getInteger(ctx, "level");
                            d.xp = 0;
                            Progression.dirty(p);
                            Progression.applyStats(p, d);
                            Progression.sync(p);
                            return 1;
                        })))
                .then(Commands.literal("skill").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("profession", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    for (Profession pr : Profession.values()) b.suggest(pr.name().toLowerCase());
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, Profession.MAX_SKILL)).executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    Profession pr = Profession.byName(StringArgumentType.getString(ctx, "profession"));
                                    if (pr == null) {
                                        ctx.getSource().sendFailure(Component.literal("mining / blacksmithing / leatherworking"));
                                        return 0;
                                    }
                                    Progression.data(p).skills[pr.ordinal()] = IntegerArgumentType.getInteger(ctx, "value");
                                    Progression.dirty(p);
                                    Progression.sync(p);
                                    return 1;
                                })))));
    }
}
