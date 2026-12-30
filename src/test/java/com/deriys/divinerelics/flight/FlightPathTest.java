package com.deriys.divinerelics.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlightPathTest {
    private static final Vec3 LEVEL = new Vec3(0.0D, 0.0D, 1.0D);

    @Test
    void theFartherTheHammerTheStrongerThePull() {
        double last = 0.0D;
        for (double distance : new double[]{2.0D, 8.0D, 16.0D, 28.0D}) {
            double pull = FlightPath.pull(Vec3.ZERO, LEVEL.scale(distance), Vec3.ZERO).length();
            assertTrue(pull > last, "stronger at " + distance + " blocks");
            last = pull;
        }
    }

    @Test
    void aFlyingHammerIsCaughtWithSpeedLeft() {
        Vec3 hammer = new Vec3(0.0D, 0.0D, 30.0D);
        Vec3 hammerMotion = LEVEL.scale(3.6D);
        Vec3 rider = Vec3.ZERO;
        Vec3 movement = Vec3.ZERO;
        double fastest = 0.0D;
        for (int tick = 1; tick <= 60; tick++) {
            hammerMotion = FlightPath.towing(hammerMotion);
            hammer = hammer.add(hammerMotion);
            hammerMotion = hammerMotion.scale(FlightPath.HAMMER_DRAG);
            movement = FlightPath.pull(movement, hammer.subtract(rider), hammerMotion);
            rider = rider.add(movement);
            fastest = Math.max(fastest, movement.length());
            if (hammer.distanceTo(rider) < 2.2D) {
                assertTrue(movement.length() > 0.5D * fastest && movement.length() < 0.85D * fastest, "a little slower at the catch, but it was " + movement.length() + " of " + fastest);
                return;
            }
        }
        throw new AssertionError("never caught, still " + hammer.distanceTo(rider) + " blocks away");
    }

    @Test
    void aSlowHammerIsNotSpedUpByPulling() {
        Vec3 slow = LEVEL.scale(0.3D);
        assertEquals(slow, FlightPath.towing(slow));
        assertTrue(FlightPath.towing(LEVEL.scale(3.0D)).length() < 3.0D);
    }

    /** The movement after so many ticks of a dive that began in the middle of an ordinary jump. */
    private static Vec3 dive(float pitch, float yaw, int ticks) {
        Vec3 movement = new Vec3(0.2D, 0.3D, 0.0D);
        for (int tick = 1; tick <= ticks; tick++) {
            movement = FlightPath.dive(movement, pitch, yaw, tick);
        }
        return movement;
    }

    private static double steepness(Vec3 movement) {
        return Math.toDegrees(Math.atan2(-movement.y, movement.horizontalDistance()));
    }

    @Test
    void aDiveGoesWhereTheDiverLooksButNeverStraightOn() {
        for (float pitch : new float[]{-90.0F, -30.0F, 0.0F, 25.0F, 40.0F}) {
            assertEquals(40.0D, steepness(dive(pitch, 0.0F, 30)), 0.5D, "looking " + pitch + " degrees down");
        }
        assertEquals(65.0D, steepness(dive(65.0F, 0.0F, 30)), 0.5D);
        assertEquals(90.0D, steepness(dive(90.0F, 0.0F, 30)), 0.5D);
        Vec3 west = dive(50.0F, 90.0F, 30);
        assertTrue(west.x < -1.5D && Math.abs(west.z) < 0.05D, "to the west, but was " + west);
    }

    @Test
    void aDiveIsEquallyFastInEveryDirection() {
        for (float pitch : new float[]{0.0F, 60.0F, 90.0F}) {
            assertEquals(3.2D, dive(pitch, 0.0F, 30).length(), 0.02D);
        }
    }

    @Test
    void aDiveOnlyEverGetsFasterDownwards() {
        for (float pitch : new float[]{0.0F, 60.0F, 90.0F}) {
            for (int ticks = 4; ticks < 20; ticks++) {
                assertTrue(dive(pitch, 0.0F, ticks + 1).y <= dive(pitch, 0.0F, ticks).y, "in tick " + ticks);
            }
        }
    }

    @Test
    void aDiverCanTurnAroundButNotAtOnce() {
        Vec3 movement = dive(0.0F, 0.0F, 25);
        double before = movement.z;
        movement = FlightPath.dive(movement, 0.0F, 180.0F, 26);
        assertTrue(movement.z > 0.0D && movement.z < before, "still on the way south, but slower: " + movement);
        for (int tick = 27; tick < 40; tick++) {
            movement = FlightPath.dive(movement, 0.0F, 180.0F, tick);
        }
        assertTrue(movement.z < -2.0D, "to the north, but was " + movement);
    }
}
