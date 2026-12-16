package io.github.connerkward.bountylaw;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** A Wanted Poster: custom data {target, name, bounty-at-posting}. The poster is the claim contract in contract mode. */
public final class PosterItem extends Item {
    public PosterItem(Properties p) { super(p); }

    public static ItemStack make(UUID target, String name, long bounty) {
        ItemStack s = new ItemStack(BountyLaw.WANTED_POSTER.get());
        CompoundTag t = new CompoundTag();
        t.putUUID("target", target);
        t.putString("name", name);
        t.putLong("bounty", bounty);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        s.set(DataComponents.CUSTOM_NAME, Component.translatable("item.tradewind_bounty_law.wanted_poster.named", name)
                .withStyle(ChatFormatting.GOLD));
        return s;
    }

    /** The target of a poster stack, or null. */
    public static UUID target(ItemStack s) {
        if (!(s.getItem() instanceof PosterItem)) return null;
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return null;
        CompoundTag t = cd.copyTag();
        return t.hasUUID("target") ? t.getUUID("target") : null;
    }

    public static boolean holds(Player p, UUID target) {
        for (ItemStack s : p.getInventory().items) if (target.equals(target(s))) return true;
        return target.equals(target(p.getOffhandItem()));
    }

    /** Removes one poster for the target from the player's inventory. */
    public static void consume(Player p, UUID target) {
        for (ItemStack s : p.getInventory().items) if (target.equals(target(s))) { s.shrink(1); return; }
        if (target.equals(target(p.getOffhandItem()))) p.getOffhandItem().shrink(1);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return;
        CompoundTag t = cd.copyTag();
        tip.add(Component.translatable("item.tradewind_bounty_law.wanted_poster.reward", Money.format(t.getLong("bounty")))
                .withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.tradewind_bounty_law.wanted_poster.how").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!level.isClientSide && p instanceof ServerPlayer sp) {
            UUID t = target(s);
            if (t != null) {
                long b = Bounty.bounty(sp.getServer(), t);
                String name = s.get(DataComponents.CUSTOM_DATA).copyTag().getString("name");
                sp.sendSystemMessage(b > 0
                        ? Component.translatable("message.tradewind_bounty_law.poster_live", name, Money.format(b))
                        : Component.translatable("message.tradewind_bounty_law.poster_lapsed", name));
            }
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }
}
