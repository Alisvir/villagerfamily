package com.xairis.realmclasses.data;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Способности (до 10 на путь: 1–0 в режиме способностей, первые четыре ещё и на Z X C V).
 * spell = заклинание: заряжается удержанием клавиши (сила 1–4),
 * тратит осколки лазурита (по числу силы) и ману (cost × сила).
 * Приёмы (spell = false) срабатывают сразу и тратят только ресурс класса.
 */
public enum Ability {
    // Ловец Солнца — свет Шеруру
    SUN_SPARK(ClassType.SUN_CATCHER, 0, 1, true, 8, 25, Items.BLAZE_POWDER),
    SUN_RADIANCE(ClassType.SUN_CATCHER, 1, 3, true, 12, 200, Items.GLOWSTONE_DUST),
    SUNBLADE(ClassType.SUN_CATCHER, 2, 6, false, 15, 100, Items.GOLDEN_SWORD),
    MIRAGE(ClassType.SUN_CATCHER, 3, 10, true, 15, 400, Items.SUNFLOWER),
    // Клинок тени — клинки и тени
    TWIN_STRIKE(ClassType.TRICKSTER, 0, 1, false, 35, 20, Items.IRON_SWORD),
    // тень — не способность: присед при активной панели (R), см. Forms.tickShadow
    AMBUSH(ClassType.TRICKSTER, 1, 4, false, 60, 120, Items.SHEARS),
    TUMBLE(ClassType.TRICKSTER, 2, 8, false, 25, 160, Items.FEATHER),
    // Воин — сила Гримхала
    HEAVY_BLOW(ClassType.WARRIOR, 0, 1, false, 15, 60, Items.IRON_AXE),
    CHARGE(ClassType.WARRIOR, 1, 3, false, 0, 240, Items.LEATHER_BOOTS),
    WAR_CRY(ClassType.WARRIOR, 2, 6, false, 10, 600, Items.GOAT_HORN),
    WHIRLWIND(ClassType.WARRIOR, 3, 10, false, 25, 160, Items.IRON_SWORD),
    // Друид — дыхание Хамнори. Все облики зверей — в одной способности с выбором
    THORN(ClassType.DRUID, 0, 1, true, 8, 25, Items.SWEET_BERRIES),
    REGROWTH(ClassType.DRUID, 1, 3, true, 12, 160, Items.OAK_SAPLING),
    SHAPESHIFT(ClassType.DRUID, 2, 5, false, 20, 40, Items.RABBIT_FOOT),
    ROOTS(ClassType.DRUID, 3, 6, true, 10, 200, Items.HANGING_ROOTS),
    BLOOM(ClassType.DRUID, 4, 10, true, 20, 600, Items.BONE_MEAL),
    // Чародей — знания Звёздной Пыли
    STAR_SPARK(ClassType.ENCHANTER, 0, 1, true, 8, 20, Items.AMETHYST_SHARD),
    RIME(ClassType.ENCHANTER, 1, 3, true, 10, 60, Items.BLUE_ICE),
    STARSTEP(ClassType.ENCHANTER, 2, 6, true, 15, 300, Items.ENDER_PEARL),
    STARDUST_WARD(ClassType.ENCHANTER, 3, 10, true, 18, 400, Items.NETHER_STAR);

    public final ClassType cls;
    public final int slot, unlockLevel, cost, cooldown;
    public final boolean spell;
    public final Item icon;

    Ability(ClassType cls, int slot, int unlockLevel, boolean spell, int cost, int cooldown, Item icon) {
        this.cls = cls;
        this.slot = slot;
        this.unlockLevel = unlockLevel;
        this.spell = spell;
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

    /** Сколько ресурса стоит применение с данной силой. */
    public int costAt(int power) {
        return spell ? cost * power : cost;
    }

    /** Сколько способностей у пути. */
    public static int countFor(ClassType cls) {
        int n = 0;
        for (Ability a : values()) if (a.cls == cls) n++;
        return n;
    }

    public static Ability of(ClassType cls, int slot) {
        for (Ability a : values()) if (a.cls == cls && a.slot == slot) return a;
        return null;
    }
}
