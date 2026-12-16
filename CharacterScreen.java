package com.xairis.realmclasses.client;

import net.minecraft.client.Minecraft;

import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Окно персонажа (K): путь и уровень, способности, специализация, снаряжение. */
public class CharacterScreen extends Screen {
    public CharacterScreen() {
        super(Component.translatable("realmclasses.gui.character"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        SyncPayload s = ClientState.data;
        if (s == null) return;
        ClassType c = ClassType.byId(s.cls());
        if (c == null) { // пути ещё нет
            int w = Math.min(320, width - 30), left = (width - w) / 2;
            g.fill(left - 6, 20, left + w + 6, height / 2 + 60, 0xC0101010);
            g.drawCenteredString(font, Component.translatable("realmclasses.gui.no_path").withStyle(ChatFormatting.GOLD), width / 2, 30, 0xFFFFFFFF);
            List<FormattedCharSequence> lines = font.split(Component.translatable("realmclasses.gui.no_path_hint"), w);
            for (int l = 0; l < lines.size(); l++) g.drawString(font, lines.get(l), left, 48 + l * 10, 0xFFCCCCCC);
            int y = 56 + lines.size() * 10;
            for (ClassType t : ClassType.values()) {
                g.drawString(font, Component.literal("• ").append(Component.translatable(t.nameKey()).withColor(t.color))
                        .append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.translatable("realmclasses.book.recipe." + t.id).withStyle(ChatFormatting.GRAY)), left, y, 0xFFFFFFFF);
                y += 11;
            }
            return;
        }

        int w = Math.min(320, width - 30);
        int left = (width - w) / 2, top = 14;
        g.fill(left - 6, top - 6, left + w + 6, height - 10, 0xC0101010);

        // заголовок
        Component head = Component.translatable(c.nameKey()).withColor(c.color)
                .append(Component.translatable("realmclasses.gui.level", s.level()).withStyle(ChatFormatting.WHITE));
        g.drawString(font, head, left, top, 0xFFFFFFFF);
        String xp = s.level() >= 20 ? "MAX" : s.xp() + " / " + s.xpNeeded();
        g.drawString(font, Component.translatable("realmclasses.gui.xp", xp), left + w - font.width("XP: " + xp) - 4, top, 0xFFB090FF);

        // способности
        int y = top + 16;
        int count = Ability.countFor(c);
        for (int i = 0; i < count; i++) {
            Ability a = Ability.of(c, i);
            boolean altar = i >= s.unlocked();
            boolean open = !altar && s.level() >= a.unlockLevel;
            g.renderItem(new ItemStack(a.icon), left, y);
            String key = (i == 9 ? "0" : String.valueOf(i + 1))
                    + (i < 4 ? "/" + ClientSetup.ABILITY_KEYS[i].getTranslatedKeyMessage().getString() : "");
            Component name = Component.literal("[" + key + "] ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.translatable(a.nameKey()).withColor(open ? c.color : 0xFF808080));
            if (altar) name = name.copy().append(Component.translatable(
                    c == com.xairis.realmclasses.data.ClassType.TRICKSTER ? "realmclasses.gui.at_market" : "realmclasses.gui.at_altar",
                    a.unlockLevel, com.xairis.realmclasses.Progression.altarCost(i),
                    com.xairis.realmclasses.Progression.altarItemCost(c, i),
                    new ItemStack(com.xairis.realmclasses.Progression.altarItem(c)).getHoverName()).withStyle(ChatFormatting.DARK_PURPLE));
            else if (!open) name = name.copy().append(Component.translatable("realmclasses.gui.from_level", a.unlockLevel).withStyle(ChatFormatting.GRAY));
            g.drawString(font, name, left + 20, y, 0xFFFFFFFF);
            Component cost = Component.literal(a.cost > 0 ? (a.spell ? a.cost + "×N " : a.cost + " ") : "")
                    .append(a.cost > 0 ? Component.translatable(c.resource.key()).withColor(c.resource.color) : Component.empty())
                    .append(a.spell ? Component.literal(" +N◆").withColor(0xFF4F86FF) : Component.empty())
                    .append(Component.literal("  ⟳ " + trim(a.cooldown / 20.0) + "s").withStyle(ChatFormatting.GRAY));
            g.drawString(font, cost, left + w - font.width(cost) - 4, y, 0xFFFFFFFF);
            List<FormattedCharSequence> desc = font.split(Component.translatable(a.descKey()), w - 24);
            if (desc.size() > 2) desc = desc.subList(0, 2);
            for (int l = 0; l < desc.size(); l++) g.drawString(font, desc.get(l), left + 20, y + 10 + l * 9, 0xFFB8B8B8);
            y += 12 + Math.max(1, desc.size()) * 9 + 4;
        }

        // сила заклинаний
        int maxPw = com.xairis.realmclasses.data.PlayerData.maxPower(s.level());
        g.drawString(font, Component.translatable("realmclasses.gui.power", new String[]{"", "I", "II", "III", "IV"}[maxPw])
                .withStyle(ChatFormatting.AQUA), left, y, 0xFFFFFFFF);
        y += 12;

        // специализация
        Component spec = s.spec() > 0
                ? Component.translatable("realmclasses.gui.spec", Component.translatable(
                        com.xairis.realmclasses.data.Specs.nameKey(c, s.spec())).withColor(c.color))
                : Component.translatable(s.level() >= com.xairis.realmclasses.data.Specs.LEVEL
                        ? "realmclasses.gui.spec_ready" : "realmclasses.gui.spec_none", com.xairis.realmclasses.data.Specs.LEVEL);
        g.drawString(font, spec, left, y, 0xFFE0C0FF);
        y += 12;

        // испытание друида
        if (c == ClassType.DRUID && s.level() >= com.xairis.realmclasses.data.PlayerData.MAX_LEVEL) {
            String[] animals = {"cat", "parrot", "wolf", "fox"};
            Component line = Component.translatable("realmclasses.gui.trial").withStyle(ChatFormatting.GREEN);
            for (int i = 0; i < 4; i++) {
                boolean done = (s.trial() & (1 << i)) != 0;
                line = line.copy().append(Component.literal(done ? " ✔" : " ✘").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
                        .append(Component.translatable("entity.minecraft." + animals[i]).withStyle(done ? ChatFormatting.WHITE : ChatFormatting.GRAY));
            }
            g.drawString(font, line, left, y, 0xFFFFFFFF);
            y += 12;
        }

        // комплект брони пути
        y += 4;
        int pieces = com.xairis.realmclasses.PathArmorItem.piecesWorn(Minecraft.getInstance().player, c);
        g.drawString(font, Component.translatable("realmclasses.gui.armor_set", pieces)
                .withStyle(ChatFormatting.GOLD), left, y, 0xFFFFFFFF);
        y += 12;
        List<FormattedCharSequence> hint = font.split(Component.translatable("realmclasses.gui.armor_hint"), w);
        for (int l = 0; l < hint.size(); l++) g.drawString(font, hint.get(l), left, y + l * 9, 0xFF909090);
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }
}
