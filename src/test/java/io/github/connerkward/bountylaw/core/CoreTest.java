package io.github.connerkward.bountylaw.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CoreTest {
    private static final Rules R = Rules.DEFAULT; // 10/40/100, decay 20 per day, 0.5 unit per point
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID();

    @Test void levelsFollowThresholds() {
        assertEquals(0, R.levelOf(0));
        assertEquals(0, R.levelOf(9.9));
        assertEquals(1, R.levelOf(10));
        assertEquals(2, R.levelOf(40));
        assertEquals(3, R.levelOf(100));
    }

    @Test void bountyRoundsUpAndZeroIsZero() {
        assertEquals(0, R.bountyOf(0));
        assertEquals(1, R.bountyOf(1));      // 0.5 -> 1
        assertEquals(20, R.bountyOf(40));
        assertEquals(13, R.bountyOf(25));    // 12.5 -> 13
    }

    @Test void pointsAddAndDecayWithGameTime() {
        Ledger l = new Ledger();
        l.add(A, "a", 50, 0, R);
        assertEquals(50, l.points(A, 0, R), 1e-9);
        assertEquals(40, l.points(A, Rules.TICKS_PER_DAY / 2, R), 1e-9); // half a day: 10 gone
        assertEquals(30, l.points(A, Rules.TICKS_PER_DAY, R), 1e-9);
        assertEquals(0, l.points(A, Rules.TICKS_PER_DAY * 10, R), 1e-9);
        assertEquals(2, l.level(A, 0, R));
        assertEquals(1, l.level(A, Rules.TICKS_PER_DAY, R));
        assertEquals(0, l.level(A, Rules.TICKS_PER_DAY * 3, R));
    }

    @Test void addAppliesOwedDecayFirst() {
        Ledger l = new Ledger();
        l.add(A, "a", 30, 0, R);
        double now = l.add(A, "a", 5, Rules.TICKS_PER_DAY, R); // 30 - 20 = 10, +5
        assertEquals(15, now, 1e-9);
        assertEquals(15, l.points(A, Rules.TICKS_PER_DAY, R), 1e-9);
    }

    @Test void unknownPlayerIsClean() {
        Ledger l = new Ledger();
        assertEquals(0, l.points(A, 123, R));
        assertEquals(0, l.level(A, 123, R));
        assertEquals(0, l.bounty(A, 123, R));
    }

    @Test void clearAndPrune() {
        Ledger l = new Ledger();
        l.add(A, "a", 50, 0, R);
        l.add(B, "b", 5, 0, R);
        l.clear(A);
        assertEquals(0, l.level(A, 0, R));
        assertEquals(0, l.prune(0, R));
        assertEquals(1, l.prune(Rules.TICKS_PER_DAY, R)); // B decayed to nothing
        assertTrue(l.entries().isEmpty());
    }

    @Test void wantedListIsBiggestFirstAndHonoursMinLevel() {
        Ledger l = new Ledger();
        l.add(A, "a", 45, 0, R);
        l.add(B, "b", 120, 0, R);
        assertEquals(List.of(B, A), l.wanted(0, R, 1));
        assertEquals(List.of(B, A), l.wanted(0, R, 2));
        assertEquals(List.of(B), l.wanted(0, R, 3));
    }

    @Test void negativeNeverGoesBelowZero() {
        Ledger l = new Ledger();
        l.add(A, "a", 10, 0, R);
        assertEquals(0, l.add(A, "a", -50, 0, R));
    }

    @Test void claimModeN9() {
        // contract (default): only a poster holder collects
        assertTrue(Claim.mayCollect(Claim.Mode.CONTRACT, true, false, true));
        assertFalse(Claim.mayCollect(Claim.Mode.CONTRACT, true, false, false));
        // any_kill: any other player
        assertTrue(Claim.mayCollect(Claim.Mode.ANY_KILL, true, false, false));
        // never yourself, never a mob, never in enforcers_only
        assertFalse(Claim.mayCollect(Claim.Mode.ANY_KILL, true, true, true));
        assertFalse(Claim.mayCollect(Claim.Mode.ANY_KILL, false, false, true));
        assertFalse(Claim.mayCollect(Claim.Mode.ENFORCERS_ONLY, true, false, true));
    }

    @Test void modeParseDefaultsToContract() {
        assertEquals(Claim.Mode.CONTRACT, Claim.Mode.parse(null));
        assertEquals(Claim.Mode.CONTRACT, Claim.Mode.parse("nonsense"));
        assertEquals(Claim.Mode.ANY_KILL, Claim.Mode.parse(" any_kill "));
        assertEquals(Claim.Mode.ENFORCERS_ONLY, Claim.Mode.parse("ENFORCERS_ONLY"));
    }

    @Test void payoutIsCappedByThePurseAndNeverMints() {
        assertEquals(20, Claim.payout(20, 100));
        assertEquals(7, Claim.payout(20, 7));
        assertEquals(0, Claim.payout(20, 0));
        assertEquals(0, Claim.payout(0, 50));
        assertEquals(0, Claim.payout(-5, 50));
    }

    @Test void arrestNeedsLowHealth() {
        assertTrue(Claim.lowEnough(5f, 20f, 0.25));
        assertFalse(Claim.lowEnough(5.1f, 20f, 0.25));
        assertFalse(Claim.lowEnough(1f, 0f, 0.25));
    }

    @Test void everyCrimeHasPointsAndKeys() {
        for (Crime c : Crime.values()) { assertTrue(c.defaultPoints > 0); assertFalse(c.key.isEmpty()); }
        assertTrue(Crime.PIRACY.defaultPoints > Crime.PIRACY_ASSAULT.defaultPoints);
        assertFalse(Crime.PIRACY.needsWitness);
    }
}
