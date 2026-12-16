package io.github.connerkward.bountylaw;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.connerkward.bountylaw.core.Crime;
import io.github.connerkward.bountylaw.core.Ledger;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /bounty}: status, list, pay; operator tools add, clear, arrest, selftest. */
final class BountyCommand {
    private BountyCommand() {}

    static void register(RegisterCommandsEvent ev) {
        ev.getDispatcher().register(Commands.literal("bounty")
                .executes(c -> status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("pay").executes(c -> pay(c.getSource().getPlayerOrException())))
                .then(Commands.literal("add").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("points", IntegerArgumentType.integer(1, 10000)).executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    int lvl = Bounty.addPoints(p, IntegerArgumentType.getInteger(c, "points"), "command");
                                    c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName() + " is now level " + lvl
                                            + " (" + Bounty.LEVEL_NAMES[lvl] + "), bounty " + Money.format(Bounty.bounty(p.getServer(), p.getUUID()))), true);
                                    return lvl;
                                }))))
                .then(Commands.literal("clear").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            Bounty.clear(EntityArgument.getPlayer(c, "player"));
                            return 1;
                        })))
                .then(Commands.literal("arrest").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("hunter", EntityArgument.player())
                                .then(Commands.argument("target", EntityArgument.player()).executes(c -> {
                                    String r = Settle.arrest(EntityArgument.getPlayer(c, "hunter"), EntityArgument.getPlayer(c, "target"), true);
                                    c.getSource().sendSuccess(() -> Component.literal("arrest: " + r), true);
                                    return r.equals("ok") ? 1 : 0;
                                }))))
                // operator test helpers: a stand-in wanted player, a poster for a ledger name, hanging the held poster like a use-click
                .then(Commands.literal("fake").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .then(Commands.argument("points", IntegerArgumentType.integer(1, 10000)).executes(c -> {
                                    String n = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name");
                                    ServerPlayer f = fake(c.getSource().getLevel(), n, c.getSource().getPosition());
                                    return Bounty.addPoints(f, IntegerArgumentType.getInteger(c, "points"), "command");
                                }))))
                .then(Commands.literal("poster").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("receiver", EntityArgument.player())
                                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                                    ServerPlayer r = EntityArgument.getPlayer(c, "receiver");
                                    String n = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name");
                                    Ledger l = Bounty.ledger(c.getSource().getServer());
                                    for (var en : l.entries().entrySet())
                                        if (en.getValue().name.equalsIgnoreCase(n)) {
                                            r.getInventory().placeItemBackInInventory(PosterItem.make(en.getKey(), en.getValue().name, en.getValue().skin,
                                                    l.bounty(en.getKey(), BountyData.now(c.getSource().getServer()), BountyConfig.rules())));
                                            return 1;
                                        }
                                    return 0;
                                }))))
                .then(Commands.literal("plasterreport").requires(s -> s.hasPermission(2)).executes(c -> {
                    var lines = VillageBoards.report(c.getSource().getServer());
                    for (String ln : lines) BountyLaw.LOG.info("PLASTER {}", ln);
                    return lines.size();
                }))
                // lean check: a fake player builds a wall of stone bricks with real place events; how many poster spots does it offer?
                .then(Commands.literal("buildcheck").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c -> {
                            var base = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "pos");
                            return buildCheck(c.getSource(), base);
                        })))
                .then(Commands.literal("claim").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("hunter", EntityArgument.player())
                                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                                    ServerPlayer f = fake(c.getSource().getLevel(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name"), c.getSource().getPosition());
                                    Settle.settle(f, EntityArgument.getPlayer(c, "hunter"), false);
                                    return 1;
                                }))))
                .then(Commands.literal("hang").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("wall", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("face", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            var wall = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "wall");
                                            var face = net.minecraft.core.Direction.byName(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "face"));
                                            if (face == null) return 0;
                                            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wall).relative(face, 0.5), face, wall, false);
                                            var ctx = new net.minecraft.world.item.context.UseOnContext(p.serverLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND, p.getMainHandItem(), hit);
                                            var r = p.getMainHandItem().useOn(ctx);
                                            c.getSource().sendSuccess(() -> Component.literal("hang: " + r), false);
                                            return r.consumesAction() ? 1 : 0;
                                        })))))
                .then(Commands.literal("selftest").requires(s -> s.hasPermission(2)).executes(c -> selftest(c.getSource()))));
    }

    private static int status(ServerPlayer p) {
        var s = p.getServer();
        int lvl = Bounty.level(s, p.getUUID());
        p.sendSystemMessage(lvl == 0 ? Component.translatable("message.tradewind_bounty_law.status_clean").withStyle(ChatFormatting.GREEN)
                : Component.translatable("message.tradewind_bounty_law.status", Bounty.LEVEL_NAMES[lvl],
                Money.format(Bounty.bounty(s, p.getUUID()))).withStyle(ChatFormatting.GOLD));
        return lvl;
    }

    private static int list(CommandSourceStack src) {
        Ledger l = Bounty.ledger(src.getServer());
        long now = BountyData.now(src.getServer());
        var r = BountyConfig.rules();
        var w = l.wanted(now, r, 1);
        if (w.isEmpty()) src.sendSuccess(() -> Component.translatable("message.tradewind_bounty_law.board_empty"), false);
        for (UUID id : w)
            src.sendSuccess(() -> Component.literal(l.entries().get(id).name + "  " + Bounty.LEVEL_NAMES[l.level(id, now, r)] + "  "
                    + Money.format(l.bounty(id, now, r))), false);
        return w.size();
    }

    private static int pay(ServerPlayer p) {
        long n = Settle.payFine(p);
        if (n == 0) p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.status_clean"));
        else if (n < 0) p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.cannot_pay",
                Money.format(Bounty.bounty(p.getServer(), p.getUUID()))).withStyle(ChatFormatting.RED));
        else p.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.paid", Money.format(n)).withStyle(ChatFormatting.GREEN));
        return (int) Math.max(0, n);
    }

    // ---- the lean-server driver: fake players commit crimes, get hunted, arrested ----

    private static int fails;

    private static void check(String what, boolean ok) {
        if (!ok) fails++;
        BountyLaw.LOG.info("SELFTEST {} {}", ok ? "PASS" : "FAIL", what);
    }

    private static int selftest(CommandSourceStack src) {
        ServerLevel lvl = src.getLevel();
        var server = src.getServer();
        var pos = src.getPosition();
        fails = 0;
        long run = System.nanoTime() & 0xffff;
        ServerPlayer crook = fake(lvl, "crook" + run, pos);
        ServerPlayer hunter = fake(lvl, "hunter" + run, pos);
        ServerPlayer bystander = fake(lvl, "claimless" + run, pos);
        ServerPlayer arrestee = fake(lvl, "arrestee" + run, pos);
        crook.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (ServerPlayer f : new ServerPlayer[]{hunter, bystander, arrestee}) f.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

        Villager[] v = new Villager[4];
        for (int i = 0; i < v.length; i++) {
            v[i] = EntityType.VILLAGER.spawn(lvl, net.minecraft.core.BlockPos.containing(pos.x + 1 + i, pos.y, pos.z + 2), MobSpawnType.COMMAND);
        }
        crook.teleportTo(lvl, pos.x, pos.y, pos.z, java.util.Set.of(), 0, 0);
        long now0 = BountyData.now(server);
        // 1. assault a witnessed villager
        v[0].hurt(lvl.damageSources().playerAttack(crook), 1f);
        check("assault adds points (witness: the villager)", Bounty.points(server, crook.getUUID()) == BountyConfig.points(Crime.ASSAULT));
        // 2. murder with a witness left
        v[1].hurt(lvl.damageSources().playerAttack(crook), 1000f);
        check("murder adds points", Bounty.points(server, crook.getUUID()) == BountyConfig.points(Crime.ASSAULT) + BountyConfig.points(Crime.MURDER));
        v[2].hurt(lvl.damageSources().playerAttack(crook), 1000f);
        int level = Bounty.level(server, crook.getUUID());
        long bounty = Bounty.bounty(server, crook.getUUID());
        check("second murder reaches level 2+ (level " + level + ", bounty " + bounty + ")", level >= 2 && bounty > 0);
        // 4. trade refusal and enforcer goal presence
        check("level >= refuseTradeLevel", level >= BountyConfig.refuseTradeLevel());
        // 5. claim without a poster in contract mode pays nothing; any_kill is config-driven so only checked in contract
        Money.pay(crook, bounty + 20);
        long purseBefore = Money.count(crook);
        // fake players cannot die (invulnerable), so post the real death event through the bus
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(crook, lvl.damageSources().playerAttack(bystander)));
        if (BountyConfig.claimMode() == io.github.connerkward.bountylaw.core.Claim.Mode.CONTRACT) {
            check("contract mode: kill without a poster pays nothing", Money.count(bystander) == 0);
        }
        check("death clears the ledger", Bounty.level(server, crook.getUUID()) == 0);
        // 5b. contract mode, with the poster: paid from the purse (cap by what is carried)
        ServerPlayer mark = fake(lvl, "mark" + run, pos);
        mark.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Bounty.addPoints(mark, 80, "selftest");
        long bm = Bounty.bounty(server, mark.getUUID());
        Money.pay(mark, bm - 10);
        ServerPlayer hunter2 = fake(lvl, "hunter2_" + run, pos);
        hunter2.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        hunter2.getInventory().placeItemBackInInventory(PosterItem.make(mark.getUUID(), "mark", "", bm));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(mark, lvl.damageSources().playerAttack(hunter2)));
        if (!BountyConfig.payMinted()) check("poster holder paid the purse, short of the bounty (" + Money.count(hunter2) + " of " + bm + ")", Money.count(hunter2) == bm - 10 && Money.count(mark) == 0);
        check("poster consumed and ledger cleared", !PosterItem.holds(hunter2, mark.getUUID()) && Bounty.level(server, mark.getUUID()) == 0);
        // 5c. an enforcer kill: the crown takes the purse up to the bounty, nobody is paid
        ServerPlayer outlaw = fake(lvl, "outlaw" + run, pos);
        outlaw.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Bounty.addPoints(outlaw, 60, "selftest");
        long bo = Bounty.bounty(server, outlaw.getUUID());
        Money.pay(outlaw, bo + 3);
        var golem = EntityType.IRON_GOLEM.spawn(lvl, net.minecraft.core.BlockPos.containing(pos.x + 3, pos.y, pos.z), MobSpawnType.COMMAND);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(outlaw, lvl.damageSources().mobAttack(golem)));
        check("enforcer (iron golem) kill: crown took " + bo + ", left " + Money.count(outlaw), Money.count(outlaw) == 3 && Bounty.level(server, outlaw.getUUID()) == 0);
        golem.discard();
        // 5d. a non-claim death (fall) ends the bounty and pays nobody
        ServerPlayer faller = fake(lvl, "faller" + run, pos);
        faller.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Bounty.addPoints(faller, 60, "selftest");
        Money.pay(faller, 50);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(faller, lvl.damageSources().fall()));
        check("fall death clears and keeps the purse", Bounty.level(server, faller.getUUID()) == 0 && Money.count(faller) == 50);
        // 5e. no witness: a lone kill 60 blocks from every other villager is no crime
        ServerPlayer lone = fake(lvl, "lone" + run, pos.add(60, 0, 0));
        lone.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Villager far = EntityType.VILLAGER.spawn(lvl, net.minecraft.core.BlockPos.containing(pos.x + 60, pos.y, pos.z), MobSpawnType.COMMAND);
        check("far villager spawned", far != null);
        if (far != null) {
            far.hurt(lvl.damageSources().playerAttack(lone), 1000f);
            check("unwitnessed murder adds no points", Bounty.points(server, lone.getUUID()) == 0);
        }
        // 6. a poster holder kills the wanted player and is paid from the purse
        Bounty.addPoints(arrestee, 60, "selftest");
        long b2 = Bounty.bounty(server, arrestee.getUUID());
        Money.pay(arrestee, b2 + 5);
        hunter.getInventory().placeItemBackInInventory(PosterItem.make(arrestee.getUUID(), "arrestee", "", b2));
        check("poster holder recognised", PosterItem.holds(hunter, arrestee.getUUID()));
        // 7. arrest: refused while healthy, allowed at low health
        String healthy = Settle.arrest(hunter, arrestee, false);
        check("arrest refused at full health (" + healthy + ")", healthy.equals("too_strong"));
        arrestee.setHealth(arrestee.getMaxHealth() * 0.2f);
        String done = Settle.arrest(hunter, arrestee, false);
        check("arrest at low health (" + done + ")", done.equals("ok"));
        check("arrest paid the hunter the bounty " + b2 + " (has " + Money.count(hunter) + ")", Money.count(hunter) == b2);
        check("arrest left the victim the rest", Money.count(arrestee) == 5);
        check("arrest cleared the ledger and consumed the poster", Bounty.level(server, arrestee.getUUID()) == 0 && !PosterItem.holds(hunter, arrestee.getUUID()));
        check("cuffed compat present=" + CuffedCompat.present() + "; fallback or cuffs applied",
                CuffedCompat.present() || arrestee.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN));
        // 8. piracy needs Caravan Roads
        boolean near = RoadCompat.nearRoad(lvl, net.minecraft.core.BlockPos.containing(pos), 24);
        check("road compat present=" + RoadCompat.present() + ", API resolved (nearRoad=" + near + ")", !RoadCompat.broken());
        // 9. fine
        ServerPlayer payer = fake(lvl, "payer" + run, pos);
        payer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Bounty.addPoints(payer, 50, "selftest");
        long fine = Bounty.bounty(server, payer.getUUID());
        check("cannot pay with an empty purse", Settle.payFine(payer) == -1);
        Money.pay(payer, fine);
        check("fine paid and cleared", Settle.payFine(payer) == fine && Bounty.level(server, payer.getUUID()) == 0 && Money.count(payer) == 0);
        for (Villager x : v) if (x != null && x.isAlive()) x.discard();
        // 10. hung posters follow the ledger: live amount, CLAIMED stamp, PARDONED stamp; the board pins the top wanted
        var wall = net.minecraft.core.BlockPos.containing(pos.x - 6, pos.y + 1, pos.z);
        lvl.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        lvl.setBlock(wall.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        var ppos = wall.east();
        lvl.setBlock(ppos, BountyLaw.WANTED_POSTER_BLOCK.get().defaultBlockState().setValue(WantedPosterBlock.FACING, net.minecraft.core.Direction.EAST), 3);
        var ppos2 = wall.above().east();
        lvl.setBlock(wall.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        lvl.setBlock(ppos2, BountyLaw.WANTED_POSTER_BLOCK.get().defaultBlockState().setValue(WantedPosterBlock.FACING, net.minecraft.core.Direction.EAST), 3);
        ServerPlayer w1 = fake(lvl, "wanted1_" + run, pos), w2 = fake(lvl, "wanted2_" + run, pos), w3 = fake(lvl, "wanted3_" + run, pos);
        Bounty.addPoints(w1, 60, "selftest");
        var be1 = (PosterBlockEntity) lvl.getBlockEntity(ppos);
        var be2 = (PosterBlockEntity) lvl.getBlockEntity(ppos2);
        be1.setData(new PosterData(w1.getUUID(), "wanted1", "", 0, io.github.connerkward.bountylaw.core.PosterState.LIVE)); be1.refresh(server);
        be2.setData(new PosterData(w2.getUUID(), "wanted2", "", 0, io.github.connerkward.bountylaw.core.PosterState.LIVE)); be2.refresh(server);
        check("poster reads the live bounty (" + be1.data().bounty + ")", be1.data().bounty == Bounty.bounty(server, w1.getUUID()) && be1.data().bounty > 0);
        check("poster of a clean target is pardoned at once", be2.data().state == io.github.connerkward.bountylaw.core.PosterState.PARDONED);
        Bounty.addPoints(w1, 40, "selftest");
        check("poster follows a raised bounty (" + be1.data().bounty + ")", be1.data().bounty == Bounty.bounty(server, w1.getUUID()));
        var bpos = net.minecraft.core.BlockPos.containing(pos.x - 6, pos.y + 1, pos.z + 3);
        lvl.setBlock(bpos, BountyLaw.BOUNTY_BOARD.get().defaultBlockState(), 3);
        Bounty.addPoints(w3, 30, "selftest");
        var board = (BoardBlockEntity) lvl.getBlockEntity(bpos);
        board.refresh(server);
        check("board pins wanted players (" + board.shown().size() + ")", board.shown().size() >= 2 && board.shown().get(0).bounty >= board.shown().get(1).bounty);
        Settle.settle(w1, hunter, false);
        check("claimed poster is stamped CLAIMED", be1.data().state == io.github.connerkward.bountylaw.core.PosterState.CLAIMED);
        be2.setData(new PosterData(w3.getUUID(), "wanted3", "", Bounty.bounty(server, w3.getUUID()), io.github.connerkward.bountylaw.core.PosterState.LIVE));
        Money.pay(w3, 100);
        Settle.payFine(w3);
        check("a paid fine stamps PARDONED", be2.data().state == io.github.connerkward.bountylaw.core.PosterState.PARDONED);
        var drops = net.minecraft.world.level.block.Block.getDrops(lvl.getBlockState(ppos), lvl, ppos, be1);
        check("drop gives the poster item back (" + drops.size() + ")", drops.size() == 1 && PosterItem.target(drops.get(0)) != null && PosterItem.target(drops.get(0)).equals(w1.getUUID()));
        for (var bp : new net.minecraft.core.BlockPos[]{ppos, ppos2, bpos, wall, wall.above(), wall.below()}) lvl.setBlock(bp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        String msg = "bounty selftest: " + (fails == 0 ? "ALL PASS" : fails + " FAILED");
        BountyLaw.LOG.info("SELFTEST {}", msg);
        src.sendSuccess(() -> Component.literal(msg), false);
        return fails == 0 ? 1 : 0;
    }

    private static int buildCheck(CommandSourceStack src, net.minecraft.core.BlockPos base) {
        ServerLevel lvl = src.getLevel();
        ServerPlayer b = fake(lvl, "builder", net.minecraft.world.phys.Vec3.atCenterOf(base));
        b.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var bell = new net.minecraft.core.BlockPos(base.getX(), base.getY(), base.getZ());
        java.util.Set<Long> wall = new java.util.HashSet<>();
        // a 6 wide, 3 high wall of stone bricks along x, laid on the ground at base with real placement
        for (int x = 0; x < 6; x++)
            for (int y = 0; y < 3; y++) {
                var below = base.offset(x, y - 1, 0);
                var target = base.offset(x, y, 0);
                b.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_BRICKS, 1));
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(below).add(0, 0.5, 0), net.minecraft.core.Direction.UP, below, false);
                var r = b.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(lvl, b, net.minecraft.world.InteractionHand.MAIN_HAND, b.getMainHandItem(), hit));
                if (lvl.getBlockState(target).is(Blocks.STONE_BRICKS)) wall.add(target.asLong());
            }
        int placed = wall.size();
        int recorded = 0;
        for (long l : wall) if (PlayerBuilds.touched(lvl, net.minecraft.core.BlockPos.of(l))) recorded++;
        int spotsWith = 0, spotsWithout = 0;
        for (boolean honour : new boolean[]{true, false}) {
            var spots = Plastering.candidates(lvl, bell, honour);
            int n = 0;
            for (var sp : spots) {
                var w = new net.minecraft.core.BlockPos(sp.x(), sp.y(), sp.z()).relative(net.minecraft.core.Direction.from3DDataValue(0));
                var dirs = new net.minecraft.core.Direction[]{net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST};
                var wp = new net.minecraft.core.BlockPos(sp.x(), sp.y(), sp.z()).relative(dirs[io.github.connerkward.bountylaw.core.Plaster.facingForWall(sp.facing())]);
                if (wall.contains(wp.asLong()) || wall.contains(new net.minecraft.core.BlockPos(sp.x(), sp.y(), sp.z()).asLong())) n++;
            }
            if (honour) spotsWith = n; else spotsWithout = n;
        }
        String msg = "buildcheck: placed " + placed + " of 18 wall blocks, recorded " + recorded + ", poster spots on the wall: " + spotsWithout + " without the record, " + spotsWith + " with it";
        BountyLaw.LOG.info("BUILDCHECK {}", msg);
        src.sendSuccess(() -> Component.literal(msg), false);
        return spotsWith == 0 ? 1 : 0;
    }

    private static ServerPlayer fake(ServerLevel lvl, String name, net.minecraft.world.phys.Vec3 pos) {
        ServerPlayer p = FakePlayerFactory.get(lvl, new GameProfile(UUID.nameUUIDFromBytes(("bountylaw:" + name).getBytes()), name));
        p.setPos(pos.x, pos.y, pos.z);
        p.setHealth(p.getMaxHealth());
        return p;
    }
}
