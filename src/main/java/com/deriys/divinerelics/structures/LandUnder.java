package com.deriys.divinerelics.structures;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;

/**
 * The land under a structure before it is built, measured in a grid over its whole footprint.
 *
 * @param middle the height that half of the land does not reach: a structure at this height has to dig as often as to fill
 * @param wet    whether some of it lies under water
 */
record LandUnder(int lowest, int highest, int middle, boolean wet) {
    /** At most so many blocks lie between two measured columns. */
    private static final int GRID = 7;

    static LandUnder measure(ChunkGenerator generator, LevelHeightAccessor heightAccessor, RandomState randomState, BoundingBox footprint) {
        int alongX = steps(footprint.getXSpan());
        int alongZ = steps(footprint.getZSpan());
        int[] heights = new int[(alongX + 1) * (alongZ + 1)];
        boolean wet = false;
        for (int i = 0; i < heights.length; i++) {
            int x = footprint.minX() + (footprint.getXSpan() - 1) * (i % (alongX + 1)) / alongX;
            int z = footprint.minZ() + (footprint.getZSpan() - 1) * (i / (alongX + 1)) / alongZ;
            NoiseColumn column = generator.getBaseColumn(x, z, heightAccessor, randomState);
            heights[i] = NoWaterNearbyStructure.surfaceY(column, heightAccessor);
            wet |= NoWaterNearbyStructure.isFluid(column, heights[i]);
        }
        Arrays.sort(heights);
        return new LandUnder(heights[0], heights[heights.length - 1], heights[heights.length / 2], wet);
    }

    private static int steps(int span) {
        return Math.max(1, (span - 2) / GRID + 1);
    }

    int unevenness() {
        return this.highest - this.lowest;
    }
}
