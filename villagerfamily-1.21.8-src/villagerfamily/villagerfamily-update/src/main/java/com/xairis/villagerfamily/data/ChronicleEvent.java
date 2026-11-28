package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Запись летописи: день, ключ перевода с аргументами (имена на момент события), место, главный герой. */
public record ChronicleEvent(long day, String key, List<String> args, BlockPos pos, Optional<UUID> subject) {
    public static final Codec<ChronicleEvent> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(ChronicleEvent::day),
            Codec.STRING.fieldOf("key").forGetter(ChronicleEvent::key),
            Codec.STRING.listOf().fieldOf("args").forGetter(ChronicleEvent::args),
            BlockPos.CODEC.fieldOf("pos").forGetter(ChronicleEvent::pos),
            UUIDUtil.CODEC.optionalFieldOf("subject").forGetter(ChronicleEvent::subject)
    ).apply(i, ChronicleEvent::new));
}
