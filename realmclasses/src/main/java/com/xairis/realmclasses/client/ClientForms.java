package com.xairis.realmclasses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Облики друида на клиенте: вместо модели игрока рисуем зверя (лису, волка, медведя).
 * Для каждого игрока в облике держим «куклу» — сущность, которая повторяет его движения.
 */
public final class ClientForms {
    private static final Map<UUID, String> FORMS = new HashMap<>();
    private static final Map<UUID, LivingEntity> DOLLS = new HashMap<>();
    private static ClientLevel dollLevel;

    private ClientForms() {}

    /** Текущий облик игрока без окраса ("" — свой). */
    public static String formOf(UUID player) {
        String f = FORMS.getOrDefault(player, "");
        int i = f.indexOf(':');
        return i < 0 ? f : f.substring(0, i);
    }

    public static void set(UUID player, String form) {
        if (form.isEmpty()) FORMS.remove(player);
        else FORMS.put(player, form);
        DOLLS.remove(player); // пересоздастся с нужным видом
    }

    /**
     * Кукла для облика. wire — "fox:silver", "cat:siamese", "wolf"…
     * Окрасы лисы — из мода Fox Taming (его ручная лиса), без него — ванильная рыжая/снежная.
     */
    public static LivingEntity createDoll(ClientLevel level, String wire) {
        int sep = wire.indexOf(':');
        String form = sep < 0 ? wire : wire.substring(0, sep);
        String skin = sep < 0 ? "" : wire.substring(sep + 1);
        LivingEntity doll = null;
        try {
            switch (form) {
                case "fox" -> doll = createFox(level, skin);
                case "cat" -> doll = createCat(level, skin);
                case "wolf" -> doll = EntityType.WOLF.create(level, EntitySpawnReason.LOAD);
                case "bear" -> doll = EntityType.POLAR_BEAR.create(level, EntitySpawnReason.LOAD);
                case "bird" -> doll = EntityType.PARROT.create(level, EntitySpawnReason.LOAD);
                default -> { }
            }
        } catch (Throwable t) {
            doll = null;
        }
        if (doll != null && ("cat".equals(form) || "bird".equals(form))) { // большая кошка и большая птица
            var scale = doll.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
            if (scale != null) scale.setBaseValue("cat".equals(form) ? 1.8 : 2.2);
        }
        return doll;
    }

    private static LivingEntity createFox(ClientLevel level, String skin) {
        if (com.xairis.realmclasses.data.Skins.foxTamingLoaded()) {
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("foxtaming", "tamed_fox"));
            if (type != null && type != EntityType.PIG && type.create(level, EntitySpawnReason.LOAD) instanceof LivingEntity fox) {
                invoke(fox, "setSkin", skin.isEmpty() ? "red" : skin);
                return fox;
            }
        }
        var fox = EntityType.FOX.create(level, EntitySpawnReason.LOAD);
        if (fox != null && "snow".equals(skin)) invoke(fox, "setVariant", net.minecraft.world.entity.animal.Fox.Variant.SNOW);
        return fox;
    }

    private static LivingEntity createCat(ClientLevel level, String skin) {
        if (skin.isEmpty() || "ocelot".equals(skin)) return EntityType.OCELOT.create(level, EntitySpawnReason.LOAD);
        var cat = EntityType.CAT.create(level, EntitySpawnReason.LOAD);
        if (cat == null) return null;
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.CAT_VARIANT,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace(skin));
        level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.CAT_VARIANT).get(key)
                .ifPresent(holder -> invoke(cat, "setVariant", holder));
        return cat;
    }

    /** Вызов метода по имени (без жёсткой зависимости от Fox Taming и закрытых методов). */
    private static void invoke(Object target, String name, Object arg) {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isAssignableFrom(arg.getClass())) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(target, arg);
                    return;
                } catch (Exception ignored) {
                    return;
                }
            }
        }
    }

    /** Каждый тик куклы повторяют позицию, повороты и шаг своих игроков. */
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            FORMS.clear();
            DOLLS.clear();
            return;
        }
        if (mc.level != dollLevel) { // сменился мир — куклы старые
            DOLLS.clear();
            dollLevel = mc.level;
        }
        for (Map.Entry<UUID, String> en : FORMS.entrySet()) {
            Player p = mc.level.getPlayerByUUID(en.getKey());
            if (p == null) continue;
            LivingEntity doll = DOLLS.computeIfAbsent(en.getKey(), k -> createDoll(mc.level, en.getValue()));
            if (doll == null) continue;
            boolean first = doll.tickCount == 0;
            doll.setOldPosAndRot();
            doll.yBodyRotO = doll.yBodyRot;
            doll.yHeadRotO = doll.yHeadRot;
            doll.setPos(p.getX(), p.getY(), p.getZ());
            doll.setYRot(p.getYRot());
            doll.setXRot(p.getXRot());
            doll.yBodyRot = p.yBodyRot;
            doll.yHeadRot = p.yHeadRot;
            if (first) doll.setOldPosAndRot();
            doll.calculateEntityAnimation(false); // шаги лап
            doll.tickCount++;
        }
    }

    /** Вместо игрока в облике рисуем куклу-зверя. */
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        if (FORMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var state = e.getRenderState();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (UUID id : FORMS.keySet()) {
            Player p = mc.level.getPlayerByUUID(id);
            LivingEntity doll = DOLLS.get(id);
            if (p == null || doll == null) continue;
            Vec3 pos = p.getPosition(pt);
            if (Math.abs(pos.x - state.x) > 0.05 || Math.abs(pos.y - state.y) > 0.05 || Math.abs(pos.z - state.z) > 0.05) continue;
            e.setCanceled(true);
            // кошка в тени: чужие игроки её не видят, сам друид видит лишь лёгкую дымку
            if (p.isInvisible()) {
                if (p == mc.player && mc.level.random.nextInt(4) == 0)
                    mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, pos.x, pos.y + 0.4, pos.z, 0, 0.01, 0);
                return;
            }
            PoseStack pose = e.getPoseStack();
            mc.getEntityRenderDispatcher().render(doll, 0, 0, 0, pt, pose, e.getMultiBufferSource(), e.getPackedLight());
            return;
        }
    }
}
