package com.giulio.papouhud;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server -> client: "nascondi l'HUD" (true) o "rimettilo" (false); vedi {@link HudHider}. Lo puo' mandare
 * qualunque server o plugin, per esempio per una scena: un solo byte, 1 o 0.
 */
record HideHudPayload(boolean hidden) implements CustomPacketPayload {
	static final Type<HideHudPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("papouhud", "hide_hud"));
	static final StreamCodec<RegistryFriendlyByteBuf, HideHudPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, HideHudPayload::hidden,
			HideHudPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
