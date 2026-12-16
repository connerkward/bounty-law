package io.github.connerkward.bountylaw.core;

import static org.junit.jupiter.api.Assertions.*;

import io.github.connerkward.bountylaw.core.Plaster.Existing;
import io.github.connerkward.bountylaw.core.Plaster.Spot;
import io.github.connerkward.bountylaw.core.Plaster.Want;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlasterTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final long DAY = 24000;

    private static int sum(int[] a) { int s = 0; for (int x : a) s += x; return s; }

    @Test void apportionSumsToTotalAndFollowsBounty() {
        int[] r = Plaster.apportion(6, new long[]{130, 90});
        assertEquals(6, sum(r));
        assertTrue(r[0] > r[1]);
        assertTrue(r[1] >= 1);
        assertArrayEquals(new int[]{6}, Plaster.apportion(6, new long[]{5}));
    }

    @Test void everyoneGetsOneWhenThereIsRoom() {
        int[] r = Plaster.apportion(3, new long[]{1000, 1, 1});
        assertArrayEquals(new int[]{1, 1, 1}, r);
    }

    @Test void fewerSlotsThanPlayersGoToTheBiggestBounties() {
        int[] r = Plaster.apportion(2, new long[]{10, 50, 30});
        assertArrayEquals(new int[]{0, 1, 1}, r);
    }

    @Test void apportionHandlesNothing() {
        assertEquals(0, sum(Plaster.apportion(0, new long[]{1, 2})));
        assertEquals(0, Plaster.apportion(5, new long[]{}).length);
    }

    @Test void emptyVillageGetsASpreadUpToTheCap() {
        var p = Plaster.plan(List.of(), List.of(new Want(A, 130), new Want(B, 90)), 6, 0, DAY);
        assertEquals(6, p.place().size());
        assertTrue(p.remove().isEmpty());
        long a = p.place().stream().filter(A::equals).count();
        long b = p.place().stream().filter(B::equals).count();
        assertEquals(6, a + b);
        assertTrue(a > b && b >= 1);
    }

    @Test void neverMoreThanTheCap() {
        List<Existing> ex = new ArrayList<>();
        for (int i = 0; i < 5; i++) ex.add(new Existing(i, A, true, 0));
        var p = Plaster.plan(ex, List.of(new Want(A, 100), new Want(B, 100)), 6, 0, DAY);
        assertEquals(1, p.place().size());
        assertEquals(B, p.place().get(0)); // A is already over its half
    }

    @Test void stampedPosterStaysForADayThenGoes() {
        var ex = List.of(new Existing(0, A, false, 1000));
        var early = Plaster.plan(ex, List.of(), 6, 1000 + DAY - 1, DAY);
        assertTrue(early.remove().isEmpty());
        var late = Plaster.plan(ex, List.of(), 6, 1000 + DAY, DAY);
        assertEquals(List.of(0), late.remove());
    }

    @Test void aStampedPosterWithUnknownTimeIsNotRemovedYet() {
        var p = Plaster.plan(List.of(new Existing(0, A, false, 0)), List.of(), 6, 5 * DAY, DAY);
        assertTrue(p.remove().isEmpty());
    }

    @Test void expiredSlotIsRefilledByAnotherWantedPlayer() {
        var ex = List.of(new Existing(0, A, false, 0 + 1));
        var p = Plaster.plan(ex, List.of(new Want(B, 80)), 1, DAY + 5, DAY);
        assertEquals(List.of(0), p.remove());
        assertEquals(List.of(B), p.place()); // cap 1: freed slot goes to B in the same pass
    }

    @Test void stampedPostersTakeSlotsUntilTheyExpire() {
        List<Existing> ex = new ArrayList<>();
        for (int i = 0; i < 6; i++) ex.add(new Existing(i, A, false, 100));
        var p = Plaster.plan(ex, List.of(new Want(B, 50)), 6, 200, DAY);
        assertTrue(p.place().isEmpty());
    }

    @Test void loweringTheCapTakesDownStampedFirst() {
        List<Existing> ex = List.of(new Existing(0, A, true, 0), new Existing(1, B, false, 50), new Existing(2, C, true, 0));
        var p = Plaster.plan(ex, List.of(new Want(A, 1), new Want(C, 1)), 2, 100, DAY);
        assertEquals(List.of(1), p.remove());
        assertTrue(p.place().isEmpty());
    }

    @Test void noWantedNoNewPosters() {
        assertTrue(Plaster.plan(List.of(), List.of(), 6, 0, DAY).place().isEmpty());
    }

    @Test void capZeroPlacesNothing() {
        assertTrue(Plaster.plan(List.of(), List.of(new Want(A, 9)), 0, 0, DAY).place().isEmpty());
    }

    @Test void posterTurnsAwayFromTheWall() {
        assertEquals(2, Plaster.facingForWall(0)); // wall to the north: faces south
        assertEquals(3, Plaster.facingForWall(1));
        assertEquals(0, Plaster.facingForWall(2));
        assertEquals(1, Plaster.facingForWall(3));
        for (int d = 0; d < 4; d++) assertEquals(d, Plaster.facingForWall(Plaster.facingForWall(d)));
    }

    @Test void spotsComeNearestFirstAndRespectSpacing() {
        List<Spot> s = new ArrayList<>();
        for (int x = -10; x <= 10; x++) s.add(new Spot(x, 64, 3, 2));
        Plaster.sortNearest(s, 0, 0);
        assertEquals(0, s.get(0).x());
        var picked = Plaster.pick(s, List.of(), 10, 5, sp -> true);
        for (int i = 0; i < picked.size(); i++)
            for (int j = i + 1; j < picked.size(); j++)
                assertTrue(Math.abs(picked.get(i).x() - picked.get(j).x()) >= 5);
        assertEquals(0, picked.get(0).x());
        assertEquals(5, picked.size()); // x = 0, 5, -5, 10, -10
    }

    @Test void pickSkipsTakenSpotsAndRejectedOnes() {
        List<Spot> s = List.of(new Spot(0, 64, 0, 0), new Spot(1, 64, 0, 0), new Spot(8, 64, 0, 0), new Spot(16, 64, 0, 0));
        var picked = Plaster.pick(s, List.of(new int[]{0, 64, 0}), 4, 4, sp -> sp.x() != 8);
        assertEquals(1, picked.size());
        assertEquals(16, picked.get(0).x());
    }

    @Test void differentHeightsMayShareAColumn() {
        List<Spot> s = List.of(new Spot(0, 64, 0, 0), new Spot(0, 70, 0, 0));
        assertEquals(2, Plaster.pick(s, List.of(), 2, 5, sp -> true).size());
    }
}
