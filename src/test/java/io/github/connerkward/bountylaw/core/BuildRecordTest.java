package io.github.connerkward.bountylaw.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BuildRecordTest {
    @Test void placedBlocksAreRecorded() {
        BuildRecord r = new BuildRecord(100);
        r.placed(5L);
        assertTrue(r.touched(5L));
        assertFalse(r.touched(6L));
    }

    @Test void breakingYourOwnBuildClearsIt() {
        BuildRecord r = new BuildRecord(100);
        r.placed(5L);
        r.broken(5L);
        assertFalse(r.touched(5L));
        assertEquals(0, r.size());
    }

    @Test void breakingAnOriginalBlockRecordsTheAlteration() {
        BuildRecord r = new BuildRecord(100);
        r.broken(9L);
        assertTrue(r.touched(9L));
    }

    @Test void theCapForgetsTheOldest() {
        BuildRecord r = new BuildRecord(3);
        for (long i = 1; i <= 5; i++) r.placed(i);
        assertEquals(3, r.size());
        assertFalse(r.touched(1L));
        assertFalse(r.touched(2L));
        assertTrue(r.touched(5L));
    }

    @Test void replacingKeepsItNewest() {
        BuildRecord r = new BuildRecord(3);
        r.placed(1); r.placed(2); r.placed(3);
        r.placed(1);          // 1 is now the newest
        r.placed(4);          // evicts 2
        assertTrue(r.touched(1L));
        assertFalse(r.touched(2L));
    }

    @Test void saveAndLoadRoundTrip() {
        BuildRecord r = new BuildRecord(10);
        r.placed(11); r.placed(-22); r.broken(33);
        BuildRecord s = new BuildRecord(10);
        s.load(r.toArray());
        assertTrue(s.touched(11) && s.touched(-22) && s.touched(33));
        assertEquals(3, s.size());
    }

    @Test void loadRespectsTheCap() {
        BuildRecord s = new BuildRecord(2);
        s.load(new long[]{1, 2, 3, 4});
        assertEquals(2, s.size());
        assertTrue(s.touched(4));
    }
}
