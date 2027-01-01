package com.deriys.divinerelics.structures;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;
import java.util.Optional;

/**
 * The land under a structure before it is built, measured in a grid over its whole footprint.
 *
 * @param middle the height that half of the land does not reach: a structure at this height has to dig as often as to fill
 * @param wet    whether some of it lies under water
 */
record LandUnder(int lowest, int highest, int middle, boolean wet) {
    /** At most so many blocks lie between two measured columns. */
    private static final int GRID = 7;

    /** With a limit it first looks at the corners, the sides and the middle only, and stops as soon as the land is too uneven or wet: most places are refused. */
    static LandUnder measure(ChunkGenerator generator, LevelHeightAccessor heightAccessor, RandomState randomState, BoundingBox footprint, Optional<Integer> maxUnevenness) {
        if (maxUnevenness.isPresent()) {
            LandUnder rough = measure(generator, heightAccessor, randomState, footprint, maxUnevenness, 2, 2);
            if (!rough.suits(maxUnevenness)) {
                return rough;
            }
        }
        return measure(generator, heightAccessor, randomState, footprint, maxUnevenness, steps(footprint.getXSpan()), steps(footprint.getZSpan()));
    }

    private static LandUnder measure(ChunkGenerator generator, LevelHeightAccessor heightAccessor, RandomState randomState, BoundingBox footprint, Optional<Integer> maxUnevenness,
                                     int alongX, int alongZ) {
        int[] heights = new int[(alongX + 1) * (alongZ + 1)];
        LandUnder land = new LandUnder(Integer.MAX_VALUE, Integer.MIN_VALUE, 0, false);
        for (int i = 0; i < heights.length; i++) {
            int x = footprint.minX() + (footprint.getXSpan() - 1) * (i % (alongX + 1)) / alongX;
            int z = footprint.minZ() + (footprint.getZSpan() - 1) * (i / (alongX + 1)) / alongZ;
            NoiseColumn column = generator.getBaseColumn(x, z, heightAccessor, randomState);
            heights[i] = NoWaterNearbyStructure.surfaceY(column, heightAccessor);
            land = new LandUnder(Math.min(land.lowest, heights[i]), Math.max(land.highest, heights[i]), heights[i], land.wet || NoWaterNearbyStructure.isFluid(column, heights[i]));
            if (!land.suits(maxUnevenness)) {
                return land;
            }
        }
        Arrays.sort(heights);
        return new LandUnder(land.lowest, land.highest, heights[heights.length / 2], land.wet);
    }

    /** Whether it is dry and even enough. Without a limit every land will do. */
    boolean suits(Optional<Integer> maxUnevenness) {
        return maxUnevenness.isEmpty() || !this.wet && this.highest - this.lowest <= maxUnevenness.get();
    }

    private static int steps(int span) {
        return Math.max(1, (span - 2) / GRID + 1);
    }
}
