package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Crime;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Public hooks for other mods. All server side. */
public final class BountyLawApi {
    private BountyLawApi() {}

    /** Records a crime (witness rules are the caller's business here). Returns the new wanted level. */
    public static int reportCrime(ServerPlayer p, Crime crime, int points) {
        return Bounty.addPoints(p, points, crime.key);
    }

    public static int wantedLevel(MinecraftServer server, UUID player) { return Bounty.level(server, player); }

    /** Bounty in currency units. */
    public static long bounty(MinecraftServer server, UUID player) { return Bounty.bounty(server, player); }

    /** Is this entity one of the enforcers (entity tag tradewind_bounty_law:enforcers)? */
    public static boolean isEnforcer(Entity e) { return e.getType().is(BountyLaw.ENFORCERS); }
}
