package com.giulio.papouhud.mixin;

import java.util.BitSet;
import java.util.Iterator;

import com.giulio.papouhud.HeldLight;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Avvisa HeldLight quando la luce dei blocchi di una sezione arriva dal server e sostituisce quella del client. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "readSectionList", at = @At("HEAD"))
	private void papouhud$serverLight(int chunkX, int chunkZ, LevelLightEngine engine, LightLayer layer, BitSet yMask,
			BitSet emptyYMask, Iterator<byte[]> updates, boolean markDirty, CallbackInfo ci) {
		if (layer == LightLayer.BLOCK) {
			HeldLight.serverLight(chunkX, chunkZ, engine.getMinLightSection(), yMask, emptyYMask);
		}
	}
}
