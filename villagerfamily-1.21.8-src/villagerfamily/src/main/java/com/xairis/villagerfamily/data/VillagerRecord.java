package com.xairis.villagerfamily.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Запись о жителе в родословной. Живёт дольше самой сущности (после смерти тоже хранится). */
public class VillagerRecord {
    public final UUID id;
    public UUID entityId;          // текущая сущность (житель или зомби-житель), может быть null
    public String firstName;
    public String surname;         // мужская (базовая) форма фамилии
    public String maidenSurname;   // девичья фамилия (базовая форма), null если не менялась
    public Gender gender;
    public UUID father;
    public UUID mother;
    public final List<UUID> children = new ArrayList<>();
    public final List<UUID> spouses = new ArrayList<>();
    public LifeStatus status = LifeStatus.ALIVE;
    public long bornDay = -1;      // -1 = основатель, дата неизвестна
    public long deathDay = -1;
    public String deathCause;
    public String profession;      // например "minecraft:farmer"
    public final List<String> traits = new ArrayList<>(); // черты характера

    public VillagerRecord(UUID id) {
        this.id = id;
    }

    public boolean hasRelations() {
        return father != null || mother != null || !children.isEmpty() || !spouses.isEmpty();
    }

    public static final Codec<VillagerRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(r -> r.id),
            UUIDUtil.CODEC.optionalFieldOf("entity").forGetter(r -> Optional.ofNullable(r.entityId)),
            Codec.STRING.fieldOf("first").forGetter(r -> r.firstName),
            Codec.STRING.fieldOf("surname").forGetter(r -> r.surname),
            Codec.STRING.optionalFieldOf("maiden").forGetter(r -> Optional.ofNullable(r.maidenSurname)),
            Gender.CODEC.fieldOf("gender").forGetter(r -> r.gender),
            UUIDUtil.CODEC.optionalFieldOf("father").forGetter(r -> Optional.ofNullable(r.father)),
            UUIDUtil.CODEC.optionalFieldOf("mother").forGetter(r -> Optional.ofNullable(r.mother)),
            UUIDUtil.CODEC.listOf().optionalFieldOf("children", List.of()).forGetter(r -> r.children),
            UUIDUtil.CODEC.listOf().optionalFieldOf("spouses", List.of()).forGetter(r -> r.spouses),
            LifeStatus.CODEC.optionalFieldOf("status", LifeStatus.ALIVE).forGetter(r -> r.status),
            Codec.LONG.optionalFieldOf("born", -1L).forGetter(r -> r.bornDay),
            Codec.LONG.optionalFieldOf("death", -1L).forGetter(r -> r.deathDay),
            Codec.STRING.optionalFieldOf("cause").forGetter(r -> Optional.ofNullable(r.deathCause)),
            Codec.STRING.optionalFieldOf("profession").forGetter(r -> Optional.ofNullable(r.profession)),
            Codec.STRING.listOf().optionalFieldOf("traits", List.of()).forGetter(r -> r.traits)
    ).apply(i, VillagerRecord::decode));

    private static VillagerRecord decode(UUID id, Optional<UUID> entity, String first, String surname,
                                         Optional<String> maiden, Gender gender, Optional<UUID> father,
                                         Optional<UUID> mother, List<UUID> children, List<UUID> spouses,
                                         LifeStatus status, Long born, Long death, Optional<String> cause,
                                         Optional<String> profession, List<String> traits) {
        VillagerRecord r = new VillagerRecord(id);
        r.entityId = entity.orElse(null);
        r.firstName = first;
        r.surname = surname;
        r.maidenSurname = maiden.orElse(null);
        r.gender = gender;
        r.father = father.orElse(null);
        r.mother = mother.orElse(null);
        r.children.addAll(children);
        r.spouses.addAll(spouses);
        r.status = status;
        r.bornDay = born;
        r.deathDay = death;
        r.deathCause = cause.orElse(null);
        r.profession = profession.orElse(null);
        r.traits.addAll(traits);
        return r;
    }
}
