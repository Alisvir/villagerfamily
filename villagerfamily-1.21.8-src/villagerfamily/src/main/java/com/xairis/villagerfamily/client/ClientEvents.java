package com.xairis.villagerfamily.client;

import com.xairis.villagerfamily.Config;
import com.xairis.villagerfamily.VillagerFamily;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.UUID;

@EventBusSubscriber(modid = VillagerFamily.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final ItemStack ICON = new ItemStack(Items.OAK_SAPLING);
    /** Житель, с которым игрок последним заговорил (окно торговли его не знает). */
    private static UUID lastVillager;

    private ClientEvents() {}

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() && e.getTarget() instanceof AbstractVillager av) {
            lastVillager = av instanceof Villager ? av.getUUID() : null; // у бродячего торговца древа нет
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof MerchantScreen screen) || lastVillager == null || !Config.TRADE_BUTTON.get()) return;

        // справа от окна торговли; если не влезает — над его правым краем
        int x = screen.getGuiLeft() + screen.getXSize() + 2;
        int y = screen.getGuiTop();
        if (x + 20 > screen.width) {
            x = screen.getGuiLeft() + screen.getXSize() - 20;
            y = screen.getGuiTop() - 22;
        }

        UUID target = lastVillager;
        Button button = new Button(x, y, 20, 20, Component.empty(), b -> openFromTrade(target), s -> s.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                g.renderItem(ICON, getX() + 2, getY() + 2);
            }
        };
        button.setTooltip(Tooltip.create(Component.translatable("villagerfamily.gui.open_tree")));
        e.addListener(button);
    }

    private static void openFromTrade(UUID villager) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.connection.sendCommand("villagerfamily entity " + villager);
        mc.player.closeContainer(); // корректно закрываем торговлю, древо откроется ответом сервера
    }
}
