package com.chillpavz.dynamicnutrition.client;

import net.minecraft.client.DeltaTracker;
import com.chillpavz.dynamicnutrition.Constants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;

/**
 * The strip's GUI layer: on top of whatever NeoForge's right-column counter already holds, raising
 * the counter past it, or vanilla's fixed rows where the counter cannot be read. Its own class per
 * band because GuiLayer's shape is the one thing here that changes: 26.4 dropped the DeltaTracker.
 */
final class NutritionHudLayer {

    private NutritionHudLayer() {
    }

    /** A MOD bus event: above every layer, placed by NeoForge's right-column counter. */
    static void register(IEventBus modBus) {
        modBus.addListener(RegisterGuiLayersEvent.class, event ->
                event.registerAboveAll(
                        Identifier.fromNamespaceAndPath(Constants.MOD_ID, "nutrients"), LAYER));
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
