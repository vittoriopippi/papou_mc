package com.giulio.papouhud;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client -> server: "dammi l'XP della fornace aperta nel menu {@code containerId}" (il pulsante di
 * FurnaceXpOverlay). Il server la da' come quando si ritira il prodotto: vedi FurnaceXpSync.take e,
 * su Paper, FurnaceXp.take nel plugin.
 */
record TakeFurnaceXpPayload(int containerId) implements CustomPacketPayload {
	static final Type<TakeFurnaceXpPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("papouhud", "furnace_take_xp"));
	static final StreamCodec<RegistryFriendlyByteBuf, TakeFurnaceXpPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TakeFurnaceXpPayload::containerId,
			TakeFurnaceXpPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
