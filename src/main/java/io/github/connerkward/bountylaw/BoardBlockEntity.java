package io.github.connerkward.bountylaw;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The Bounty Board: pins the top four wanted players on its front face. */
public final class BoardBlockEntity extends BlockEntity implements Posters.Live {
    public static final int SLOTS = 4;
    private List<PosterData> shown = new ArrayList<>();

    public BoardBlockEntity(BlockPos pos, BlockState state) {
        super(BountyLaw.BOARD_BE.get(), pos, state);
    }

    public List<PosterData> shown() { return shown; }

    @Override
    public void setLevel(net.minecraft.world.level.Level l) {
        super.setLevel(l);
        if (!l.isClientSide) Posters.add(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) Posters.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Posters.remove(this);
    }

    @Override
    public void refresh(MinecraftServer s) {
        List<PosterData> next = Posters.top(s, SLOTS);
        boolean same = next.size() == shown.size();
        for (int i = 0; same && i < next.size(); i++) same = next.get(i).sameAs(shown.get(i));
        if (same) return;
        shown = next;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        ListTag l = new ListTag();
        for (PosterData d : shown) l.add(d.save());
        tag.put("shown", l);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        shown = new ArrayList<>();
        ListTag l = tag.getList("shown", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size() && i < SLOTS; i++) shown.add(PosterData.load(l.getCompound(i)));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
