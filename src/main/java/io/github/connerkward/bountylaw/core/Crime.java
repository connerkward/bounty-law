package io.github.connerkward.bountylaw.core;

/** The crimes the mod knows, with their default points. Config overrides the points. */
public enum Crime {
    ASSAULT("assault", 5, true),
    MURDER("murder", 25, true),
    GOLEM_KILL("golemKill", 30, true),
    THEFT("theft", 10, true),
    PIRACY_ASSAULT("piracyAssault", 15, false),
    PIRACY("piracy", 40, false);

    public final String key;
    public final int defaultPoints;
    /** Needs a witness (villager or golem with line of sight) in range. */
    public final boolean needsWitness;

    Crime(String key, int defaultPoints, boolean needsWitness) {
        this.key = key; this.defaultPoints = defaultPoints; this.needsWitness = needsWitness;
    }
}
