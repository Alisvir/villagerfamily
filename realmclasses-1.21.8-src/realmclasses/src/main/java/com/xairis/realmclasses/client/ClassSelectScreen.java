package com.xairis.realmclasses.client;

import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.network.ChooseClassPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Выбор класса: 4 кнопки, у каждой — описание и список способностей в подсказке. */
public class ClassSelectScreen extends Screen {
    public ClassSelectScreen() {
        super(Component.translatable("realmclasses.gui.choose_class"));
    }

    @Override
    protected void init() {
        int w = Math.min(140, (width - 40) / 2);
        int cx = width / 2;
        int y = height / 2 - 40;
        ClassType[] all = ClassType.values();
        for (int i = 0; i < all.length; i++) {
            ClassType c = all[i];
            int col = i % 2, row = i / 2;
            int x = cx - w - 4 + col * (w + 8);
            MutableComponent tip = Component.translatable(c.descKey()).copy();
            tip.append("\n\n").append(Component.translatable("realmclasses.gui.resource",
                    Component.translatable(c.resource.key()).withColor(c.resource.color)));
            for (int s = 0; s < 4; s++) {
                Ability a = Ability.of(c, s);
                tip.append("\n• ").append(Component.translatable(a.nameKey()).withColor(c.color))
                        .append(Component.translatable("realmclasses.gui.from_level", a.unlockLevel));
            }
            addRenderableWidget(Button.builder(Component.translatable(c.nameKey()).withColor(c.color), b -> {
                        ClientSetup.send(new ChooseClassPayload(c.id));
                        onClose();
                    })
                    .bounds(x, y + row * 30, w, 24)
                    .tooltip(Tooltip.create(tip))
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, height / 2 - 75, 0xFFFFD27F);
        List<FormattedCharSequence> hint = font.split(Component.translatable("realmclasses.gui.choose_hint"), Math.min(300, width - 40));
        for (int i = 0; i < hint.size(); i++)
            g.drawCenteredString(font, hint.get(i), width / 2, height / 2 - 60 + i * 10, 0xFFB0B0B0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
