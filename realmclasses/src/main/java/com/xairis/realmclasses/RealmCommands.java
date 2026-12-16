package com.xairis.realmclasses;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.xairis.realmclasses.data.PlayerData;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class RealmCommands {
    private RealmCommands() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("realmclasses")
                // снять путь (для тестов; обычно путь меняют Книгой Пути)
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer rp = ctx.getSource().getPlayerOrException();
                    Forms.clear(rp);
                    Progression.resetClass(rp);
                    return 1;
                }))
                // выдать путеводитель заново
                .then(Commands.literal("guide").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ItemStack book = Guide.create();
                    if (!p.getInventory().add(book)) p.drop(book, false);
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
                        }))));
    }
}
