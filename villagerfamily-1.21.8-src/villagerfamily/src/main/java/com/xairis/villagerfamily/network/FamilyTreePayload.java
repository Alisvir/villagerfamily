package com.xairis.villagerfamily.network;

import com.xairis.villagerfamily.VillagerFamily;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Данные для экрана родословной.
 * grand: [дед по отцу, бабушка по отцу, дед по матери, бабушка по матери], элементы могут быть null.
 */
public record FamilyTreePayload(TreeNode self, TreeNode[] grand, TreeNode father, TreeNode mother,
                                List<TreeNode> siblings, List<Integer> siblingKinds,
                                List<TreeNode> spouses, List<Boolean> spouseSeparated, List<TreeNode> children,
                                long currentDay, boolean parentsSeparated) implements CustomPacketPayload {

    public static final Type<FamilyTreePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VillagerFamily.MODID, "family_tree"));

    public static final StreamCodec<FriendlyByteBuf, FamilyTreePayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), FamilyTreePayload::read);

    private void write(FriendlyByteBuf buf) {
        self.write(buf);
        for (int i = 0; i < 4; i++) TreeNode.writeNullable(buf, grand[i]);
        TreeNode.writeNullable(buf, father);
        TreeNode.writeNullable(buf, mother);
        writeList(buf, siblings);
        for (int k : siblingKinds) buf.writeVarInt(k);
        writeList(buf, spouses);
        for (boolean b : spouseSeparated) buf.writeBoolean(b);
        writeList(buf, children);
        buf.writeVarLong(currentDay);
        buf.writeBoolean(parentsSeparated);
    }

    private static FamilyTreePayload read(FriendlyByteBuf buf) {
        TreeNode self = TreeNode.read(buf);
        TreeNode[] grand = new TreeNode[4];
        for (int i = 0; i < 4; i++) grand[i] = TreeNode.readNullable(buf);
        TreeNode father = TreeNode.readNullable(buf);
        TreeNode mother = TreeNode.readNullable(buf);
        List<TreeNode> siblings = readList(buf);
        List<Integer> kinds = new ArrayList<>();
        for (int i = 0; i < siblings.size(); i++) kinds.add(buf.readVarInt());
        List<TreeNode> spouses = readList(buf);
        List<Boolean> separated = new ArrayList<>();
        for (int i = 0; i < spouses.size(); i++) separated.add(buf.readBoolean());
        List<TreeNode> children = readList(buf);
        return new FamilyTreePayload(self, grand, father, mother, siblings, kinds, spouses, separated,
                children, buf.readVarLong(), buf.readBoolean());
    }

    private static void writeList(FriendlyByteBuf buf, List<TreeNode> list) {
        buf.writeVarInt(list.size());
        for (TreeNode n : list) n.write(buf);
    }

    private static List<TreeNode> readList(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<TreeNode> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) list.add(TreeNode.read(buf));
        return list;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
