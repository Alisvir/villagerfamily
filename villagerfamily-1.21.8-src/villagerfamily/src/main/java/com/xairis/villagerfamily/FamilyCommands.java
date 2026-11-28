package com.xairis.villagerfamily;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.xairis.villagerfamily.data.FamilyData;
import com.xairis.villagerfamily.data.LifeStatus;
import com.xairis.villagerfamily.data.VillagerRecord;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class FamilyCommands {
    private static final int LIST_LIMIT = 200;

    private FamilyCommands() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("villagerfamily")
                .then(Commands.literal("tree")
                        .then(Commands.argument("id", StringArgumentType.word()).executes(FamilyCommands::tree)))
                .then(Commands.literal("entity")
                        .then(Commands.argument("uuid", StringArgumentType.word()).executes(FamilyCommands::entity)))
                .then(Commands.literal("beds").executes(FamilyCommands::beds))
                .then(Commands.literal("settlers")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            boolean ok = Settlers.trySpawn(ctx.getSource().getLevel(),
                                    BlockPos.containing(ctx.getSource().getPosition()), true);
                            if (ok) ctx.getSource().sendSuccess(() -> Component.translatable("villagerfamily.cmd.settlers_ok"), false);
                            else ctx.getSource().sendFailure(Component.translatable("villagerfamily.cmd.settlers_fail"));
                            return ok ? 1 : 0;
                        }))
                .then(Commands.literal("list")
                        .executes(c -> list(c, false))
                        .then(Commands.literal("all").executes(c -> list(c, true)))));
    }

    private static int tree(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var src = ctx.getSource();
        var player = src.getPlayerOrException();
        UUID id;
        try {
            id = UUID.fromString(StringArgumentType.getString(ctx, "id"));
        } catch (IllegalArgumentException ex) {
            src.sendFailure(Component.translatable("villagerfamily.cmd.not_found"));
            return 0;
        }
        VillagerRecord r = FamilyData.get(src.getServer()).byId(id);
        if (r == null) {
            src.sendFailure(Component.translatable("villagerfamily.cmd.not_found"));
            return 0;
        }
        FamilyLogic.sendTree(src.getServer(), player, r);
        return 1;
    }

    /** Служебная: древо жителя по UUID сущности (используется кнопкой в окне торговли). */
    private static int entity(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var src = ctx.getSource();
        var player = src.getPlayerOrException();
        try {
            UUID uuid = UUID.fromString(StringArgumentType.getString(ctx, "uuid"));
            if (src.getLevel().getEntity(uuid) instanceof Villager v && v.distanceToSqr(player) < 32 * 32) {
                FamilyLogic.sendTree(src.getServer(), player, FamilyLogic.ensureRecord(src.getLevel(), v));
                return 1;
            }
        } catch (IllegalArgumentException ignored) {
        }
        src.sendFailure(Component.translatable("villagerfamily.cmd.not_found"));
        return 0;
    }

    /** Диагностика: сколько кроватей и жителей вокруг и сколько кроватей свободно. */
    private static int beds(CommandContext<CommandSourceStack> ctx) {
        var src = ctx.getSource();
        var level = src.getLevel();
        BlockPos pos = BlockPos.containing(src.getPosition());
        var poi = level.getPoiManager();
        long total = poi.getCountInRange(p -> p.is(PoiTypes.HOME), pos, 48, PoiManager.Occupancy.ANY);
        long free = poi.getCountInRange(p -> p.is(PoiTypes.HOME), pos, 48, PoiManager.Occupancy.HAS_SPACE);
        int villagers = level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(48)).size();
        src.sendSuccess(() -> Component.translatable("villagerfamily.cmd.beds", total, free, villagers)
                .withStyle(free > 0 ? ChatFormatting.GREEN : ChatFormatting.RED), false);
        return (int) free;
    }

    private static int list(CommandContext<CommandSourceStack> ctx, boolean all) {
        var src = ctx.getSource();
        List<VillagerRecord> list = new ArrayList<>();
        for (VillagerRecord r : FamilyData.get(src.getServer()).all())
            if (all || r.status == LifeStatus.ALIVE) list.add(r);
        list.sort(Comparator.comparing((VillagerRecord r) -> r.surname).thenComparing(r -> r.firstName));

        src.sendSuccess(() -> Component.translatable("villagerfamily.cmd.list_header", list.size())
                .withStyle(ChatFormatting.GOLD), false);
        int n = 0;
        for (VillagerRecord r : list) {
            if (n++ >= LIST_LIMIT) {
                int rest = list.size() - LIST_LIMIT;
                src.sendSuccess(() -> Component.translatable("villagerfamily.cmd.more", rest), false);
                break;
            }
            MutableComponent line = Component.literal(" • ").append(FamilyLogic.nameComponent(r));
            if (r.status == LifeStatus.DEAD) line.append(Component.literal(" ✝").withStyle(ChatFormatting.GRAY));
            if (r.status == LifeStatus.ZOMBIE) line.append(Component.literal(" ☠").withStyle(ChatFormatting.DARK_GREEN));
            String cmd = "/villagerfamily tree " + r.id;
            line.withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(cmd))
                    .withHoverEvent(new HoverEvent.ShowText(Component.translatable("villagerfamily.cmd.click"))));
            src.sendSuccess(() -> line, false);
        }
        return list.size();
    }
}
