package com.chillpavz.dynamicnutrition.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;

/**
 * 26.4 builds the renderer's fog list with {@code List.of}, which cannot be added to, where 26.1 to
 * 26.3 used an {@code ArrayList}. Copying it into an {@code ArrayList} once, as the class
 * initialises, lets {@code NutrientBlindnessFog.install()} add the vitamins fog the same way on
 * every 26.x version. The order and contents are unchanged, so vanilla behaves exactly as before.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {

    @Shadow
    @Final
    @Mutable
    private static List<FogEnvironment> FOG_ENVIRONMENTS;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void dynamicnutrition$mutableFogList(CallbackInfo ci) {
        FOG_ENVIRONMENTS = new ArrayList<>(FOG_ENVIRONMENTS);
    }
}
