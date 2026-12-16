package io.github.connerkward.bountylaw.core;

/** What a hung Wanted Poster shows: the live bounty, or a stamp once it cleared. Pure. */
public enum PosterState {
    LIVE, CLAIMED, PARDONED;

    /** The state after the bounty was cleared: a stamp for how it cleared. A stamped poster stays stamped. */
    public PosterState onClear(boolean claimed) {
        if (this != LIVE) return this;
        return claimed ? CLAIMED : PARDONED;
    }

    /** The state after a refresh that read this live bounty (decay to nothing is a pardon). */
    public PosterState afterRefresh(long bounty) {
        return this == LIVE && bounty <= 0 ? PARDONED : this;
    }

    public static PosterState of(int ordinal) {
        PosterState[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : LIVE;
    }
}
