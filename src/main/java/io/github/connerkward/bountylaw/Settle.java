package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Claim;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** Pays and closes a bounty: a kill, an enforcer, or an arrest. Money only through {@link Money}. */
public final class Settle {
    private Settle() {}

    /**
     * Settles {@code victim}'s bounty. {@code hunter} may be null (an enforcer or a non-claim death: the crown keeps the money).
     * Returns the units moved out of the victim's purse (or minted to the hunter in {@code payMinted} mode).
     */
    public static long settle(ServerPlayer victim, @Nullable ServerPlayer hunter, boolean crown) {
        var server = victim.getServer();
        long bounty = Bounty.bounty(server, victim.getUUID());
        long paid = 0;
        if (bounty > 0) {
            if (hunter != null && BountyConfig.payMinted()) {
                paid = bounty;
                Money.pay(hunter, paid);
            } else if (hunter != null || crown) {
                paid = Claim.payout(bounty, Money.count(victim));
                if (paid > 0 && Money.take(victim, paid) && hunter != null) Money.pay(hunter, paid);
            }
            if (hunter != null) {
                hunter.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.collected", Money.format(paid),
                        victim.getDisplayName()).withStyle(ChatFormatting.GREEN));
                PosterItem.consume(hunter, victim.getUUID());
            }
            if (paid > 0 && !BountyConfig.payMinted())
                victim.sendSystemMessage(Component.translatable(hunter != null ? "message.tradewind_bounty_law.seized_by"
                        : "message.tradewind_bounty_law.seized_crown", Money.format(paid)).withStyle(ChatFormatting.RED));
        }
        Bounty.clear(victim, hunter != null);
        BountyLaw.LOG.info("Bounty settled: victim={} hunter={} bounty={} paid={}", victim.getGameProfile().getName(),
                hunter == null ? (crown ? "crown" : "none") : hunter.getGameProfile().getName(), bounty, paid);
        return paid;
    }

    /** The player pays their own fine to the crown. Returns the units taken, or -1 when they cannot cover it. */
    public static long payFine(ServerPlayer p) {
        long bounty = Bounty.bounty(p.getServer(), p.getUUID());
        if (bounty <= 0) return 0;
        if (!Money.take(p, bounty)) return -1;
        Bounty.clear(p);
        BountyLaw.LOG.info("Fine paid: {} paid {}", p.getGameProfile().getName(), bounty);
        return bounty;
    }

    /** A poster holder arrests the target. Returns a message key describing the outcome ("ok" on success). */
    public static String arrest(ServerPlayer hunter, ServerPlayer target, boolean force) {
        UUID id = target.getUUID();
        var server = hunter.getServer();
        if (hunter == target) return "self";
        if (Bounty.level(server, id) < BountyConfig.boardMinLevel()) return "not_wanted";
        if (!force && !PosterItem.holds(hunter, id)) return "no_poster";
        if (!force && !Claim.lowEnough(target.getHealth(), target.getMaxHealth(), BountyConfig.arrestFraction())) return "too_strong";
        boolean cuffed = CuffedCompat.shackle(target);
        settle(target, hunter, false);
        target.sendSystemMessage(Component.translatable(cuffed ? "message.tradewind_bounty_law.arrested_cuffed"
                : "message.tradewind_bounty_law.arrested").withStyle(ChatFormatting.RED));
        return "ok";
    }
}
