package com.xairis.realmclasses.client;

import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.data.Profession;
import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Окно персонажа (K): класс и уровень, 4 способности с описаниями, навыки профессий. */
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
        if (c == null) return;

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
        for (int i = 0; i < 4; i++) {
            Ability a = Ability.of(c, i);
            boolean open = s.level() >= a.unlockLevel;
            g.renderItem(new ItemStack(a.icon), left, y);
            String key = ClientSetup.ABILITY_KEYS[i].getTranslatedKeyMessage().getString();
            Component name = Component.literal("[" + key + "] ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.translatable(a.nameKey()).withColor(open ? c.color : 0xFF808080));
            if (!open) name = name.copy().append(Component.translatable("realmclasses.gui.from_level", a.unlockLevel).withStyle(ChatFormatting.GRAY));
            g.drawString(font, name, left + 20, y, 0xFFFFFFFF);
            Component cost = Component.literal(a.cost > 0 ? a.cost + " " : "")
                    .append(a.cost > 0 ? Component.translatable(c.resource.key()).withColor(c.resource.color) : Component.empty())
                    .append(Component.literal("  ⟳ " + trim(a.cooldown / 20.0) + "s").withStyle(ChatFormatting.GRAY));
            g.drawString(font, cost, left + w - font.width(cost) - 4, y, 0xFFFFFFFF);
            List<FormattedCharSequence> desc = font.split(Component.translatable(a.descKey()), w - 24);
            for (int l = 0; l < desc.size(); l++) g.drawString(font, desc.get(l), left + 20, y + 10 + l * 9, 0xFFB8B8B8);
            y += 12 + Math.max(1, desc.size()) * 9 + 4;
        }

        // профессии
        y += 4;
        g.drawString(font, Component.translatable("realmclasses.gui.professions").withStyle(ChatFormatting.GOLD), left, y, 0xFFFFFFFF);
        y += 12;
        for (Profession p : Profession.values()) {
            int val = s.skills().length > p.ordinal() ? s.skills()[p.ordinal()] : 0;
            g.drawString(font, Component.translatable(p.key()), left, y, 0xFFFFFFFF);
            int bx = left + 110, bw = w - 110 - 50;
            g.fill(bx, y + 1, bx + bw, y + 8, 0xFF303030);
            g.fill(bx, y + 1, bx + (int) (bw * val / (float) Profession.MAX_SKILL), y + 8, 0xFF3FA34D);
            String txt = val + " / " + Profession.MAX_SKILL;
            g.drawString(font, txt, left + w - font.width(txt) - 4, y, 0xFFDDDDDD);
            y += 12;
        }
        y += 2;
        List<FormattedCharSequence> hint = font.split(Component.translatable("realmclasses.gui.prof_hint"), w);
        for (int l = 0; l < hint.size(); l++) g.drawString(font, hint.get(l), left, y + l * 9, 0xFF909090);
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }
}
