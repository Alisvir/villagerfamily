package com.xairis.foxtaming;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Fox;

import java.util.UUID;

/**
 * Окрасы лис. Текстуры (кроме red и snow) взяты из мода Vulpine (TalonFloof, лицензия MIT)
 * и лежат в assets/foxtaming/textures/entity/fox/.
 *
 * Окрас дикой лисы вычисляется из её UUID: он одинаков на сервере и клиенте,
 * сохраняется сам собой и не требует синхронизации.
 */
public final class FoxSkins {
    public static final String RED = "red";
    public static final String SNOW = "snow";

    private record W(String skin, int weight) {}

    /** Редкие «волшебные» окрасы — встречаются у любых лис. */
    private static final W[] RARE = {
            new W("albino", 2), new W("pink", 1), new W("talon", 1),
            new W("nether", 1), new W("soul", 1), new W("sculk", 1), new W("ender", 1),
            new W("skeleton", 1), new W("zombie", 1), new W("zombified", 1)
    };

    /** Рыжие лисы (тайга, леса). */
    private static final W[] FROM_RED = concat(new W[]{
            new W(RED, 25), new W("red2", 12), new W("cross", 10), new W("silver", 8),
            new W("gray", 8), new W("gray2", 8), new W("black", 5), new W("fennec", 3)
    }, RARE);

    /** Снежные лисы (заснеженная тайга). */
    private static final W[] FROM_SNOW = concat(new W[]{
            new W(SNOW, 25), new W("polar", 15), new W("blue", 10), new W("silver", 8)
    }, RARE);

    private FoxSkins() {}

    /** Окрас конкретной дикой лисы. */
    public static String forFox(Fox fox) {
        return forUuid(fox.getUUID(), fox.getVariant() == Fox.Variant.SNOW);
    }

    public static String forUuid(UUID uuid, boolean snow) {
        RandomSource r = RandomSource.create(uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits());
        return pick(snow ? FROM_SNOW : FROM_RED, r);
    }

    public static String random(boolean snow, RandomSource r) {
        return pick(snow ? FROM_SNOW : FROM_RED, r);
    }

    private static String pick(W[] pool, RandomSource r) {
        int total = 0;
        for (W w : pool) total += w.weight;
        int n = r.nextInt(total);
        for (W w : pool) {
            n -= w.weight;
            if (n < 0) return w.skin;
        }
        return pool[0].skin;
    }

    private static W[] concat(W[] a, W[] b) {
        W[] out = new W[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}
