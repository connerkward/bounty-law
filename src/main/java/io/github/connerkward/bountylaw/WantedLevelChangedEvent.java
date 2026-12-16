package io.github.connerkward.bountylaw;

import java.util.UUID;
import net.neoforged.bus.api.Event;

/** Posted on the NeoForge bus (server side) when a player's wanted level changes: other mods (a navy, a prison) listen. */
public final class WantedLevelChangedEvent extends Event {
    private final UUID player;
    private final int oldLevel, newLevel;
    private final long bounty;

    public WantedLevelChangedEvent(UUID player, int oldLevel, int newLevel, long bounty) {
        this.player = player; this.oldLevel = oldLevel; this.newLevel = newLevel; this.bounty = bounty;
    }

    public UUID player() { return player; }
    public int oldLevel() { return oldLevel; }
    public int newLevel() { return newLevel; }
    /** Bounty in currency units after the change. */
    public long bounty() { return bounty; }
}
