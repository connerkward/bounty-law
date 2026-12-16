package io.github.connerkward.bountylaw.core;

import java.util.Locale;

/** Who collects a wanted player's bounty (decision N9, open: Conner picks; the default is {@link Mode#CONTRACT}). */
public final class Claim {
    private Claim() {}

    public enum Mode {
        /** Only a holder of the target's Wanted Poster collects (the poster is the board contract). */
        CONTRACT,
        /** Anyone who kills a wanted player collects. */
        ANY_KILL,
        /** Players never collect; only enforcers settle bounties (the money is a sink). */
        ENFORCERS_ONLY;

        public static Mode parse(String s) {
            if (s == null) return CONTRACT;
            try { return valueOf(s.trim().toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return CONTRACT; }
        }
    }

    /** May this killer be paid? */
    public static boolean mayCollect(Mode mode, boolean killerIsPlayer, boolean selfKill, boolean holdsPoster) {
        if (!killerIsPlayer || selfKill) return false;
        return switch (mode) {
            case CONTRACT -> holdsPoster;
            case ANY_KILL -> true;
            case ENFORCERS_ONLY -> false;
        };
    }

    /** Units taken from a purse: the bounty, capped by what is carried. The rest is forgiven; nothing is minted. */
    public static long payout(long bounty, long purse) {
        return Math.max(0, Math.min(bounty, purse));
    }

    /** True when an arrest is allowed: health is at or under the fraction of max. */
    public static boolean lowEnough(float health, float max, double fraction) {
        return max > 0 && health <= max * fraction;
    }
}
