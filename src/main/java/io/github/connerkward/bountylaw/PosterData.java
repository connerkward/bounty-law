package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.PosterState;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** One poster's content: who, what the face is drawn from, the live amount and the stamp. Synced to clients in BE data. */
public final class PosterData {
    public UUID id;
    public String name = "";
    public String skin = "";
    public long bounty;
    public PosterState state = PosterState.LIVE;
    /** Game time the poster was stamped (0 while live, or unknown for an older poster). Server only; not drawn. */
    public long clearedAt;

    public PosterData() {}

    public PosterData(UUID id, String name, String skin, long bounty, PosterState state) {
        this.id = id; this.name = name; this.skin = skin; this.bounty = bounty; this.state = state;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        if (id != null) t.putUUID("id", id);
        t.putString("name", name);
        t.putString("skin", skin);
        t.putLong("bounty", bounty);
        t.putByte("state", (byte) state.ordinal());
        t.putLong("cleared", clearedAt);
        return t;
    }

    public static PosterData load(CompoundTag t) {
        PosterData d = new PosterData();
        if (t.hasUUID("id")) d.id = t.getUUID("id");
        d.name = t.getString("name");
        d.skin = t.getString("skin");
        d.bounty = t.getLong("bounty");
        d.state = PosterState.of(t.getByte("state"));
        d.clearedAt = t.getLong("cleared");
        return d;
    }

    public boolean sameAs(PosterData o) {
        return o != null && Objects.equals(id, o.id) && name.equals(o.name) && skin.equals(o.skin) && bounty == o.bounty && state == o.state && clearedAt == o.clearedAt;
    }

    public PosterData copy() { PosterData d = new PosterData(id, name, skin, bounty, state); d.clearedAt = clearedAt; return d; }
}
