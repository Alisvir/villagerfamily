package com.xairis.realmclasses.client;

import com.xairis.realmclasses.data.Skins;
import com.xairis.realmclasses.network.SkinPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Выбор окраса облика лисы или кошки: слева — зверь, справа — список окрасов.
 * Выбор сразу уходит на сервер; Esc — назад в меню обликов.
 */
public class SkinSelectScreen extends Screen {
    private static final int BTN_W = 96, BTN_H = 16, COLS = 3, PREVIEW = 90;

    private final String form;
    private final Screen parent;
    private final List<String> skins;
    private String current;
    private String hovered;
    private final Map<String, LivingEntity> previews = new HashMap<>();

    public SkinSelectScreen(String form, Screen parent) {
        super(Component.translatable("realmclasses.gui.skin_title." + form));
        this.form = form;
        this.parent = parent;
        this.skins = Skins.available(form);
        var s = ClientState.data;
        this.current = s == null ? "" : "fox".equals(form) ? s.foxSkin() : s.catSkin();
        if (!skins.contains(current)) current = skins.get(0);
    }

    private int gridLeft() {
        return (width - (PREVIEW + 12 + COLS * (BTN_W + 4))) / 2 + PREVIEW + 12;
    }

    private int gridTop() {
        int rows = (skins.size() + COLS - 1) / COLS;
        return Math.max(30, (height - rows * (BTN_H + 3)) / 2);
    }

    private LivingEntity preview(String skin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        return previews.computeIfAbsent(skin, k -> ClientForms.createDoll(mc.level, form + ":" + k));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int gl = gridLeft(), gt = gridTop();
        g.drawCenteredString(font, title, width / 2, gt - 20, 0xFF6FBF4A);
        hovered = null;
        for (int i = 0; i < skins.size(); i++) {
            String skin = skins.get(i);
            int x = gl + (i % COLS) * (BTN_W + 4), y = gt + (i / COLS) * (BTN_H + 3);
            boolean hover = mouseX >= x && mouseX < x + BTN_W && mouseY >= y && mouseY < y + BTN_H;
            if (hover) hovered = skin;
            boolean sel = skin.equals(current);
            g.fill(x, y, x + BTN_W, y + BTN_H, sel ? 0xFF3A5A2A : hover ? 0xFF3A3A3A : 0xFF222222);
            if (sel) g.fill(x, y + BTN_H - 1, x + BTN_W, y + BTN_H, 0xFF6FBF4A);
            g.drawCenteredString(font, Component.translatable("realmclasses.skin." + form + "." + skin),
                    x + BTN_W / 2, y + 4, sel ? 0xFFFFFFFF : 0xFFC0C0C0);
        }
        // превью: зверь под курсором, иначе выбранный
        int px = gl - 12 - PREVIEW, py = gt;
        g.fill(px, py, px + PREVIEW, py + PREVIEW + 20, 0xC0101010);
        LivingEntity doll = preview(hovered != null ? hovered : current);
        if (doll != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, px, py, px + PREVIEW, py + PREVIEW + 20,
                    "cat".equals(form) ? 30 : 34, 0.0625F, mouseX, mouseY, doll);
        }
        g.drawCenteredString(font, Component.translatable("realmclasses.gui.skin_hint"), width / 2,
                gt + ((skins.size() + COLS - 1) / COLS) * (BTN_H + 3) + 10, 0xFF909090);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int gl = gridLeft(), gt = gridTop();
        for (int i = 0; i < skins.size(); i++) {
            int x = gl + (i % COLS) * (BTN_W + 4), y = gt + (i / COLS) * (BTN_H + 3);
            if (mouseX >= x && mouseX < x + BTN_W && mouseY >= y && mouseY < y + BTN_H) {
                current = skins.get(i);
                ClientSetup.send(new SkinPayload(form, current));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
