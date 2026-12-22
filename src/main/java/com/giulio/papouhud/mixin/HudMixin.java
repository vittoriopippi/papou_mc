package com.giulio.papouhud.mixin;

import com.giulio.papouhud.HudHider;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.Hud;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** L'HUD nascosto dal server (vedi HudHider) vale come quello nascosto con F1, che non viene toccato. */
@Mixin(Hud.class)
abstract class HudMixin {
	/** Chi chiede da fuori: mano, contorno dei blocchi, nomi, F3, avvisi. */
	@ModifyReturnValue(method = "isHidden", at = @At("RETURN"))
	private boolean papouhud$hidden(boolean hidden) {
		return hidden || HudHider.active();
	}

	/** Il disegno dell'HUD legge direttamente il campo. */
	@ModifyExpressionValue(method = "extractRenderState",
			at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Hud;isHidden:Z", opcode = Opcodes.GETFIELD))
	private boolean papouhud$hiddenWhileDrawing(boolean hidden) {
		return hidden || HudHider.active();
	}
}
