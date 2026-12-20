package com.chillpavz.dynamicnutrition.client;

import com.chillpavz.dynamicnutrition.Constants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.HudLayer;

/**
 * The strip's GUI layer: on top of whatever NeoForge's right-column counter already holds, raising
 * the counter past it, or vanilla's fixed rows where the counter cannot be read. Its own class per
 * band because the layer's shape changes: 26.4 dropped the DeltaTracker, and NeoForge 26.4.0.6-beta
 * renamed GuiLayer and RegisterGuiLayersEvent to HudLayer and RegisterHudLayersEvent.
 */
final class NutritionHudLayer {

    private NutritionHudLayer() {
    }

    /** A MOD bus event: above every layer, placed by NeoForge's right-column counter. */
    static void register(IEventBus modBus) {
        modBus.addListener(RegisterHudLayersEvent.class, event ->
                event.registerAboveAll(
                        Identifier.fromNamespaceAndPath(Constants.MOD_ID, "nutrients"), LAYER));
    }

    static final HudLayer LAYER = NutritionHudLayer::draw;

    private static void draw(GuiGraphicsExtractor graphics) {
        if (RightColumn.available()) {
            RightColumn.set(NutritionHud.renderOnCounter(graphics, RightColumn.get()));
        } else {
            NutritionHud.render(graphics);
        }
    }
}
