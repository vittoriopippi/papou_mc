package com.giulio.papouhud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Same rule as the Paper plugin's GolemSortingTest. */
class GolemSortingTest {
	private static final int CAP = GolemSorting.MAX_UNREACHABLE_MATCHES;

	@Test
	void rule() {
		assertTrue(GolemSorting.keep(false, false, false, 3, 0), "empty hands: the game decides");
		assertTrue(GolemSorting.keep(true, true, false, 3, 0), "a chest that already holds the item, with room");
		assertFalse(GolemSorting.keep(true, false, false, 0, 0), "a chest that can't take the item");
		assertFalse(GolemSorting.keep(true, false, true, 1, 0), "an empty chest while a matching one is usable");
		assertTrue(GolemSorting.keep(true, false, true, 0, 0), "no usable matching chest: the leftover chest");
		assertTrue(GolemSorting.keep(true, false, true, 2, CAP), "too many unreachable matching chests");
	}
}
