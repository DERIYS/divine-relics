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
 * @param stagger    how the rest of the body goes along
 * @param right      where the shield is in front of one's own eyes, compared with where it is held up: to the right, in blocks
 * @param up         upwards
 * @param back       towards the eyes
 * @param tilt       how it is turned there: its upper edge towards the eyes
 * @param turn       its face outward
 * @param roll       around the way the player looks
 * @param open       from 0, folded, to 1, open
 */
@OnlyIn(Dist.CLIENT)
record ShieldPose(double armForward, double armOutward, double armAside, double bodyTurn, double push, Stagger stagger, double right, double up, double back, double tilt, double turn, double roll, double open) {
    /** So many values are for the arm with the shield, then follow those of the {@link Stagger}. */
    static final int ARM = 5;
    /** The first value that belongs to one's own view. The ones before are what others see. */
    static final int OWN_VIEW = ARM + Stagger.VALUES;
    static final int ARM_FORWARD = 0;
    static final int ARM_ASIDE = 2;
    static final int TILT = OWN_VIEW + 3;
    static final int ROLL = OWN_VIEW + 5;
    static final int OPEN = OWN_VIEW + 6;
    static final int VALUES = OPEN + 1;

    /**
     * What a broken guard does to the rest of the body. All of it is 0 in the other movements.
     *
     * @param back     how far it leans back
     * @param aside    how far it leans to the side of the shield
     * @param forward  how far the other arm is turned forward (negative: up in front of the body), compared with how it is held otherwise
     * @param outward  how far it is turned outward
     * @param raised   how far it is raised to its side
     * @param leg      how far the leg on the side of the shield is set back
     * @param otherLeg and the other one
     * @param chin     how far the head goes down
     */
    record Stagger(double back, double aside, double forward, double outward, double raised, double leg, double otherLeg, double chin) {
        static final int VALUES = 8;
    }

    static ShieldPose of(double[] v) {
        return new ShieldPose(v[0], v[1], v[2], v[3], v[4], new Stagger(v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12]), v[13], v[14], v[15], v[16], v[17], v[18], v[OPEN]);
    }

    /** Whether a value is a length in blocks and not an angle. */
    static boolean isPlace(int value) {
        return value >= OWN_VIEW && value < OWN_VIEW + 3;
    }
}
