package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Claim;
import io.github.connerkward.bountylaw.core.Crime;
import io.github.connerkward.bountylaw.core.Rules;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/tradewind_bounty_law-common.toml}. */
public final class BountyConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.ConfigValue<String> CLAIM_MODE;
    private static final ModConfigSpec.BooleanValue PAY_MINT;
    private static final ModConfigSpec.BooleanValue VILLAGE_BOARDS, PLASTER;
    private static final ModConfigSpec.IntValue POSTERS_PER_VILLAGE;
    private static final ModConfigSpec.DoubleValue CLAIMED_DAYS;
    private static final Map<Crime, ModConfigSpec.IntValue> CRIME = new EnumMap<>(Crime.class);
    private static final ModConfigSpec.IntValue WITNESS_RADIUS;
    private static final ModConfigSpec.IntValue L1, L2, L3;
    private static final ModConfigSpec.DoubleValue DECAY, UNITS_PER_POINT;
    private static final ModConfigSpec.IntValue REFUSE_TRADE, ENFORCER_MIN, BOARD_MIN, PIRATE_RADIUS;
    private static final ModConfigSpec.DoubleValue ARREST_FRACTION;
    private static final ModConfigSpec.ConfigValue<String> CUFFED_ITEM;
    private static final ModConfigSpec.ConfigValue<String> MONEY_ITEM;
    private static final ModConfigSpec.IntValue MONEY_ITEMS_PER_UNIT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Master switch. Off: no crimes are recorded and nothing is enforced.").define("enabled", true);
        CLAIM_MODE = b.comment("N9, who collects a wanted player's bounty.",
                "contract = only a holder of the target's Wanted Poster (default); any_kill = anyone who kills a wanted player;",
                "enforcers_only = players never collect.")
                .define("claimMode", "contract");
        PAY_MINT = b.comment("false (default): a claim is paid from the victim's purse, up to the bounty, nothing is minted.",
                "true: the claimant is paid the full bounty out of thin air and the victim loses nothing.")
                .define("payMinted", false);
        VILLAGE_BOARDS = b.comment("Place a Bounty Board beside the bell of each village when it is first loaded (new and existing villages).")
                .define("villageBoards", true);
        PLASTER = b.comment("Hang the Wanted Posters of wanted players on house walls in every village (new and existing villages).")
                .define("plasterTowns", true);
        POSTERS_PER_VILLAGE = b.comment("Most posters hung automatically in one village (spread across the wanted players by bounty size).")
                .defineInRange("postersPerVillage", 6, 0, 24);
        CLAIMED_DAYS = b.comment("How long a CLAIMED or PARDONED poster stays up, in game days, before it is taken down or replaced.")
                .defineInRange("claimedPosterDays", 1.0, 0.0, 100.0);
        b.push("crimes");
        for (Crime c : Crime.values())
            CRIME.put(c, b.comment("Points for " + c.key + (c.needsWitness ? " (needs a witness)" : " (no witness needed)"))
                    .defineInRange(c.key, c.defaultPoints, 0, 1000));
        WITNESS_RADIUS = b.comment("Blocks within which a villager or iron golem with line of sight witnesses a crime.")
                .defineInRange("witnessRadius", 16, 1, 64);
        PIRATE_RADIUS = b.comment("Piracy: blocks from a Caravan Roads road within which hurting trade-route traffic is piracy.",
                "Needs Caravan Roads installed; 0 turns piracy off.").defineInRange("pirateRoadRadius", 24, 0, 128);
        b.pop();
        b.push("wanted");
        L1 = b.comment("Points for level 1 (noticed, on the board).").defineInRange("level1", 10, 1, 10000);
        L2 = b.comment("Points for level 2 (wanted).").defineInRange("level2", 40, 1, 10000);
        L3 = b.comment("Points for level 3 (outlaw).").defineInRange("level3", 100, 1, 10000);
        DECAY = b.comment("Points forgiven per game day (counted from game time, so only while the server runs).")
                .defineInRange("decayPerDay", 20.0, 0.0, 10000.0);
        UNITS_PER_POINT = b.comment("Bounty in currency units per point.").defineInRange("unitsPerPoint", 0.5, 0.01, 1000.0);
        REFUSE_TRADE = b.comment("Villagers refuse to trade from this level up. 0 = never.").defineInRange("refuseTradeLevel", 2, 0, 3);
        ENFORCER_MIN = b.comment("Enforcers (entity tag tradewind_bounty_law:enforcers) hunt the player from this level up. 0 = never.")
                .defineInRange("enforcerMinLevel", 2, 0, 3);
        BOARD_MIN = b.comment("A player is on the Bounty Board, and claimable, from this level up.").defineInRange("boardMinLevel", 1, 1, 3);
        ARREST_FRACTION = b.comment("A poster holder can arrest the target at or under this fraction of max health.")
                .defineInRange("arrestHealthFraction", 0.25, 0.0, 1.0);
        CUFFED_ITEM = b.comment("Arrest restraint item when Cuffed Ported (cuffed_ported) is installed.").define("cuffedItem", "cuffed:shackles");
        b.pop();
        b.push("money");
        MONEY_ITEM = b.comment("Fallback money, used ONLY when the Tradewind Currency mod is not installed (with it, its currency.json decides).")
                .define("fallbackItem", "minecraft:emerald");
        MONEY_ITEMS_PER_UNIT = b.comment("Fallback money: items that make up 1 bounty unit. Default 1.")
                .defineInRange("fallbackItemsPerUnit", 1, 1, 64);
        b.pop();
        SPEC = b.build();
    }

    private BountyConfig() {}

    private static boolean loaded() { return SPEC.isLoaded(); }

    public static boolean enabled() { try { return !loaded() || ENABLED.get(); } catch (RuntimeException e) { return true; } }
    public static Claim.Mode claimMode() { try { return loaded() ? Claim.Mode.parse(CLAIM_MODE.get()) : Claim.Mode.CONTRACT; } catch (RuntimeException e) { return Claim.Mode.CONTRACT; } }
    public static boolean villageBoards() { try { return !loaded() || VILLAGE_BOARDS.get(); } catch (RuntimeException e) { return true; } }
    public static boolean plasterTowns() { try { return !loaded() || PLASTER.get(); } catch (RuntimeException e) { return true; } }
    public static int postersPerVillage() { try { return loaded() ? POSTERS_PER_VILLAGE.get() : 6; } catch (RuntimeException e) { return 6; } }
    public static long claimedPosterTicks() { try { return (long) ((loaded() ? CLAIMED_DAYS.get() : 1.0) * 24000L); } catch (RuntimeException e) { return 24000L; } }
    public static boolean payMinted() { try { return loaded() && PAY_MINT.get(); } catch (RuntimeException e) { return false; } }
    public static int points(Crime c) { try { return loaded() ? CRIME.get(c).get() : c.defaultPoints; } catch (RuntimeException e) { return c.defaultPoints; } }
    public static int witnessRadius() { try { return loaded() ? WITNESS_RADIUS.get() : 16; } catch (RuntimeException e) { return 16; } }
    public static int pirateRadius() { try { return loaded() ? PIRATE_RADIUS.get() : 24; } catch (RuntimeException e) { return 24; } }
    public static int refuseTradeLevel() { try { return loaded() ? REFUSE_TRADE.get() : 2; } catch (RuntimeException e) { return 2; } }
    public static int enforcerMinLevel() { try { return loaded() ? ENFORCER_MIN.get() : 2; } catch (RuntimeException e) { return 2; } }
    public static int boardMinLevel() { try { return loaded() ? BOARD_MIN.get() : 1; } catch (RuntimeException e) { return 1; } }
    public static double arrestFraction() { try { return loaded() ? ARREST_FRACTION.get() : 0.25; } catch (RuntimeException e) { return 0.25; } }
    public static String cuffedItem() { try { return loaded() ? CUFFED_ITEM.get() : "cuffed:shackles"; } catch (RuntimeException e) { return "cuffed:shackles"; } }

    public static Rules rules() {
        try {
            if (!loaded()) return Rules.DEFAULT;
            return new Rules(L1.get(), Math.max(L1.get(), L2.get()), Math.max(L2.get(), L3.get()), DECAY.get(), UNITS_PER_POINT.get());
        } catch (RuntimeException e) { return Rules.DEFAULT; }
    }

    static String fallbackItem() { try { return loaded() ? MONEY_ITEM.get() : "minecraft:emerald"; } catch (RuntimeException e) { return "minecraft:emerald"; } }
    static int itemsPerUnit() { try { return loaded() ? MONEY_ITEMS_PER_UNIT.get() : 1; } catch (RuntimeException e) { return 1; } }
}
