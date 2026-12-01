package com.giulio.papouhud.paper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

/** Only droppers lose the "empty" click; dispensers keep it. */
class QuietDroppersTest {
	@Test
	void silencesDroppersOnly() {
		assertTrue(QuietDroppers.silences(Material.DROPPER));
		assertFalse(QuietDroppers.silences(Material.DISPENSER));
	}
}
