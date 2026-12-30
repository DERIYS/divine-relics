package com.deriys.divinerelics.entities.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoseBlendTest {
    /** Ticks per frame at 60 frames per second. */
    private static final double FRAME = 1.0D / 3.0D;

    private static double[] pose(double angle, double position) {
        return new double[]{angle, 0.0D, 0.0D, position, 0.0D, 0.0D};
    }

    @Test
    void firstPoseIsShownAsItIs() {
        PoseBlend blend = new PoseBlend();
        blend.next(pose(0.7D, 2.0D), 0.0D);
        assertEquals(0.7D, blend.value(0), 1.0E-9D);
        assertEquals(2.0D, blend.value(3), 1.0E-9D);
        assertFalse(blend.isBlending());
    }

    @Test
    void changeFromAStillPoseStartsSmoothlyAndEndsExactlyOnTheAnimation() {
        PoseBlend blend = new PoseBlend();
        for (int i = 0; i < 5; i++) {
            blend.next(pose(0.6D, 0.0D), FRAME);
        }
        blend.start(pose(-0.4D, 0.0D));
        double previous = 0.6D;
        for (int i = 0; i < 60; i++) {
            blend.next(pose(-0.4D, 0.0D), FRAME);
            assertTrue(Math.abs(blend.value(0) - previous) < 0.14D, "jumps by " + (blend.value(0) - previous) + " on frame " + i);
            assertTrue(blend.value(0) >= -0.4D - 1.0E-9D, "swings past the new pose");
            previous = blend.value(0);
        }
        assertEquals(-0.4D, blend.value(0), 1.0E-9D);
        assertFalse(blend.isBlending());
    }

    @Test
    void almostAllOfTheDifferenceIsGoneAfterSixTicks() {
        PoseBlend blend = new PoseBlend();
        blend.next(pose(1.0D, 4.0D), 0.0D);
        blend.start(pose(0.0D, 0.0D));
        for (double t = 0.0D; t < 6.0D; t += FRAME) {
            blend.next(pose(0.0D, 0.0D), FRAME);
        }
        assertTrue(Math.abs(blend.value(0)) < 0.03D);
        assertTrue(Math.abs(blend.value(3)) < 0.12D);
    }

    @Test
    void aLongerFadeTakesLonger() {
        PoseBlend quick = new PoseBlend();
        PoseBlend slow = new PoseBlend();
        for (PoseBlend blend : new PoseBlend[]{quick, slow}) {
            blend.next(pose(1.0D, 4.0D), 0.0D);
        }
        quick.start(pose(0.0D, 0.0D));
        slow.start(pose(0.0D, 0.0D), 9.0D);
        double fastest = 0.0D;
        for (double t = 0.0D; t < 4.0D; t += FRAME) {
            double before = slow.value(0);
            quick.next(pose(0.0D, 0.0D), FRAME);
            slow.next(pose(0.0D, 0.0D), FRAME);
            fastest = Math.max(fastest, before - slow.value(0));
        }
        assertTrue(quick.value(0) < 0.15D, "" + quick.value(0));
        assertTrue(slow.value(0) > 0.4D && slow.value(0) < 0.6D, "" + slow.value(0));
        assertTrue(fastest < 0.07D, "it still jumps by " + fastest);
        for (double t = 4.0D; t < 24.0D; t += FRAME) {
            slow.next(pose(0.0D, 0.0D), FRAME);
        }
        assertEquals(0.0D, slow.value(0), 1.0E-9D);
        assertFalse(slow.isBlending());
    }

    @Test
    void speedCarriesOverFromOneMovementToAnother() {
        PoseBlend blend = new PoseBlend();
        double before = 0.12D;
        double after = -0.05D;
        double angle = 0.0D;
        for (int i = 0; i < 10; i++) {
            angle = i * FRAME * before;
            blend.next(pose(angle, 0.0D), FRAME);
        }
        double previous = blend.value(0);
        double speed = before;
        blend.start(pose(0.5D, 0.0D));
        for (int i = 0; i < 40; i++) {
            blend.next(pose(0.5D + i * FRAME * after, 0.0D), FRAME);
            double now = (blend.value(0) - previous) / FRAME;
            assertTrue(Math.abs(now - speed) < 0.09D, "speed jumps from " + speed + " to " + now + " on frame " + i);
            speed = now;
            previous = blend.value(0);
        }
        assertEquals(after, speed, 0.001D);
    }

    @Test
    void anglesTurnTheShortWayRound() {
        PoseBlend blend = new PoseBlend();
        blend.next(pose(Math.toRadians(175.0D), 0.0D), 0.0D);
        blend.start(pose(Math.toRadians(-175.0D), 0.0D));
        blend.next(pose(Math.toRadians(-175.0D), 0.0D), FRAME);
        assertTrue(Math.abs(Math.toDegrees(blend.value(0)) + 180.0D) < 15.0D, "went to " + Math.toDegrees(blend.value(0)));
    }

    /** Half a turn around each axis is the same as none at all. Each angle by itself would go half a turn back, and the body with it upside down. */
    @Test
    void aPoseWrittenWithOtherAnglesDoesNotTurnAround() {
        PoseBlend blend = new PoseBlend();
        double[] target = {0.05D, 0.2D, -0.02D, 0.0D, 0.0D, 0.0D};
        double[] same = {0.05D + Math.PI, Math.PI - 0.4D, -0.02D + Math.PI, 0.0D, 0.0D, 0.0D}; // only y differs, by 0.2
        blend.next(same, 0.0D);
        blend.start(target);
        for (int i = 0; i < 40; i++) {
            blend.next(target, FRAME);
            assertTrue(up(blend) > 0.99D, "it tips over in picture " + i + ": " + up(blend));
        }
        assertEquals(0.2D, blend.value(1), 1.0E-6D);
    }

    /** The angles are added to those of the resting pose. A bone that is turned there has to be written in another way to stay the same. */
    @Test
    void aBoneThatIsTurnedAnywayStaysTheSame() {
        double resting = 0.7D;
        PoseBlend blend = new PoseBlend(resting);
        double[] target = {0.05D, 0.2D, -0.02D, 0.0D, 0.0D, 0.0D};
        blend.next(new double[]{0.05D + Math.PI, Math.PI - (resting + 0.2D) - resting, -0.02D + Math.PI, 0.0D, 0.0D, 0.0D}, 0.0D);
        blend.start(target);
        for (int i = 0; i < 40; i++) {
            blend.next(target, FRAME);
            for (int angle = 0; angle < 3; angle++) {
                assertEquals(target[angle], blend.value(angle), 1.0E-9D, "it was in this pose already, but angle " + angle + " moves in picture " + i);
            }
        }
    }

    /** How much of what was up in the bone is still up, from 1 to -1. */
    private static double up(PoseBlend blend) {
        return Math.sin(blend.value(2)) * Math.sin(blend.value(1)) * Math.sin(blend.value(0)) + Math.cos(blend.value(2)) * Math.cos(blend.value(0));
    }

    @Test
    void aSecondChangeDuringTheFirstDoesNotJump() {
        PoseBlend blend = new PoseBlend();
        blend.next(pose(0.8D, 0.0D), 0.0D);
        blend.start(pose(0.0D, 0.0D));
        blend.next(pose(0.0D, 0.0D), FRAME);
        blend.next(pose(0.0D, 0.0D), FRAME);
        double previous = blend.value(0);
        blend.start(pose(-0.5D, 0.0D));
        blend.next(pose(-0.5D, 0.0D), FRAME);
        assertTrue(Math.abs(blend.value(0) - previous) < 0.16D);
    }
}
