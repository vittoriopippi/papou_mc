package com.giulio.papouhud.mixin;

import com.giulio.papouhud.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lo zoom (vedi Zoom): il campo visivo calcolato a ogni fotogramma, diviso per lo zoom. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private boolean isPanoramicMode;

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void papouhud$zoom(float partialTick, CallbackInfoReturnable<Float> cir) {
		// Le foto panoramiche (F2 con il comando apposito) restano a 90 gradi.
		if (!isPanoramicMode) {
			cir.setReturnValue(Zoom.applyToFov(cir.getReturnValueF()));
		}
	}
}
