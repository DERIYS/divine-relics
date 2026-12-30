package com.deriys.divinerelics.flight;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Server: whether the hammer gets the player it pulls anywhere. Nobody hangs in its pull for longer than this, whatever it is that holds them. */
final class PullProgress {
    /** In ticks. A slow connection needs some of it: the pull begins on the server up to a second before it hears that the player has moved. */
    static final int LONGEST_HANG = 40;
    /** Whoever has come this much farther, in blocks, does not hang. */
    private static final double SOME_WAY = 0.5D;

    @Nullable
    private Vec3 place;
    private double way;
    private double farthest;
    private int ticks;

    /**
     * Once per tick.
     *
     * @param place   where the player is now
     * @param heading from there to the hammer, one block long
     * @return whether the pull has led nowhere for too long
     */
    boolean hangs(Vec3 place, Vec3 heading) {
        if (this.place != null) {
            // Not simply the distance: at first the hammer often flies faster than whoever it pulls.
            this.way += place.subtract(this.place).dot(heading);
        }
        this.place = place;
        this.ticks++;
        if (this.way > this.farthest + SOME_WAY) {
            this.farthest = this.way;
            this.ticks = 0;
        }
        return this.ticks >= LONGEST_HANG;
    }
}
