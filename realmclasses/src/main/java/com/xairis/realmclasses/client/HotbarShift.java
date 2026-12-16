package com.xairis.realmclasses.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

import java.util.Set;

/**
 * В режиме способностей поднимаем хотбар и всё, что над ним (здоровье, еда, опыт…),
 * а сам хотбар затемняем — внизу освобождается место под панель способностей 1–9.
 */
public final class HotbarShift {
    public static final int SHIFT = 26;

    /** Ванильные слои нижней части экрана (по имени, чтобы не зависеть от констант). */
    private static final Set<String> SHIFTED = Set.of(
            "hotbar", "player_health", "armor_level", "food_level", "air_level", "vehicle_health",
            "experience_bar", "experience_level", "jump_meter", "contextual_info_bar",
            "contextual_info_bar_background", "selected_item_name", "tool_highlight", "locator_bar");

    private static boolean shifted;

    private HotbarShift() {}

    private static boolean applies(ResourceLocation name) {
        return ClientSetup.abilityMode && name.getNamespace().equals("minecraft") && SHIFTED.contains(name.getPath());
    }

    public static void onLayerPre(RenderGuiLayerEvent.Pre e) {
        shifted = false;
        if (!applies(e.getName())) return;
        e.getGuiGraphics().pose().pushMatrix();
        e.getGuiGraphics().pose().translate(0, -SHIFT);
        shifted = true;
    }

    public static void onLayerPost(RenderGuiLayerEvent.Post e) {
        if (!shifted) return;
        shifted = false;
        GuiGraphics g = e.getGuiGraphics();
        if (e.getName().getPath().equals("hotbar")) { // хотбар полупрозрачный
            int cx = g.guiWidth() / 2, h = g.guiHeight();
            g.fill(cx - 92, h - 23, cx + 92, h, 0x99101018);
        }
        g.pose().popMatrix();
    }
}
