package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import net.minecraft.world.phys.Vec3;

/**
 * The way on which Thor shoots down out of the sky when his fight begins, and up again when he leaves. It only depends on how long he still has to fall, so the entity itself
 * already waits at the place where he lands: every client draws him on this way, in every frame exactly where he belongs, and nothing has to be sent.
 */
public final class ThorFall {
    /** How long he can be seen falling, in ticks. */
    public static final int TICKS = ThorAttackState.ARRIVAL.getImpactTick();
    /** How fast he comes nearer and down, in blocks per tick. */
    private static final double FORWARD = 3.1D;
    private static final double DOWN = 2.8D;
    /** So much slower down in every tick before that: he falls faster and faster. */
    private static final double GAIN = 0.02D;
    /** In so many ticks he gets as fast as that when he leaves, and even faster upwards after that. */
    private static final double RUN_UP = 4.0D;
    private static final double RISE_GAIN = 0.004D;

    private ThorFall() {
    }

    /**
     * Where he is, from the place where he lands. He comes from behind his back, not from straight above, so whoever stands in front of him can
     * see him all the way without looking up.
     *
     * @param ticksLeft until he lands; nothing is left of the way after that
     */
    public static Vec3 offset(double ticksLeft, float yaw) {
        if (!(ticksLeft > 0.0D)) {
            return Vec3.ZERO;
        }
        double left = Math.min(ticksLeft, TICKS);
        return Vec3.directionFromRotation(0.0F, yaw).scale(-FORWARD * left).add(0.0D, DOWN * left - GAIN * left * left, 0.0D);
    }

    /**
     * Where he is when he leaves, from the place where he jumps off.
     *
     * @param ticks since he has
     * @param yaw   the direction in which he flies away
     */
    public static Vec3 rise(double ticks, float yaw) {
        if (!(ticks > 0.0D)) {
            return Vec3.ZERO;
        }
        double way = ticks < RUN_UP ? ticks * ticks / (2.0D * RUN_UP) : ticks - RUN_UP / 2.0D;
        return Vec3.directionFromRotation(0.0F, yaw).scale(FORWARD * way).add(0.0D, DOWN * way + RISE_GAIN * way * way, 0.0D);
    }
}
