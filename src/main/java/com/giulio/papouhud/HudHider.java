package com.giulio.papouhud;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.util.Util;

/**
 * L'HUD nascosto su richiesta del server ({@link HideHudPayload}), come con F1: barra degli oggetti, cuori,
 * mirino, mano, nomi, chat e gli elementi di Papou HUD. F1 resta indipendente. I menu si aprono come sempre.
 *
 * <p>Il server ripete la richiesta mentre serve: se tace per 5 secondi l'HUD torna da solo, cosi' nessuno
 * resta senza se il server o il plugin si fermano.
 */
public final class HudHider {
	static final long LASTS_MILLIS = 5000;

	private static long until;

	private HudHider() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(HideHudPayload.TYPE, (payload, context) -> set(payload.hidden()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> set(false));
	}

	static void set(boolean hidden) {
		until = hidden ? Util.getMillis() + LASTS_MILLIS : 0;
	}

	public static boolean active() {
		return until != 0 && Util.getMillis() < until;
	}
}
