package com.deriys.divinerelics.entities.client.render;

/**
 * How a glow texture is animated: all frames, each as big as the mob's own texture, lie on one sheet, row by row. With one
 * sheet instead of one file per frame, the texture never has to be changed between two mobs of the same kind.
 */
record GlowFrames(int columns, int rows, int ticksPerFrame) {
    /** An ordinary glow texture that never changes. */
    static final GlowFrames STILL = new GlowFrames(1, 1, 1);
    /** How far apart in the animation two mobs that appeared one after the other are, so that a group does not glow in step. */
    private static final int STAGGER = 31;

    int count() {
        return this.columns * this.rows;
    }

    /** The frame a mob shows when it is {@code ageInTicks} old. */
    int at(float ageInTicks, int entityId) {
        return Math.floorMod((int) (ageInTicks / this.ticksPerFrame) + entityId * STAGGER, this.count());
    }
}
