package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.world.phys.Vec3;

/** Notices once that something is about to rush past somebody's ears. */
final class FlyPast {
    /** The recording is loudest so many ticks after it begins (0.35 seconds), and then it should be closest. */
    static final double LEAD = 7.0D;
    static final double CLOSE = 4.0D;
    /** Whatever comes closer than this hits, and that has a sound of its own. */
    static final double HITS = 1.0D;
    /** Slower than this, in blocks per tick, nothing rushes. */
    private static final double SLOWEST = 0.5D;

    private boolean heard;

    /** @param motion how it moves in a tick */
    boolean isNow(Vec3 place, Vec3 motion, Vec3 ear) {
        double speed = motion.lengthSqr();
        if (this.heard || speed < SLOWEST * SLOWEST) {
            return false;
        }
        double ticks = ear.subtract(place).dot(motion) / speed;
        double closest = place.add(motion.scale(ticks)).distanceTo(ear);
        this.heard = ticks > 0.0D && ticks <= LEAD && closest >= HITS && closest < CLOSE;
        return this.heard;
    }

    /** It has turned round and may come past once more. */
    void again() {
        this.heard = false;
    }
}
