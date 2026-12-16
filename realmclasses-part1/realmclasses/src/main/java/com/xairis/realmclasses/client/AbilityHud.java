package com.xairis.realmclasses.client;

import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Панель способностей справа от хотбара: 4 ячейки, перезарядка, полоса ресурса и опыта класса. */
public final class AbilityHud {
    private AbilityHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        SyncPayload s = ClientState.data;
        if (mc.options.hideGui || mc.player == null || s == null) return;
        ClassType c = ClassType.byId(s.cls());
        if (c == null) return;
        Font font = mc.font;
        if (ClientSetup.abilityMode) {
            renderModeBar(g, mc, s, c, font);
            return;
        }

        int x0 = g.guiWidth() / 2 + 91 + 8;
        int y0 = g.guiHeight() - 22;
        int width = 4 * 22 - 2;

        // подпись: класс, уровень, ресурс
        Component title = Component.translatable(c.nameKey()).withColor(c.color)
                .append(Component.literal(" " + s.level() + "  ").withStyle(net.minecraft.ChatFormatting.WHITE))
                .append(Component.literal((int) s.resource() + "/" + (int) s.maxResource()).withColor(c.resource.color));
        g.drawString(font, title, x0, y0 - 19, 0xFFFFFFFF);
        // осколки лазурита — для путей с заклинаниями
        boolean caster = false;
        for (int i = 0; i < 4; i++) if (Ability.of(c, i) != null && Ability.of(c, i).spell) caster = true;
        if (caster) {
            String sh = "◆" + ClientState.shards();
            g.drawString(font, sh, x0 + width - font.width(sh), y0 - 19, 0xFF4F86FF);
        }

        // полоса ресурса
        g.fill(x0, y0 - 9, x0 + width, y0 - 4, 0xC0000000);
        int rw = s.maxResource() > 0 ? (int) (width * Math.min(1F, s.resource() / s.maxResource())) : 0;
        g.fill(x0, y0 - 9, x0 + rw, y0 - 4, c.resource.color);
        // полоса опыта класса
        g.fill(x0, y0 - 3, x0 + width, y0 - 2, 0xC0000000);
        int xw = s.xpNeeded() > 0 ? (int) (width * Math.min(1F, s.xp() / (float) s.xpNeeded())) : width;
        g.fill(x0, y0 - 3, x0 + xw, y0 - 2, 0xFF8040FF);

        for (int i = 0; i < 4; i++) {
            Ability a = Ability.of(c, i);
            if (a == null) continue;
            int x = x0 + i * 22, y = y0;
            g.fill(x - 1, y - 1, x + 21, y + 21, 0xFF3A3A3A);
            g.fill(x, y, x + 20, y + 20, 0xC0101010);
            g.renderItem(new ItemStack(a.icon), x + 2, y + 2);

            if (i >= s.unlocked()) { // откроется на алтаре
                g.fill(x, y, x + 20, y + 20, 0xD0000000);
                g.renderItem(new ItemStack(com.xairis.realmclasses.ModItems.ALTARS.get(c).get()), x + 2, y + 2);
                g.fill(x, y, x + 20, y + 20, 0x90000000);
                continue;
            }
            if (s.level() < a.unlockLevel) {
                g.fill(x, y, x + 20, y + 20, 0xC0000000);
                String lv = String.valueOf(a.unlockLevel);
                g.drawString(font, lv, x + 10 - font.width(lv) / 2, y + 6, 0xFFAAAAAA);
                continue;
            }
            int cd = ClientState.cooldownLeft(i);
            if (cd > 0) {
                int h = (int) Math.ceil(20 * Math.min(1F, cd / (float) a.cooldown));
                g.fill(x, y + 20 - h, x + 20, y + 20, 0xA0000000);
                String sec = String.valueOf((cd + 19) / 20);
                g.drawString(font, sec, x + 10 - font.width(sec) / 2, y + 6, 0xFFFFFFFF);
            } else if (s.resource() < a.cost || (a.spell && ClientState.shards() < 1 && !mc.player.isCreative())) {
                g.fill(x, y, x + 20, y + 20, 0x603050FF); // не хватает ресурса или осколков
            }
            // заряд заклинания: сила I–IV и деления над ячейкой
            if (ClientSetup.chargingSlot == i) {
                int power = ClientSetup.currentPower();
                int max = com.xairis.realmclasses.data.PlayerData.maxPower(s.level());
                g.fill(x - 1, y - 1, x + 21, y, 0xFFFFD27F);
                for (int pip = 0; pip < 4; pip++) {
                    int px = x + pip * 5, color = pip < power ? 0xFF4F86FF : pip < max ? 0xFF303A55 : 0xFF202020;
                    g.fill(px, y - 31, px + 4, y - 28, color);
                }
                String roman = new String[]{"", "I", "II", "III", "IV"}[power];
                g.drawString(font, roman, x + 10 - font.width(roman) / 2, y + 11, 0xFFFFD27F);
            }
            // клавиша в углу
            String key = ClientSetup.ABILITY_KEYS[i].getTranslatedKeyMessage().getString();
            if (key.length() > 2) key = key.substring(0, 2);
            g.drawString(font, key, x + 1, y + 1, 0xFFFFE080);
        }
    }

    /** Режим способностей: панель на 10 ячеек внизу экрана вместо хотбара, клавиши 1–0. */
    private static void renderModeBar(GuiGraphics g, Minecraft mc, SyncPayload s, ClassType c, Font font) {
        int n = ClientSetup.MODE_SLOTS;
        int w = n * 22 - 2;
        int x0 = g.guiWidth() / 2 - w / 2;
        int y0 = g.guiHeight() - 22;

        // ресурс и осколки — тонкая полоса над панелью
        g.fill(x0, y0 - 4, x0 + w, y0 - 2, 0xC0000000);
        int rw = s.maxResource() > 0 ? (int) (w * Math.min(1F, s.resource() / s.maxResource())) : 0;
        g.fill(x0, y0 - 4, x0 + rw, y0 - 2, c.resource.color);

        for (int i = 0; i < n; i++) {
            int x = x0 + i * 22, y = y0;
            g.fill(x - 1, y - 1, x + 21, y + 21, 0xFF4A3A20);
            g.fill(x, y, x + 20, y + 20, 0xD0101010);
            Ability a = Ability.of(c, i);
            if (a != null) {
                g.renderItem(new ItemStack(a.icon), x + 2, y + 2);
                if (i >= s.unlocked()) {
                    g.fill(x, y, x + 20, y + 20, 0xC0000000);
                } else {
                    int cd = ClientState.cooldownLeft(i);
                    if (cd > 0) {
                        int h = (int) Math.ceil(20 * Math.min(1F, cd / (float) a.cooldown));
                        g.fill(x, y + 20 - h, x + 20, y + 20, 0xA0000000);
                        String sec = String.valueOf((cd + 19) / 20);
                        g.drawString(font, sec, x + 10 - font.width(sec) / 2, y + 6, 0xFFFFFFFF);
                    }
                    if (ClientSetup.chargingSlot == i) {
                        int power = ClientSetup.currentPower();
                        g.fill(x - 1, y - 1, x + 21, y, 0xFFFFD27F);
                        String roman = new String[]{"", "I", "II", "III", "IV"}[power];
                        g.drawString(font, roman, x + 10 - font.width(roman) / 2, y - 10, 0xFFFFD27F);
                    }
                }
            }
            String key = i == 9 ? "0" : String.valueOf(i + 1);
            g.drawString(font, key, x + 1, y + 1, 0xFFFFE080);
        }
    }
}
