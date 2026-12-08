package com.giulio.papouhud.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The copper golem rule: a golem holding an item skips chests that can't take it, and while a usable
 * chest already holds the item, it skips empty chests too.
 */
class GolemSortingTest {
	private static final int CAP = GolemSorting.MAX_UNREACHABLE_MATCHES;

	@Test
	void emptyHandsAreLeftAlone() {
		assertTrue(GolemSorting.keep(false, false, false, 3, 0));
		assertTrue(GolemSorting.keep(false, false, true, 3, 0));
	}

	@Test
	void aChestThatAlreadyHoldsTheItemWithRoomIsAlwaysFine() {
		assertTrue(GolemSorting.keep(true, true, false, 3, 0));
	}

	@Test
	void chestsThatCantTakeTheItemAreSkipped() {
		// Full of other things, or holding the item with no room left: opening it would be for nothing.
		assertFalse(GolemSorting.keep(true, false, false, 0, 0));
		assertFalse(GolemSorting.keep(true, false, false, 0, CAP));
	}

	@Test
	void emptyChestsWaitWhileAMatchingOneIsUsable() {
		assertFalse(GolemSorting.keep(true, false, true, 1, 0));
		assertFalse(GolemSorting.keep(true, false, true, 1, CAP - 1));
	}

	@Test
	void withoutAUsableMatchTheNearestEmptyChestTakesIt() {
		// No chest has the item (or they are full, tried, or unreachable): the leftover chest takes it.
		assertTrue(GolemSorting.keep(true, false, true, 0, 0));
		assertTrue(GolemSorting.keep(true, false, true, 0, 3));
	}

	@Test
	void tooManyUnreachableMatchesGiveUp() {
		assertTrue(GolemSorting.keep(true, false, true, 2, CAP));
	}

	@Test
	void positionsDoNotCollide() {
		assertEquals(GolemSorting.pack(1399, 73, 463), GolemSorting.pack(1399, 73, 463));
		assertNotEquals(GolemSorting.pack(1399, 73, 463), GolemSorting.pack(1399, 73, 464));
		assertNotEquals(GolemSorting.pack(-5, -60, 7), GolemSorting.pack(-5, 60, 7));
		assertNotEquals(GolemSorting.pack(-5, 64, 7), GolemSorting.pack(5, 64, -7));
	}
}
