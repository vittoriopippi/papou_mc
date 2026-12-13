package com.giulio.papouhud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** La matematica dello zoom (vedi Zoom): scatti della rotella e animazione. */
class ZoomTest {
	@Test
	void wheelStepsMultiplyWithinLimits() {
		assertEquals(5.0, Zoom.step(4.0, 1), 1e-9);
		assertEquals(3.2, Zoom.step(4.0, -1), 1e-9);
		assertEquals(Zoom.MAX_LEVEL, Zoom.step(4.0, 100), 1e-9);
		assertEquals(Zoom.MIN_LEVEL, Zoom.step(4.0, -100), 1e-9);
		// Su e giu' dello stesso numero di scatti torna dove era.
		assertEquals(4.0, Zoom.step(Zoom.step(4.0, 3), -3), 1e-9);
	}

	@Test
	void animationIsSmoothAndLandsExactly() {
		double zoom = 1.0;
		// Primo fotogramma (o pausa): nessun salto.
		assertEquals(1.0, Zoom.approach(zoom, 4.0, 0.0), 1e-9);
		// A 60 fotogrammi al secondo: sale sempre, senza mai superare la meta.
		double previous = zoom;
		int frames = 0;
		while (zoom != 4.0) {
			zoom = Zoom.approach(zoom, 4.0, 1.0 / 60);
			assertTrue(zoom > previous && zoom <= 4.0, "step " + frames + ": " + zoom);
			previous = zoom;
			frames++;
		}
		// Ci mette tra un decimo di secondo e mezzo secondo.
		assertTrue(frames >= 6 && frames <= 30, frames + " frames");
		// All'uscita torna esattamente a 1: il campo visivo resta quello di prima.
		while (zoom != 1.0 && frames < 1000) {
			zoom = Zoom.approach(zoom, 1.0, 1.0 / 60);
			frames++;
		}
		assertEquals(1.0, zoom);
	}
}
