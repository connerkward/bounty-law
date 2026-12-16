package io.github.connerkward.bountylaw;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(BountyLaw.MODID)
public final class BountyLaw {
    public static final String MODID = "tradewind_bounty_law";
    public static final Logger LOG = LogUtils.getLogger();

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredBlock<BountyBoardBlock> BOUNTY_BOARD = BLOCKS.registerBlock("bounty_board", BountyBoardBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS));
    public static final DeferredItem<BlockItem> BOUNTY_BOARD_ITEM = ITEMS.registerSimpleBlockItem(BOUNTY_BOARD);
    public static final DeferredItem<PosterItem> WANTED_POSTER = ITEMS.registerItem("wanted_poster", PosterItem::new,
            new Item.Properties().stacksTo(1));

    /** Mobs that hunt wanted players (the faction hook). */
    public static final TagKey<EntityType<?>> ENFORCERS = TagKey.create(Registries.ENTITY_TYPE, id("enforcers"));
    /** Trade-route traffic: hurting these near a road is piracy. */
    public static final TagKey<EntityType<?>> CARAVAN_FOLK = TagKey.create(Registries.ENTITY_TYPE, id("caravan_folk"));

    public BountyLaw(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, BountyConfig.SPEC);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(BOUNTY_BOARD_ITEM);
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(WANTED_POSTER);
        });
        NeoForge.EVENT_BUS.register(CrimeEvents.class);
        NeoForge.EVENT_BUS.addListener(BountyCommand::register);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }
}
