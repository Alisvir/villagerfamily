package com.xairis.villagerfamily.network;

import com.xairis.villagerfamily.data.LifeStatus;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

public record TreeNode(UUID id, String name, String maiden, boolean male, LifeStatus status, String profession,
                       long born, long death, String cause, int children, boolean baby) {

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
    }

    public static TreeNode read(FriendlyByteBuf buf) {
        return new TreeNode(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readBoolean(),
                buf.readEnum(LifeStatus.class), buf.readUtf(), buf.readVarLong() - 1, buf.readVarLong() - 1,
                buf.readUtf(), buf.readVarInt(), buf.readBoolean());
    }

    static void writeNullable(FriendlyByteBuf buf, TreeNode n) {
        buf.writeBoolean(n != null);
        if (n != null) n.write(buf);
    }

    static TreeNode readNullable(FriendlyByteBuf buf) {
        return buf.readBoolean() ? read(buf) : null;
    }
}
