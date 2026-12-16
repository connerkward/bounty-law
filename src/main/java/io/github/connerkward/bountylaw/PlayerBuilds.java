package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.BuildRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.item.BucketItem;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Remembers blocks players placed or broke inside villages, so a Wanted Poster never hangs on or against a player's build.
 * Only villages we know about are watched; anything placed before this mod was installed cannot be known.
 */
public final class PlayerBuilds extends SavedData {
    private static final String NAME = "tradewind_bounty_law_builds";
    static final int CAP = 60000;
    final BuildRecord record = new BuildRecord(CAP);

    static PlayerBuilds get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlayerBuilds::new, PlayerBuilds::load, null), NAME);
    }

    static PlayerBuilds load(CompoundTag tag, HolderLookup.Provider lookup) {
        PlayerBuilds b = new PlayerBuilds();
        b.record.load(tag.getLongArray("t"));
        return b;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putLongArray("t", record.toArray());
        return tag;
    }

    /** Was this position touched by a player? */
    static boolean touched(ServerLevel l, BlockPos p) { return get(l).record.touched(p.asLong()); }

    private static void place(ServerLevel l, BlockPos p) {
        if (!VillageBoards.insideKnownVillage(l, p)) return;
        PlayerBuilds b = get(l);
        b.record.placed(p.asLong());
        b.setDirty();
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof Player) || !(e.getLevel() instanceof ServerLevel l)) return;
        if (e instanceof BlockEvent.EntityMultiPlaceEvent m) for (var snap : m.getReplacedBlockSnapshots()) place(l, snap.getPos());
        place(l, e.getPos());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !VillageBoards.insideKnownVillage(l, e.getPos())) return;
        PlayerBuilds b = get(l);
        b.record.broken(e.getPos().asLong());
        b.setDirty();
    }

    /** Emptying a bucket places a fluid at the clicked face, so a bucket use on a block records both cells. */
    @SubscribeEvent
    public static void onBucket(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !(e.getItemStack().getItem() instanceof BucketItem)) return;
        place(l, e.getPos().relative(e.getFace() == null ? net.minecraft.core.Direction.UP : e.getFace()));
        place(l, e.getPos());
    }
}
