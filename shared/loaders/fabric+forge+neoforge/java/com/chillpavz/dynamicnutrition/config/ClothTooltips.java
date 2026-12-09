package com.chillpavz.dynamicnutrition.config;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import me.shedaniel.autoconfig.gui.registry.GuiRegistry;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.TooltipListEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The "Config menu tooltips" setting: hides the hover text of every row of the config screen.
 *
 * <p>Cloth reads tooltips from the {@code @Tooltip} annotation once, when the screen is built, so
 * the setting cannot remove them there. Instead every row's tooltip is wrapped in a check, on the
 * FINISHED screen: a transformer of ours cannot do it, because the screen runs this mod's registry
 * before Cloth's default one, and the default tooltip transformer then replaces any wrapper (seen in
 * the first 26.4 client run). The transformer only remembers which row is the toggle. The check
 * reads the toggle row's CURRENT value while the screen is open, so flipping it takes effect at once,
 * before saving. The toggle's own tooltip is never hidden, so the setting can still be found again.
 *
 * <p>Like {@link ClothConfigData}, only {@link ClothCompat} may name this class: it is cloth-shaped.
 */
final class ClothTooltips {

    private static final String TOGGLE = "configTooltips";

    /** The toggle row of the screen open now, or null before the first screen is built. */
    private static AbstractConfigListEntry<?> toggle;

    private ClothTooltips() {
    }

    /** Remembers the toggle row each time a screen is built. Order among transformers is irrelevant. */
    static void install(GuiRegistry registry) {
        registry.registerPredicateTransformer((entries, i18n, field, config, defaults, access) -> {
            if (TOGGLE.equals(field.getName()) && !entries.isEmpty()) {
                toggle = entries.get(0);
            }
            return entries;
        }, field -> TOGGLE.equals(field.getName()));
    }

    /** Wraps every row's tooltip but the toggle's. Any other screen shape is returned untouched. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static Screen wrap(Screen screen) {
        if (!(screen instanceof ClothConfigScreen)) {
            return screen;
        }
        for (Object rows : ((ClothConfigScreen) screen).getCategorizedEntries().values()) {
            for (Object row : (List<?>) rows) {
                if (row != toggle && row instanceof TooltipListEntry) {
                    TooltipListEntry tip = (TooltipListEntry) row;
                    Supplier<Optional<Component[]>> original = tip.getTooltipSupplier();
                    tip.setTooltipSupplier(() -> shown() ? original.get() : Optional.empty());
                }
            }
        }
        return screen;
    }

    private static boolean shown() {
        AbstractConfigListEntry<?> row = toggle;
        if (row != null && row.getValue() instanceof Boolean) {
            return (Boolean) row.getValue();
        }
        return NutritionConfig.configTooltips;
    }
}
