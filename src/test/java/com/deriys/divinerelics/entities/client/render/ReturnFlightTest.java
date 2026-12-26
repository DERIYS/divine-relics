package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ReturnPath;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The way of a called weapon back into the hand: its curve, its speed, and how the weapon turns. */
class ReturnFlightTest {
    private static final Vec3 HAND = new Vec3(-0.5D, 1.1D, 0.85D);
    private static final double[] DISTANCES = {2.0D, 5.0D, 10.0D, 20.0D, 50.0D, 100.0D};
    private static final double FRAME = 1.0D / 6.0D; // 120 pictures per second

    private static ReturnPath path(double distance, Vec3 momentum) {
        Vec3 start = HAND.add(0.0D, 0.0D, distance);
        return new ReturnPath(start, new Vec3(-ReturnPath.width(distance), 0.0D, 0.0D), momentum, distance, ReturnPath.duration(distance, 3.0D));
    }

    private static double speed(ReturnPath path, double age) {
        return path.position(age + FRAME, HAND).distanceTo(path.position(age, HAND)) / FRAME;
    }

    @Test
    void startsWhereItLiesAndEndsInTheHand() {
        for (double distance : DISTANCES) {
            ReturnPath path = path(distance, Vec3.ZERO);
            assertEquals(0.0D, path.position(0.0D, HAND).distanceTo(path.start()), 1.0E-9D);
            assertEquals(0.0D, path.position(path.duration(), HAND).distanceTo(HAND), 1.0E-9D);
            assertEquals(0.0D, path.position(path.duration() + 5.0D, HAND).distanceTo(HAND), 1.0E-9D);
        }
    }

    @Test
    void breaksLooseSlowlyAndOnlyGetsFaster() {
        for (double distance : DISTANCES) {
            ReturnPath path = path(distance, Vec3.ZERO);
            double last = 0.0D;
            for (double age = 0.0D; age < path.duration() - FRAME; age += FRAME) {
                double speed = speed(path, age);
                assertTrue(speed > last - 0.03D * Math.max(1.0D, last), "at " + distance + " blocks it slows down from " + last + " to " + speed + " after " + age + " ticks");
                last = Math.max(last, speed);
            }
            double early = path.position(path.duration() * 0.2D, HAND).distanceTo(path.start());
            assertTrue(early < 0.12D * distance, "after a fifth of the time it has already covered " + early + " of " + distance + " blocks");
            assertTrue(last < 6.5D, "too fast to see: " + last + " blocks per tick from " + distance + " blocks away");
        }
    }

    /** The numbers the demonstration (blockbench/remodel/recall_demo) shows for the settings the user chose there. */
    @Test
    void fliesAsSetInTheDemonstration() {
        ReturnPath path = path(40.0D, Vec3.ZERO);
        assertEquals(20, path.duration());
        double half = (path.start().z - path.position(path.duration() * 0.5D, HAND).z) / 40.0D;
        assertEquals(0.19D, half, 0.01D, "part of the way after half the time");
        assertEquals(90.0D, speed(path, path.duration() - FRAME) * 20.0D, 3.0D, "blocks per second at the end");
        assertEquals(1.35D, ReturnPath.width(40.0D), 0.01D);
    }

    @Test
    void swingsOutToTheSideAndComesInFromThere() {
        ReturnPath path = path(14.0D, Vec3.ZERO);
        double widest = 0.0D;
        for (double age = 0.0D; age <= path.duration(); age += FRAME) {
            widest = Math.max(widest, HAND.x - path.position(age, HAND).x);
        }
        assertEquals(ReturnPath.width(14.0D), widest, 0.01D);
        Vec3 arrival = path.heading(path.duration(), HAND);
        assertTrue(arrival.x > 0.45D, "it should come in from the side, but flies along " + arrival);
    }

    @Test
    void longWaysTakeLongerButNotForever() {
        assertTrue(ReturnPath.duration(5.0D, 3.0D) >= 8 && ReturnPath.duration(5.0D, 3.0D) <= 12);
        assertTrue(ReturnPath.duration(100.0D, 3.0D) <= 50);
        assertEquals(ReturnPath.duration(20.0D, 3.0D) / 2.0D, ReturnPath.duration(20.0D, 6.0D), 1.0D);
        assertTrue(ReturnPath.duration(20.0D, 0.0D) < 20 * 60, "with the lowest setting it must still arrive");
    }

    @Test
    void calledInTheMiddleOfAThrowItTurnsInsteadOfStopping() {
        Vec3 thrown = new Vec3(0.0D, 0.2D, 3.5D);
        ReturnPath path = path(12.0D, thrown);
        Vec3 first = path.position(FRAME, HAND).subtract(path.position(0.0D, HAND)).scale(1.0D / FRAME);
        assertTrue(first.distanceTo(thrown) < 0.7D, "it was thrown with " + thrown + " but goes on with " + first);
        double farthest = 0.0D;
        for (double age = 0.0D; age <= path.duration(); age += FRAME) {
            farthest = Math.max(farthest, path.position(age, HAND).z - path.start().z);
        }
        assertTrue(farthest > 1.0D && farthest < 6.0D, "it flies on for " + farthest + " blocks");
        assertEquals(0.0D, path.position(path.duration(), HAND).distanceTo(HAND), 1.0E-9D);
    }

    @Test
    void theHandMayMoveWithoutMakingTheWeaponJump() {
        ReturnPath path = path(20.0D, Vec3.ZERO);
        Vec3 running = new Vec3(0.28D, 0.0D, -0.1D);
        Vec3 last = path.start();
        double lastStep = 0.0D;
        for (double age = FRAME; age <= path.duration(); age += FRAME) {
            Vec3 place = path.position(age, HAND.add(running.scale(age)));
            double step = place.distanceTo(last);
            assertTrue(Math.abs(step - lastStep) < 0.1D, "a jerk after " + age + " ticks: " + lastStep + ", then " + step);
            last = place;
            lastStep = step;
        }
    }

    @Test
    void theWeaponTurnsSmoothlyFromItsRestingPlaceToUprightInTheHand() {
        for (ReturnPose.Style style : List.<ReturnPose.Style>of(ReturnPose::axe, ReturnPose::hammer)) {
            for (double distance : DISTANCES) {
                for (float restAngle : new float[]{5.0F, 90.0F, 175.0F, 300.0F, -2400.0F}) {
                    for (float restYaw : new float[]{0.0F, 60.0F, -120.0F}) {
                        ReturnPath path = path(distance, Vec3.ZERO);
                        ReturnPose last = style.at(path, 0.0D, HAND, restYaw, restAngle);
                        assertEquals(restAngle, last.angle(), 1.0E-3F);
                        assertEquals(restYaw, last.yaw(), 1.0E-3F);
                        for (double age = FRAME; age <= path.duration() + 1.0E-6D; age += FRAME) {
                            ReturnPose pose = style.at(path, age, HAND, restYaw, restAngle);
                            float turn = Math.abs(pose.angle() - last.angle());
                            float swing = Math.abs(Mth.wrapDegrees(pose.yaw() - last.yaw()));
                            assertTrue(turn < 100.0F * FRAME, "turns by " + turn + " degrees in one picture, " + distance + " blocks, from " + restAngle);
                            assertTrue(swing < 70.0F * FRAME, "swings by " + swing + " degrees in one picture, " + distance + " blocks, from " + restYaw);
                            last = pose;
                        }
                        ReturnPose caught = style.at(path, path.duration(), HAND, restYaw, restAngle);
                        assertEquals(0.0F, Mth.wrapDegrees(caught.angle() - 180.0F), 0.01F, "not upright in the hand");
                        assertEquals(1.0F, caught.grip(), 1.0E-6F);
                    }
                }
            }
        }
    }
}
