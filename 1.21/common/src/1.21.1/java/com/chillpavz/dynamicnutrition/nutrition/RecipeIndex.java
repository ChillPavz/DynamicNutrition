package com.chillpavz.dynamicnutrition.nutrition;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;

import com.chillpavz.dynamicnutrition.Constants;

/**
 * Inverse recipe index: output {@link Item} to the recipes that produce it.
 *
 * <p><b>Why this class exists rather than a scan.</b> The obvious implementation of "what is this
 * food made of" walks every recipe in the game looking for one whose output matches. In a large
 * modpack that is tens of thousands of recipes per uncached lookup, and the lookups are triggered by
 * JEI, REI or EMI indexing every item's tooltip at once on first login. Mods of this kind have
 * shipped that, and the symptom is a multi-second to multi-minute hang on first join, reported as
 * the mod being broken. The index is built once and reused.
 *
 * <p><b>Staleness is detected by IDENTITY, not by a callback.</b> A {@code /reload} or a world
 * change gives the level a new {@link RecipeManager} instance, so comparing the instance the index
 * was built from against the current one is a complete and callback-free staleness check.
 *
 * <p>The whole class is server-side by construction: {@code Level.recipeAccess()} returns the narrow
 * {@code RecipeAccess} interface, which cannot enumerate anything. Only {@code ServerLevel} narrows
 * the return type to {@link RecipeManager}, which is where {@code getRecipes()} lives.
 */
public final class RecipeIndex {

    private Map<Item, List<RecipeHolder<?>>> byOutput = null;
    private Object builtFrom = null;
    /** Recipes kept outside the recipe manager (Expanded Foodsystem's stations), by output. */
    private Map<Item, List<StationRecipes.Made>> stations = Map.of();

    /** Recipes producing this item, empty if none. Builds or rebuilds the index as needed. */
    public List<RecipeHolder<?>> recipesFor(ServerLevel level, Item item) {
        RecipeManager manager = level.getRecipeManager();
        if (byOutput == null || builtFrom != manager) {
            build(manager, level.registryAccess());
        }
        List<RecipeHolder<?>> found = byOutput.get(item);
        return found != null ? found : Collections.emptyList();
    }

    /**
     * Station recipes producing this item, empty if none. Read again with every index build, so a
     * reload or a new world sees the same lists the recipes do.
     */
    public List<StationRecipes.Made> stationsFor(ServerLevel level, Item item) {
        recipesFor(level, item);
        return stations.getOrDefault(item, List.of());
    }

    private void build(RecipeManager manager, HolderLookup.Provider registries) {
        long start = System.currentTimeMillis();
        Map<Item, List<RecipeHolder<?>>> index = new HashMap<>();
        Set<Item> outputs = new HashSet<>();
        int skipped = 0;

        for (RecipeHolder<?> holder : manager.getRecipes()) {
            outputs.clear();
            try {
                // One result per recipe on this band. The 26.x recipe display tree, with several
                // possible results, arrived at 1.21.2.
                ItemStack result = holder.value().getResultItem(registries);
                if (result != null && !result.isEmpty()) {
                    outputs.add(result.getItem());
                }
                // A recipe that makes a fluid (Create's mixer making cream frosting) is filed under
                // the fluid's bucket too, or the bucket only knows the recipe that fills it.
                for (Object fluid : RecipeFluids.fluidResultsOf(holder.value())) {
                    if (fluid instanceof Fluid f) {
                        Item bucket = f.getBucket();
                        if (bucket != null && bucket != Items.AIR && bucket != Items.BUCKET) {
                            outputs.add(bucket);
                        }
                    }
                }
            } catch (Throwable t) {
                // Some modded recipes throw from getResultItem outside a crafting context. Skipping the
                // offender is right; letting it abort the build would lose the whole index and
                // silently disable derivation for every food in the game.
                skipped++;
                continue;
            }
            for (Item out : outputs) {
                index.computeIfAbsent(out, k -> new java.util.ArrayList<>()).add(holder);
            }
        }

        // The recipe manager hands recipes back in hash order, which can differ between two runs of
        // the same pack, and the walk takes the first recipe that answers. Sorted by id, every run of
        // a pack gives the same values.
        for (List<RecipeHolder<?>> recipes : index.values()) {
            recipes.sort(java.util.Comparator.comparing((RecipeHolder<?> r) -> r.id().toString()));
        }

        byOutput = index;
        builtFrom = manager;
        stations = StationRecipes.byOutput();
        Constants.LOG.info("Built recipe output index: {} items, {} ms{}",
                index.size(), System.currentTimeMillis() - start,
                skipped > 0 ? ", skipped " + skipped + " recipes that threw from getResultItem()" : "");
    }

    /** Drop the index. Called on server stop so nothing holds a dead RecipeManager. */
    public void clear() {
        byOutput = null;
        builtFrom = null;
        stations = Map.of();
    }

    /** Whether an index is currently built, for diagnostics and the audit. */
    public boolean isBuilt() {
        return byOutput != null;
    }

    public int size() {
        return byOutput == null ? 0 : byOutput.size();
    }
}
