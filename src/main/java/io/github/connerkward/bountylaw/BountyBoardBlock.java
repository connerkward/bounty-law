package io.github.connerkward.bountylaw;

import io.github.connerkward.bountylaw.core.Ledger;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The village notice board: lists wanted players; sneak-use hands out a Wanted Poster. */
public final class BountyBoardBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BountyBoardBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BoardBlockEntity(pos, state); }


    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        MinecraftServer s = sp.getServer();
        Ledger l = Bounty.ledger(s);
        long now = BountyData.now(s);
        var r = BountyConfig.rules();
        List<UUID> wanted = l.wanted(now, r, BountyConfig.boardMinLevel());
        if (wanted.isEmpty()) {
            sp.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.board_empty").withStyle(ChatFormatting.GRAY));
            return InteractionResult.CONSUME;
        }
        if (!player.isShiftKeyDown()) {
            sp.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.board_header").withStyle(ChatFormatting.GOLD));
            for (UUID id : wanted)
                sp.sendSystemMessage(Component.literal(" " + l.entries().get(id).name + "  "
                        + Bounty.LEVEL_NAMES[l.level(id, now, r)] + "  " + Money.format(l.bounty(id, now, r))).withStyle(ChatFormatting.YELLOW));
            sp.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.board_hint").withStyle(ChatFormatting.DARK_GRAY));
            return InteractionResult.CONSUME;
        }
        for (UUID id : wanted) {
            if (id.equals(sp.getUUID()) || PosterItem.holds(sp, id)) continue;
            String name = l.entries().get(id).name;
            sp.getInventory().placeItemBackInInventory(PosterItem.make(id, name, l.entries().get(id).skin, l.bounty(id, now, r)));
            sp.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.poster_taken", name).withStyle(ChatFormatting.GOLD));
            ServerPlayer target = s.getPlayerList().getPlayer(id);
            if (target != null)
                target.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.hunted_by", sp.getDisplayName())
                        .withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }
        sp.sendSystemMessage(Component.translatable("message.tradewind_bounty_law.board_none_new").withStyle(ChatFormatting.GRAY));
        return InteractionResult.CONSUME;
    }
}
