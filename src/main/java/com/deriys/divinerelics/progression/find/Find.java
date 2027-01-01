package com.deriys.divinerelics.progression.find;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ToolActions;
import org.jetbrains.annotations.NotNull;

/**
 * Something precious that lies in an old place. Everybody takes theirs with a right-click, once, and no longer sees it afterwards; for all others it is still there. Nobody can break it. Structures bring it
 * along, and {@link FindEntity} knows what it is. Whoever comes near hears it chime now and then.
 */
public class Find extends BaseEntityBlock {
    /** Where its front looks. What hangs, hangs on the block behind it. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<FindPlace> PLACE = EnumProperty.create("place", FindPlace.class);
    private static final VoxelShape ON_THE_GROUND = box(1.0D, 0.0D, 1.0D, 15.0D, 3.0D, 15.0D);
    private static final VoxelShape[] ON_THE_WALL = new VoxelShape[]{box(1.0D, 1.0D, 0.0D, 15.0D, 15.0D, 3.0D), box(13.0D, 1.0D, 1.0D, 16.0D, 15.0D, 15.0D), box(1.0D, 1.0D, 13.0D, 15.0D, 15.0D, 16.0D),
            box(0.0D, 1.0D, 1.0D, 3.0D, 15.0D, 15.0D)};

    public Find(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PLACE, FindPlace.LYING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PLACE);
    }

    private static boolean opensIce(ItemStack tool) {
        return tool.canPerformAction(ToolActions.PICKAXE_DIG) || tool.getItem() instanceof FlintAndSteelItem || tool.getItem() instanceof FireChargeItem;
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FindEntity find) || find.isTakenBy(player)) {
            return InteractionResult.PASS;
        }
        if (state.getValue(PLACE) == FindPlace.FROZEN && !opensIce(player.getMainHandItem()) && !opensIce(player.getOffhandItem())) {
            if (hand == InteractionHand.MAIN_HAND && !level.isClientSide) {
                player.displayClientMessage(Component.translatable("block.divinerelics.find.frozen"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            find.giveTo(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        Player player = level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 12.0D, false); // whose own game this is
        if (player != null && level.getBlockEntity(pos) instanceof FindEntity find && !find.isTakenBy(player)) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 0.3D + 0.7D * random.nextDouble(), pos.getZ() + random.nextDouble(), 0.0D, 0.01D, 0.0D);
            if (random.nextInt(4) == 0) {
                level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.6F + 0.3F * random.nextFloat(), false);
            }
        }
    }

    // ---------------------------------------------------------------- what it is like

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new FindEntity(pos, state);
    }

    @Override
    public @NotNull RenderShape getRenderShape(BlockState state) {
        return state.getValue(PLACE) == FindPlace.FROZEN ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    public @NotNull VoxelShape getShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return switch (state.getValue(PLACE)) {
            case FROZEN -> Shapes.block();
            case HANGING -> ON_THE_WALL[state.getValue(FACING).get2DDataValue()];
            case LYING, SUNK -> ON_THE_GROUND;
        };
    }

    @Override
    public @NotNull VoxelShape getCollisionShape(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return state.getValue(PLACE) == FindPlace.FROZEN ? Shapes.block() : Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    public @NotNull FluidState getFluidState(BlockState state) {
        return state.getValue(PLACE) == FindPlace.SUNK ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public @NotNull ItemStack getCloneItemStack(@NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull BlockState state) {
        return level.getBlockEntity(pos) instanceof FindEntity find ? find.getThing().copy() : ItemStack.EMPTY;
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
