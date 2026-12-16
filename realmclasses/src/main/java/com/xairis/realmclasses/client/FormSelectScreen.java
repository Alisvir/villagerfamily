package com.xairis.realmclasses.client;

import com.xairis.realmclasses.Forms;
import com.xairis.realmclasses.network.UseAbilityPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/**
 * Меню «Звериный облик»: свой облик, большая кошка, лиса, волк, медведь, птица (порядок = Forms.Form).
 * Выбор мышью или цифрами 1–6, Esc — закрыть. Птица — после испытания на 20-м уровне.
 */
public class FormSelectScreen extends Screen {
    private static final String[] IDS = {"", "cat", "fox", "wolf", "bear", "bird"};
    private static final Item[] ICONS = {Items.OAK_SAPLING, Items.COD, Items.SWEET_BERRIES, Items.BONE, Items.SALMON, Items.FEATHER};
    private static final int BOX = 50, GAP = 5;

    private final int slot;

    public FormSelectScreen(int slot) {
        super(Component.translatable("realmclasses.gui.form_title"));
        this.slot = slot;
    }

    private static int levelFor(int i) {
        return i == 0 ? 0 : Forms.Form.values()[i - 1].level;
    }

    private static int playerLevel() {
        return ClientState.data == null ? 1 : ClientState.data.level();
    }

    private static boolean trialDone() {
        return ClientState.data != null && ClientState.data.trial() == com.xairis.realmclasses.data.PlayerData.TRIAL_DONE;
    }

    private static boolean isOpen(int i) {
        return playerLevel() >= levelFor(i) && (i != 5 || trialDone());
    }

    private int boxX(int i) {
        int total = IDS.length * BOX + (IDS.length - 1) * GAP;
        return (width - total) / 2 + i * (BOX + GAP);
    }

    private int boxY() {
        return height / 2 - BOX / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        String current = mc.player == null ? "" : ClientForms.formOf(mc.player.getUUID());
        g.drawCenteredString(font, title, width / 2, boxY() - 22, 0xFF6FBF4A);
        int y = boxY();
        for (int i = 0; i < IDS.length; i++) {
            int x = boxX(i);
            boolean open = isOpen(i);
            boolean hover = mouseX >= x && mouseX < x + BOX && mouseY >= y && mouseY < y + BOX;
            boolean active = IDS[i].equals(current);
            int border = active ? 0xFF6FBF4A : hover && open ? 0xFFFFFFFF : 0xFF404040;
            g.fill(x - 1, y - 1, x + BOX + 1, y + BOX + 1, border);
            g.fill(x, y, x + BOX, y + BOX, hover && open ? 0xE0303A28 : 0xE0181818);
            g.pose().pushMatrix();
            g.pose().translate(x + BOX / 2F - 16, y + 6);
            g.pose().scale(2F, 2F);
            g.renderItem(new ItemStack(ICONS[i]), 0, 0);
            g.pose().popMatrix();
            if (!open) g.fill(x, y, x + BOX, y + BOX, 0xA0000000);
            g.drawString(font, String.valueOf(i + 1), x + 3, y + 3, 0xFFFFFF55);
            Component name = Component.translatable("realmclasses.form." + (i == 0 ? "own" : IDS[i]));
            g.drawCenteredString(font, name, x + BOX / 2, y + BOX - 12, open ? 0xFFFFFFFF : 0xFF808080);
            if (!open) g.drawCenteredString(font, playerLevel() >= levelFor(i) ? Component.translatable("realmclasses.gui.trial_short")
                    : Component.translatable("realmclasses.gui.from_level", levelFor(i))
                    .withStyle(ChatFormatting.GRAY), x + BOX / 2, y + BOX + 4, 0xFF909090);
        }
        g.drawCenteredString(font, Component.translatable("realmclasses.gui.form_hint"), width / 2, y + BOX + 18, 0xFFA0A0A0);
        g.drawCenteredString(font, Component.translatable("realmclasses.gui.skin_open_hint"), width / 2, y + BOX + 30, 0xFF6FBF4A);
    }

    private void choose(int i) {
        if (i < 0 || i >= IDS.length) return;
        if (!isOpen(i)) return;
        ClientSetup.send(new UseAbilityPayload(slot, i)); // 0 — свой облик, 1–5 — звери
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int y = boxY();
        for (int i = 0; i < IDS.length; i++) {
            int x = boxX(i);
            if (mouseX >= x && mouseX < x + BOX && mouseY >= y && mouseY < y + BOX) {
                // ПКМ по лисе или кошке — выбор окраса
                if (button == 1 && ("fox".equals(IDS[i]) || "cat".equals(IDS[i]))) {
                    if (isOpen(i)) Minecraft.getInstance().setScreen(new SkinSelectScreen(IDS[i], this));
                    return true;
                }
                choose(i);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_6) {
            choose(keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
