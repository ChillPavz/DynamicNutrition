package com.chillpavz.dynamicnutrition.nutrition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

import com.chillpavz.dynamicnutrition.Constants;

/**
 * Loads {@code data/&lt;namespace&gt;/nutrition/*.json} into the explicit table.
 *
 * <p>Format is a flat map of item id to nutrient values:
 * <pre>
 * {
 *   "minecraft:carrot": { "carbohydrates": 7, "protein": 1, "vitamins": 27, "minerals": 6 }
 * }
 * </pre>
 *
 * <p>Files override each other per ITEM rather than per file, which is what a pack author expects:
 * adding one food should not require restating the other forty. When an item is listed in more than
 * one file, this mod's own namespace is applied first and every other namespace after it, in id
 * order, so a pack's {@code data/mypack/nutrition/food.json} reliably beats the built-in
 * {@code vanilla.json}. (Two files at the SAME path are already settled by pack order before this
 * point: only the top one arrives here.)
 *
 * <p>Unknown item ids and unknown nutrient names are SKIPPED WITH A WARNING rather than failing the
 * load. A pack that mentions a food from a mod the player has not installed is the normal case, not
 * an error, and refusing the whole file over one line would take the other thirty-nine down with it.
 */
public class NutritionDataLoader extends SimpleJsonResourceReloadListener<Map<String, Map<String, Integer>>> {

    public static final Identifier ID =
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "nutrition");

    private static final Codec<Map<String, Map<String, Integer>>> CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.INT));

    private final NutritionTable table;

    public NutritionDataLoader(NutritionTable table) {
        super(CODEC, FileToIdConverter.json("nutrition"));
        this.table = table;
    }

    @Override
    protected void apply(Map<Identifier, Map<String, Map<String, Integer>>> files,
                         ResourceManager manager, ProfilerFiller profiler) {
        Map<Item, NutritionValues> out = new HashMap<>();
        int unknownItems = 0;
        int unknownNutrients = 0;

        int overridden = 0;
        for (Map.Entry<Identifier, Map<String, Map<String, Integer>>> file : applyOrder(files)) {
            for (Map.Entry<String, Map<String, Integer>> entry : file.getValue().entrySet()) {
                Identifier itemId = Identifier.tryParse(entry.getKey());
                if (itemId == null) {
                    Constants.LOG.warn("{}: {} is not a valid item id", file.getKey(), entry.getKey());
                    continue;
                }
                // BLOCK and ITEM are DEFAULTED registries: an absent id resolves to AIR, not null.
                // Checking containsKey first is the only correct way to ask, and getting it wrong
                // maps air itself to a nutrition value, which in a food lookup reads as the mod
                // firing constantly rather than as a lookup bug.
                if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                    unknownItems++;
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.getValue(itemId);

                Map<Nutrient, Integer> values = new LinkedHashMap<>();
                for (Map.Entry<String, Integer> pair : entry.getValue().entrySet()) {
                    Nutrient nutrient = Nutrients.byName(pair.getKey());
                    if (nutrient == null) {
                        unknownNutrients++;
                        Constants.LOG.warn("{}: {} names unknown nutrient '{}'",
                                file.getKey(), itemId, pair.getKey());
                        continue;
                    }
                    values.put(nutrient, pair.getValue());
                }
                NutritionValues resolved = NutritionValues.of(values);
                if (!resolved.isEmpty() && out.put(item, resolved) != null) {
                    overridden++;
                }
            }
        }

        if (overridden > 0) {
            Constants.LOG.info("{} nutrition entries replaced an entry from an earlier file", overridden);
        }
        if (unknownItems > 0) {
            Constants.LOG.info("Skipped {} nutrition entries for items that are not installed",
                    unknownItems);
        }
        if (unknownNutrients > 0) {
            Constants.LOG.warn("Skipped {} entries naming a nutrient this mod does not track",
                    unknownNutrients);
        }
        table.setExplicit(out);
    }

    /** Files in {@link NutritionFileOrder} order: the last one to list an item wins (issue #5). */
    static <V> List<Map.Entry<Identifier, V>> applyOrder(Map<Identifier, V> files) {
        List<Map.Entry<Identifier, V>> ordered = new ArrayList<>(files.entrySet());
        ordered.sort(Comparator.comparing(e -> e.getKey().toString(), NutritionFileOrder.ORDER));
        return ordered;
    }
}
