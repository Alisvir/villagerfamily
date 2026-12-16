package com.xairis.realmclasses.client;

import com.xairis.realmclasses.ModArmor;
import com.xairis.realmclasses.PathArmorItem;
import com.xairis.realmclasses.Progression;
import com.xairis.realmclasses.data.Ability;
import com.xairis.realmclasses.data.ClassType;
import com.xairis.realmclasses.data.Specs;
import com.xairis.realmclasses.network.AltarActionPayload;
import com.xairis.realmclasses.network.OpenAltarPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Окно алтаря пути (у Клинка тени — Чёрного рынка). Вкладки:
 * «Путь» — следующая способность и специализация; «Рецепты» — броня и оружие; «Улучшение» — ступени надетой брони.
 */
public class AltarScreen extends Screen {
    private static final int ROW = 28, W = 310, BTN = 74, TAB_W = 96;
    private static final String[] ROMAN = {"", "I", "II", "III"};

    private final ClassType cls;
    private final BlockPos pos;
    private int owned;
    private int tab = 0;

    /**
     * Строка окна. sub — своя вторая строка (иначе — цена); done — надпись вместо кнопки.
     */
    private record Row(int action, ItemStack icon, Component name, Component sub, int xp, int tribute,
                       Item extra, int extraCount, Component done, boolean available, String button) {}

    private AltarScreen(ClassType cls, BlockPos pos, int owned) {
        super(Component.translatable("block.realmclasses.altar_" + cls.id));
        this.cls = cls;
        this.pos = pos;
        this.owned = owned;
    }

    /** Открыть или обновить окно (после покупки сервер присылает свежие данные). */
    public static void open(OpenAltarPayload p) {
        ClassType c = ClassType.byId(p.cls());
        if (c == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AltarScreen s && s.pos.equals(p.pos())) s.owned = p.owned();
        else mc.setScreen(new AltarScreen(c, p.pos(), p.owned()));
    }

    private static int level() {
        return ClientState.data == null ? 1 : ClientState.data.level();
    }

    private Component fromLevel(int lvl) {
        return Component.translatable("realmclasses.gui.from_level", lvl).withStyle(ChatFormatting.GRAY);
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        var s = ClientState.data;
        int unlocked = s == null ? 1 : s.unlocked();
        int lvl = level();
        int unit = Progression.altarItemCost(cls, 1);
        Component owned = Component.translatable("realmclasses.gui.owned").withStyle(ChatFormatting.GREEN);

        if (tab == 0) {
            // способность
            if (unlocked < Ability.countFor(cls)) {
                Ability a = Ability.of(cls, unlocked);
                rows.add(new Row(0, new ItemStack(a.icon), Component.translatable(a.nameKey()).withColor(cls.color),
                        lvl < a.unlockLevel ? fromLevel(a.unlockLevel) : null,
                        Progression.altarCost(unlocked), Progression.altarItemCost(cls, unlocked), null, 0,
                        null, lvl >= a.unlockLevel, "realmclasses.gui.learn"));
            } else {
                rows.add(new Row(0, new ItemStack(Ability.of(cls, 0).icon), Component.translatable("realmclasses.altar.all"),
                        Component.empty(), 0, 0, null, 0, Component.empty(), false, ""));
            }
            // специализации
            int spec = s == null ? 0 : s.spec();
            for (int i = 1; i <= 2; i++) {
                Component name = Component.translatable(Specs.nameKey(cls, i)).withColor(cls.color);
                Component desc = Component.translatable(Specs.descKey(cls, i)).withStyle(ChatFormatting.GRAY);
                ItemStack icon = new ItemStack(i == 1 ? Items.NETHER_STAR : Items.HEART_OF_THE_SEA);
                if (lvl < Specs.LEVEL) {
                    rows.add(new Row(-1, icon, name, fromLevel(Specs.LEVEL), 0, 0, null, 0, null, false, "realmclasses.gui.choose"));
                } else if (spec == i) {
                    rows.add(new Row(-1, icon, name, desc, 0, 0, null, 0,
                            Component.translatable("realmclasses.gui.spec_current").withStyle(ChatFormatting.GREEN), false, ""));
                } else if (spec == 0) {
                    rows.add(new Row(9 + i, icon, name, desc, 0, 0, null, 0, null, true, "realmclasses.gui.choose"));
                } else {
                    rows.add(new Row(9 + i, icon, name, null, Specs.SWITCH_XP, 0, null, 0, null, true, "realmclasses.gui.switch"));
                }
            }
        } else if (tab == 1) {
            for (ModArmor.Piece piece : ModArmor.Piece.values()) {
                Item item = ModArmor.ARMOR.get(cls).get(piece).get();
                boolean has = (this.owned & (1 << (piece.ordinal() + 1))) != 0;
                rows.add(new Row(piece.ordinal() + 1, new ItemStack(item), new ItemStack(item).getHoverName(),
                        lvl < piece.minLevel ? fromLevel(piece.minLevel) : null, piece.xpCost, unit * piece.tributeFactor(),
                        null, 0, has ? owned : null, lvl >= piece.minLevel, "realmclasses.gui.buy"));
            }
            var weapons = ModArmor.weapons(cls);
            for (int i = 0; i < weapons.size(); i++) {
                Item item = weapons.get(i).get();
                boolean has = (this.owned & (1 << (5 + i))) != 0;
                rows.add(new Row(5 + i, new ItemStack(item), new ItemStack(item).getHoverName(),
                        lvl < ModArmor.WEAPON_MIN_LEVEL ? fromLevel(ModArmor.WEAPON_MIN_LEVEL) : null,
                        ModArmor.WEAPON_XP_COST, unit * ModArmor.WEAPON_TRIBUTE_FACTOR, null, 0,
                        has ? owned : null, lvl >= ModArmor.WEAPON_MIN_LEVEL, "realmclasses.gui.buy"));
            }
        } else {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                for (int i = 0; i < PathArmorItem.SLOTS.length; i++) {
                    EquipmentSlot slot = PathArmorItem.SLOTS[i];
                    ItemStack st = player.getItemBySlot(slot);
                    if (!(st.getItem() instanceof PathArmorItem a) || a.cls != cls) continue;
                    int tier = PathArmorItem.tier(st);
                    MutableComponent name = st.getHoverName().copy().append(Component.literal(" " + ROMAN[tier]).withStyle(ChatFormatting.GOLD));
                    if (tier >= PathArmorItem.MAX_TIER) {
                        rows.add(new Row(-1, st.copy(), name, Component.translatable("realmclasses.gui.tier_max").withStyle(ChatFormatting.GRAY),
                                0, 0, null, 0, Component.literal("✔").withStyle(ChatFormatting.GREEN), false, ""));
                        continue;
                    }
                    int next = tier + 1;
                    name = name.append(Component.literal(" → " + ROMAN[next]).withStyle(ChatFormatting.YELLOW));
                    boolean ok = lvl >= ModArmor.UPGRADE_LEVEL[next];
                    rows.add(new Row(20 + i, st.copy(), name, ok ? null : fromLevel(ModArmor.UPGRADE_LEVEL[next]),
                            ModArmor.UPGRADE_XP[next], unit * ModArmor.UPGRADE_TRIBUTE[next],
                            ModArmor.upgradeExtra(next), ModArmor.UPGRADE_EXTRA_COUNT[next], null, ok, "realmclasses.gui.upgrade"));
                }
            }
        }
        return rows;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(52, (height - 6 * ROW) / 2);
    }

    private int tabX(int i) {
        return width / 2 - (3 * TAB_W + 8) / 2 + i * (TAB_W + 4);
    }

    private int tabY() {
        return top() - 26;
    }

    private static int count(Player p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.is(item)) n += st.getCount();
        }
        return n;
    }

    private static int color(boolean ok) {
        return ok ? 0xFF80FF20 : 0xFFFF5555;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        List<Row> rows = rows();
        int left = left(), top = top();
        int bottom = top + Math.max(rows.size(), 3) * ROW + 18;
        g.fill(left - 8, tabY() - 22, left + W + 8, bottom, 0xE0101014);
        g.fill(left - 8, tabY() - 22, left + W + 8, tabY() - 21, cls.color);
        g.drawCenteredString(font, title, width / 2, tabY() - 15, cls.color);

        // вкладки
        String[] tabs = {"realmclasses.gui.tab_path", "realmclasses.gui.tab_recipes", "realmclasses.gui.tab_upgrade"};
        for (int i = 0; i < 3; i++) {
            int x = tabX(i), y = tabY();
            boolean hover = mouseX >= x && mouseX < x + TAB_W && mouseY >= y && mouseY < y + 16;
            g.fill(x, y, x + TAB_W, y + 16, tab == i ? 0xFF3A3020 : hover ? 0xFF2A2A2A : 0xFF1E1E1E);
            if (tab == i) g.fill(x, y + 15, x + TAB_W, y + 16, cls.color);
            g.drawCenteredString(font, Component.translatable(tabs[i]), x + TAB_W / 2, y + 4, tab == i ? 0xFFFFFFFF : 0xFFA0A0A0);
        }

        Item tributeItem = Progression.altarItem(cls);
        int have = count(player, tributeItem);
        boolean creative = player.isCreative();

        if (rows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("realmclasses.gui.upgrade_hint"), width / 2, top + 10, 0xFFA0A0A0);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = top + i * ROW;
            g.renderItem(r.icon(), left, y + 4);
            g.drawString(font, r.name(), left + 20, y + 2, 0xFFFFFFFF);
            Component sub = r.sub();
            if (sub == null && r.done() == null) { // цена
                MutableComponent cost = Component.translatable("realmclasses.gui.cost_xp", r.xp())
                        .withColor(color(creative || player.experienceLevel >= r.xp()));
                if (r.tribute() > 0) {
                    boolean ok = creative || have >= r.tribute();
                    cost.append(Component.literal(" + " + r.tribute() + " × ").withColor(color(ok)))
                            .append(new ItemStack(tributeItem).getHoverName().copy().withColor(color(ok)));
                }
                if (r.extra() != null) {
                    boolean ok = creative || count(player, r.extra()) >= r.extraCount();
                    cost.append(Component.literal(" + " + r.extraCount() + " × ").withColor(color(ok)))
                            .append(new ItemStack(r.extra()).getHoverName().copy().withColor(color(ok)));
                }
                sub = cost;
            }
            if (sub != null) {
                var lines = font.split(sub, W - BTN - 26);
                if (!lines.isEmpty()) g.drawString(font, lines.get(0), left + 20, y + 13, 0xFFFFFFFF);
            }
            int bx = left + W - BTN, by = y + 4;
            if (r.done() != null) {
                g.drawCenteredString(font, r.done(), bx + BTN / 2, by + 5, 0xFF80FF20);
            } else if (!r.button().isEmpty()) {
                boolean can = r.available();
                boolean hover = can && mouseX >= bx && mouseX < bx + BTN && mouseY >= by && mouseY < by + 18;
                g.fill(bx, by, bx + BTN, by + 18, !can ? 0xFF303030 : hover ? 0xFF5A4A20 : 0xFF3A3020);
                g.fill(bx, by, bx + BTN, by + 1, can ? cls.color : 0xFF505050);
                g.drawCenteredString(font, Component.translatable(r.button()), bx + BTN / 2, by + 5, can ? 0xFFFFFFFF : 0xFF808080);
            }
        }
        g.drawCenteredString(font, Component.translatable(tab == 2 ? "realmclasses.gui.upgrade_hint2" : "realmclasses.gui.altar_hint"),
                width / 2, bottom - 12, 0xFF909090);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < 3; i++) {
            int x = tabX(i), y = tabY();
            if (mouseX >= x && mouseX < x + TAB_W && mouseY >= y && mouseY < y + 16) {
                tab = i;
                click();
                return true;
            }
        }
        List<Row> rows = rows();
        int left = left(), top = top();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.done() != null || !r.available() || r.action() < 0) continue;
            int bx = left + W - BTN, by = top + i * ROW + 4;
            if (mouseX >= bx && mouseX < bx + BTN && mouseY >= by && mouseY < by + 18) {
                ClientSetup.send(new AltarActionPayload(pos, r.action()));
                click();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
