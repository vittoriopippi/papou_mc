package com.giulio.papouhud.mixin;

import com.giulio.papouhud.HeldLight;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Le torce in mano ai giocatori (vedi HeldLight): per il motore della luce dei blocchi del client, la
 * posizione di un giocatore con una torcia in mano emette luce come se la torcia fosse appoggiata li'.
 */
@Mixin(BlockLightEngine.class)
abstract class BlockLightEngineMixin {
	@ModifyReturnValue(method = "getEmission", at = @At("RETURN"))
	private int papouhud$heldLight(int emission, long packedPos, BlockState state) {
		int held = HeldLight.emission(this, packedPos);
		return Math.max(emission, held);
	}
}
