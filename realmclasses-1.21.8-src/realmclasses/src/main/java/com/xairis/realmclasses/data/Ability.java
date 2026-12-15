package com.xairis.realmclasses.data;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Способности: класс, слот (0–3), уровень открытия, стоимость, перезарядка (тики), иконка-предмет. */
public enum Ability {
    // Воин (ярость)
    HEROIC_STRIKE(ClassType.WARRIOR, 0, 1, 15, 60, Items.IRON_SWORD),
    CHARGE(ClassType.WARRIOR, 1, 3, 0, 240, Items.FEATHER),
    BATTLE_SHOUT(ClassType.WARRIOR, 2, 6, 10, 600, Items.GOAT_HORN),
    WHIRLWIND(ClassType.WARRIOR, 3, 10, 25, 160, Items.IRON_AXE),
    // Маг (мана)
    FIREBALL(ClassType.MAGE, 0, 1, 20, 30, Items.FIRE_CHARGE),
    FROSTBOLT(ClassType.MAGE, 1, 3, 20, 60, Items.BLUE_ICE),
    BLINK(ClassType.MAGE, 2, 6, 25, 300, Items.ENDER_PEARL),
    FROST_NOVA(ClassType.MAGE, 3, 10, 35, 400, Items.PACKED_ICE),
    // Разбойник (энергия)
    SINISTER_STRIKE(ClassType.ROGUE, 0, 1, 40, 20, Items.STONE_SWORD),
    STEALTH(ClassType.ROGUE, 1, 3, 0, 400, Items.PHANTOM_MEMBRANE),
    BACKSTAB(ClassType.ROGUE, 2, 6, 60, 120, Items.SHEARS),
    DEADLY_POISON(ClassType.ROGUE, 3, 10, 40, 200, Items.SPIDER_EYE),
    // Жрец (мана): свет и тьма
    WAND_SHOT(ClassType.PRIEST, 0, 1, 0, 30, Items.BLAZE_ROD),
    POWER_WORD_SHIELD(ClassType.PRIEST, 1, 3, 25, 120, Items.SHIELD),
    HEAL(ClassType.PRIEST, 2, 6, 30, 80, Items.GLISTERING_MELON_SLICE),
    SHADOW_WORD_PAIN(ClassType.PRIEST, 3, 10, 20, 120, Items.WITHER_ROSE);

    public final ClassType cls;
    public final int slot, unlockLevel, cost, cooldown;
    public final Item icon;

    Ability(ClassType cls, int slot, int unlockLevel, int cost, int cooldown, Item icon) {
        this.cls = cls;
        this.slot = slot;
        this.unlockLevel = unlockLevel;
        this.cost = cost;
        this.cooldown = cooldown;
        this.icon = icon;
    }

    public String nameKey() {
        return "realmclasses.ability." + name().toLowerCase();
    }

    public String descKey() {
        return nameKey() + ".desc";
    }

    public static Ability of(ClassType cls, int slot) {
        for (Ability a : values()) if (a.cls == cls && a.slot == slot) return a;
        return null;
    }
}
