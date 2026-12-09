package com.chillpavz.dynamicnutrition.nutrition;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.chillpavz.dynamicnutrition.Constants;
import com.chillpavz.dynamicnutrition.platform.Services;

/**
 * Recipes a mod keeps outside the game's recipe manager, so the walk can still see what its dishes
 * are made of.
 *
 * <p>Expanded Foodsystem's eight cooking stations hold their recipes as plain records in static
 * lists, each behind a public {@code getRecipes()} on a {@code *RecipeHelper}. The game's recipe
 * manager never sees them, so without this every station dish fell back to its name, and a dish made
 * from another dish got nothing. Its drying rack and mortar keep theirs in code instead: a static
 * list of the items they take and a {@code getResult(ItemStack)} on the block entity. The classes,
 * accessors and helpers are the same in every build of it this band covers, and none of the names
 * here is remapped by a loader. Each station is read on its own: one that fails is skipped with one
 * log line, and the others still count.
 */
public final class StationRecipes {

    /** One station recipe: the namespace it counts under, what it makes, what it uses up. */
    public record Made(String namespace, Item output, List<Item> inputs, boolean cooked) {
    }

    private static final String MOD = "expandedfoodsystem";
    private static final String PACKAGE = "com.mki.expandedfoodsystem.recipe.";

    /**
     * Each station: its helper, the accessors that give its ingredients, and whether it cooks one
     * food the way a smoker or campfire does (which earns the cooked bonus). The blender's
     * container and the cutting board's tool are kept, not eaten, so they are not read.
     */
    private static final Station[] STATIONS = {
            new Station("CookingPotRecipeHelper", false, "foodIngredients", "spiceIngredients"),
            new Station("OvenRecipeHelper", false, "ingredients"),
            new Station("FermentationRecipeHelper", false, "ingredients"),
            new Station("BlenderRecipeHelper", false, "ingredients"),
            new Station("FryingPanRecipeHelper", true, "input"),
            new Station("GrillRecipeHelper", true, "input"),
            new Station("CuttingBoardRecipeHelper", false, "input"),
            new Station("ChillingRecipeHelper", false, "input"),
    };

    private record Station(String helper, boolean cooked, String... inputs) {
    }

    /**
     * Stations that map one item to one result in code: the block entity, the static method listing
     * what it takes, and whether that method asks if Wild Creatures is installed (its inputs then).
     */
    private static final Mapped[] MAPPED = {
            new Mapped("DryingRackBlockEntity", "getDryableInputs", true),
            new Mapped("MortarBlockEntity", "getGrindableInputs", false),
    };

    private record Mapped(String entity, String inputs, boolean wild) {
    }

    private static final String ENTITIES = "com.mki.expandedfoodsystem.blockentity.";
    private static final String WILD = "com.mki.expandedfoodsystem.compat.WildCreaturesCompat";

    private static volatile boolean reported;

    private StationRecipes() {
    }

    /**
     * Every station recipe of every supported mod that is installed, by what it makes. Empty when
     * none is installed. Read fresh each call (the recipe index calls it once per build); never throws.
     */
    public static Map<Item, List<Made>> byOutput() {
        if (!isLoaded(MOD)) {
            return Collections.emptyMap();
        }
        Map<Item, List<Made>> index = new HashMap<>();
        int count = 0;
        List<String> failed = new ArrayList<>();
        for (Station station : STATIONS) {
            try {
                List<Made> read = read(station);
                for (Made made : read) {
                    index.computeIfAbsent(made.output(), k -> new ArrayList<>()).add(made);
                }
                count += read.size();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                failed.add(station.helper() + " (" + e + ")");
            }
        }
        for (Mapped station : MAPPED) {
            try {
                List<Made> read = read(station);
                for (Made made : read) {
                    index.computeIfAbsent(made.output(), k -> new ArrayList<>()).add(made);
                }
                count += read.size();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                failed.add(station.entity() + " (" + e + ")");
            }
        }
        int stations = STATIONS.length + MAPPED.length;
        if (!reported) {
            reported = true;
            Constants.LOG.info("Read {} Expanded Foodsystem station recipes from {} of {} stations",
                    count, stations - failed.size(), stations);
            if (!failed.isEmpty()) {
                Constants.LOG.warn("Could not read these Expanded Foodsystem stations, their dishes "
                        + "fall back to their names: {}", String.join(", ", failed));
            }
        }
        return index;
    }

    private static boolean isLoaded(String mod) {
        try {
            return Services.PLATFORM.isModLoaded(mod);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private static List<Made> read(Station station) throws ReflectiveOperationException {
        Class<?> helper = Class.forName(PACKAGE + station.helper());
        Object list = helper.getMethod("getRecipes").invoke(null);
        List<Made> found = new ArrayList<>();
        if (!(list instanceof List<?> recipes)) {
            return found;
        }
        Method output = null;
        Method[] inputs = null;
        for (Object recipe : recipes) {
            if (recipe == null) {
                continue;
            }
            if (output == null) {
                output = recipe.getClass().getMethod("output");
                inputs = new Method[station.inputs().length];
                for (int i = 0; i < inputs.length; i++) {
                    inputs[i] = recipe.getClass().getMethod(station.inputs()[i]);
                }
            }
            if (!(output.invoke(recipe) instanceof Item made)) {
                continue;
            }
            List<Item> uses = new ArrayList<>();
            for (Method input : inputs) {
                add(input.invoke(recipe), uses);
            }
            if (!uses.isEmpty()) {
                found.add(new Made(MOD, made, List.copyOf(uses), station.cooked()));
            }
        }
        return found;
    }

    private static List<Made> read(Mapped station) throws ReflectiveOperationException {
        Class<?> entity = Class.forName(ENTITIES + station.entity());
        Object list;
        if (station.wild()) {
            boolean wild = Boolean.TRUE.equals(Class.forName(WILD).getMethod("isLoaded").invoke(null));
            list = entity.getMethod(station.inputs(), boolean.class).invoke(null, wild);
        } else {
            list = entity.getMethod(station.inputs()).invoke(null);
        }
        Method result = entity.getMethod("getResult", ItemStack.class);
        List<Made> found = new ArrayList<>();
        if (!(list instanceof List<?> inputs)) {
            return found;
        }
        for (Object input : inputs) {
            if (!(input instanceof Item item)) {
                continue;
            }
            if (result.invoke(null, new ItemStack(item)) instanceof ItemStack out && !out.isEmpty()
                    && out.getItem() != item) {
                found.add(new Made(MOD, out.getItem(), List.of(item), false));
            }
        }
        return found;
    }

    /** An accessor gives one item or a list of them; anything else adds nothing. */
    private static void add(Object value, List<Item> sink) {
        if (value instanceof Item item) {
            sink.add(item);
        } else if (value instanceof List<?> list) {
            for (Object each : list) {
                if (each instanceof Item item) {
                    sink.add(item);
                }
            }
        }
    }
}
