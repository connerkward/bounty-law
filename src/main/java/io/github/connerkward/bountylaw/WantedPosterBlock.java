package io.github.connerkward.bountylaw;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.RenderShape;

/** A Wanted Poster hung on a wall like a painting. FACING is the side it faces; the 1 px plate sits against the wall. */
public final class WantedPosterBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape NORTH = Block.box(2, 0, 15, 14, 16, 16);
    private static final VoxelShape SOUTH = Block.box(2, 0, 0, 14, 16, 1);
    private static final VoxelShape WEST = Block.box(15, 0, 2, 16, 16, 14);
    private static final VoxelShape EAST = Block.box(0, 0, 2, 1, 16, 14);

    public WantedPosterBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case SOUTH -> SOUTH; case WEST -> WEST; case EAST -> EAST; default -> NORTH;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PosterBlockEntity(pos, state); }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        Direction f = s.getValue(FACING);
        BlockPos support = p.relative(f.getOpposite());
        return l.getBlockState(support).isFaceSturdy(l, support, f);
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        return d == s.getValue(FACING).getOpposite() && !canSurvive(s, l, p) ? Blocks.AIR.defaultBlockState() : s;
    }

    /** Breaking (by hand, a wall going away, an explosion) gives the poster item back, with its target. */
    @Override
    protected List<ItemStack> getDrops(BlockState s, LootParams.Builder b) {
        BlockEntity be = b.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof PosterBlockEntity p && p.data().id != null)
            return List.of(PosterItem.make(p.data().id, p.data().name, p.data().skin, Math.max(0, p.data().bounty)));
        return List.of();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof PosterBlockEntity p && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            p.refresh(sp.getServer());
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    p.data().state == io.github.connerkward.bountylaw.core.PosterState.LIVE
                            ? "message.tradewind_bounty_law.poster_live" : "message.tradewind_bounty_law.poster_lapsed",
                    p.data().name, Money.format(p.data().bounty)));
        }
        return InteractionResult.CONSUME;
    }
}
