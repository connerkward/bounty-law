package io.github.connerkward.bountylaw.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PosterTest {
    @Test void liveStaysLiveWhileThereIsABounty() {
        assertEquals(PosterState.LIVE, PosterState.LIVE.afterRefresh(5));
    }

    @Test void decayToNothingIsAPardon() {
        assertEquals(PosterState.PARDONED, PosterState.LIVE.afterRefresh(0));
    }

    @Test void clearStampsByHowItCleared() {
        assertEquals(PosterState.CLAIMED, PosterState.LIVE.onClear(true));
        assertEquals(PosterState.PARDONED, PosterState.LIVE.onClear(false));
    }

    @Test void aStampedPosterStaysStamped() {
        assertEquals(PosterState.CLAIMED, PosterState.CLAIMED.onClear(false));
        assertEquals(PosterState.PARDONED, PosterState.PARDONED.onClear(true));
        assertEquals(PosterState.CLAIMED, PosterState.CLAIMED.afterRefresh(0));
    }

    @Test void ordinalRoundTripAndBadValues() {
        for (PosterState s : PosterState.values()) assertEquals(s, PosterState.of(s.ordinal()));
        assertEquals(PosterState.LIVE, PosterState.of(99));
        assertEquals(PosterState.LIVE, PosterState.of(-1));
    }

    @Test void fitScaleShrinksLongTextAndCapsShortText() {
        assertEquals(0.3f, PosterLayout.fitScale(10, 10.5f, 0.3f), 1e-6);
        assertEquals(0.25f, PosterLayout.fitScale(40, 10f, 0.3f), 1e-6);
        assertEquals(0.3f, PosterLayout.fitScale(0, 10f, 0.3f), 1e-6);
    }

    @Test void clipKeepsShortNamesAndDotsLongOnes() {
        assertEquals("Mara", PosterLayout.clip("Mara", 16));
        assertEquals("abcdefghijklmn.", PosterLayout.clip("abcdefghijklmnopqrstuvwxyz", 15));
        assertEquals("", PosterLayout.clip(null, 5));
    }

    @Test void boardCellsAreAGrid() {
        assertArrayEquals(new float[]{-4, 4}, PosterLayout.boardCell(0));
        assertArrayEquals(new float[]{4, 4}, PosterLayout.boardCell(1));
        assertArrayEquals(new float[]{-4, -4}, PosterLayout.boardCell(2));
        assertArrayEquals(new float[]{4, -4}, PosterLayout.boardCell(3));
    }

    @Test void spotsAreNearestFirstAndInTheRing() {
        List<int[]> s = Spots.around(2, 3);
        int prev = -1;
        for (int[] o : s) {
            int r = Math.max(Math.abs(o[0]), Math.abs(o[1]));
            assertTrue(r >= 2 && r <= 3);
            int d = o[0] * o[0] + o[1] * o[1];
            assertTrue(d >= prev);
            prev = d;
        }
        assertEquals(49 - 9, s.size());
    }

    @Test void boardsFaceTheBell() {
        assertEquals(2, Spots.facingToward(0, -3));
        assertEquals(0, Spots.facingToward(0, 3));
        assertEquals(3, Spots.facingToward(3, 0));
        assertEquals(1, Spots.facingToward(-3, 1));
    }

    @Test void pendingGivesUpAfterThreeLooks() {
        assertFalse(Spots.giveUp(2));
        assertTrue(Spots.giveUp(3));
    }
}
