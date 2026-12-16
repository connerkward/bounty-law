package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Ledger;
import io.github.connerkward.bountylaw.core.Rules;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

/** Ledger access with the side effects (messages, the level-change event). */
public final class Bounty {
    private Bounty() {}

    public static final String[] LEVEL_NAMES = {"clean", "noticed", "wanted", "outlaw"};

    public static int level(MinecraftServer s, UUID id) {
        return BountyData.get(s).ledger.level(id, BountyData.now(s), BountyConfig.rules());
    }

    public static long bounty(MinecraftServer s, UUID id) {
        return BountyData.get(s).ledger.bounty(id, BountyData.now(s), BountyConfig.rules());
    }

    public static double points(MinecraftServer s, UUID id) {
        return BountyData.get(s).ledger.points(id, BountyData.now(s), BountyConfig.rules());
    }

    /** Adds points, tells the player when the level changes, posts the event. Returns the new level. */
    public static int addPoints(ServerPlayer p, int pts, String why) {
        MinecraftServer s = p.getServer();
        BountyData d = BountyData.get(s);
        Rules r = BountyConfig.rules();
        long now = BountyData.now(s);
        int before = d.ledger.level(p.getUUID(), now, r);
        d.ledger.add(p.getUUID(), p.getGameProfile().getName(), pts, now, r);
        String skin = skinOf(p);
        if (!skin.isEmpty()) d.ledger.entries().get(p.getUUID()).skin = skin;
        d.setDirty();
        int after = d.ledger.level(p.getUUID(), now, r);
        if (after != before) changed(p, before, after, d.ledger.bounty(p.getUUID(), now, r));
        Posters.onChange(s, p.getUUID(), 0);
        return after;
    }

    /** The Mojang textures property value of a player's profile, or "" (offline-mode servers have none). */
    static String skinOf(ServerPlayer p) {
        var props = p.getGameProfile().getProperties().get("textures");
        for (var pr : props) return pr.value();
        return "";
    }

    public static void clear(ServerPlayer p) { clear(p, false); }

    /** Wipes the ledger entry; hung posters get a CLAIMED stamp when {@code claimed}, else PARDONED. */
    public static void clear(ServerPlayer p, boolean claimed) {
        MinecraftServer s = p.getServer();
        BountyData d = BountyData.get(s);
        long now = BountyData.now(s);
        int before = d.ledger.level(p.getUUID(), now, BountyConfig.rules());
        d.ledger.clear(p.getUUID());
        d.setDirty();
        if (before != 0) changed(p, before, 0, 0);
        Posters.onChange(s, p.getUUID(), claimed ? 1 : 2);
    }

    private static void changed(ServerPlayer p, int before, int after, long bounty) {
        NeoForge.EVENT_BUS.post(new WantedLevelChangedEvent(p.getUUID(), before, after, bounty));
        if (after > before) {
            p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.level_up", LEVEL_NAMES[after], Money.format(bounty))
                    .withStyle(after >= 2 ? ChatFormatting.RED : ChatFormatting.GOLD));
            if (after >= 2 && before < 2)
                p.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.tradewind_bounty_law.posted",
                        p.getDisplayName(), Money.format(bounty)).withStyle(ChatFormatting.GOLD), false);
        } else if (after == 0) {
            p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.cleared").withStyle(ChatFormatting.GREEN));
        } else {
            p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.level_down", LEVEL_NAMES[after]).withStyle(ChatFormatting.GREEN));
        }
    }

    public static Ledger ledger(MinecraftServer s) { return BountyData.get(s).ledger; }
}
