package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Ledger;
import io.github.connerkward.bountylaw.core.Plaster;
import io.github.connerkward.bountylaw.core.PosterState;
import io.github.connerkward.bountylaw.core.Rules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Plasters villages with the posters of wanted players (Conner, Q230: "their posters should be plastered in every town").
 * The rules live in {@link Plaster}; this reads blocks: it finds exposed village wall faces at eye height near the bell and hangs
 * the hung-poster block there, so the live amount and the CLAIMED / PARDONED stamps work as on any hung poster.
 * Only walls inside a generated village structure piece count; nothing is placed on blocks outside the village's pieces.
 */
final class Plastering {
    private Plastering() {}

    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final int RADIUS = 36, SPACING = 4, RETRY_TICKS = 1200;
    private static final Map<String, Long> COOLDOWN = new HashMap<>();

    /** One village, one sweep. Returns true when the saved list of poster positions changed. */
    static boolean sweep(ServerLevel sl, BoundingBox box, long chunk, List<Long> posters, LongSupplier bellGet, LongConsumer bellSet) {
        MinecraftServer s = sl.getServer();
        ChunkPos cp = new ChunkPos(chunk);
        if (!sl.hasChunk(cp.x, cp.z)) return false;
        for (long l : posters) if (!sl.hasChunkAt(BlockPos.of(l))) return false; // wait until the posters' chunks are loaded
        long now = BountyData.now(s);
        boolean changed = false;
        List<Plaster.Existing> ex = new ArrayList<>();
        List<BlockPos> pos = new ArrayList<>();
        for (Iterator<Long> it = posters.iterator(); it.hasNext(); ) {
            BlockPos p = BlockPos.of(it.next());
            if (!(sl.getBlockState(p).getBlock() instanceof WantedPosterBlock) || !(sl.getBlockEntity(p) instanceof PosterBlockEntity be)) {
                it.remove(); changed = true; continue; // broken by a player
            }
            BlockState ps = sl.getBlockState(p);
            Direction pf = ps.getValue(WantedPosterBlock.FACING);
            if (!okWall(sl, p.relative(pf.getOpposite()), pf) || PlayerBuilds.touched(sl, p.relative(pf.getOpposite()))) { // an older poster on a tree or a bad wall: take it down
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                it.remove(); changed = true; continue;
            }
            PosterData d = be.data();
            if (d.state != PosterState.LIVE && d.clearedAt == 0) { d.clearedAt = now; be.setData(d); }
            ex.add(new Plaster.Existing(pos.size(), d.id, d.state == PosterState.LIVE, d.clearedAt));
            pos.add(p);
        }
        Ledger l = Bounty.ledger(s);
        Rules r = BountyConfig.rules();
        List<Plaster.Want> wants = new ArrayList<>();
        for (UUID id : l.wanted(now, r, 1)) wants.add(new Plaster.Want(id, l.bounty(id, now, r)));
        Plaster.Plan plan = Plaster.plan(ex, wants, BountyConfig.postersPerVillage(), now, BountyConfig.claimedPosterTicks());
        // take down (no drop)
        List<BlockPos> gone = new ArrayList<>();
        for (int id : plan.remove()) gone.add(pos.get(id));
        for (BlockPos p : gone) {
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            posters.remove(p.asLong());
            pos.remove(p);
            changed = true;
        }
        if (plan.place().isEmpty()) return changed;
        String key = sl.dimension().location() + "|" + chunk;
        Long until = COOLDOWN.get(key);
        if (until != null && now < until) return changed;
        BlockPos bell = bellGet.getAsLong() != 0 ? BlockPos.of(bellGet.getAsLong()) : null;
        if (bell == null) {
            var f = sl.getPoiManager().findClosest(h -> h.is(PoiTypes.MEETING), box.getCenter(), 96, PoiManager.Occupancy.ANY);
            if (f.isEmpty() || !box.inflatedBy(4).isInside(f.get())) { COOLDOWN.put(key, now + RETRY_TICKS); return changed; }
            bell = f.get();
            bellSet.accept(bell.asLong());
            changed = true;
        }
        if (!sl.hasChunkAt(bell)) return changed;
        List<Plaster.Spot> spots = candidates(sl, bell);
        Plaster.sortNearest(spots, bell.getX(), bell.getZ());
        List<int[]> taken = new ArrayList<>();
        for (BlockPos p : pos) taken.add(new int[]{p.getX(), p.getY(), p.getZ()});
        List<Plaster.Spot> picked = Plaster.pick(spots, taken, plan.place().size(), SPACING, sp -> inVillage(sl, wallOf(sp)));
        BountyLaw.LOG.info("Plaster: {} wall spots near the bell {}, {} picked for {} wanted slots", spots.size(), bell.toShortString(), picked.size(), plan.place().size());
        for (int i = 0; i < picked.size(); i++) {
            Plaster.Spot sp = picked.get(i);
            UUID target = plan.place().get(i);
            BlockPos at = new BlockPos(sp.x(), sp.y(), sp.z());
            Plaster.Want w = null;
            for (Plaster.Want x : wants) if (x.target().equals(target)) w = x;
            Ledger.Entry en = l.entries().get(target);
            if (w == null || en == null) continue;
            sl.setBlock(at, BountyLaw.WANTED_POSTER_BLOCK.get().defaultBlockState().setValue(WantedPosterBlock.FACING, DIRS[sp.facing()]), 3);
            if (sl.getBlockEntity(at) instanceof PosterBlockEntity be) {
                be.setData(new PosterData(target, en.name, en.skin, w.bounty(), PosterState.LIVE));
                be.refresh(s);
                posters.add(at.asLong());
                changed = true;
                BountyLaw.LOG.info("Poster for {} hung at {} (facing {}) in the village at {}", en.name, at.toShortString(), DIRS[sp.facing()], bell.toShortString());
            }
        }
        if (picked.size() < plan.place().size()) COOLDOWN.put(key, now + RETRY_TICKS);
        return changed;
    }

    private static BlockPos wallOf(Plaster.Spot sp) {
        return new BlockPos(sp.x(), sp.y(), sp.z()).relative(DIRS[Plaster.facingForWall(sp.facing())]);
    }

    /** The wall block is inside a piece of a generated village structure (so it was placed by the village, not by a player nearby). */
    static boolean inVillage(ServerLevel sl, BlockPos wall) {
        return sl.structureManager().getStructureWithPieceAt(wall, StructureTags.VILLAGE).isValid();
    }

    /** Air cells one block above the street (eye height) with a solid, exposed, village-looking wall behind them. */
    static List<Plaster.Spot> candidates(ServerLevel sl, BlockPos bell) { return candidates(sl, bell, true); }

    static List<Plaster.Spot> candidates(ServerLevel sl, BlockPos bell, boolean honourRecord) {
        PlayerBuilds pb = honourRecord ? PlayerBuilds.get(sl) : null;
        List<Plaster.Spot> out = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
            for (int dz = -RADIUS; dz <= RADIUS; dz++)
                for (int dy = -3; dy <= 4; dy++) {
                    p.set(bell.getX() + dx, bell.getY() + dy, bell.getZ() + dz);
                    if (!sl.hasChunkAt(p)) continue;
                    if (!sl.getBlockState(p).isAir() || !sl.getBlockState(p.above()).isAir()) continue;
                    if (pb != null && pb.record.touched(p.asLong())) continue;
                    // eye height: the cell under the poster is the one a player stands in, the street is one further down
                    BlockPos stand = p.below();
                    if (!sl.getBlockState(stand).isAir()) continue;
                    BlockPos floor = stand.below();
                    BlockState bs = sl.getBlockState(floor);
                    if (!bs.isFaceSturdy(sl, floor, Direction.UP) || !bs.getFluidState().isEmpty()) continue;
                    for (int d = 0; d < 4; d++) {
                        BlockPos w = p.relative(DIRS[d]);
                        if (pb != null && pb.record.touched(w.asLong())) continue; // a player built or broke this block
                        if (okWall(sl, w, DIRS[d].getOpposite()))
                            out.add(new Plaster.Spot(p.getX(), p.getY(), p.getZ(), Plaster.facingForWall(d)));
                    }
                }
        return out;
    }

    /** A plain opaque wall block: not natural ground, not a door, window, trapdoor, leaves or anything with a block entity. */
    static boolean okWall(ServerLevel sl, BlockPos w, Direction face) {
        if (!sl.hasChunkAt(w)) return false;
        BlockState ws = sl.getBlockState(w);
        if (!ws.isSolidRender(sl, w) || !ws.isFaceSturdy(sl, w, face) || ws.hasBlockEntity()) return false;
        if (isNaturalOrOpening(ws)) return false;
        return flatPatch(sl, w, face);
    }

    /** A real wall is a flat patch: at least 5 of the 8 cells around this one in the wall plane are opaque, non-natural blocks. Trees and rocks are not. */
    private static boolean flatPatch(ServerLevel sl, BlockPos w, Direction face) {
        Direction side = face.getClockWise();
        int ok = 0;
        for (int dy = -1; dy <= 1; dy++)
            for (int ds = -1; ds <= 1; ds++) {
                if (dy == 0 && ds == 0) continue;
                BlockPos q = w.above(dy).relative(side, ds);
                if (!sl.hasChunkAt(q)) continue;
                BlockState qs = sl.getBlockState(q);
                if (qs.isSolidRender(sl, q) && !isNaturalOrOpening(qs)) ok++;
            }
        return ok >= 5;
    }

    static boolean isNaturalOrOpening(BlockState ws) {
        return ws.is(BlockTags.LOGS) || ws.is(BlockTags.DOORS) || ws.is(BlockTags.TRAPDOORS) || ws.is(BlockTags.LEAVES) || ws.is(BlockTags.DIRT)
                || ws.is(BlockTags.BASE_STONE_OVERWORLD) || ws.is(BlockTags.SAND) || ws.is(BlockTags.SNOW) || ws.is(BlockTags.ICE)
                || ws.is(BlockTags.FENCE_GATES) || ws.is(BlockTags.IMPERMEABLE) || ws.getBlock() instanceof BellBlock;
    }

    /** Test report lines: each poster, its target, and what it hangs on. */
    static List<String> report(ServerLevel sl, List<Long> posters) {
        List<String> out = new ArrayList<>();
        for (long l : posters) {
            BlockPos p = BlockPos.of(l);
            if (!sl.hasChunkAt(p)) { out.add("  " + p.toShortString() + " (unloaded)"); continue; }
            BlockState st = sl.getBlockState(p);
            if (!(st.getBlock() instanceof WantedPosterBlock) || !(sl.getBlockEntity(p) instanceof PosterBlockEntity be)) { out.add("  " + p.toShortString() + " gone"); continue; }
            Direction f = st.getValue(WantedPosterBlock.FACING);
            BlockPos w = p.relative(f.getOpposite());
            BlockState ws = sl.getBlockState(w);
            boolean bad = ws.is(BlockTags.DOORS) || ws.is(BlockTags.TRAPDOORS) || ws.is(BlockTags.IMPERMEABLE) || !ws.isSolidRender(sl, w)
                    || ws.getBlock().getDescriptionId().contains("glass") || ws.getBlock().getDescriptionId().contains("pane");
            out.add("  " + p.toShortString() + " " + be.data().name + " " + be.data().state + " facing=" + f + " wall=" + ws.getBlock().getDescriptionId()
                    + " inVillage=" + inVillage(sl, w) + " doorOrWindow=" + bad);
        }
        return out;
    }
}
