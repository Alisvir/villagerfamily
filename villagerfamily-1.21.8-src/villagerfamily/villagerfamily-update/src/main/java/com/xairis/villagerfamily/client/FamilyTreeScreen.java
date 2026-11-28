package com.xairis.villagerfamily.client;

import com.xairis.villagerfamily.data.LifeStatus;
import com.xairis.villagerfamily.network.FamilyTreePayload;
import com.xairis.villagerfamily.network.TreeNode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

public class FamilyTreeScreen extends Screen {
    private static final int BH = 20, GAP = 6;
    private static final int LINE = 0xFFA0A0A0, SPOUSE_LINE = 0xFFFF77AA, SELF_FRAME = 0xFFFFC000;
    private static final int HALF_FATHER_LINE = 0xFF5FA8D3, HALF_MOTHER_LINE = 0xFFD37FB4, EX_LINE = 0xFF707070;
    /** Дополнительная строка подсказки для узла: «сводная сестра по матери», «расстались». */
    private final java.util.Map<java.util.UUID, Component> extraInfo = new java.util.HashMap<>();

    private final FamilyTreePayload data;
    private final List<int[]> rects = new ArrayList<>(); // x1, y1, x2, y2, color
    private int bw = 96;
    private int childrenY;
    private Component info1 = Component.empty(), info2 = Component.empty();

    public FamilyTreeScreen(FamilyTreePayload data) {
        super(Component.translatable("villagerfamily.gui.title", data.self().name()));
        this.data = data;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        rects.clear();
        extraInfo.clear();
        bw = Math.max(60, Math.min(100, (width - 40) / 4 - GAP));
        int cx = width / 2;
        int yG = 24, yP = yG + BH + 14, yS = yP + BH + 18;
        childrenY = yS + BH + 18;

        // --- бабушки/дедушки ---
        int gStart = cx - (4 * bw + 3 * GAP) / 2;
        int[] gX = new int[4];
        for (int i = 0; i < 4; i++) gX[i] = gStart + i * (bw + GAP);
        int fatherX = (gX[0] + gX[1] + bw) / 2 - bw / 2;
        int motherX = (gX[2] + gX[3] + bw) / 2 - bw / 2;
        TreeNode[] g = data.grand();
        if (data.father() != null) {
            node(g[0], gX[0], yG);
            node(g[1], gX[1], yG);
            if (g[0] != null || g[1] != null)
                connect(new int[]{mid(gX[0]), mid(gX[1])}, yG + BH, new int[]{mid(fatherX)}, yP);
        }
        if (data.mother() != null) {
            node(g[2], gX[2], yG);
            node(g[3], gX[3], yG);
            if (g[2] != null || g[3] != null)
                connect(new int[]{mid(gX[2]), mid(gX[3])}, yG + BH, new int[]{mid(motherX)}, yP);
        }

        // --- родители ---
        node(data.father(), fatherX, yP);
        node(data.mother(), motherX, yP);
        if (data.father() != null && data.mother() != null)
            rects.add(new int[]{fatherX + bw, yP + BH / 2, motherX, yP + BH / 2 + 1,
                    data.parentsSeparated() ? EX_LINE : SPOUSE_LINE});

        // --- я, братья/сёстры, супруги ---
        int selfX = cx - bw / 2;
        node(data.self(), selfX, yS);
        rects.add(new int[]{selfX - 2, yS - 2, selfX + bw + 2, yS + BH + 2, SELF_FRAME});

        List<Integer> rowCenters = new ArrayList<>();
        rowCenters.add(cx);
        int sideSlots = Math.max(0, (cx - bw / 2 - 12 - 8) / (bw + GAP));

        List<TreeNode> sib = data.siblings();
        List<Integer> halfFather = new ArrayList<>(), halfMother = new ArrayList<>();
        int sibShown = overflowCount(sib.size(), sideSlots);
        for (int i = 0; i < sibShown; i++) {
            int x = selfX - 12 - (i + 1) * bw - i * GAP;
            TreeNode n = sib.get(i);
            int kind = data.siblingKinds().get(i);
            if (kind != 0) {
                String who = (kind == 1 ? "father." : "mother.") + (n.male() ? "m" : "f");
                extraInfo.put(n.id(), Component.translatable("villagerfamily.gui.half." + who)
                        .withStyle(kind == 1 ? ChatFormatting.BLUE : ChatFormatting.LIGHT_PURPLE));
            }
            node(n, x, yS);
            if (kind == 0) rowCenters.add(mid(x));
            else if (kind == 1) halfFather.add(mid(x));
            else halfMother.add(mid(x));
        }
        if (sibShown < sib.size()) {
            int x = selfX - 12 - (sibShown + 1) * bw - sibShown * GAP;
            more(sib.subList(sibShown, sib.size()), x, yS);
        }

        List<TreeNode> sp = data.spouses();
        int spShown = overflowCount(sp.size(), sideSlots);
        for (int i = 0; i < spShown; i++) {
            int x = selfX + bw + 12 + i * (bw + GAP);
            if (data.spouseSeparated().get(i))
                extraInfo.put(sp.get(i).id(), Component.translatable("villagerfamily.gui.separated").withStyle(ChatFormatting.RED));
            node(sp.get(i), x, yS);
        }
        if (spShown < sp.size()) more(sp.subList(spShown, sp.size()), selfX + bw + 12 + spShown * (bw + GAP), yS);
        if (!sp.isEmpty()) {
            int color = data.spouseSeparated().get(0) ? EX_LINE : SPOUSE_LINE;
            rects.add(new int[]{selfX + bw + 2, yS + BH / 2, selfX + bw + 12, yS + BH / 2 + 1, color});
        }

        // Родные братья/сёстры — от обоих родителей; сводные — только от общего родителя, своим цветом
        List<Integer> parentCenters = new ArrayList<>();
        if (data.father() != null) parentCenters.add(mid(fatherX));
        if (data.mother() != null) parentCenters.add(mid(motherX));
        if (!parentCenters.isEmpty()) connect(toArr(parentCenters), yP + BH, toArr(rowCenters), yS - 2, LINE, 0);
        if (data.father() != null && !halfFather.isEmpty())
            connect(new int[]{mid(fatherX)}, yP + BH, toArr(halfFather), yS - 2, HALF_FATHER_LINE, -5);
        if (data.mother() != null && !halfMother.isEmpty())
            connect(new int[]{mid(motherX)}, yP + BH, toArr(halfMother), yS - 2, HALF_MOTHER_LINE, 5);

        // --- дети ---
        int perRow = Math.max(1, (width - 20) / (bw + GAP));
        int maxRows = childrenY + 2 * (BH + 6) <= height - 62 ? 2 : 1;
        List<TreeNode> ch = data.children();
        int shown = overflowCount(ch.size(), perRow * maxRows);
        int slots = shown < ch.size() ? shown + 1 : shown;
        List<Integer> firstRow = new ArrayList<>();
        for (int i = 0; i < slots; i++) {
            int row = i / perRow, col = i % perRow;
            int inRow = Math.min(perRow, slots - row * perRow);
            int rowStart = cx - (inRow * bw + (inRow - 1) * GAP) / 2;
            int x = rowStart + col * (bw + GAP);
            int y = childrenY + row * (BH + 6);
            if (i < shown) node(ch.get(i), x, y);
            else more(ch.subList(shown, ch.size()), x, y);
            if (row == 0) firstRow.add(mid(x));
        }
        if (!firstRow.isEmpty()) connect(new int[]{cx}, yS + BH + 2, toArr(firstRow), childrenY);

        // --- инфо и кнопки ---
        buildInfo();
        int by = height - 26;
        if (ClientPayloadHandler.canGoBack()) {
            addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> ClientPayloadHandler.back())
                    .bounds(cx - 104, by, 100, 20).build());
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                    .bounds(cx + 4, by, 100, 20).build());
        } else {
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                    .bounds(cx - 50, by, 100, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        for (int[] r : rects) g.fill(r[0], r[1], r[2], r[3], r[4]);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFFFF);
        if (data.children().isEmpty())
            g.drawCenteredString(font, Component.translatable("villagerfamily.gui.no_children"),
                    width / 2, childrenY + 6, 0xFF808080);
        g.drawCenteredString(font, info1, width / 2, height - 52, 0xFFDDDDDD);
        g.drawCenteredString(font, info2, width / 2, height - 40, 0xFFDDDDDD);
    }

    // ---------- элементы ----------

    private void node(TreeNode n, int x, int y) {
        if (n == null) {
            Button b = Button.builder(Component.literal("?").withStyle(ChatFormatting.DARK_GRAY), btn -> {})
                    .bounds(x, y, bw, BH).build();
            b.active = false;
            addRenderableWidget(b);
            return;
        }
        boolean isSelf = n.id().equals(data.self().id());
        addRenderableWidget(Button.builder(label(n), btn -> {
                    if (!isSelf) ClientPayloadHandler.navigate(data.self().id(), n.id());
                })
                .bounds(x, y, bw, BH)
                .tooltip(Tooltip.create(tooltip(n, !isSelf)))
                .build());
    }

    private void more(List<TreeNode> rest, int x, int y) {
        MutableComponent tip = Component.empty();
        for (int i = 0; i < rest.size(); i++) {
            if (i > 0) tip.append("\n");
            tip.append(label(rest.get(i)));
        }
        addRenderableWidget(Button.builder(Component.literal("+" + rest.size()), b -> {})
                .bounds(x, y, bw, BH).tooltip(Tooltip.create(tip)).build());
    }

    private static int overflowCount(int size, int slots) {
        if (slots <= 0) return 0;
        return size <= slots ? size : slots - 1;
    }

    private int mid(int x) {
        return x + bw / 2;
    }

    private static int[] toArr(List<Integer> l) {
        return l.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Линии «родители → дети»: вниз от родителей, горизонтальная планка, вниз к детям. */
    private void connect(int[] parents, int parentBottom, int[] kids, int kidsTop) {
        connect(parents, parentBottom, kids, kidsTop, LINE, 0);
    }

    private void connect(int[] parents, int parentBottom, int[] kids, int kidsTop, int color, int offset) {
        int midY = (parentBottom + kidsTop) / 2 + offset;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        for (int p : parents) {
            rects.add(new int[]{p, parentBottom, p + 1, midY + 1, color});
            minX = Math.min(minX, p);
            maxX = Math.max(maxX, p);
        }
        for (int k : kids) {
            rects.add(new int[]{k, midY, k + 1, kidsTop, color});
            minX = Math.min(minX, k);
            maxX = Math.max(maxX, k);
        }
        rects.add(new int[]{minX, midY, maxX + 1, midY + 1, color});
    }

    // ---------- тексты ----------

    private static String g(TreeNode n) {
        return n.male() ? "m" : "f";
    }

    private static Component label(TreeNode n) {
        MutableComponent c = Component.empty();
        ChatFormatting color = switch (n.status()) {
            case ALIVE -> ChatFormatting.WHITE;
            case DEAD -> ChatFormatting.GRAY;
            case ZOMBIE -> ChatFormatting.DARK_GREEN;
        };
        if (n.status() == LifeStatus.DEAD) c.append(Component.literal("✝ ").withStyle(ChatFormatting.GRAY));
        if (n.status() == LifeStatus.ZOMBIE) c.append(Component.literal("☠ ").withStyle(ChatFormatting.DARK_GREEN));
        c.append(Component.literal(n.name()).withStyle(color));
        c.append(Component.literal(n.male() ? " ♂" : " ♀")
                .withStyle(n.male() ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE));
        return c;
    }

    private Component status(TreeNode n) {
        return switch (n.status()) {
            case ALIVE -> Component.translatable("villagerfamily.status.alive." + g(n)).withStyle(ChatFormatting.GREEN);
            case DEAD -> n.death() >= 0
                    ? Component.translatable("villagerfamily.status.dead_day." + g(n), n.death()).withStyle(ChatFormatting.GRAY)
                    : Component.translatable("villagerfamily.status.dead." + g(n)).withStyle(ChatFormatting.GRAY);
            case ZOMBIE -> Component.translatable("villagerfamily.status.zombie", Math.max(0, n.death()))
                    .withStyle(ChatFormatting.DARK_GREEN);
        };
    }

    private static Component profession(TreeNode n) {
        if (n.baby()) return Component.translatable("villagerfamily.gui.baby");
        String p = n.profession();
        if (p.isEmpty()) return Component.translatable("villagerfamily.profession.none");
        int colon = p.indexOf(':');
        String ns = colon < 0 ? "minecraft" : p.substring(0, colon);
        String path = colon < 0 ? p : p.substring(colon + 1);
        if (path.equals("none")) return Component.translatable("villagerfamily.profession.none");
        return Component.translatable("entity." + ns + ".villager." + path);
    }

    private Component born(TreeNode n) {
        if (n.born() < 0) return Component.translatable("villagerfamily.gui.founder");
        MutableComponent c = Component.translatable("villagerfamily.gui.born." + g(n), n.born());
        if (n.status() == LifeStatus.ALIVE)
            c.append(" ").append(Component.translatable("villagerfamily.gui.age", Math.max(0, data.currentDay() - n.born())));
        return c;
    }

    private Component tooltip(TreeNode n, boolean clickable) {
        MutableComponent t = Component.empty();
        t.append(label(n));
        Component extra = extraInfo.get(n.id());
        if (extra != null) t.append("\n").append(extra);
        if (!n.maiden().isEmpty())
            t.append("\n").append(maiden(n).withStyle(ChatFormatting.GRAY));
        t.append("\n").append(status(n));
        t.append("\n").append(Component.translatable("villagerfamily.gui.profession", profession(n)));
        t.append("\n").append(born(n));
        t.append("\n").append(Component.translatable("villagerfamily.gui.children", n.children()));
        for (String trait : n.traits())
            t.append("\n").append(Component.literal("• ").withStyle(ChatFormatting.DARK_AQUA))
                    .append(Component.translatable("villagerfamily.trait." + trait).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("villagerfamily.trait." + trait + ".desc").withStyle(ChatFormatting.GRAY));
        if (n.status() != LifeStatus.ALIVE && !n.cause().isEmpty())
            t.append("\n").append(Component.literal(n.cause()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        if (clickable)
            t.append("\n").append(Component.translatable("villagerfamily.gui.click").withStyle(ChatFormatting.YELLOW));
        return t;
    }

    /** «Девичья фамилия: X» или «Девичья фамилия: X (не меняла)». */
    private static MutableComponent maiden(TreeNode n) {
        boolean kept = n.name().endsWith(" " + n.maiden());
        return Component.translatable(kept ? "villagerfamily.gui.maiden_kept" : "villagerfamily.gui.maiden", n.maiden());
    }

    private void buildInfo() {
        TreeNode s = data.self();
        Component sep = Component.literal("  •  ").withStyle(ChatFormatting.DARK_GRAY);
        info1 = Component.empty()
                .append(Component.translatable("villagerfamily.gender." + g(s)))
                .append(sep).append(status(s))
                .append(sep).append(profession(s));
        MutableComponent l2 = Component.empty().append(born(s))
                .append(sep).append(Component.translatable("villagerfamily.gui.children", s.children()));
        if (!s.maiden().isEmpty()) l2.append(sep).append(maiden(s));
        for (String trait : s.traits())
            l2.append(sep).append(Component.translatable("villagerfamily.trait." + trait).withStyle(ChatFormatting.AQUA));
        info2 = l2;
    }
}
