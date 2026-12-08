package com.chillpavz.dynamicnutrition.nutrition;

import java.util.Comparator;

import com.chillpavz.dynamicnutrition.Constants;

/**
 * The order {@code data/<namespace>/nutrition/*.json} files are applied in, so the LAST file that
 * lists an item wins: this mod's own namespace first, then every other namespace, each group sorted
 * by file id. A pack's {@code data/mypack/nutrition/food.json} therefore always beats the built-in
 * {@code data/dynamicnutrition/nutrition/vanilla.json}. Before 4.0.0 the files were applied in hash
 * map order, so which file won an item listed twice depended on id hashes.
 *
 * <p>Works on the id's text ({@code namespace:path}) so it is the same on every band, whatever the
 * id class is called there.
 */
public final class NutritionFileOrder {

    /** Compares file ids written as {@code namespace:path}. */
    public static final Comparator<String> ORDER = Comparator
            .comparing((String id) -> !Constants.MOD_ID.equals(namespace(id)))
            .thenComparing(Comparator.naturalOrder());

    private NutritionFileOrder() {
    }

    static String namespace(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }
}
