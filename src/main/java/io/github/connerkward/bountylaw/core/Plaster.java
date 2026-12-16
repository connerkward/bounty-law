package io.github.connerkward.bountylaw.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The rules for plastering villages with Wanted Posters, without Minecraft: how many posters each wanted player gets,
 * what is taken down, which wall spots are picked and how a poster is turned. The game side only reads blocks and places them.
 */
public final class Plaster {
    private Plaster() {}

    /** A poster already hung in a village by us. {@code clearedAt} is 0 while live; else the game time it was stamped (or first noticed stamped). */
    public record Existing(int id, UUID target, boolean live, long clearedAt) {}

    public record Want(UUID target, long bounty) {}

    /** {@code remove}: ids of posters to take down. {@code place}: the targets to hang a new poster for, one entry per poster. */
    public record Plan(List<Integer> remove, List<UUID> place) {}

    /** Splits {@code total} posters across weights: every player gets one if there is room, the rest follows the bounty size (largest remainder). */
    public static int[] apportion(int total, long[] weights) {
        int n = weights.length;
        int[] out = new int[n];
        if (n == 0 || total <= 0) return out;
        Integer[] byWeight = new Integer[n];
        for (int i = 0; i < n; i++) byWeight[i] = i;
        java.util.Arrays.sort(byWeight, (a, b) -> Long.compare(weights[b], weights[a]));
        if (total < n) {
            for (int i = 0; i < total; i++) out[byWeight[i]] = 1;
            return out;
        }
        double sum = 0;
        for (long w : weights) sum += Math.max(1, w);
        double[] frac = new double[n];
        int given = 0;
        for (int i = 0; i < n; i++) {
            double ideal = total * Math.max(1, weights[i]) / sum;
            out[i] = (int) Math.floor(ideal);
            frac[i] = ideal - out[i];
            given += out[i];
        }
        Integer[] byFrac = byWeight.clone();
        java.util.Arrays.sort(byFrac, (a, b) -> Double.compare(frac[b], frac[a]));
        for (int k = 0; given < total; k++, given++) out[byFrac[k % n]]++;
        // everyone gets at least one: take from the biggest share
        for (int i = 0; i < n; i++) {
            while (out[i] == 0) {
                int big = 0;
                for (int j = 1; j < n; j++) if (out[j] > out[big]) big = j;
                out[big]--; out[i]++;
            }
        }
        return out;
    }

    /**
     * One village's reconciliation. Stamped posters stay {@code keepTicks}, then go. Never more than {@code cap} in total.
     * Free slots are filled for the wanted players furthest below their share.
     */
    public static Plan plan(List<Existing> existing, List<Want> wants, int cap, long now, long keepTicks) {
        List<Integer> remove = new ArrayList<>();
        List<Existing> keep = new ArrayList<>();
        for (Existing e : existing) {
            boolean expired = !e.live() && e.clearedAt() > 0 && now - e.clearedAt() >= keepTicks;
            if (expired) remove.add(e.id()); else keep.add(e);
        }
        // over the cap (the config was lowered): stamped ones go first, oldest first
        List<Existing> stamped = new ArrayList<>();
        for (Existing e : keep) if (!e.live()) stamped.add(e);
        stamped.sort(Comparator.comparingLong(Existing::clearedAt));
        int over = keep.size() - Math.max(0, cap);
        for (int i = 0; i < stamped.size() && over > 0; i++, over--) { remove.add(stamped.get(i).id()); keep.remove(stamped.get(i)); }
        int stampedLeft = 0;
        for (Existing e : keep) if (!e.live()) stampedLeft++;
        int free = Math.max(0, cap) - keep.size();
        List<UUID> place = new ArrayList<>();
        if (free <= 0 || wants.isEmpty()) return new Plan(remove, place);
        long[] w = new long[wants.size()];
        for (int i = 0; i < w.length; i++) w[i] = wants.get(i).bounty();
        int[] share = apportion(Math.max(0, cap) - stampedLeft, w);
        int[] have = new int[w.length];
        for (Existing e : keep) {
            if (!e.live()) continue;
            for (int i = 0; i < w.length; i++) if (wants.get(i).target().equals(e.target())) have[i]++;
        }
        for (int placed = 0; placed < free; placed++) {
            int best = -1;
            int bestGap = 0;
            for (int i = 0; i < w.length; i++) {
                int gap = share[i] - have[i];
                if (gap > bestGap || (gap == bestGap && gap > 0 && best >= 0 && w[i] > w[best])) { best = i; bestGap = gap; }
            }
            if (best < 0) break;
            place.add(wants.get(best).target());
            have[best]++;
        }
        return new Plan(remove, place);
    }

    /** A candidate poster spot: the air cell and the way the poster faces (0 north, 1 east, 2 south, 3 west). */
    public record Spot(int x, int y, int z, int facing) {}

    /** The poster faces away from the wall: the wall is in direction {@code dirToWall}, so the poster turns the other way. */
    public static int facingForWall(int dirToWall) { return (dirToWall + 2) & 3; }

    /** Nearest to the bell first; ties in a fixed order so a village always plasters the same way. */
    public static void sortNearest(List<Spot> spots, int bx, int bz) {
        spots.sort(Comparator.<Spot>comparingInt(s -> (s.x() - bx) * (s.x() - bx) + (s.z() - bz) * (s.z() - bz))
                .thenComparingInt(Spot::x).thenComparingInt(Spot::z).thenComparingInt(Spot::y).thenComparingInt(Spot::facing));
    }

    /** True when two spots are closer than {@code spacing} on the street (same height band). */
    public static boolean tooClose(Spot a, int x, int y, int z, int spacing) {
        return Math.abs(a.y() - y) < 3 && Math.max(Math.abs(a.x() - x), Math.abs(a.z() - z)) < spacing;
    }

    /** Takes up to {@code count} spots in order, at least {@code spacing} blocks from each other and from {@code taken}, if {@code accept} says yes. */
    public static List<Spot> pick(List<Spot> sorted, List<int[]> taken, int count, int spacing, Predicate<Spot> accept) {
        List<Spot> out = new ArrayList<>();
        for (Spot s : sorted) {
            if (out.size() >= count) break;
            boolean near = false;
            for (int[] t : taken) if (tooClose(s, t[0], t[1], t[2], spacing)) { near = true; break; }
            if (!near) for (Spot o : out) if (tooClose(o, s.x(), s.y(), s.z(), spacing)) { near = true; break; }
            if (near || !accept.test(s)) continue;
            out.add(s);
        }
        return out;
    }
}
