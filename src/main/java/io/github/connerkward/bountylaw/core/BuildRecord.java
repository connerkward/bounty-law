package io.github.connerkward.bountylaw.core;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Block positions a player touched inside a village (placed, or broke an original block). Posters never hang on or against these.
 * A capped set: past the cap the oldest records are forgotten. Breaking a recorded block clears its record (a player
 * took their own build away again); breaking an unrecorded one records it (the village was altered there). Pure.
 */
public final class BuildRecord {
    private final int cap;
    private final LinkedHashSet<Long> touched = new LinkedHashSet<>();

    public BuildRecord(int cap) { this.cap = Math.max(1, cap); }

    public void placed(long pos) {
        touched.remove(pos);   // re-adding moves it to the newest end
        touched.add(pos);
        trim();
    }

    public void broken(long pos) {
        if (!touched.remove(pos)) { touched.add(pos); trim(); }
    }

    public boolean touched(long pos) { return touched.contains(pos); }

    public int size() { return touched.size(); }

    public Set<Long> all() { return touched; }

    public void load(long[] positions) {
        for (long p : positions) touched.add(p);
        trim();
    }

    public long[] toArray() {
        long[] out = new long[touched.size()];
        int i = 0;
        for (long p : touched) out[i++] = p;
        return out;
    }

    private void trim() {
        Iterator<Long> it = touched.iterator();
        while (touched.size() > cap && it.hasNext()) { it.next(); it.remove(); }
    }
}
