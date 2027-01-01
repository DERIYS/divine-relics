package com.deriys.divinerelics.boss.hrolf.grave;

import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Gathering;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

/**
 * The rune stone under which King Hrolf Kraki lies. Nobody can break it who is not in creative mode. It is two blocks high, so that one can put the key where one sees the slot. The lower one
 * knows everything, see {@link HrolfGraveEntity}.
 */
public class HrolfGrave extends BaseEntityBlock {
    /** Where its front looks. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<GraveState> STATE = EnumProperty.create("state", GraveState.class);

    /** The two steps and the slab, looking north or south. Lying across, x and z change places. */
    private static final VoxelShape STONE = Shapes.or(box(-5.0D, 0.0D, 1.0D, 21.0D, 5.0D, 15.0D), box(-2.5D, 5.0D, 2.0D, 18.5D, 9.5D, 14.0D), box(0.0D, 9.5D, 4.5D, 16.0D, 16.0D, 11.0D));
    private static final VoxelShape STONE_ACROSS = Shapes.or(box(1.0D, 0.0D, -5.0D, 15.0D, 5.0D, 21.0D), box(2.0D, 5.0D, -2.5D, 14.0D, 9.5D, 18.5D), box(5.0D, 9.5D, 0.0D, 11.5D, 16.0D, 16.0D));
    private static final VoxelShape TOP = box(0.0D, 0.0D, 4.5D, 16.0D, 16.0D, 11.0D);
    private static final VoxelShape TOP_ACROSS = box(4.5D, 0.0D, 0.0D, 11.5D, 16.0D, 16.0D);
    /** What lies on the ground until it has crumbled: one can walk over it. */
    private static final VoxelShape FLAGSTONES = box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D);

    public HrolfGrave(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(STATE, GraveState.ASLEEP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, STATE);
    }

    /** Both blocks of it change together. */
    static void change(Level level, BlockPos lower, GraveState state) {
        for (BlockPos place : new BlockPos[]{lower, lower.above()}) {
            BlockState now = level.getBlockState(place);
            if (now.getBlock() instanceof HrolfGrave) {
                level.setBlock(place, now.setValue(STATE, state), UPDATE_CLIENTS);
            }
        }
    }

    /** Puts a whole one there. */
    static void build(Level level, BlockPos lower, Direction facing) {
        BlockState stone = DRBlocks.HROLF_GRAVE.get().defaultBlockState().setValue(FACING, facing);
        level.setBlock(lower, stone, UPDATE_ALL);
        level.setBlock(lower.above(), stone.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
    }

    // ---------------------------------------------------------------- the key

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (state.getValue(STATE) != GraveState.ASLEEP || hand != InteractionHand.MAIN_HAND && !player.getItemInHand(hand).is(DRItems.SKOFNUNG_HILT.get())) {
            return InteractionResult.PASS;
        }
        ItemStack key = player.getItemInHand(hand);
        if (!key.is(DRItems.SKOFNUNG_HILT.get())) {
            if (player.getOffhandItem().is(DRItems.SKOFNUNG_HILT.get())) {
                return InteractionResult.PASS; // the other hand is next
            }
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.divinerelics.hrolf_grave.locked"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!Gathering.isWhole(key, DRItems.SKOFNUNG_HILT.get())) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.divinerelics.hrolf_grave.asleep"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && level.getBlockEntity(lower(state, pos)) instanceof HrolfGraveEntity grave) {
            boolean isUsedUp = !player.getAbilities().instabuild;
            grave.wake(isUsedUp);
            if (isUsedUp) {
                key.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    // ---------------------------------------------------------------- two blocks

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        boolean fits = above.getY() < context.getLevel().getMaxBuildHeight() && context.getLevel().getBlockState(above).canBeReplaced(context);
        return fits ? this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
    }

    /** One block does not stay without the other. */
    @Override
    public @NotNull BlockState updateShape(BlockState state, @NotNull Direction side, @NotNull BlockState other, @NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockPos otherPos) {
        Direction where = state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        return side == where && !other.is(this) ? Blocks.AIR.defaultBlockState() : state;
    }

    // ---------------------------------------------------------------- what it is like

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new HrolfGraveEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, DRBlockEntities.HROLF_GRAVE.get(), (world, pos, now, grave) -> grave.tick());
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        boolean isAcross = state.getValue(FACING).getAxis() == Direction.Axis.X;
        boolean isLower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (!state.getValue(STATE).isWhole()) {
            return isLower ? FLAGSTONES : Shapes.empty();
        }
        if (isLower) {
            return isAcross ? STONE_ACROSS : STONE;
        }
        return isAcross ? TOP_ACROSS : TOP;
    }

    /** Where it has burst he stands, and one walks through what is left of it. */
    @Override
    public @NotNull VoxelShape getCollisionShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return state.getValue(STATE).isWhole() ? this.getShape(state, level, pos, context) : Shapes.empty();
    }

    @Override
    public @NotNull PushReaction getPistonPushReaction(@NotNull BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public @NotNull BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
