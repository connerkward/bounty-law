package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.PosterState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A poster hung on a wall. Holds the target, the live amount and the stamp; synced to clients on change only. */
public final class PosterBlockEntity extends BlockEntity implements Posters.Live {
    private PosterData data = new PosterData();

    public PosterBlockEntity(BlockPos pos, BlockState state) {
        super(BountyLaw.POSTER_BE.get(), pos, state);
    }

    public PosterData data() { return data; }

    public void setData(PosterData d) { this.data = d; setChanged(); }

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

    /** Stamps the poster (CLAIMED or PARDONED) when its bounty cleared. */
    public void stamp(boolean claimed) {
        PosterState next = data.state.onClear(claimed);
        if (next != data.state) { data.state = next; data.clearedAt = now(); push(); }
    }

    @Override
    public void refresh(MinecraftServer s) {
        if (data.id == null) return;
        PosterData next = Posters.read(s, data.id, data);
        if (next.state != PosterState.LIVE && data.state == PosterState.LIVE && next.clearedAt == 0) next.clearedAt = now();
        if (!next.sameAs(data)) { data = next; push(); }
    }

    private long now() { return level == null ? 0 : level.getGameTime(); }

    private void push() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("poster", data.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        data = PosterData.load(tag.getCompound("poster"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
