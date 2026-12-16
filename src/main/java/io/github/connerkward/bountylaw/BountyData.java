package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Ledger;
import io.github.connerkward.bountylaw.core.Rules;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The world's ledger, saved with the overworld. */
public final class BountyData extends SavedData {
    private static final String NAME = "tradewind_bounty_law";
    public final Ledger ledger = new Ledger();

    public static BountyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(BountyData::new, BountyData::load, null), NAME);
    }

    public static long now(MinecraftServer server) { return server.overworld().getGameTime(); }

    static BountyData load(CompoundTag tag, HolderLookup.Provider lookup) {
        BountyData d = new BountyData();
        ListTag list = tag.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            UUID id = NbtUtils.loadUUID(e.get("id"));
            Ledger.Entry en = new Ledger.Entry(e.getDouble("points"), e.getLong("stamp"), e.getString("name"));
            en.skin = e.getString("skin");
            d.ledger.entries().put(id, en);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (var en : ledger.entries().entrySet()) {
            CompoundTag e = new CompoundTag();
            e.put("id", NbtUtils.createUUID(en.getKey()));
            e.putDouble("points", en.getValue().points);
            e.putLong("stamp", en.getValue().stamp);
            e.putString("name", en.getValue().name);
            e.putString("skin", en.getValue().skin);
            list.add(e);
        }
        tag.put("entries", list);
        return tag;
    }

    public Rules rules() { return BountyConfig.rules(); }
}
