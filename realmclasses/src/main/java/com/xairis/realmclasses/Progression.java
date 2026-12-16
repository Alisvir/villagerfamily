package com.xairis.realmclasses;

import com.xairis.realmclasses.data.*;
import com.xairis.realmclasses.network.SyncPayload;
import com.xairis.realmclasses.network.OpenAltarPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import java.util.List;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Выбор класса, опыт и уровни, ресурсы (мана/ярость/энергия), синхронизация с клиентом. */
public final class Progression {
    private static final ResourceLocation LEVEL_HEALTH =
            ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "level_health");
    private static final ResourceLocation SPEC_HEALTH = ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "spec_health");
    private static final ResourceLocation SPEC_ARMOR = ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "spec_armor");
    private static final ResourceLocation SPEC_KB = ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "spec_knockback");

    private Progression() {}

    public static PlayerData data(ServerPlayer p) {
        return RealmData.get(p.level().getServer()).of(p.getUUID());
    }

    public static void dirty(ServerPlayer p) {
        RealmData.get(p.level().getServer()).setDirty();
    }

    // ---------- путь (класс) ----------

    /** Ожидающие подтверждения смены пути: игрок → (класс, до какого тика). */
    private record SwitchRequest(ClassType cls, long until) {}
    private static final Map<UUID, SwitchRequest> PENDING_SWITCH = new HashMap<>();

    /**
     * Прочитать Книгу Пути. Без класса — сразу становишься им.
     * С другим классом — нужно прочитать книгу ещё раз в течение 5 секунд (уровень пути сбросится).
     * @return true, если книга израсходована
     */
    public static boolean useBook(ServerPlayer p, ClassType c) {
        PlayerData d = data(p);
        ClassType current = d.classType();
        if (current == c) {
            p.displayClientMessage(Component.translatable("realmclasses.msg.same_path"), true);
            return false;
        }
        if (current != null) {
            long now = p.level().getGameTime();
            SwitchRequest req = PENDING_SWITCH.get(p.getUUID());
            if (req == null || req.cls() != c || now > req.until()) {
                PENDING_SWITCH.put(p.getUUID(), new SwitchRequest(c, now + 100));
                p.displayClientMessage(Component.translatable("realmclasses.msg.switch_confirm",
                        Component.translatable(current.nameKey()).withColor(current.color),
                        Component.translatable(c.nameKey()).withColor(c.color)), true);
                return false;
            }
            PENDING_SWITCH.remove(p.getUUID());
        }
        d.cls = c.id;
        d.level = 1;
        d.xp = 0;
        d.unlocked = 1; // остальное — на алтаре
        d.spec = 0;
        d.trial = 0;
        Forms.clear(p);
        d.resource = c.resource == Resource.RAGE ? 0 : d.maxResource();
        dirty(p);
        Abilities.clearCooldowns(p);
        // открыть рецепт алтаря этого пути
        p.awardRecipesByKey(List.of(ResourceKey.create(Registries.RECIPE,
                ResourceLocation.fromNamespaceAndPath(RealmClasses.MODID, "altar_" + c.id))));
        applyStats(p, d);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1F, 0.8F);
        p.sendSystemMessage(Component.translatable("realmclasses.msg.chosen",
                Component.translatable(c.nameKey()).withColor(c.color)).withStyle(ChatFormatting.GOLD));
        sync(p);
        return true;
    }

    /** Плата уровнями опыта за способность в слоте N (2-я — 5, 3-я — 7, 4-я — 9 … 7-я — 15). */
    public static int altarCost(int slot) {
        return 3 + 2 * slot;
    }

    /** Плата предметами за способность на алтаре: у каждого пути — свой ресурс. */
    public static net.minecraft.world.item.Item altarItem(ClassType c) {
        return switch (c) {
            case SUN_CATCHER -> net.minecraft.world.item.Items.BLAZE_ROD;
            case TRICKSTER -> net.minecraft.world.item.Items.GOLD_INGOT;
            case WARRIOR -> net.minecraft.world.item.Items.REDSTONE;
            case DRUID -> net.minecraft.world.item.Items.EMERALD;
            case ENCHANTER -> net.minecraft.world.item.Items.LAPIS_LAZULI;
        };
    }

    public static int altarItemCost(ClassType c, int slot) {
        return switch (c) {
            case SUN_CATCHER -> slot;          // 1, 2, 3
            case TRICKSTER -> 4 * slot;        // 4, 8, 12
            case WARRIOR, ENCHANTER -> 9 * slot; // 9, 18, 27
            case DRUID -> 2 * slot;            // 2 … 12
        };
    }

    private static int countItem(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(item)) n += st.getCount();
        }
        return n;
    }

    private static void takeItem(ServerPlayer p, net.minecraft.world.item.Item item, int count) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.is(item)) continue;
            int take = Math.min(count, st.getCount());
            st.shrink(take);
            count -= take;
        }
        inv.setChanged();
    }

    // ---------- окно алтаря: способности и рецепты снаряжения ----------

    private static boolean knows(ServerPlayer p, ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> key) {
        return p.getRecipeBook().contains(key);
    }

    /** Биты купленных рецептов: 1–4 — броня, 5–6 — оружие. */
    public static int ownedMask(ServerPlayer p, ClassType c) {
        int mask = 0;
        for (ModArmor.Piece piece : ModArmor.Piece.values())
            if (knows(p, ModArmor.recipeKey(c, piece))) mask |= 1 << (piece.ordinal() + 1);
        var kinds = ModArmor.weaponKinds(c);
        for (int i = 0; i < kinds.size(); i++)
            if (knows(p, ModArmor.weaponRecipeKey(c, kinds.get(i)))) mask |= 1 << (5 + i);
        return mask;
    }

    /** Выбор или смена специализации (с 10-го уровня; смена стоит уровней опыта). */
    private static void chooseSpec(ServerPlayer p, PlayerData d, ClassType c, BlockPos pos, int spec) {
        if (d.level < Specs.LEVEL || d.spec == spec) return;
        if (d.spec != 0 && !p.isCreative()) {
            if (p.experienceLevel < Specs.SWITCH_XP) {
                p.displayClientMessage(Component.translatable("realmclasses.spec.need_xp", Specs.SWITCH_XP), true);
                return;
            }
            p.giveExperienceLevels(-Specs.SWITCH_XP);
        }
        d.spec = spec;
        if (d.resource > d.maxResource()) d.resource = d.maxResource();
        dirty(p);
        applyStats(p, d);
        Forms.refresh(p);
        sync(p);
        if (p.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 30, 0.4, 0.5, 0.4, 0.3);
        p.level().playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1F, 0.8F);
        p.sendSystemMessage(Component.translatable("realmclasses.spec.chosen",
                Component.translatable(Specs.nameKey(c, spec)).withColor(c.color)).withStyle(ChatFormatting.GOLD));
    }

    /** Улучшить надетый предмет брони пути на ступень. */
    private static void upgradeArmor(ServerPlayer p, PlayerData d, ClassType c, BlockPos pos,
                                     net.minecraft.world.entity.EquipmentSlot slot) {
        ItemStack st = p.getItemBySlot(slot);
        if (!(st.getItem() instanceof PathArmorItem a) || a.cls != c) return;
        int next = PathArmorItem.tier(st) + 1;
        if (next > PathArmorItem.MAX_TIER) return;
        Component name = st.getHoverName();
        if (d.level < ModArmor.UPGRADE_LEVEL[next]) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_level", name, ModArmor.UPGRADE_LEVEL[next]), true);
            return;
        }
        var tribute = altarItem(c);
        int tributeCount = altarItemCost(c, 1) * ModArmor.UPGRADE_TRIBUTE[next];
        var extra = ModArmor.upgradeExtra(next);
        int extraCount = ModArmor.UPGRADE_EXTRA_COUNT[next];
        int xp = ModArmor.UPGRADE_XP[next];
        if (!p.isCreative() && (p.experienceLevel < xp || countItem(p, tribute) < tributeCount || countItem(p, extra) < extraCount)) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_upgrade", xp, tributeCount,
                    new ItemStack(tribute).getHoverName(), extraCount, new ItemStack(extra).getHoverName()), true);
            return;
        }
        if (!p.isCreative()) {
            p.giveExperienceLevels(-xp);
            takeItem(p, tribute, tributeCount);
            takeItem(p, extra, extraCount);
        }
        PathArmorItem.setTier(st, next);
        if (p.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 50, 0.5, 0.5, 0.5, 1.0);
        p.level().playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1F, 1F);
        p.sendSystemMessage(Component.translatable("realmclasses.altar.upgraded", name, new String[]{"", "I", "II", "III"}[next])
                .withStyle(ChatFormatting.GOLD));
    }

    /** ПКМ по алтарю: проверить путь и открыть окно алтаря. */
    public static void openAltar(ServerPlayer p, ClassType altar, BlockPos pos) {
        ClassType c = data(p).classType();
        if (c == null) {
            p.displayClientMessage(Component.translatable(altar == ClassType.TRICKSTER ? "realmclasses.market.no_path" : "realmclasses.altar.no_path"), true);
            return;
        }
        if (c != altar) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.other_path",
                    Component.translatable(altar.nameKey()).withColor(altar.color)), true);
            return;
        }
        PacketDistributor.sendToPlayer(p, new OpenAltarPayload(c.id, pos, ownedMask(p, c)));
    }

    /** Кнопка в окне алтаря. */
    public static void altarAction(ServerPlayer p, BlockPos pos, int action) {
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64) return;
        if (!(p.level().getBlockState(pos).getBlock() instanceof AltarBlock altar)) return;
        ClassType c = data(p).classType();
        if (c != altar.cls) return;
        PlayerData d = data(p);
        if (action == 0) {
            useAltar(p, c, pos);
        } else if (action >= 1 && action <= 4) {
            ModArmor.Piece piece = ModArmor.Piece.values()[action - 1];
            buyRecipe(p, c, pos, ModArmor.recipeKey(c, piece), piece.xpCost,
                    altarItemCost(c, 1) * piece.tributeFactor(), ModArmor.ARMOR.get(c).get(piece).get(), piece.minLevel);
        } else if (action >= 5 && action < 5 + ModArmor.weapons(c).size()) {
            int i = action - 5;
            buyRecipe(p, c, pos, ModArmor.weaponRecipeKey(c, ModArmor.weaponKinds(c).get(i)), ModArmor.WEAPON_XP_COST,
                    altarItemCost(c, 1) * ModArmor.WEAPON_TRIBUTE_FACTOR, ModArmor.weapons(c).get(i).get(), ModArmor.WEAPON_MIN_LEVEL);
        } else if (action == 10 || action == 11) {
            chooseSpec(p, d, c, pos, action - 9);
        } else if (action >= 20 && action <= 23) {
            upgradeArmor(p, d, c, pos, PathArmorItem.SLOTS[action - 20]);
        }
        PacketDistributor.sendToPlayer(p, new OpenAltarPayload(c.id, pos, ownedMask(p, c)));
    }

    private static void buyRecipe(ServerPlayer p, ClassType c, BlockPos pos,
                                  ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> key,
                                  int xp, int tribute, net.minecraft.world.item.Item result, int minLevel) {
        Component name = new ItemStack(result).getHoverName();
        if (knows(p, key)) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.recipe_owned", name), true);
            return;
        }
        if (data(p).level < minLevel) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_level", name, minLevel), true);
            return;
        }
        var item = altarItem(c);
        if (!p.isCreative() && (p.experienceLevel < xp || countItem(p, item) < tribute)) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_cost", name, xp, tribute,
                    new ItemStack(item).getHoverName()), true);
            return;
        }
        if (!p.isCreative()) {
            p.giveExperienceLevels(-xp);
            takeItem(p, item, tribute);
        }
        p.awardRecipesByKey(List.of(key));
        if (p.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 1.0);
        p.level().playSound(null, pos, c == ClassType.TRICKSTER ? SoundEvents.VILLAGER_TRADE : SoundEvents.BOOK_PAGE_TURN,
                SoundSource.BLOCKS, 1F, 0.8F);
        p.sendSystemMessage(Component.translatable("realmclasses.altar.recipe_bought", name).withStyle(ChatFormatting.GOLD));
    }

    /** ПКМ по алтарю пути: открыть следующую способность. */
    public static void useAltar(ServerPlayer p, ClassType altar, BlockPos pos) {
        PlayerData d = data(p);
        ClassType c = d.classType();
        Component altarName = Component.translatable(altar.nameKey()).withColor(altar.color);
        if (c == null) {
            p.displayClientMessage(Component.translatable(altar == ClassType.TRICKSTER ? "realmclasses.market.no_path" : "realmclasses.altar.no_path"), true);
            return;
        }
        if (c != altar) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.other_path", altarName), true);
            return;
        }
        if (d.unlocked >= Ability.countFor(c)) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.all"), true);
            return;
        }
        Ability next = Ability.of(c, d.unlocked);
        Component nextName = Component.translatable(next.nameKey()).withColor(c.color);
        if (d.level < next.unlockLevel) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_level", nextName, next.unlockLevel), true);
            return;
        }
        int cost = altarCost(d.unlocked);
        var item = altarItem(c);
        int itemCost = altarItemCost(c, d.unlocked);
        Component itemName = new ItemStack(item).getHoverName();
        if (!p.isCreative() && (p.experienceLevel < cost || countItem(p, item) < itemCost)) {
            p.displayClientMessage(Component.translatable("realmclasses.altar.need_cost", nextName, cost, itemCost, itemName), true);
            return;
        }
        if (!p.isCreative()) {
            p.giveExperienceLevels(-cost);
            takeItem(p, item, itemCost);
        }
        d.unlocked++;
        dirty(p);
        if (p.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 60, 0.6, 0.6, 0.6, 1.0);
            sl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
        }
        if (c == ClassType.TRICKSTER) {
            p.level().playSound(null, pos, SoundEvents.VILLAGER_TRADE, SoundSource.BLOCKS, 1F, 0.7F);
            p.level().playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, 1.2F);
        } else {
            p.level().playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1F, 0.6F);
        }
        p.level().playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
        p.sendSystemMessage(Component.translatable(c == ClassType.TRICKSTER ? "realmclasses.market.unlocked" : "realmclasses.altar.unlocked", nextName).withStyle(ChatFormatting.GOLD));
        sync(p);
    }

    public static void resetClass(ServerPlayer p) {
        PlayerData d = data(p);
        d.cls = "";
        d.level = 1;
        d.xp = 0;
        d.resource = 0;
        d.unlocked = 1;
        d.spec = 0;
        d.trial = 0;
        Forms.clear(p);
        dirty(p);
        Abilities.clearCooldowns(p);
        applyStats(p, d);
        sync(p);
    }

    // ---------- Книга забвения ----------
    private static final Map<UUID, Long> PENDING_FORGET = new HashMap<>();

    /** Книга забвения: забыть путь (уровень, способности, специализацию). Требует повторного чтения в течение 5 с. */
    public static boolean forget(ServerPlayer p) {
        PlayerData d = data(p);
        ClassType c = d.classType();
        if (c == null) {
            p.displayClientMessage(Component.translatable("realmclasses.oblivion.no_path"), true);
            return false;
        }
        long now = p.level().getGameTime();
        Long until = PENDING_FORGET.get(p.getUUID());
        if (until == null || now > until) {
            PENDING_FORGET.put(p.getUUID(), now + 100);
            p.displayClientMessage(Component.translatable("realmclasses.oblivion.confirm",
                    Component.translatable(c.nameKey()).withColor(c.color)), true);
            return false;
        }
        PENDING_FORGET.remove(p.getUUID());
        resetClass(p);
        if (p.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.6, 0.5, 0.05);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.6F, 1.4F);
        p.sendSystemMessage(Component.translatable("realmclasses.oblivion.done",
                Component.translatable(c.nameKey()).withColor(c.color)).withStyle(ChatFormatting.GRAY));
        return true;
    }

    // ---------- испытание друида на 20-м уровне ----------
    private static void trialProgress(ServerPlayer p, net.minecraft.world.entity.Entity animal) {
        PlayerData d = data(p);
        if (d.classType() != ClassType.DRUID || d.level < PlayerData.MAX_LEVEL || d.trial == PlayerData.TRIAL_DONE) return;
        int bit;
        if (animal instanceof net.minecraft.world.entity.animal.Cat) bit = 1;
        else if (animal instanceof net.minecraft.world.entity.animal.Parrot) bit = 2;
        else if (animal instanceof net.minecraft.world.entity.animal.wolf.Wolf) bit = 4;
        else if (animal instanceof net.minecraft.world.entity.animal.Fox) bit = 8;
        else return;
        if ((d.trial & bit) != 0) return;
        d.trial |= bit;
        dirty(p);
        sync(p);
        int done = Integer.bitCount(d.trial);
        if (d.trial == PlayerData.TRIAL_DONE) {
            if (p.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 40, 0.8, 0.8, 0.8, 0);
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1F, 1F);
            p.sendSystemMessage(Component.translatable("realmclasses.trial.done").withStyle(ChatFormatting.GREEN));
        } else {
            p.sendSystemMessage(Component.translatable("realmclasses.trial.progress", animal.getDisplayName(), done)
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    public static void onTame(net.neoforged.neoforge.event.entity.living.AnimalTameEvent e) {
        if (e.getTamer() instanceof ServerPlayer p) trialProgress(p, e.getAnimal());
    }

    /** Лису в ванильной игре не приручить — её доверие завоёвывают, выведя лисёнка. */
    public static void onBaby(net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent e) {
        if (e.getCausedByPlayer() instanceof ServerPlayer p && e.getChild() != null) trialProgress(p, e.getChild());
    }

    /** +0.5 здоровья за каждый уровень после первого (до +9.5 на 20-м). */
    public static void applyStats(ServerPlayer p, PlayerData d) {
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        hp.removeModifier(LEVEL_HEALTH);
        if (!d.cls.isEmpty() && d.level > 1) {
            hp.addTransientModifier(new AttributeModifier(LEVEL_HEALTH, (d.level - 1) * 0.5,
                    AttributeModifier.Operation.ADD_VALUE));
        }
        // специализации Гримхала: Берсерк −2 брони; Защитник +4 здоровья, +2 брони, стойкость
        AttributeInstance armor = p.getAttribute(Attributes.ARMOR);
        AttributeInstance kb = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        hp.removeModifier(SPEC_HEALTH);
        if (armor != null) armor.removeModifier(SPEC_ARMOR);
        if (kb != null) kb.removeModifier(SPEC_KB);
        if (Specs.is(d, ClassType.WARRIOR, 1) && armor != null) {
            armor.addTransientModifier(new AttributeModifier(SPEC_ARMOR, -2, AttributeModifier.Operation.ADD_VALUE));
        } else if (Specs.is(d, ClassType.WARRIOR, 2)) {
            hp.addTransientModifier(new AttributeModifier(SPEC_HEALTH, 4, AttributeModifier.Operation.ADD_VALUE));
            if (armor != null) armor.addTransientModifier(new AttributeModifier(SPEC_ARMOR, 2, AttributeModifier.Operation.ADD_VALUE));
            if (kb != null) kb.addTransientModifier(new AttributeModifier(SPEC_KB, 0.2, AttributeModifier.Operation.ADD_VALUE));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    // ---------- опыт ----------

    public static void addXp(ServerPlayer p, int amount) {
        PlayerData d = data(p);
        ClassType c = d.classType();
        if (c == null || d.level >= PlayerData.MAX_LEVEL || amount <= 0) return;
        d.xp += amount;
        boolean leveled = false;
        while (d.level < PlayerData.MAX_LEVEL && d.xp >= PlayerData.xpNeeded(d.level)) {
            d.xp -= PlayerData.xpNeeded(d.level);
            d.level++;
            leveled = true;
            p.sendSystemMessage(Component.translatable("realmclasses.msg.level_up", d.level).withStyle(ChatFormatting.GOLD));
            if (d.level == Specs.LEVEL && d.spec == 0)
                p.sendSystemMessage(Component.translatable("realmclasses.spec.ready").withStyle(ChatFormatting.LIGHT_PURPLE));
            if (d.level == PlayerData.MAX_LEVEL && c == ClassType.DRUID && d.trial != PlayerData.TRIAL_DONE)
                p.sendSystemMessage(Component.translatable("realmclasses.trial.start").withStyle(ChatFormatting.GREEN));
            for (Ability a : Ability.values()) {
                if (a.cls == c && a.unlockLevel == d.level && a.slot >= d.unlocked) {
                    p.sendSystemMessage(Component.translatable("realmclasses.msg.altar_ready",
                            Component.translatable(a.nameKey()).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        if (d.level >= PlayerData.MAX_LEVEL) d.xp = 0;
        if (leveled) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 1.2F);
            applyStats(p, d);
            if (c.resource == Resource.MANA) d.resource = d.maxResource();
        }
        dirty(p);
        sync(p);
    }

    /** Опыт за убийство: враги — по их максимальному здоровью, остальные — пятая часть. */
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity victim = e.getEntity();
        if (victim instanceof ServerPlayer) return;
        float hp = victim.getMaxHealth();
        int xp = Math.round(victim instanceof Enemy ? hp : hp * 0.2F);
        addXp(p, Math.max(1, xp));
    }

    // ---------- ресурсы ----------

    /** Ярость: воин получает её, нанося и получая урон. */
    public static void onDamage(LivingDamageEvent.Post e) {
        float dmg = e.getNewDamage();
        if (dmg <= 0) return;
        if (e.getSource().getEntity() instanceof ServerPlayer attacker) {
            gainRage(attacker, 5 + dmg * 2);
            Forms.breakShadow(attacker);
        }
        if (e.getEntity() instanceof ServerPlayer hurt) Forms.breakShadow(hurt);
        if (e.getEntity() instanceof ServerPlayer victim) gainRage(victim, dmg * 2.5F);
    }

    private static void gainRage(ServerPlayer p, float amount) {
        PlayerData d = data(p);
        if (d.classType() != ClassType.WARRIOR) return;
        if (Specs.is(d, ClassType.WARRIOR, 1)) amount *= 1.5F; // Берсерк
        d.resource = Math.min(d.maxResource(), d.resource + amount);
        Abilities.markCombat(p);
        sync(p);
    }

    /** Раз в полсекунды: мана и энергия восстанавливаются, ярость вне боя угасает. */
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        PlayerData d = data(p);
        float before = d.resource;
        Forms.tickShadow(p);
        PathWeaponItem.tickTwoHanded(p);
        ClassType c = d.classType();
        if (c == null) return;
        float max = d.maxResource();
        // в тени энергия не копится, в полёте птицы не копится мана
        boolean noRegen = Forms.flyingBird(p) || (c == ClassType.TRICKSTER && Forms.inShadow(p));
        float manaRegen = (1.5F + d.level * 0.1F) * (Specs.is(d, ClassType.ENCHANTER, 2) ? 1.5F : 1F);
        if (!noRegen) switch (c.resource) {
            case MANA -> d.resource = Math.min(max, d.resource + manaRegen);
            case ENERGY -> d.resource = Math.min(max, d.resource + 5F);
            case RAGE -> {
                if (!Abilities.inCombat(p)) d.resource = Math.max(0, d.resource - 1.5F);
            }
        }
        if (d.resource != before) {
            dirty(p);
            sync(p);
        }
    }

    // ---------- вход/выход/возрождение ----------

    public static void onLogoutMode(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Abilities.setMode(p, false);
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PlayerData d = data(p);
        applyStats(p, d);
        sync(p);
        Forms.sendAllTo(p);
        if (!d.guideGiven) { // путеводитель — один раз, при первом входе
            d.guideGiven = true;
            dirty(p);
            ItemStack guide = Guide.create();
            if (!p.getInventory().add(guide)) p.drop(guide, false);
            p.sendSystemMessage(Component.translatable("realmclasses.msg.guide").withStyle(ChatFormatting.GOLD));
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Abilities.clearCooldowns(p);
            Forms.clear(p);
        }
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Forms.clear(p); // после смерти — снова в своём облике
        PlayerData d = data(p);
        applyStats(p, d);
        p.setHealth(p.getMaxHealth());
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        PlayerData d = data(p);
        PacketDistributor.sendToPlayer(p, new SyncPayload(d.cls, d.level, d.xp, PlayerData.xpNeeded(d.level),
                d.resource, d.maxResource(), Abilities.cooldownsLeft(p), d.unlocked, d.spec, d.trial, d.foxSkin, d.catSkin));
    }
}
