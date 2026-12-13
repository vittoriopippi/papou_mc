package com.giulio.papouhud.mixin;

import com.giulio.papouhud.Zoom;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.MouseHandler;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lo zoom (vedi Zoom): la rotella cambia lo zoom invece dello slot, e il mouse rallenta. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	private double accumulatedDX;
	@Shadow
	private double accumulatedDY;

	/**
	 * In gioco la rotella passa da ScrollWheelHandler, che la converte in scatti interi (anche per i trackpad).
	 * Se li prende lo zoom, il gioco riceve zero scatti e si ferma li': la hotbar (o la velocita' di volo in
	 * spettatore) non cambia.
	 */
	@ModifyExpressionValue(method = "onScroll", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"))
	private Vector2i papouhud$zoomScroll(Vector2i notches) {
		int steps = notches.y != 0 ? notches.y : -notches.x;
		return Zoom.onScroll(steps) ? new Vector2i(0, 0) : notches;
	}

	/** Il movimento del mouse accumulato dall'ultimo fotogramma, ridotto quanto lo zoom (azzerato subito dopo). */
	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void papouhud$zoomSensitivity(double movementTime, CallbackInfo ci) {
		if (Zoom.active()) {
			double factor = Zoom.sensitivityFactor();
			accumulatedDX *= factor;
			accumulatedDY *= factor;
		}
	}
}
