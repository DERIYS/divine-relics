package com.deriys.divinerelics.flight;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The numbers behind flying with Mjölnir, without the game around them. Distances are in blocks, times in ticks. */
public final class FlightPath {
    /** The hammer is still far away: a strong pull. Close to it the rider only catches up slowly. */
    private static final double PULL_NEAR = 0.35D;
    private static final double PULL_PER_BLOCK = 0.085D;
    private static final double PULL_MAX_SPEED = 3.0D;
    /** From very far away it is faster still: this much more, between these two distances. */
    private static final double PULL_FAR_SPEED = 0.8D;
    private static final double FAR_FROM = 45.0D;
    private static final double FAR_TO = 90.0D;
    /** How much of the difference to the wanted speed is made up in one tick. */
    private static final double PULL_EASE = 0.22D;

    /** A flying hammer that pulls somebody gets slower, but not slower than this, so that it stays ahead until it is caught. */
    private static final double TOWING_DRAG = 0.92D;
    private static final double TOWING_MIN_SPEED = 0.8D;

    /** So much of its speed the air leaves to a flying hammer in every tick, as to every arrow. */
    static final double HAMMER_DRAG = 0.99D;

    private static final double DIVE_SPEED = 3.2D;
    /** For this many ticks the diver hangs in the air and swings the hammer over their head. Then they get faster by this much in every tick. */
    private static final int DIVE_SWING_TICKS = 3;
    private static final double DIVE_GAIN = 0.34D;
    /** A dive goes where the diver looks, but at least this steeply down, in degrees: nobody can fly straight on with it. */
    public static final float FLATTEST_DIVE = 40.0F;
    /** How much of the difference to the wanted movement is made up in one tick. */
    private static final double DIVE_EASE = 0.28D;

    private FlightPath() {
    }

    /**
     * The next movement of somebody who is pulled to the hammer: the farther away, the stronger.
     *
     * @param movement     how the rider moved in the last tick
     * @param toHammer     from the rider to the hammer
     * @param hammerMotion how the hammer itself moves
     */
    public static Vec3 pull(Vec3 movement, Vec3 toHammer, Vec3 hammerMotion) {
        double distance = toHammer.length();
        if (distance < 0.01D) {
            return movement.lerp(hammerMotion, PULL_EASE);
        }
        Vec3 way = toHammer.scale(1.0D / distance);
        double most = PULL_MAX_SPEED + PULL_FAR_SPEED * Mth.clamp((distance - FAR_FROM) / (FAR_TO - FAR_FROM), 0.0D, 1.0D);
        double speed = Math.min(most, Math.max(0.0D, hammerMotion.dot(way)) + PULL_NEAR + PULL_PER_BLOCK * distance);
        return movement.lerp(way.scale(speed), PULL_EASE);
    }

    /**
     * The next movement of somebody who dives with the hammer. They steer by looking, and can change their mind on the way.
     *
     * @param movement how the diver moved in the last tick
     * @param pitch    where they look, in degrees: 90 is straight down, 0 is level
     * @param tick     of the dive, counted from 1
     */
    public static Vec3 dive(Vec3 movement, float pitch, float yaw, int tick) {
        if (tick <= DIVE_SWING_TICKS) {
            return new Vec3(movement.x * 0.93D, Math.max(movement.y * 0.93D, 0.1D), movement.z * 0.93D);
        }
        double speed = Math.min(DIVE_SPEED, DIVE_GAIN * (tick - DIVE_SWING_TICKS));
        Vec3 wanted = Vec3.directionFromRotation(Mth.clamp(pitch, FLATTEST_DIVE, 90.0F), yaw).scale(speed);
        Vec3 next = movement.lerp(wanted, DIVE_EASE);
        // Down it goes at once. Easing into that as well would feel like hanging on a rubber band.
        return new Vec3(next.x, Math.min(next.y, wanted.y), next.z);
    }

    /** The movement of a flying hammer that pulls somebody. */
    public static Vec3 towing(Vec3 movement) {
        double speed = movement.length();
        return speed <= TOWING_MIN_SPEED ? movement : movement.scale(Math.max(TOWING_MIN_SPEED, speed * TOWING_DRAG) / speed);
    }
}
