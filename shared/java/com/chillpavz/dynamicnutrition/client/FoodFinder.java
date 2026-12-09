package com.chillpavz.dynamicnutrition.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.chillpavz.dynamicnutrition.Constants;
import com.chillpavz.dynamicnutrition.DynamicNutrition;
import com.chillpavz.dynamicnutrition.config.NutritionConfig;
import com.chillpavz.dynamicnutrition.nutrition.FoodBrowse;
import com.chillpavz.dynamicnutrition.nutrition.FoodRanking;
import com.chillpavz.dynamicnutrition.nutrition.MealHistory;
import com.chillpavz.dynamicnutrition.nutrition.Nutrient;
import com.chillpavz.dynamicnutrition.nutrition.Nutrients;
import com.chillpavz.dynamicnutrition.nutrition.NutritionTable;
import com.chillpavz.dynamicnutrition.nutrition.NutritionValues;
import com.chillpavz.dynamicnutrition.platform.Services;
import com.chillpavz.dynamicnutrition.player.PlayerNutrition;

/**
 * The food finder, once for every band: which foods have what, and which the player should eat next.
 *
 * <p>With a nutrient picked the list is that nutrient, most first. With none, which is how the
 * question mark opens it, the list is what this player should eat next.
 *
 * <p>Everything a band draws differently goes through {@link Painter}, implemented by that band's
 * {@code FoodFinderScreen}, which also forwards input. The list comes from the synced table, so it
 * covers what the tooltips cover, and it is rebuilt only when a filter, the table or the bars
 * change: a pack can hold thousands of foods, and this runs inside a frame.
 *
 * <p>The same class is the food browser ({@link #browser}): every food of one mod, picked from a
 * drop-down, sorted by a fixed score, with the search beside the drop-down and no nutrient chips.
 */
public final class FoodFinder {

    /** The drawing a band has to supply. Colours are ARGB. */
    public interface Painter {
        void panel(int x, int y, int w, int h);

        void text(Component text, int x, int y, int colour);

        void item(ItemStack stack, int x, int y);

        void fill(int x0, int y0, int x1, int y1, int colour);

        void tooltip(List<Component> lines, int x, int y);
    }

    private record Row(Item item, ItemStack stack, Component name, String search, int[] values,
                       float score, boolean harmful, boolean unvalued) {
    }

    private static final String KEY = "screen." + Constants.MOD_ID + ".finder.";

    private static final int MAX_W = 270;
    private static final int MAX_H = 240;
    private static final int PAD = 8;
    private static final int GAP = 4;
    private static final int CHIP = 20;
    private static final int CONTROL_H = 16;
    private static final int ROW_H = 18;
    private static final int ICON = 16;
    private static final int PIP_W = 3;
    private static final int PIP_GAP = 1;
    private static final int PIP_H = 14;
    private static final int SCROLLBAR_W = 3;
    private static final int DROP_W = 110;
    private static final int DROP_ENTRY_H = 12;

    /** Row text, centred on what is drawn: glyphs are seven pixels tall in a nine pixel line. */
    private static final int TEXT_IN_ROW = (ROW_H - 7) / 2;

    /** A thin bar is hard to hit, so a click this close counts. */
    private static final int SCROLLBAR_REACH = 2;

    private static final int TEXT = 0xFF3F3F3F;
    private static final int TEXT_HARMFUL = 0xFFB02020;
    private static final int HOVER = 0x30000000;
    private static final int SELECTED = 0x60FFFFFF;
    private static final int PIP_TRACK = 0x30000000;
    private static final int TEXT_UNVALUED = 0xFF8A8A8A;
    private static final int FIELD_BORDER = 0xFFA0A0A0;
    private static final int FIELD = 0xFF000000;
    private static final int FIELD_TEXT = 0xFFE0E0E0;
    private static final int FIELD_PICKED = 0xFFFFFF55;
    private static final int FIELD_HOVER = 0x40FFFFFF;

    private final Consumer<AbstractWidget> widgets;
    private final boolean browser;
    private Nutrient nutrient;
    private String search = "";

    private int left;
    private int top;
    private int width;
    private int height;
    private int chipsY;
    private int listY;
    private int visibleRows;
    private int scroll;
    private EditBox searchBox;
    private boolean dragging;

    /** The browser's mod list in drop-down order, the namespace shown, and the open drop-down. */
    private List<String> mods = List.of();
    private String mod;
    private boolean dropOpen;
    private int dropScroll;

    private final List<Row> rows = new ArrayList<>();
    private int builtGeneration = -1;
    private int builtLevels;
    private boolean stale = true;

    /**
     * @param nutrient the bar the player came from, or null for every nutrient
     * @param widgets  adds a widget to the screen
     */
    public FoodFinder(Nutrient nutrient, Consumer<AbstractWidget> widgets) {
        this(nutrient, widgets, false);
    }

    private FoodFinder(Nutrient nutrient, Consumer<AbstractWidget> widgets, boolean browser) {
        this.nutrient = nutrient;
        this.widgets = widgets;
        this.browser = browser;
    }

    /** The food browser: one mod's foods at a time, by fixed score. */
    public static FoodFinder browser(Consumer<AbstractWidget> widgets) {
        return new FoodFinder(null, widgets, true);
    }

    /** Called from the screen's init, and so again on every resize. */
    public void layout(int screenW, int screenH, Font font) {
        width = Math.min(MAX_W, screenW - 2 * PAD);
        int headerH = PAD + font.lineHeight + GAP + CHIP + GAP;
        visibleRows = Math.max(1, (Math.min(MAX_H, screenH - 2 * PAD) - headerH - PAD) / ROW_H);
        // The panel fits its rows, so no strip of empty panel is left under the list.
        height = headerH + visibleRows * ROW_H + PAD;
        left = (screenW - width) / 2;
        top = (screenH - height) / 2;
        chipsY = top + PAD + font.lineHeight + GAP;
        listY = chipsY + CHIP + GAP;

        // One row: the search, taking what the nutrients (or the browser's drop-down) leave of it.
        int searchEnd = browser ? dropX() : chipX(0);
        searchBox = new EditBox(font, left + PAD, chipsY + (CHIP - CONTROL_H) / 2,
                searchEnd - GAP - (left + PAD), CONTROL_H, Component.translatable(KEY + "search"));
        searchBox.setHint(Component.translatable(KEY + "search"));
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value.toLowerCase(Locale.ROOT);
            stale = true;
        });
        widgets.accept(searchBox);
        scroll = Math.min(scroll, maxScroll());
    }

    /** The content's top left corner, where a screen puts its back arrow. */
    public int left() {
        return left + PAD;
    }

    public int top() {
        return top + PAD;
    }

    public int right() {
        return left + width - PAD;
    }

    /** Back to what this player should eat next, from the star. */
    public void showBest() {
        nutrient = null;
        stale = true;
        scroll = 0;
    }

    public boolean showingBest() {
        return nutrient == null;
    }

    /** True while the player is typing, so a key that would close the screen goes to the box. */
    public boolean typing() {
        return searchBox != null && searchBox.isFocused();
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - visibleRows);
    }

    private PlayerNutrition nutrition() {
        Player player = Minecraft.getInstance().player;
        return player == null ? null : Services.STORAGE.get(player);
    }

    /** A fingerprint of the bars, so "best" reorders when the player eats and at no other time. */
    private static int levelsHash(PlayerNutrition nutrition) {
        int hash = nutrition.meals().hashCode();
        for (Nutrient n : Nutrients.all()) {
            hash = 31 * hash + nutrition.display(n);
        }
        return hash;
    }

    private void rebuildIfStale() {
        if (browser) {
            rebuildBrowserIfStale();
            return;
        }
        PlayerNutrition nutrition = nutrition();
        int generation = DynamicNutrition.table().generation();
        int levels = nutrition == null ? 0 : levelsHash(nutrition);
        if (!stale && generation == builtGeneration && levels == builtLevels) {
            return;
        }
        stale = false;
        builtGeneration = generation;
        builtLevels = levels;
        rows.clear();

        List<Nutrient> all = List.copyOf(Nutrients.all());
        float[] current = new float[all.size()];
        float[] targets = new float[all.size()];
        for (int i = 0; i < all.size(); i++) {
            current[i] = nutrition == null ? 0.0F : nutrition.display(all.get(i));
            targets[i] = all.get(i).targetLow();
        }
        for (Map.Entry<Item, NutritionValues> entry : DynamicNutrition.table().snapshot().entrySet()) {
            Item item = entry.getKey();
            NutritionValues values = entry.getValue();
            if (values.isEmpty() || (nutrient != null && values.get(nutrient) <= 0)) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            Component name = stack.getHoverName();
            String lower = name.getString().toLowerCase(Locale.ROOT);
            if (!search.isEmpty() && !lower.contains(search)) {
                continue;
            }
            int[] amounts = new int[all.size()];
            for (int i = 0; i < amounts.length; i++) {
                amounts[i] = values.get(all.get(i));
            }
            float multiplier = nutrition == null ? 1.0F : MealHistory.multiplier(nutrition.meals(), item);
            rows.add(new Row(item, stack, name, lower, amounts,
                    FoodRanking.score(current, targets, amounts, multiplier, PlayerNutrition.MAX),
                    FoodHarm.isHarmful(stack), false));
        }
        rows.sort(comparator(all));
        scroll = Math.min(scroll, maxScroll());
    }

    /**
     * Every food of the picked mod, from the item registry, so a food the table holds no values for
     * can still be listed when the setting asks for it. Foods are what the export counts as foods.
     */
    private void rebuildBrowserIfStale() {
        int generation = DynamicNutrition.table().generation();
        if (!stale && generation == builtGeneration) {
            return;
        }
        stale = false;
        builtGeneration = generation;
        rows.clear();

        List<Nutrient> all = List.copyOf(Nutrients.all());
        Map<Item, NutritionValues> table = DynamicNutrition.table().snapshot();
        Map<String, String> names = new HashMap<>();
        List<Item> foods = new ArrayList<>();
        List<String> namespaces = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            try {
                if (!NutritionTable.isEdible(item)) {
                    continue;
                }
                NutritionValues values = table.get(item);
                if ((values == null || values.isEmpty()) && !NutritionConfig.browserUnvaluedFoods) {
                    continue;
                }
                String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
                names.computeIfAbsent(namespace, ModNames::of);
                foods.add(item);
                namespaces.add(namespace);
            } catch (RuntimeException | LinkageError e) {
                // One odd item must not empty the browser; FoodHarm logs the same kind of failure.
            }
        }
        mods = FoodBrowse.orderMods(names);
        if (mod == null || !mods.contains(mod)) {
            mod = mods.isEmpty() ? null : mods.get(0);
        }
        for (int f = 0; f < foods.size(); f++) {
            if (!namespaces.get(f).equals(mod)) {
                continue;
            }
            Item item = foods.get(f);
            ItemStack stack = new ItemStack(item);
            Component name = stack.getHoverName();
            String lower = name.getString().toLowerCase(Locale.ROOT);
            if (!search.isEmpty() && !lower.contains(search)) {
                continue;
            }
            NutritionValues values = table.get(item);
            boolean unvalued = values == null || values.isEmpty();
            int[] amounts = new int[all.size()];
            for (int i = 0; i < amounts.length && !unvalued; i++) {
                amounts[i] = values.get(all.get(i));
            }
            rows.add(new Row(item, stack, name, lower, amounts, unvalued ? 0.0F : FoodBrowse.score(amounts),
                    FoodHarm.isHarmful(stack), unvalued));
        }
        // Valued foods by score, best first; the unvalued ones after them, by name.
        rows.sort(Comparator.comparing(Row::unvalued).thenComparingDouble((Row r) -> -r.score())
                .thenComparing(Row::search));
        scroll = Math.min(scroll, maxScroll());
        dropScroll = Math.min(dropScroll, Math.max(0, mods.size() - dropEntries()));
    }

    /** The mods in the drop-down, in order: Minecraft, then A to Z. Empty outside the browser. */
    public List<String> mods() {
        rebuildIfStale();
        return mods;
    }

    /** The namespace the browser shows, or null when no food is listed at all. */
    public String mod() {
        rebuildIfStale();
        return mod;
    }

    /** Shows this mod's foods, as picking it from the drop-down does. */
    public void pickMod(String namespace) {
        mod = namespace;
        dropOpen = false;
        stale = true;
        scroll = 0;
    }

    /**
     * What the list holds, top to bottom, one line per food: its id, then its score, or
     * {@code unvalued}. For logs and checks; drawing does not use it.
     */
    public List<String> listing() {
        rebuildIfStale();
        List<String> out = new ArrayList<>();
        for (Row row : rows) {
            out.add(BuiltInRegistries.ITEM.getKey(row.item()) + " "
                    + (row.unvalued() ? "unvalued" : FoodBrowse.format(row.score())));
        }
        return out;
    }

    private Comparator<Row> comparator(List<Nutrient> all) {
        Comparator<Row> byName = Comparator.comparing(Row::search);
        if (nutrient == null) {
            return Comparator.comparingDouble((Row r) -> -r.score()).thenComparing(byName);
        }
        int index = all.indexOf(nutrient);
        return Comparator.comparingInt((Row r) -> -r.values()[index]).thenComparing(byName);
    }

    private static int colour(Nutrient nutrient) {
        return switch (nutrient.name()) {
            case "carbohydrates" -> 0xFFCC6600;
            case "protein" -> 0xFFB20000;
            case "fat" -> 0xFFD8D800;
            case "vitamins" -> 0xFF00C800;
            case "minerals" -> 0xFF0051F2;
            default -> 0xFF808080;
        };
    }

    /** The nutrients sit at the right of the row, the last one against the panel's margin. */
    private int chipX(int index) {
        return left + width - PAD - (Nutrients.count() - index) * CHIP - (Nutrients.count() - 1 - index) * GAP;
    }

    private int chipAt(double mouseX, double mouseY) {
        if (mouseY < chipsY || mouseY >= chipsY + CHIP) {
            return -1;
        }
        for (int i = 0; i < Nutrients.count(); i++) {
            if (mouseX >= chipX(i) && mouseX < chipX(i) + CHIP) {
                return i;
            }
        }
        return -1;
    }

    private int rowAt(double mouseX, double mouseY) {
        if (dropOpen && dropEntryAt(mouseX, mouseY) != -2) {
            return -1;
        }
        if (mouseX < left + PAD || mouseX >= scrollbarX() - GAP || mouseY < listY) {
            return -1;
        }
        int index = ((int) mouseY - listY) / ROW_H;
        return index < visibleRows && scroll + index < rows.size() ? scroll + index : -1;
    }

    /** The whole screen. Bands call this where their panel has to be drawn. */
    public void draw(Painter paint, Font font, Component title, int mouseX, int mouseY) {
        rebuildIfStale();
        paint.panel(left, top, width, height);
        paint.text(title, left + (width - font.width(title)) / 2, top + PAD, TEXT);

        PlayerNutrition nutrition = nutrition();
        int index = 0;
        int hoveredChip = browser ? -1 : chipAt(mouseX, mouseY);
        int hoveredRow = rowAt(mouseX, mouseY);
        Player player = Minecraft.getInstance().player;
        NutritionValues meal = hoveredRow >= 0 && player != null && NutritionConfig.mealPreviewEnabled
                ? MealPreview.of(player, rows.get(hoveredRow).item()) : MealPreview.held(player);
        if (!browser) {
            for (Nutrient n : Nutrients.all()) {
                drawChip(paint, n, index, nutrition, hoveredChip == index, meal.get(n));
                index++;
            }
        }

        for (int i = 0; i < visibleRows && scroll + i < rows.size(); i++) {
            drawRow(paint, font, rows.get(scroll + i), listY + i * ROW_H, scroll + i == hoveredRow);
        }
        if (rows.isEmpty()) {
            Component none = Component.translatable(KEY + "none");
            paint.text(none, left + (width - font.width(none)) / 2, listY + GAP, TEXT);
        }
        drawScrollbar(paint);
        if (browser) {
            drawDropDown(paint, font, mouseX, mouseY);
        }

        String fullName = browser ? cutModName(font, mouseX, mouseY) : null;
        if (fullName != null) {
            paint.tooltip(List.of(Component.literal(fullName)), mouseX, mouseY);
        } else if (hoveredRow >= 0 && NutritionConfig.finderTooltipsEnabled) {
            paint.tooltip(Screen.getTooltipFromItem(Minecraft.getInstance(), rows.get(hoveredRow).stack()),
                    mouseX, mouseY);
        } else if (hoveredChip >= 0) {
            Nutrient n = List.copyOf(Nutrients.all()).get(hoveredChip);
            paint.tooltip(List.of(Component.translatable(n.translationKey())), mouseX, mouseY);
        }
    }

    private void drawChip(Painter paint, Nutrient n, int index, PlayerNutrition nutrition, boolean hovered,
                          int gain) {
        int x = chipX(index);
        if (n == nutrient) {
            paint.fill(x, chipsY, x + CHIP, chipsY + CHIP, SELECTED);
        } else if (hovered) {
            paint.fill(x, chipsY, x + CHIP, chipsY + CHIP, HOVER);
        }
        paint.item(NutrientIcons.of(n), x + (CHIP - ICON) / 2, chipsY);
        int level = nutrition == null ? 0 : nutrition.display(n);
        int filled = Math.round((CHIP - 2) * Math.min(level, PlayerNutrition.MAX) / PlayerNutrition.MAX);
        paint.fill(x + 1, chipsY + CHIP - 3, x + CHIP - 1, chipsY + CHIP - 1, PIP_TRACK);
        paint.fill(x + 1, chipsY + CHIP - 3, x + 1 + filled, chipsY + CHIP - 1, colour(n));
        if (gain > 0 && level < PlayerNutrition.MAX) {
            // One white line where the meal would land.
            int tip = x + 1 + Math.round((CHIP - 3) * Math.min(level + gain, PlayerNutrition.MAX) / PlayerNutrition.MAX);
            paint.fill(tip, chipsY + CHIP - 3, tip + 1, chipsY + CHIP - 1, 0xFFFFFFFF);
        }
    }

    private void drawRow(Painter paint, Font font, Row row, int y, boolean hovered) {
        int right = left + width - PAD - SCROLLBAR_W - GAP;
        if (hovered) {
            paint.fill(left + PAD, y, right, y + ROW_H, HOVER);
        }
        paint.item(row.stack(), left + PAD, y + 1);

        List<Nutrient> all = List.copyOf(Nutrients.all());
        int pips = all.size() * (PIP_W + PIP_GAP);
        int pipX = right - pips;
        for (int i = 0; i < all.size(); i++) {
            int x = pipX + i * (PIP_W + PIP_GAP);
            int bottom = y + (ROW_H + PIP_H) / 2;
            int tall = Math.min(PIP_H, Math.round(PIP_H * row.values()[i] / (float) PIP_FULL));
            paint.fill(x, bottom - PIP_H, x + PIP_W, bottom, PIP_TRACK);
            paint.fill(x, bottom - tall, x + PIP_W, bottom, colour(all.get(i)));
        }

        int amountW = 0;
        if (browser && !row.unvalued()) {
            Component amount = Component.literal(FoodBrowse.format(row.score()));
            amountW = font.width(amount) + GAP;
            paint.text(amount, pipX - amountW, y + TEXT_IN_ROW, TEXT);
        } else if (nutrient != null) {
            Component amount = Component.literal(String.valueOf(row.values()[all.indexOf(nutrient)]));
            amountW = font.width(amount) + GAP;
            paint.text(amount, pipX - amountW, y + TEXT_IN_ROW, TEXT);
        }
        int nameX = left + PAD + ICON + GAP;
        int room = pipX - amountW - GAP - nameX;
        paint.text(Component.literal(font.plainSubstrByWidth(row.name().getString(), room)), nameX,
                y + TEXT_IN_ROW, row.unvalued() ? TEXT_UNVALUED : row.harmful() ? TEXT_HARMFUL : TEXT);
    }

    // ---------------------------------------------------------------- the browser's drop-down

    /** The drop-down sits at the right of the header row, where the finder has its chips. */
    private int dropX() {
        return left + width - PAD - DROP_W;
    }

    private int dropY() {
        return chipsY + (CHIP - CONTROL_H) / 2;
    }

    /** As many mods as fit between the drop-down and the bottom of the list. */
    private int dropEntries() {
        int room = listY + visibleRows * ROW_H - (dropY() + CONTROL_H);
        return Math.max(1, Math.min(mods.size(), room / DROP_ENTRY_H));
    }

    private boolean onDropBox(double mouseX, double mouseY) {
        return mouseX >= dropX() && mouseX < dropX() + DROP_W && mouseY >= dropY() && mouseY < dropY() + CONTROL_H;
    }

    /** The mod index under the mouse in the open list, -1 on the list but no entry, -2 off it. */
    private int dropEntryAt(double mouseX, double mouseY) {
        int top = dropY() + CONTROL_H;
        if (mouseX < dropX() || mouseX >= dropX() + DROP_W || mouseY < top
                || mouseY >= top + dropEntries() * DROP_ENTRY_H) {
            return -2;
        }
        int index = dropScroll + ((int) mouseY - top) / DROP_ENTRY_H;
        return index < mods.size() ? index : -1;
    }

    /** The full name of the mod under the mouse when the drop-down had to cut it short, else null. */
    private String cutModName(Font font, int mouseX, int mouseY) {
        String namespace = null;
        int room = DROP_W - 8;
        if (onDropBox(mouseX, mouseY)) {
            namespace = mod;
            room = DROP_W - 16;
        } else if (dropOpen) {
            int entry = dropEntryAt(mouseX, mouseY);
            namespace = entry >= 0 ? mods.get(entry) : null;
        }
        if (namespace == null) {
            return null;
        }
        String name = ModNames.of(namespace);
        return font.width(name) > room ? name : null;
    }

    private void drawDropDown(Painter paint, Font font, int mouseX, int mouseY) {
        int x = dropX();
        int y = dropY();
        paint.fill(x, y, x + DROP_W, y + CONTROL_H, FIELD_BORDER);
        paint.fill(x + 1, y + 1, x + DROP_W - 1, y + CONTROL_H - 1, FIELD);
        String shown = mod == null ? "" : ModNames.of(mod);
        int textY = y + (CONTROL_H - 8) / 2;
        paint.text(Component.literal(font.plainSubstrByWidth(shown, DROP_W - 16)), x + 4, textY, FIELD_TEXT);
        // A small triangle, pointing down while closed and up while open.
        int cx = x + DROP_W - 8;
        int cy = y + CONTROL_H / 2;
        for (int i = 0; i < 3; i++) {
            int row = dropOpen ? cy + 1 - i : cy - 1 + i;
            paint.fill(cx - 2 + i, row, cx + 3 - i, row + 1, FIELD_TEXT);
        }
        if (!dropOpen) {
            return;
        }
        int top = y + CONTROL_H;
        int count = dropEntries();
        paint.fill(x, top, x + DROP_W, top + count * DROP_ENTRY_H + 1, FIELD_BORDER);
        paint.fill(x + 1, top, x + DROP_W - 1, top + count * DROP_ENTRY_H, FIELD);
        int hovered = dropEntryAt(mouseX, mouseY);
        for (int i = 0; i < count && dropScroll + i < mods.size(); i++) {
            int index = dropScroll + i;
            int ey = top + i * DROP_ENTRY_H;
            if (index == hovered) {
                paint.fill(x + 1, ey, x + DROP_W - 1, ey + DROP_ENTRY_H, FIELD_HOVER);
            }
            String name = font.plainSubstrByWidth(ModNames.of(mods.get(index)), DROP_W - 8);
            paint.text(Component.literal(name), x + 4, ey + (DROP_ENTRY_H - 8) / 2,
                    mods.get(index).equals(mod) ? FIELD_PICKED : FIELD_TEXT);
        }
    }

    /** A food's bar is full here, about the most one food gives of one nutrient in the vanilla table. */
    private static final int PIP_FULL = 32;

    private int scrollbarX() {
        return left + width - PAD - SCROLLBAR_W;
    }

    private int thumbH() {
        return Math.max(8, visibleRows * ROW_H * visibleRows / Math.max(1, rows.size()));
    }

    private boolean onScrollbar(double mouseX, double mouseY) {
        return rows.size() > visibleRows && mouseX >= scrollbarX() - SCROLLBAR_REACH
                && mouseX < scrollbarX() + SCROLLBAR_W + SCROLLBAR_REACH
                && mouseY >= listY && mouseY < listY + visibleRows * ROW_H;
    }

    /** Puts the middle of the thumb under the mouse. */
    private void scrollTo(double mouseY) {
        int travel = visibleRows * ROW_H - thumbH();
        double share = travel <= 0 ? 0.0 : (mouseY - listY - thumbH() / 2.0) / travel;
        scroll = (int) Math.round(Math.max(0.0, Math.min(1.0, share)) * maxScroll());
    }

    private void drawScrollbar(Painter paint) {
        int x = scrollbarX();
        int trackH = visibleRows * ROW_H;
        paint.fill(x, listY, x + SCROLLBAR_W, listY + trackH, PIP_TRACK);
        if (rows.size() > visibleRows) {
            int thumbH = thumbH();
            int thumbY = listY + (trackH - thumbH) * scroll / maxScroll();
            paint.fill(x, thumbY, x + SCROLLBAR_W, thumbY + thumbH, 0xFF606060);
        }
    }

    /** A click on a nutrient chip picks that nutrient, and again clears it. */
    public boolean click(double mouseX, double mouseY) {
        if (browser) {
            if (dropOpen) {
                int entry = dropEntryAt(mouseX, mouseY);
                if (entry >= 0) {
                    pickMod(mods.get(entry));
                    return true;
                }
                // Anywhere else closes the list, and the click does nothing more.
                dropOpen = false;
                return true;
            }
            if (onDropBox(mouseX, mouseY) && !mods.isEmpty()) {
                dropOpen = true;
                return true;
            }
        }
        if (onScrollbar(mouseX, mouseY)) {
            dragging = true;
            scrollTo(mouseY);
            return true;
        }
        int chip = browser ? -1 : chipAt(mouseX, mouseY);
        if (chip < 0) {
            return false;
        }
        Nutrient picked = List.copyOf(Nutrients.all()).get(chip);
        nutrient = picked == nutrient ? null : picked;
        stale = true;
        scroll = 0;
        return true;
    }

    /** The mouse moved with a button held: true when that was dragging the scrollbar. */
    public boolean dragged(double mouseY) {
        if (dragging) {
            scrollTo(mouseY);
        }
        return dragging;
    }

    public void released() {
        dragging = false;
    }

    public void scrolled(double amount) {
        if (dropOpen) {
            dropScroll = Math.max(0, Math.min(mods.size() - dropEntries(), dropScroll - (int) Math.signum(amount)));
            return;
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(amount)));
    }
}
