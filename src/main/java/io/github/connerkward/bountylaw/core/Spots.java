package io.github.connerkward.bountylaw.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Where a village board may stand around the bell. Pure. */
public final class Spots {
    private Spots() {}

    /** Offsets {dx, dz} with Chebyshev ring between {@code min} and {@code max}, nearest first, ties in a fixed order. */
    public static List<int[]> around(int min, int max) {
        List<int[]> out = new ArrayList<>();
        for (int dx = -max; dx <= max; dx++)
            for (int dz = -max; dz <= max; dz++) {
                int r = Math.max(Math.abs(dx), Math.abs(dz));
                if (r >= min && r <= max) out.add(new int[]{dx, dz});
            }
        out.sort(Comparator.<int[]>comparingInt(o -> o[0] * o[0] + o[1] * o[1]).thenComparingInt(o -> o[0]).thenComparingInt(o -> o[1]));
        return out;
    }

    /** Horizontal direction index (0 north, 1 east, 2 south, 3 west) a board at the offset must face to look at the origin. */
    public static int facingToward(int dx, int dz) {
        // vector from the board to the bell is (-dx, -dz)
        int vx = -dx, vz = -dz;
        if (Math.abs(vx) > Math.abs(vz)) return vx > 0 ? 1 : 3;
        return vz > 0 ? 2 : 0;
    }

    /** Pending village entries give up after this many looks with the chunks loaded and no bell found. */
    public static final int MAX_TRIES = 3;

    public static boolean giveUp(int tries) { return tries >= MAX_TRIES; }
}
