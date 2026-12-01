package com.giulio.papouhud.paper;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import io.papermc.paper.event.block.BlockFailedDispenseEvent;

/**
 * Niente "click" dai dropper che scattano vuoti.
 *
 * <p>Un dropper che spinge in un contenitore (un altro dropper, un hopper, una cassa) e' muto; suona
 * solo quando butta l'oggetto per terra o quando riceve un impulso da vuoto. Negli ascensori di dropper
 * gli observer fanno scattare tutta la colonna a ogni oggetto, quindi i dropper vuoti cliccano di
 * continuo. Il click da vuoto e' un level event (1001) mandato dal server: se il server non lo manda,
 * sparisce per tutti, anche per chi gioca da Bedrock/Xbox tramite Geyser. I dispenser restano come sono.
 */
final class QuietDroppers implements Listener {
	@EventHandler
	public void onFailedDispense(BlockFailedDispenseEvent event) {
		if (silences(event.getBlock().getType())) {
			event.shouldPlayEffect(false);
		}
	}

	static boolean silences(Material type) {
		return type == Material.DROPPER;
	}
}
