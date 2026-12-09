package com.chillpavz.dynamicnutrition.nutrition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The food browser's rules that are not drawing: a food's fixed score and the order of the mod list.
 * Kept apart from the screen so every band shares one copy.
 */
public final class FoodBrowse {

    /** The namespace that always heads the mod list. */
    public static final String VANILLA = "minecraft";

    private FoodBrowse() {
    }

    /**
     * A whole food's worth, the same for every player: the sum of its five nutrients over a hundred.
     * A big stew lands near 1, an apple near 0.2.
     */
    public static float score(int[] amounts) {
        int sum = 0;
        for (int amount : amounts) {
            sum += Math.max(0, amount);
        }
        return sum / 100.0F;
    }

    /** Two decimals, with a dot in every language, so the column lines up. */
    public static String format(float score) {
        return String.format(Locale.ROOT, "%.2f", score);
    }

    /**
     * The namespaces of the drop-down: Minecraft first, then the rest by the name the player reads,
     * case ignored, the namespace breaking ties.
     *
     * @param names display name per namespace
     */
    public static List<String> orderMods(Map<String, String> names) {
        List<String> out = new ArrayList<>(names.keySet());
        out.sort(Comparator.comparing((String ns) -> !VANILLA.equals(ns))
                .thenComparing(ns -> names.get(ns).toLowerCase(Locale.ROOT))
                .thenComparing(ns -> ns));
        return out;
    }
}
