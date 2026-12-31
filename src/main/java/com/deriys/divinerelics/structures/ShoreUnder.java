package com.deriys.divinerelics.structures;

import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Looks whether a structure with a lake side would lie on a shore here: behind it land, before it open water, and nowhere much higher than the water. */
record ShoreUnder(ChunkGenerator generator, LevelHeightAccessor heightAccessor, RandomState randomState) {
    /** So far apart are the measured columns along the shore. */
    private static final int GRID = 7;
    /** How far outside the structure there still has to be water. */
    private static final int[] OUT_ON_THE_LAKE = {4, 9};

    /** Height of the topmost layer of water in this world. */
    int waterLevel() {
        return this.generator.getSeaLevel() - 1;
    }

    /**
     * @param lakeSide where the structure looks onto the water, in the world
     * @param most     so many blocks the land may rise above the water
     */
    boolean suits(BoundingBox footprint, Direction lakeSide, int most) {
        boolean alongX = lakeSide.getAxis() == Direction.Axis.Z;
        int wide = alongX ? footprint.getXSpan() : footprint.getZSpan();
        int deep = alongX ? footprint.getZSpan() : footprint.getXSpan();
        int steps = (wide - 2) / GRID + 1;
        int wetBehind = 0;
        int wetBefore = 0;
        for (int i = 0; i <= steps; i++) {
            int along = (wide - 1) * i / steps;
            for (int out : new int[]{1 - deep, (1 - deep) * 2 / 3, (1 - deep) / 3, 0}) {
                Column column = this.at(footprint, lakeSide, along, out);
                if (Math.abs(column.height() - this.waterLevel()) > (column.wet() ? 0 : most)) {
                    return false;
                }
                wetBehind += column.wet() && out < (1 - deep) / 2 ? 1 : 0;
            }
            for (int out : OUT_ON_THE_LAKE) {
                wetBefore += this.at(footprint, lakeSide, along, out).wet() ? 1 : 0;
            }
        }
        return wetBehind * 3 <= (steps + 1) * 2 && wetBefore * 3 >= (steps + 1) * OUT_ON_THE_LAKE.length * 2;
    }

    private record Column(int height, boolean wet) {
    }

    /** The land so many blocks along the shore, and so many blocks out on the lake from the edge of the structure. */
    private Column at(BoundingBox footprint, Direction lakeSide, int along, int out) {
        int x = switch (lakeSide) {
            case WEST -> footprint.minX() - out;
            case EAST -> footprint.maxX() + out;
            default -> footprint.minX() + along;
        };
        int z = switch (lakeSide) {
            case NORTH -> footprint.minZ() - out;
            case SOUTH -> footprint.maxZ() + out;
            default -> footprint.minZ() + along;
        };
        NoiseColumn column = this.generator.getBaseColumn(x, z, this.heightAccessor, this.randomState);
        int height = NoWaterNearbyStructure.surfaceY(column, this.heightAccessor);
        return new Column(height, NoWaterNearbyStructure.isFluid(column, height));
    }
}
