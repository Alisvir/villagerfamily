package com.xairis.villagerfamily.client;

import com.xairis.villagerfamily.network.ChroniclePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Летопись деревни: прокручиваемый список событий, клик по записи открывает древо героя. */
public class ChronicleScreen extends Screen {
    private static final int LINE_H = 10, ENTRY_GAP = 4;

    private record Line(FormattedCharSequence text, int entry, UUID subject, int y) {}

    private final List<ChroniclePayload.Entry> entries;
    private final List<Line> lines = new ArrayList<>();
    private int left, top, right, bottom, contentHeight;
    private double scroll;

    public ChronicleScreen(ChroniclePayload payload) {
        super(Component.translatable("villagerfamily.chronicle.title"));
        this.entries = payload.entries();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int w = Math.min(380, width - 40);
        left = (width - w) / 2;
        right = left + w;
        top = 26;
        bottom = height - 34;

        lines.clear();
        int y = 0;
        for (int i = 0; i < entries.size(); i++) {
            ChroniclePayload.Entry e = entries.get(i);
            MutableComponent text = Component.empty()
                    .append(Component.translatable("villagerfamily.chronicle.day", e.day()).withStyle(ChatFormatting.GOLD))
                    .append(" ")
                    .append(Component.translatable(e.key(), e.args().toArray()));
            for (FormattedCharSequence seq : font.split(text, w - 12)) {
                lines.add(new Line(seq, i, e.subject(), y));
                y += LINE_H;
            }
            y += ENTRY_GAP;
        }
        contentHeight = y;
        scroll = Mth.clamp(scroll, 0, maxScroll());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - 50, height - 26, 100, 20).build());
    }

    private double maxScroll() {
        return Math.max(0, contentHeight - (bottom - top - 8));
    }

    private int hoveredEntry(double mx, double my) {
        if (mx < left || mx > right || my < top || my > bottom) return -1;
        for (Line l : lines) {
            double ly = top + 4 + l.y() - scroll;
            if (my >= ly && my < ly + LINE_H) return l.entry();
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(left, top, right, bottom, 0xC0101010);
        g.fill(left, top, right, top + 1, 0xFF8B6B3D);
        g.fill(left, bottom - 1, right, bottom, 0xFF8B6B3D);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFD27F);

        if (entries.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("villagerfamily.chronicle.empty"),
                    width / 2, (top + bottom) / 2 - 4, 0xFF909090);
            return;
        }

        int hovered = hoveredEntry(mouseX, mouseY);
        g.enableScissor(left, top + 1, right, bottom - 1);
        for (Line l : lines) {
            int y = (int) (top + 4 + l.y() - scroll);
            if (y + LINE_H < top || y > bottom) continue;
            if (l.entry() == hovered && l.subject() != null) g.fill(left + 2, y - 1, right - 2, y + LINE_H - 1, 0x30FFFFFF);
            g.drawString(font, l.text(), left + 6, y, 0xFFE0E0E0);
        }
        g.disableScissor();

        if (maxScroll() > 0) { // полоса прокрутки
            int track = bottom - top - 4;
            int bar = Math.max(16, (int) (track * (track / (double) (contentHeight + track))));
            int by = top + 2 + (int) ((track - bar) * (scroll / maxScroll()));
            g.fill(right - 4, by, right - 2, by + bar, 0xFF8B6B3D);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - scrollY * 20, 0, maxScroll());
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = hoveredEntry(mouseX, mouseY);
        if (button == 0 && i >= 0 && entries.get(i).subject() != null) {
            ClientPayloadHandler.openTree(entries.get(i).subject());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
