package com.xairis.realmclasses.client;

import com.xairis.realmclasses.network.SyncPayload;
import net.minecraft.client.Minecraft;

/** Последние данные о классе и навыках, присланные сервером. */
public final class ClientState {
    public static SyncPayload data;
    /** Игровой тик, когда пришли данные (для отсчёта перезарядки). */
    public static long syncTime;

    private ClientState() {}

    public static void onSync(SyncPayload p) {
        data = p;
        Minecraft mc = Minecraft.getInstance();
        syncTime = mc.level != null ? mc.level.getGameTime() : 0;
    }

    public static int cooldownLeft(int slot) {
        if (data == null || data.cooldowns().length <= slot) return 0;
        Minecraft mc = Minecraft.getInstance();
        long passed = mc.level != null ? mc.level.getGameTime() - syncTime : 0;
        return (int) Math.max(0, data.cooldowns()[slot] - passed);
    }

    /** Осколков лазурита в инвентаре игрока. */
    public static int shards() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var s = inv.getItem(i);
            if (s.is(com.xairis.realmclasses.ModItems.LAPIS_SHARD.get())) n += s.getCount();
        }
        return n;
    }
}
