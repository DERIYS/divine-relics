package com.deriys.divinerelics.entities.client.render;

import com.mojang.math.Vector3f;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The body of somebody who flies with Mjölnir points along the flight, head first. */
class FlightTiltTest {
    /** Where the head of an upright body points once it is tilted. */
    private static Vec3 head(FlightTilt tilt) {
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
        up.transform(tilt.turn());
        return new Vec3(up);
    }

    private static void assertClose(Vec3 expected, Vec3 actual) {
        assertTrue(expected.distanceTo(actual) < 0.001D, "expected " + expected + ", but it is " + actual);
    }

    @Test
    void headPointsWhereTheFlightGoes() {
        for (int pitch = -80; pitch <= 80; pitch += 20) {
            for (int yaw = 0; yaw < 360; yaw += 45) {
                Vec3 heading = Vec3.directionFromRotation(pitch, yaw);
                assertClose(heading, head(FlightTilt.along(heading, yaw + 70.0F, 1.0F, 1.0F, FlightTilt.TO_HAMMER))); // also while the body has not turned there yet
            }
        }
    }

    @Test
    void straightDownIsUpsideDown() {
        assertClose(new Vec3(0.0D, -1.0D, 0.0D), head(FlightTilt.along(new Vec3(0.0D, -1.0D, 0.0D), 30.0F, 1.0F, 1.0F, FlightTilt.TO_HAMMER)));
    }

    @Test
    void standsUprightWithoutAFlight() {
        FlightTilt tilt = FlightTilt.along(Vec3.directionFromRotation(60.0F, 0.0F), 0.0F, 0.0F, 0.0F, FlightTilt.TO_HAMMER);
        assertClose(new Vec3(0.0D, 1.0D, 0.0D), head(tilt));
        assertEquals(FlightTilt.STANDING, tilt.waist(), 0.001D);
    }

    @Test
    void onTheGroundTheHammerIsInItAndTheHeadIsNot() {
        for (int pitch = 40; pitch <= 90; pitch += 10) {
            Vec3 heading = Vec3.directionFromRotation(pitch, 0.0F);
            double waist = FlightTilt.along(heading, 0.0F, 1.0F, 1.0F, FlightTilt.TO_HAMMER).waist();
            assertEquals(-0.05D, waist + heading.y * FlightTilt.TO_HAMMER, 0.001D, "the hammer in a dive at " + pitch + " degrees");
            assertTrue(waist + heading.y * FlightTilt.STANDING > 0.2D, "the head in a dive at " + pitch + " degrees");
        }
    }

    @Test
    void hammerLeadsTheWay() {
        for (HumanoidArm hand : HumanoidArm.values()) {
            for (int pitch = 40; pitch <= 90; pitch += 10) {
                Vec3 heading = Vec3.directionFromRotation(pitch, 130.0F);
                FlightTilt tilt = FlightTilt.along(heading, 130.0F, 1.0F, 1.0F, FlightTilt.TO_HAMMER);
                Vec3 fromWaist = tilt.hammer(130.0F, hand).subtract(0.0D, tilt.waist(), 0.0D);
                assertEquals(FlightTilt.TO_HAMMER, fromWaist.dot(heading), 0.001D, "how far it is ahead");
                double right = fromWaist.dot(Vec3.directionFromRotation(0.0F, 220.0F));
                assertTrue(hand == HumanoidArm.RIGHT ? right > 0.2D : right < -0.2D, "the hammer in the " + hand + " hand is " + right + " blocks to the right");
            }
        }
    }
}
