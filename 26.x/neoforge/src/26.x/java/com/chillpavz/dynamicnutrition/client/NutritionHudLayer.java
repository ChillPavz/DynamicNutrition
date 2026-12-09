package com.chillpavz.dynamicnutrition.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.gui.GuiLayer;

/**
 * The strip's GUI layer: on top of whatever NeoForge's right-column counter already holds, raising
 * the counter past it, or vanilla's fixed rows where the counter cannot be read. Its own class per
 * band because GuiLayer's shape is the one thing here that changes: 26.4 dropped the DeltaTracker.
 */
final class NutritionHudLayer {

    private NutritionHudLayer() {
    }

    static final GuiLayer LAYER = (graphics, delta) -> draw(graphics, delta);

    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (RightColumn.available()) {
            RightColumn.set(NutritionHud.renderOnCounter(graphics, RightColumn.get()));
        } else {
            NutritionHud.render(graphics, delta);
        }
    }
}
