package com.deriys.divinerelics.miniboss;

import net.minecraft.world.phys.Vec3;

/**
 * A boss that has gone ahead by itself on somebody's screen, and a server that is slower: it still brings the boss to where one sees it already. If the game believed the server too soon, the boss would
 * jump back and be dragged there a second time, without its movement.
 */
final class ServerLag {
    /** This close, in blocks, counts as the same place. */
    private static final double NEAR = 0.5D;
    /** The server tells every third of its ticks where a boss is, which may take twice as long as usual. If it has not come any nearer for so long, it stays where it is. */
    private static final int STANDS = 8;
    private static final int LONGEST = 30;

    private double nearest = Double.MAX_VALUE;
    private int stands;
    private int waited;

    /** The boss goes ahead by itself again. */
    void begin() {
        this.nearest = Double.MAX_VALUE;
        this.stands = 0;
        this.waited = 0;
    }

    /**
     * Once per tick after that.
     *
     * @param here where one sees the boss
     * @param told where the server has it, as far as one has heard
     * @return whether the server is still on the way there
     */
    boolean isComing(Vec3 here, Vec3 told) {
        double missing = told.subtract(here).horizontalDistance();
        this.stands = missing < this.nearest - 0.01D ? 0 : this.stands + 1;
        this.nearest = Math.min(this.nearest, missing);
        return missing > NEAR && this.stands < STANDS && ++this.waited < LONGEST;
    }
}
