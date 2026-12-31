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
    /** Rows of columns that have to be mostly water, so many blocks out from the front edge of the structure. */
    private static final int[] ON_THE_LAKE = {0, 4, 9};

    /** Height of the topmost layer of water in this world. */
    int waterLevel() {
        return this.generator.getSeaLevel() - 1;
    }

    /**
     * @param lakeSide where the structure looks onto the water, in the world
     * @param most     so many blocks the land may rise above the water
     * @param deepest  so many blocks below the water the bed may lie under the structure: over deeper water it would hang
     */
    boolean suits(BoundingBox footprint, Direction lakeSide, int most, int deepest) {
        boolean alongX = lakeSide.getAxis() == Direction.Axis.Z;
        int wide = alongX ? footprint.getXSpan() : footprint.getZSpan();
        int deep = alongX ? footprint.getZSpan() : footprint.getXSpan();
        int steps = (wide - 2) / GRID + 1;
        for (int out : new int[]{1 - deep, (1 - deep) * 2 / 3, (1 - deep) / 3, 0}) {
            int wet = 0;
            for (int i = 0; i <= steps; i++) {
                Column column = this.at(footprint, lakeSide, (wide - 1) * i / steps, out);
                if (Math.abs(column.height() - this.waterLevel()) > (column.wet() ? 0 : most) || column.depth() > deepest) {
                    return false;
                }
                wet += column.wet() ? 1 : 0;
            }
            if (out == 1 - deep && wet * 6 > steps + 1) { // the row at the back is land
                return false;
            }
        }
        for (int out : ON_THE_LAKE) {
            int wet = 0;
            for (int i = 0; i <= steps; i++) {
                wet += this.at(footprint, lakeSide, (wide - 1) * i / steps, out).wet() ? 1 : 0;
            }
            if (wet * 3 < (steps + 1) * 2) { // no bank may cut it off
                return false;
            }
        }
        return true;
    }

    /** @param depth so many blocks of water stand over the bed */
    private record Column(int height, int depth) {
        boolean wet() {
            return this.depth > 0;
        }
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
        int depth = 0;
        while (height - depth > this.heightAccessor.getMinBuildHeight() && NoWaterNearbyStructure.isFluid(column, height - depth)) {
            depth++;
        }
        return new Column(height, depth);
    }
}
