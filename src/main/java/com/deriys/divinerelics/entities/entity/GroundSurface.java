package com.deriys.divinerelics.entities.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Finds the ground for everything that runs along it or lies on it: the surface that players see, which is not always the one they stand on.
 * Water counts as ground: lightning runs over it.
 */
public final class GroundSurface {
    /** The ground is higher than one could climb. */
    public static final double WALL = Double.POSITIVE_INFINITY;
    /** There is no ground within reach. */
    public static final double NONE = Double.NEGATIVE_INFINITY;
    private static final double ROUNDING = 1.0E-4D;
    /** Everybody sinks into snow by one layer, so this much of it lies above their soles. */
    private static final double SNOW_LAYER = 0.125D;

    private GroundSurface() {
    }

    /**
     * How high the ground is at x and z for somebody who comes from the height {@code y}. It looks at a handful of blocks at most.
     *
     * @param climb how much higher the ground may be
     * @param down  how much lower it may be
     * @return its height, {@link #WALL} or {@link #NONE}
     */
    public static double at(Level level, double x, double z, double y, double climb, int down) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        if (!level.hasChunk(SectionPos.blockToSectionCoord(blockX), SectionPos.blockToSectionCoord(blockZ))) {
            return NONE; // never load a part of the world only to look at its ground
        }
        double highest = y + climb + ROUNDING;
        int top = Mth.floor(highest);
        int lowest = Mth.floor(y - down);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int blockY = top; blockY >= lowest; blockY--) {
            BlockState state = level.getBlockState(pos.set(blockX, blockY, blockZ));
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, pos);
            FluidState fluid = state.getFluidState();
            boolean snow = state.is(BlockTags.SNOW);
            if (shape.isEmpty() && fluid.isEmpty() && !snow) {
                continue; // grass, flowers, torches
            }
            // Snow, soul sand and mud look higher than they are to stand on. What lies on them has to be on top, or nobody would see it.
            double visible = shape.isEmpty() && !snow ? 0.0D : top(state.getShape(level, pos));
            double solid = shape.isEmpty() && snow ? visible - SNOW_LAYER : top(shape);
            double water = fluid.isEmpty() ? 0.0D : fluid.getOwnHeight();
            return blockY + Math.max(solid, water) > highest ? WALL : blockY + Math.max(Math.max(solid, visible), water);
        }
        return NONE;
    }

    private static double top(VoxelShape shape) {
        return shape.isEmpty() ? 0.0D : shape.max(Direction.Axis.Y);
    }

    /** The ground nearest to the height {@code y}: up through the hill if it lies in one, or else below. */
    public static double nearest(Level level, double x, double z, double y, int up, int down) {
        for (int climb = 1; climb <= up; climb++) {
            double surface = at(level, x, z, y, climb, down);
            if (surface != WALL) {
                return surface;
            }
        }
        return WALL;
    }
}
