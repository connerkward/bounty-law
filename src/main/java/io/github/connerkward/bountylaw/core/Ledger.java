package io.github.connerkward.bountylaw.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player crime points. Points decay with game time, worked out lazily from the stamp of the last change, so a
 * ledger needs no tick. Pure Java: the SavedData wrapper and the events live outside core/.
 */
public final class Ledger {
    public static final class Entry {
        public double points;
        public long stamp;
        public String name;
        /** Mojang textures property value, for the poster face (may be empty). */
        public String skin = "";
        public Entry(double points, long stamp, String name) { this.points = points; this.stamp = stamp; this.name = name; }
    }

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public Map<UUID, Entry> entries() { return entries; }

    /** Points now, after decay (never below 0). */
    public double points(UUID id, long now, Rules r) {
        Entry e = entries.get(id);
        if (e == null) return 0;
        double left = e.points - r.decayPerDay() * Math.max(0, now - e.stamp) / Rules.TICKS_PER_DAY;
        return Math.max(0, left);
    }

    public int level(UUID id, long now, Rules r) { return r.levelOf(points(id, now, r)); }

    public long bounty(UUID id, long now, Rules r) { return r.bountyOf(points(id, now, r)); }

    /** Adds points (after applying the decay owed so far); returns the new total. */
    public double add(UUID id, String name, double pts, long now, Rules r) {
        double cur = points(id, now, r);
        double next = Math.max(0, cur + pts);
        Entry old = entries.get(id);
        Entry e = new Entry(next, now, name);
        if (old != null) e.skin = old.skin;
        entries.put(id, e);
        return next;
    }

    public void clear(UUID id) { entries.remove(id); }

    /** Drops entries that decayed to nothing. Returns how many were dropped. */
    public int prune(long now, Rules r) {
        int n = 0;
        var it = entries.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            if (points(en.getKey(), now, r) <= 0) { it.remove(); n++; }
        }
        return n;
    }

    /** Players at or above {@code minLevel}, biggest bounty first. */
    public java.util.List<UUID> wanted(long now, Rules r, int minLevel) {
        java.util.List<UUID> out = new java.util.ArrayList<>();
        for (UUID id : entries.keySet()) if (level(id, now, r) >= minLevel) out.add(id);
        out.sort((a, b) -> Double.compare(points(b, now, r), points(a, now, r)));
        return out;
    }
}
