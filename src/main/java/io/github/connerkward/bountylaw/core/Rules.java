package io.github.connerkward.bountylaw.core;

/** Ledger tuning: wanted-level thresholds (points), decay, and the points-to-money rate. Pure data. */
public record Rules(int level1, int level2, int level3, double decayPerDay, double unitsPerPoint) {
    public static final long TICKS_PER_DAY = 24000L;
    public static final Rules DEFAULT = new Rules(10, 40, 100, 20.0, 0.5);

    /** 0 clean, 1 noticed, 2 wanted, 3 outlaw. */
    public int levelOf(double points) {
        if (points >= level3) return 3;
        if (points >= level2) return 2;
        if (points >= level1) return 1;
        return 0;
    }

    /** Whole currency units the points are worth (rounded up so any open points are worth at least 1). */
    public long bountyOf(double points) {
        return points <= 0 ? 0 : (long) Math.ceil(points * unitsPerPoint);
    }
}
