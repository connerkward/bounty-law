package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Ledger;
import io.github.connerkward.bountylaw.core.PosterState;
import io.github.connerkward.bountylaw.core.Rules;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps hung posters and boards in step with the ledger. Loaded block entities register here; the ledger tells us when
 * something changes (no per-tick polling), and a slow sweep catches decay.
 */
public final class Posters {
    private Posters() {}

    /** Sweep period in ticks (decay is slow; 5 s is plenty). */
    static final int SWEEP = 100;
    /** A block entity that shows ledger data. */
    public interface Live { void refresh(MinecraftServer server); }

    private static final Map<Live, Boolean> LIVE = new ConcurrentHashMap<>();

    public static void add(Live l) { LIVE.put(l, Boolean.TRUE); }
    public static void remove(Live l) { LIVE.remove(l); }
    public static int count() { return LIVE.size(); }

    /** Reads the current state of one player from the ledger. */
    static PosterData read(MinecraftServer s, UUID id, PosterData base) {
        Ledger l = Bounty.ledger(s);
        Rules r = BountyConfig.rules();
        long now = BountyData.now(s);
        PosterData d = base.copy();
        Ledger.Entry e = l.entries().get(id);
        if (e != null) { d.name = e.name; if (!e.skin.isEmpty()) d.skin = e.skin; }
        d.bounty = d.state == PosterState.LIVE ? l.bounty(id, now, r) : base.bounty;
        d.state = d.state.afterRefresh(d.bounty);
        return d;
    }

    /** The ledger changed for this player. {@code cleared}: 0 not cleared, 1 claimed, 2 pardoned or paid. */
    public static void onChange(MinecraftServer s, UUID id, int cleared) {
        for (Live l : new ArrayList<>(LIVE.keySet())) {
            if (l instanceof PosterBlockEntity p && id.equals(p.data().id) && cleared != 0) p.stamp(cleared == 1);
            l.refresh(s);
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer();
        if (s.getTickCount() % SWEEP != 0) return;
        for (Live l : new ArrayList<>(LIVE.keySet())) l.refresh(s);
        VillageBoards.sweep(s);
    }

    /** Top wanted players for a board, biggest first. */
    static List<PosterData> top(MinecraftServer s, int n) {
        Ledger l = Bounty.ledger(s);
        Rules r = BountyConfig.rules();
        long now = BountyData.now(s);
        List<PosterData> out = new ArrayList<>();
        for (UUID id : l.wanted(now, r, BountyConfig.boardMinLevel())) {
            if (out.size() >= n) break;
            Ledger.Entry e = l.entries().get(id);
            out.add(new PosterData(id, e.name, e.skin, l.bounty(id, now, r), PosterState.LIVE));
        }
        return out;
    }
}
