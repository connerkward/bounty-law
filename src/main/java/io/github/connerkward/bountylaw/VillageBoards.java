package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Spots;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Puts a Bounty Board beside a village's bell. The chunk-load event only queues the village start (it can fire off the
 * server thread); the slow sweep on the server thread waits until the village's chunks are loaded, finds the meeting-point
 * POI (the bell), and places the board once. Remembered per level, so reloads and old worlds do not double up.
 * No Lithostitched or structure-pool edit needed.
 */
public final class VillageBoards extends SavedData {
    private static final String NAME = "tradewind_bounty_law_villages";

    private record Seen(String dim, long chunk, BoundingBox box) {}

    private static final Queue<Seen> QUEUE = new ConcurrentLinkedQueue<>();

    private static final class Entry {
        long chunk; BoundingBox box; int tries; boolean done; boolean placed;
    }

    private final List<Entry> entries = new ArrayList<>();

    static VillageBoards get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(VillageBoards::new, VillageBoards::load, null), NAME);
    }

    static VillageBoards load(CompoundTag tag, HolderLookup.Provider lookup) {
        VillageBoards v = new VillageBoards();
        ListTag l = tag.getList("v", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            Entry e = new Entry();
            e.chunk = t.getLong("chunk");
            int[] b = t.getIntArray("box");
            e.box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
            e.tries = t.getInt("tries"); e.done = t.getBoolean("done"); e.placed = t.getBoolean("placed");
            v.entries.add(e);
        }
        return v;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag l = new ListTag();
        for (Entry e : entries) {
            CompoundTag t = new CompoundTag();
            t.putLong("chunk", e.chunk);
            t.putIntArray("box", new int[]{e.box.minX(), e.box.minY(), e.box.minZ(), e.box.maxX(), e.box.maxY(), e.box.maxZ()});
            t.putInt("tries", e.tries); t.putBoolean("done", e.done); t.putBoolean("placed", e.placed);
            l.add(t);
        }
        tag.put("v", l);
        return tag;
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load e) {
        if (!BountyConfig.enabled() || !BountyConfig.villageBoards()) return;
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        ChunkAccess c = e.getChunk();
        if (c.getAllStarts().isEmpty()) return;
        var reg = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var en : c.getAllStarts().entrySet()) {
            StructureStart st = en.getValue();
            if (!st.isValid() || !st.getChunkPos().equals(c.getPos())) continue;
            if (!reg.wrapAsHolder(en.getKey()).is(StructureTags.VILLAGE)) continue;
            BountyLaw.LOG.debug("Village start seen at chunk {}", c.getPos());
            QUEUE.add(new Seen(sl.dimension().location().toString(), c.getPos().toLong(), st.getBoundingBox()));
        }
    }

    /** Server thread, every sweep: take new villages off the queue, then try the pending ones. */
    static void sweep(MinecraftServer s) {
        if (!BountyConfig.enabled() || !BountyConfig.villageBoards()) { QUEUE.clear(); return; }
        Seen q;
        List<Seen> later = new ArrayList<>();
        while ((q = QUEUE.poll()) != null) {
            ServerLevel sl = levelOf(s, q.dim());
            if (sl == null) continue;
            VillageBoards v = get(sl);
            boolean known = false;
            for (Entry e : v.entries) if (e.chunk == q.chunk()) { known = true; break; }
            if (!known) {
                Entry e = new Entry();
                e.chunk = q.chunk(); e.box = q.box();
                v.entries.add(e);
                v.setDirty();
            }
        }
        for (ServerLevel sl : s.getAllLevels()) {
            VillageBoards v = get(sl);
            boolean changed = false;
            for (Entry e : v.entries) {
                if (e.done) continue;
                ChunkPos sp = new ChunkPos(e.chunk);
                if (!sl.hasChunk(sp.x, sp.z)) continue;
                int r = tryPlace(sl, e);
                if (r == 1) { e.done = true; e.placed = true; changed = true; }
                else if (r == 0 && allLoaded(sl, e.box) && Spots.giveUp(++e.tries)) { e.done = true; changed = true; }
                else if (r == 0) changed = true;
            }
            if (changed) v.setDirty();
        }
    }

    private static ServerLevel levelOf(MinecraftServer s, String dim) {
        for (ServerLevel l : s.getAllLevels()) if (l.dimension().location().toString().equals(dim)) return l;
        return null;
    }

    private static boolean allLoaded(ServerLevel sl, BoundingBox b) {
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++)
            for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++)
                if (!sl.hasChunk(cx, cz)) return false;
        return true;
    }

    /** 1 placed, 0 no bell found yet, -1 bell found but its chunk is not loaded or no free spot yet. */
    private static int tryPlace(ServerLevel sl, Entry e) {
        BoundingBox box = e.box.inflatedBy(4);
        BlockPos center = box.getCenter();
        var bell = sl.getPoiManager().findClosest(h -> h.is(PoiTypes.MEETING), center, 96, PoiManager.Occupancy.ANY);
        BountyLaw.LOG.debug("Village board: bell search at {} -> {}", center.toShortString(), bell);
        if (bell.isEmpty() || !box.isInside(bell.get())) return 0;
        BlockPos b = bell.get();
        if (!sl.hasChunk(b.getX() >> 4, b.getZ() >> 4)) return -1;
        for (int[] o : Spots.around(2, 4)) {
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = new BlockPos(b.getX() + o[0], b.getY() + dy, b.getZ() + o[1]);
                if (!sl.hasChunkAt(p)) continue;
                if (!sl.getBlockState(p).isAir() || !sl.getBlockState(p.above()).isAir()) continue;
                if (!sl.getBlockState(p.below()).isFaceSturdy(sl, p.below(), Direction.UP)) continue;
                if (sl.getBlockState(p.below()).getFluidState().isSource()) continue;
                Direction f = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}[Spots.facingToward(o[0], o[1])];
                sl.setBlock(p, BountyLaw.BOUNTY_BOARD.get().defaultBlockState().setValue(BountyBoardBlock.FACING, f), 3);
                BountyLaw.LOG.info("Village board placed at {} (bell {}) in {}", p.toShortString(), b.toShortString(), sl.dimension().location());
                return 1;
            }
        }
        return 0;
    }
}
