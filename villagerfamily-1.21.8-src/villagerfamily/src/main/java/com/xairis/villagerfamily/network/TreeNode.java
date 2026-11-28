package com.xairis.villagerfamily.network;

import com.xairis.villagerfamily.data.LifeStatus;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record TreeNode(UUID id, String name, String maiden, boolean male, LifeStatus status, String profession,
                       long born, long death, String cause, int children, boolean baby,
                       List<String> traits) {

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUtf(name);
        buf.writeUtf(maiden);
        buf.writeBoolean(male);
        buf.writeEnum(status);
        buf.writeUtf(profession);
        buf.writeVarLong(born + 1);
        buf.writeVarLong(death + 1);
        buf.writeUtf(cause);
        buf.writeVarInt(children);
        buf.writeBoolean(baby);
        buf.writeVarInt(traits.size());
        for (String t : traits) buf.writeUtf(t);
    }

    public static TreeNode read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        String name = buf.readUtf(), maiden = buf.readUtf();
        boolean male = buf.readBoolean();
        LifeStatus status = buf.readEnum(LifeStatus.class);
        String profession = buf.readUtf();
        long born = buf.readVarLong() - 1, death = buf.readVarLong() - 1;
        String cause = buf.readUtf();
        int children = buf.readVarInt();
        boolean baby = buf.readBoolean();
        int n = buf.readVarInt();
        List<String> traits = new ArrayList<>(n);
        for (int i = 0; i < n; i++) traits.add(buf.readUtf());
        return new TreeNode(id, name, maiden, male, status, profession, born, death, cause, children, baby, traits);
    }

    static void writeNullable(FriendlyByteBuf buf, TreeNode n) {
        buf.writeBoolean(n != null);
        if (n != null) n.write(buf);
    }

    static TreeNode readNullable(FriendlyByteBuf buf) {
        return buf.readBoolean() ? read(buf) : null;
    }
}
