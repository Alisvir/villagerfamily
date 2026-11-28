package com.xairis.villagerfamily.network;

import com.xairis.villagerfamily.VillagerFamily;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Летопись деревни: события рядом с кафедрой, новые сверху. */
public record ChroniclePayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(long day, String key, List<String> args, UUID subject) {}

    public static final Type<ChroniclePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VillagerFamily.MODID, "chronicle"));

    public static final StreamCodec<FriendlyByteBuf, ChroniclePayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), ChroniclePayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeVarLong(e.day() + 1);
            buf.writeUtf(e.key());
            buf.writeVarInt(e.args().size());
            for (String a : e.args()) buf.writeUtf(a);
            buf.writeBoolean(e.subject() != null);
            if (e.subject() != null) buf.writeUUID(e.subject());
        }
    }

    private static ChroniclePayload read(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            long day = buf.readVarLong() - 1;
            String key = buf.readUtf();
            int an = buf.readVarInt();
            List<String> args = new ArrayList<>(an);
            for (int j = 0; j < an; j++) args.add(buf.readUtf());
            UUID subject = buf.readBoolean() ? buf.readUUID() : null;
            list.add(new Entry(day, key, args, subject));
        }
        return new ChroniclePayload(list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
