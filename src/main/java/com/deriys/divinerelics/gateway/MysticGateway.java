package com.deriys.divinerelics.gateway;

import com.deriys.divinerelics.entities.client.gateway.GatewayClient;
import com.deriys.divinerelics.init.DRBlockEntities;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The Mystic Gateway: a door of boards in an arch of field stones, or what is left of it. Nobody can break it who is not in creative mode. It is three blocks wide and three high; the lowest one in the middle
 * knows everything, see {@link MysticGatewayEntity}.
 */
public class MysticGateway extends BaseEntityBlock {
    /** Where its front looks. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<GatewayState> STATE = EnumProperty.create("state", GatewayState.class);
    public static final EnumProperty<Column> COLUMN = EnumProperty.create("column", Column.class);
    private static final int HEIGHT = 3;
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, HEIGHT - 1);

    /** As somebody sees them who stands in front of it. */
    public enum Column implements StringRepresentable {
        LEFT(1), MIDDLE(0), RIGHT(-1);

        /** How many blocks to the left. */
        private final int left;

        Column(int left) {
            this.left = left;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** The hit boxes of its blocks for each direction: first the columns, then the rows from below. */
    private static final Map<Direction, VoxelShape[][]> HEAP = turned(new VoxelShape[][]{
            {box(4.0D, 0.0D, 1.0D, 16.0D, 16.0D, 15.0D), box(5.0D, 0.0D, 3.0D, 16.0D, 7.0D, 15.0D), Shapes.empty()},
            {box(0.0D, 0.0D, 6.0D, 16.0D, 13.0D, 10.0D), Shapes.empty(), Shapes.empty()},
            {box(0.0D, 0.0D, 1.0D, 12.0D, 14.0D, 14.0D), Shapes.empty(), Shapes.empty()}});
    private static final VoxelShape LEFT_STONES = box(4.0D, 0.0D, 1.0D, 16.0D, 16.0D, 15.0D);
    private static final VoxelShape RIGHT_STONES = box(0.0D, 0.0D, 1.0D, 12.0D, 16.0D, 15.0D);
    private static final VoxelShape BOARDS = box(0.0D, 0.0D, 6.0D, 16.0D, 16.0D, 10.0D);
    private static final VoxelShape LEFT_TOP = box(1.0D, 0.0D, 2.0D, 16.0D, 12.0D, 14.0D);
    private static final VoxelShape RIGHT_TOP = box(0.0D, 0.0D, 2.0D, 15.0D, 12.0D, 14.0D);
    private static final VoxelShape CROWN = box(0.0D, 7.0D, 1.0D, 16.0D, 16.0D, 15.0D);
    private static final Map<Direction, VoxelShape[][]> CLOSED = turned(new VoxelShape[][]{
            {Shapes.or(LEFT_STONES, box(0.0D, 0.0D, 6.0D, 4.0D, 16.0D, 10.0D)), Shapes.or(LEFT_STONES, box(0.0D, 0.0D, 6.0D, 4.0D, 16.0D, 10.0D)), LEFT_TOP},
            {BOARDS, BOARDS, Shapes.or(CROWN, box(0.0D, 0.0D, 6.0D, 16.0D, 7.0D, 10.0D))},
            {Shapes.or(RIGHT_STONES, box(12.0D, 0.0D, 6.0D, 16.0D, 16.0D, 10.0D)), Shapes.or(RIGHT_STONES, box(12.0D, 0.0D, 6.0D, 16.0D, 16.0D, 10.0D)), RIGHT_TOP}});
    /** One can walk through. */
    private static final Map<Direction, VoxelShape[][]> OPEN = turned(new VoxelShape[][]{{LEFT_STONES, LEFT_STONES, LEFT_TOP}, {Shapes.empty(), Shapes.empty(), CROWN}, {RIGHT_STONES, RIGHT_STONES, RIGHT_TOP}});

    public MysticGateway(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, GatewayState.BROKEN).setValue(COLUMN, Column.MIDDLE).setValue(ROW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATE, COLUMN, ROW);
    }

    /** They are written down looking north. There the left column lies in the east. */
    private static Map<Direction, VoxelShape[][]> turned(VoxelShape[][] north) {
        Map<Direction, VoxelShape[][]> all = new EnumMap<>(Direction.class);
        Direction direction = Direction.NORTH;
        VoxelShape[][] now = north;
        for (int i = 0; i < 4; i++) {
            all.put(direction, now);
            VoxelShape[][] next = new VoxelShape[now.length][];
            for (int column = 0; column < now.length; column++) {
                next[column] = Arrays.stream(now[column]).map(MysticGateway::quarterTurn).toArray(VoxelShape[]::new);
            }
            now = next;
            direction = direction.getClockWise();
        }
        return all;
    }

    private static VoxelShape quarterTurn(VoxelShape shape) {
        VoxelShape[] turned = {Shapes.empty()};
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> turned[0] = Shapes.or(turned[0], Shapes.box(1.0D - z1, y0, x0, 1.0D - z0, y1, x1)));
        return turned[0];
    }

    // ---------------------------------------------------------------- nine blocks

    /** Where the block stands that knows everything. */
    public static BlockPos middle(BlockState state, BlockPos pos) {
        return pos.below(state.getValue(ROW)).relative(state.getValue(FACING).getClockWise(), -state.getValue(COLUMN).left);
    }

    private static void forEach(BlockPos middle, Direction facing, BiConsumer<BlockPos, BlockState> what) {
        BlockState state = DRBlocks.MYSTIC_GATEWAY.get().defaultBlockState().setValue(FACING, facing);
        for (Column column : Column.values()) {
            for (int row = 0; row < HEIGHT; row++) {
                what.accept(middle.relative(facing.getClockWise(), column.left).above(row), state.setValue(COLUMN, column).setValue(ROW, row));
            }
        }
    }

    /** Puts one there. */
    public static void build(LevelAccessor level, BlockPos middle, Direction facing, GatewayState state) {
        forEach(middle, facing, (place, block) -> level.setBlock(place, block.setValue(STATE, state), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE));
    }

    /** All its blocks change together. */
    static void change(Level level, BlockPos middle, GatewayState state) {
        BlockState now = level.getBlockState(middle);
        if (now.getBlock() instanceof MysticGateway) {
            build(level, middle, now.getValue(FACING), state);
        }
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        boolean[] fits = {context.getClickedPos().getY() + HEIGHT <= context.getLevel().getMaxBuildHeight()};
        forEach(context.getClickedPos(), facing, (place, block) -> fits[0] &= context.getLevel().getBlockState(place).canBeReplaced(context));
        return fits[0] ? this.defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        build(level, pos, state.getValue(FACING), state.getValue(STATE));
    }

    /** None of its blocks stays without the others. */
    @Override
    public void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState next, boolean isMoving) {
        super.onRemove(state, level, pos, next, isMoving);
        if (!next.is(this)) {
            forEach(middle(state, pos), state.getValue(FACING), (place, block) -> {
                BlockState other = level.getBlockState(place);
                if (other.is(this) && other.getValue(FACING) == block.getValue(FACING) && other.getValue(COLUMN) == block.getValue(COLUMN) && other.getValue(ROW).equals(block.getValue(ROW))) {
                    level.setBlock(place, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
                }
            });
        }
    }

    // ---------------------------------------------------------------- the seed

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        return hand == InteractionHand.MAIN_HAND ? touch(level, middle(state, pos), player) : InteractionResult.PASS;
    }

    /** Somebody touches it with whatever they have in their main hand. */
    public static InteractionResult touch(Level level, BlockPos middle, Player player) {
        if (!(level.getBlockEntity(middle) instanceof MysticGatewayEntity gateway) || gateway.isWayBack()) {
            return InteractionResult.PASS;
        }
        GatewayState state = gateway.getState();
        if (state != GatewayState.BROKEN && state != GatewayState.WHOLE) {
            return InteractionResult.CONSUME;
        }
        if (!player.getMainHandItem().is(DRItems.YGGDRASIL_SEED.get())) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.divinerelics.mystic_gateway." + (state == GatewayState.BROKEN ? "broken" : "asleep")), true);
            }
        } else if (state == GatewayState.WHOLE) {
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GatewayClient.openMenu(middle));
            } else {
                gateway.expectVisitors();
            }
        } else if (!level.isClientSide) {
            gateway.assemble();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---------------------------------------------------------------- what it is like

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, BlockState state) {
        return state.getValue(COLUMN) == Column.MIDDLE && state.getValue(ROW) == 0 ? new MysticGatewayEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, DRBlockEntities.MYSTIC_GATEWAY.get(), (world, pos, now, gateway) -> gateway.tick());
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        GatewayState now = state.getValue(STATE);
        return (now == GatewayState.OPEN ? OPEN : now.stands() ? CLOSED : HEAP).get(state.getValue(FACING))[state.getValue(COLUMN).ordinal()][state.getValue(ROW)];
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
    public @NotNull BlockState mirror(BlockState state, @NotNull Mirror mirror) {
        BlockState turned = state.rotate(mirror.getRotation(state.getValue(FACING)));
        Column column = state.getValue(COLUMN);
        return mirror == Mirror.NONE || column == Column.MIDDLE ? turned : turned.setValue(COLUMN, column == Column.LEFT ? Column.RIGHT : Column.LEFT);
    }
}
