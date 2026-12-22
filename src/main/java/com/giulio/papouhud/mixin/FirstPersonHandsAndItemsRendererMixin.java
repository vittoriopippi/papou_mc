package com.giulio.papouhud.mixin;

import com.giulio.papouhud.HudHider;
import com.giulio.papouhud.Zoom;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lo zoom (vedi Zoom): niente mano in prima persona mentre si zooma, come in Essential, ne' mentre il
 * server nasconde l'HUD (vedi HudHider). Agganciato qui e non in
 * GameRenderer, cosi' vale anche per un'altra mod che disegna la mano per conto suo chiamando questo metodo.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void papouhud$hideWhileZooming(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
			PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
		if (Zoom.active() || HudHider.active()) {
			ci.cancel();
		}
	}
}
