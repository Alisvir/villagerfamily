package com.xairis.realmclasses.client;

import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.data.PlayerData;
import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Интерфейс способностей.
 * Обычный режим: только подсказка «⇄ R» справа от хотбара.
 * Режим способностей (R): панель на 9 ячеек (клавиши 1–9) на месте хотбара, полоса ресурса,
 * справа — подсказка «⇄ R», ресурс и осколки лазурита.
 */
public final class AbilityHud {
    private static final String[] ROMAN = {"", "I", "II", "III", "IV"};

    private AbilityHud() {}

    private static String modeKey() {
        String k = ClientSetup.MODE_KEY.getTranslatedKeyMessage().getString();
        return k.length() > 3 ? k.substring(0, 3) : k;
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        SyncPayload s = ClientState.data;
        if (mc.options.hideGui || mc.player == null || s == null) return;
        ClassType c = ClassType.byId(s.cls());
        if (c == null) return;
        Font font = mc.font;
        if (ClientSetup.abilityMode) {
            renderModeBar(g, mc, s, c, font);
        } else {
            // подсказка рядом с обычным хотбаром
            int x = g.guiWidth() / 2 + 91 + 6, y = g.guiHeight() - 15;
            g.drawString(font, "⇄ " + modeKey(), x, y, c.color);
        }
    }

    /** Режим способностей: 9 ячеек на месте хотбара, клавиши 1–9. */
    private static void renderModeBar(GuiGraphics g, Minecraft mc, SyncPayload s, ClassType c, Font font) {
        int n = ClientSetup.MODE_SLOTS;
        int w = n * 20 + 2;
        int x0 = g.guiWidth() / 2 - w / 2;
        int y0 = g.guiHeight() - 22;

        // рамка и полоса ресурса над панелью
        g.fill(x0, y0, x0 + w, y0 + 22, 0xD0101010);
        g.fill(x0, y0 - 4, x0 + w, y0 - 2, 0xC0000000);
        int rw = s.maxResource() > 0 ? (int) (w * Math.min(1F, s.resource() / s.maxResource())) : 0;
        g.fill(x0, y0 - 4, x0 + rw, y0 - 2, c.resource.color);

        boolean creative = mc.player.isCreative();
        int maxPower = PlayerData.maxPower(s.level());
        boolean caster = false;
        for (int i = 0; i < n; i++) {
            int x = x0 + 1 + i * 20, y = y0 + 1;
            g.fill(x, y, x + 20, y + 20, 0xFF4A3A20);
            g.fill(x + 1, y + 1, x + 19, y + 19, 0xFF181410);
            Ability a = Ability.of(c, i);
            if (a != null) {
                if (a.spell) caster = true;
                g.renderItem(new ItemStack(a.icon), x + 2, y + 2);
                if (i >= s.unlocked()) { // откроется на алтаре
                    g.fill(x + 1, y + 1, x + 19, y + 19, 0xC0000000);
                } else if (s.level() < a.unlockLevel) {
                    g.fill(x + 1, y + 1, x + 19, y + 19, 0xC0000000);
                    String lv = String.valueOf(a.unlockLevel);
                    g.drawString(font, lv, x + 10 - font.width(lv) / 2, y + 6, 0xFFAAAAAA);
                } else {
                    int cd = ClientState.cooldownLeft(i);
                    if (cd > 0) {
                        int h = (int) Math.ceil(18 * Math.min(1F, cd / (float) a.cooldown));
                        g.fill(x + 1, y + 19 - h, x + 19, y + 19, 0xA0000000);
                        String sec = String.valueOf((cd + 19) / 20);
                        g.drawString(font, sec, x + 10 - font.width(sec) / 2, y + 6, 0xFFFFFFFF);
                    } else if (s.resource() < a.cost || (a.spell && ClientState.shards() < 1 && !creative)) {
                        g.fill(x + 1, y + 1, x + 19, y + 19, 0x603050FF); // не хватает ресурса или осколков
                    }
                    // заряд заклинания: сила I–IV и деления над ячейкой
                    if (ClientSetup.chargingSlot == i) {
                        int power = ClientSetup.currentPower();
                        g.fill(x, y - 1, x + 20, y, 0xFFFFD27F);
                        for (int pip = 0; pip < 4; pip++) {
                            int px = x + pip * 5, color = pip < power ? 0xFF4F86FF : pip < maxPower ? 0xFF303A55 : 0xFF202020;
                            g.fill(px, y - 9, px + 4, y - 6, color);
                        }
                        String roman = ROMAN[power];
                        g.drawString(font, roman, x + 10 - font.width(roman) / 2, y + 11, 0xFFFFD27F);
                    }
                }
            }
            g.drawString(font, String.valueOf(i + 1), x + 2, y + 2, 0xFFFFE080);
        }

        // справа: как вернуться к слотам, ресурс, осколки
        int rx = x0 + w + 6;
        g.drawString(font, "⇄ " + modeKey(), rx, y0 + 2, c.color);
        String res = (int) s.resource() + "/" + (int) s.maxResource();
        if (caster) res += "  ◆" + ClientState.shards();
        g.drawString(font, res, rx, y0 + 12, c.resource.color);
    }
}
