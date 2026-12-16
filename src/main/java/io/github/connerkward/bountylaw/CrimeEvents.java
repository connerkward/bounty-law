package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Claim;
import io.github.connerkward.bountylaw.core.Crime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Crime detection, the villager trade refusal, enforcer hunting, claims and arrests. */
public final class CrimeEvents {
    private CrimeEvents() {}

    private static final long ASSAULT_COOLDOWN = 200;
    private static final Map<UUID, Long> LAST_ASSAULT = new HashMap<>();

    // ---- crimes ----

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post e) {
        if (!BountyConfig.enabled() || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity v = e.getEntity();
        if (v.isDeadOrDying() || v == p) return; // the killing blow is a murder, not an assault
        long now = p.level().getGameTime();
        Long last = LAST_ASSAULT.get(p.getUUID());
        if (last != null && now - last < ASSAULT_COOLDOWN) return;
        Crime c = classify(v, false);
        if (c == null) return;
        if (commit(p, v, c, true)) LAST_ASSAULT.put(p.getUUID(), now);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!BountyConfig.enabled()) return;
        LivingEntity v = e.getEntity();
        if (v instanceof ServerPlayer victim) { onPlayerDeath(victim, e.getSource().getEntity()); return; }
        if (e.getSource().getEntity() instanceof ServerPlayer p) {
            Crime c = classify(v, true);
            if (c != null) commit(p, v, c, false);
        }
    }

    /** The crime for hurting or killing this entity, or null. Piracy only near a Caravan Roads road. */
    static Crime classify(LivingEntity v, boolean kill) {
        if (v.getType().is(BountyLaw.CARAVAN_FOLK)) {
            if (v.level() instanceof ServerLevel sl && RoadCompat.nearRoad(sl, v.blockPosition(), BountyConfig.pirateRadius()))
                return kill ? Crime.PIRACY : Crime.PIRACY_ASSAULT;
            return null;
        }
        if (v instanceof Villager) return kill ? Crime.MURDER : Crime.ASSAULT;
        if (v instanceof IronGolem) return kill ? Crime.GOLEM_KILL : Crime.ASSAULT;
        return null;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!BountyConfig.enabled() || !(e.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        BlockState s = e.getState();
        if (!(s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock || s.getBlock() instanceof ShulkerBoxBlock)) return;
        BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
        if (!(be instanceof Container c) || c.isEmpty()) return;
        commit(p, null, Crime.THEFT, false);
    }

    /** Applies a crime if its witness rule holds. Returns true when points were added. */
    static boolean commit(ServerPlayer p, LivingEntity victim, Crime c, boolean victimWitnesses) {
        if (p.isCreative() || p.isSpectator()) return false;
        if (c.needsWitness && !witnessed(p, victim, victimWitnesses)) return false;
        int pts = BountyConfig.points(c);
        if (pts <= 0) return false;
        BountyLaw.LOG.info("Crime: {} {} (+{} points)", p.getGameProfile().getName(), c.key, pts);
        Bounty.addPoints(p, pts, c.key);
        return true;
    }

    static boolean witnessed(ServerPlayer p, Entity victim, boolean victimWitnesses) {
        int r = BountyConfig.witnessRadius();
        var box = p.getBoundingBox().inflate(r);
        for (LivingEntity w : p.level().getEntitiesOfClass(LivingEntity.class, box,
                x -> (x instanceof AbstractVillager && !x.getType().is(BountyLaw.CARAVAN_FOLK)) || x instanceof IronGolem)) {
            if (!w.isAlive() || (w == victim && !victimWitnesses)) continue;
            if (w.hasLineOfSight(p)) return true;
        }
        return false;
    }

    // ---- claims ----

    private static void onPlayerDeath(ServerPlayer victim, Entity killer) {
        var server = victim.getServer();
        UUID id = victim.getUUID();
        if (Bounty.level(server, id) < BountyConfig.boardMinLevel()) { Bounty.clear(victim); return; }
        if (killer instanceof ServerPlayer k && Claim.mayCollect(BountyConfig.claimMode(), true, k == victim, PosterItem.holds(k, id))) {
            Settle.settle(victim, k, false);
        } else if (killer != null && BountyLawApi.isEnforcer(killer)) {
            Settle.settle(victim, null, true);
        } else {
            Settle.settle(victim, null, false); // any other death ends it; nobody is paid
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!BountyConfig.enabled() || e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        Entity t = e.getTarget();
        var server = p.getServer();
        if (t instanceof ServerPlayer target) {
            UUID poster = PosterItem.target(p.getMainHandItem());
            if (poster == null || !poster.equals(target.getUUID())) return;
            String r = Settle.arrest(p, target, false);
            if (!r.equals("ok")) p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.arrest_" + r));
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        int refuse = BountyConfig.refuseTradeLevel();
        if (refuse > 0 && t instanceof Villager && Bounty.level(server, p.getUUID()) >= refuse) {
            p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.refused"));
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    // ---- enforcers ----

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Mob m) || !BountyLawApi.isEnforcer(m)) return;
        m.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(m, Player.class, 10, true, false, le -> {
            int min = BountyConfig.enforcerMinLevel();
            return min > 0 && BountyConfig.enabled() && le instanceof ServerPlayer sp && Bounty.level(sp.getServer(), sp.getUUID()) >= min;
        }));
        BountyLaw.LOG.debug("Enforcer goal added to {}", m.getType());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!BountyConfig.enabled() || !(e.getEntity() instanceof ServerPlayer p)) return;
        int lvl = Bounty.level(p.getServer(), p.getUUID());
        if (lvl > 0)
            p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.login", Bounty.LEVEL_NAMES[lvl],
                    Money.format(Bounty.bounty(p.getServer(), p.getUUID()))));
    }
}
