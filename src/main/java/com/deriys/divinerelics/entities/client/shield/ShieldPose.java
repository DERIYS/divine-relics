package com.deriys.divinerelics.entities.client.shield;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How somebody holds the Guardian Shield, for the right arm; the left one does the same in a mirror. Angles are in degrees.
 *
 * @param armForward how far the arm is turned forward (negative: up in front of the body)
 * @param armOutward how far it is turned outward (negative: across the body)
 * @param armAside   how far it is tilted to the side
 * @param bodyTurn   how far the upper body is turned
 * @param push       how far the shoulder is pushed forward, in pixels
 * @param right      where the shield is in front of one's own eyes, compared with where it is held up: to the right, in blocks
 * @param up         upwards
 * @param back       towards the eyes
 * @param tilt       how it is turned there: its upper edge towards the eyes
 * @param turn       its face outward
 * @param roll       around the way the player looks
 * @param open       from 0, folded, to 1, open
 */
@OnlyIn(Dist.CLIENT)
record ShieldPose(double armForward, double armOutward, double armAside, double bodyTurn, double push, double right, double up, double back, double tilt, double turn, double roll, double open) {
    static final int VALUES = 12;
    static final int OPEN = VALUES - 1;
    /** The first value that belongs to one's own view. The ones before are what others see. */
    static final int OWN_VIEW = 5;

    static ShieldPose of(double[] v) {
        return new ShieldPose(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]);
    }

    /** Whether a value is a length in blocks and not an angle. */
    static boolean isPlace(int value) {
        return value >= OWN_VIEW && value <= 7;
    }
}
