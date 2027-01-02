package com.deriys.divinerelics.entities.client.motosignir;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What sways before the eyes of a staggering player, and how much. */
class StaggerLookTest {
    private static final double LASTS = 100.0D;

    @Test
    void itComesQuicklyButWithoutAJerkAndFades() {
        assertEquals(0.0D, StaggerLook.strength(-1.0D, LASTS, 0.0D));
        assertEquals(0.0D, StaggerLook.strength(0.0D, LASTS, 0.0D));
        assertTrue(StaggerLook.strength(3.0D, LASTS, 0.0D) > 0.95D);
        assertEquals(0.0D, StaggerLook.strength(LASTS, LASTS, 0.0D));
    }

    @Test
    void anotherStrikeGoesOnFromWhatIsLeft() {
        assertEquals(0.3D, StaggerLook.strength(0.0D, LASTS, 0.3D), 1.0E-9D);
        for (double age = 0.0D; age < LASTS; age += 0.25D) {
            assertTrue(StaggerLook.strength(age, LASTS, 1.0D) <= 1.0D, "Two must not add up");
        }
    }

    /** Slowly: nobody should get sick of it. */
    @Test
    void theViewBeginsStraightAndSwaysSlowly() {
        assertEquals(0.0D, StaggerLook.roll(0.0D));
        assertEquals(0.0D, StaggerLook.pitch(0.0D));
        assertEquals(0.0D, StaggerLook.yaw(0.0D));
        for (int tick = 0; tick < 400; tick++) {
            assertTrue(Math.abs(StaggerLook.roll(tick)) <= StaggerLook.ROLL && Math.abs(StaggerLook.roll(tick + 1) - StaggerLook.roll(tick)) < 1.0D);
            assertTrue(Math.abs(StaggerLook.pitch(tick)) <= StaggerLook.PITCH && Math.abs(StaggerLook.pitch(tick + 1) - StaggerLook.pitch(tick)) < 0.5D);
            assertTrue(Math.abs(StaggerLook.yaw(tick)) <= StaggerLook.YAW && Math.abs(StaggerLook.yaw(tick + 1) - StaggerLook.yaw(tick)) < 0.5D);
        }
    }

    @Test
    void theTwoPicturesNeverCoverEachOther() {
        for (int tick = 0; tick < 400; tick++) {
            assertTrue(StaggerLook.apart(tick) >= 0.25D * StaggerLook.APART && StaggerLook.apart(tick) <= StaggerLook.APART);
            assertTrue(Math.abs(StaggerLook.turned(tick)) <= StaggerLook.TURNED);
            assertTrue(Math.abs(StaggerLook.aside(tick)) < Math.PI / 4.0D, "They drift to the left and right, and not up and down");
        }
    }

    /** As Minecraft reckons it: (speed / walking speed + 1) / 2. */
    @Test
    void thePictureIsAsWideAsWithoutTheSlowness() {
        for (double speed : new double[]{0.1D, 0.13D, 0.06D}) { // walking, sprinting, slowed down by a potion
            for (double share : new double[]{0.35D, 0.8D, 1.0D}) {
                double closer = (speed * share / 0.1D + 1.0D) / 2.0D;
                assertEquals((speed / 0.1D + 1.0D) / 2.0D, closer * StaggerLook.wider(speed * share, 0.1D, share), 1.0E-9D);
            }
        }
        assertEquals(1.0D, StaggerLook.wider(0.0D, 0.1D, 0.35D), "Legs in the ice do not move at all");
        assertEquals(1.0D, StaggerLook.wider(0.1D, 0.0D, 0.35D));
    }

    @Test
    void ringsComeInFromTheEdgesOneAfterTheOther() {
        assertEquals(0.0D, StaggerLook.way(0.0D, 0));
        assertEquals(-1.0D, StaggerLook.way(0.0D, 1), "None may be half way in when it begins");
        for (double time = 0.0D; time < 100.0D; time += 0.5D) {
            int there = 0;
            for (int ring = 0; ring < StaggerLook.RINGS; ring++) {
                double way = StaggerLook.way(time, ring);
                there += way >= 0.0D ? 1 : 0;
                assertTrue(way < 1.0D);
            }
            assertTrue(there > 0, "No ring after " + time + " ticks");
        }
        assertTrue(StaggerLook.radius(0.0D) > Math.sqrt(2.0D), "It begins outside of the corners");
        assertTrue(StaggerLook.radius(1.0D) < 1.0D && StaggerLook.radius(0.5D) < StaggerLook.radius(0.4D));
        assertEquals(0.0D, StaggerLook.bright(0.0D), 1.0E-9D);
        assertEquals(0.0D, StaggerLook.bright(1.0D), 1.0E-9D);
    }
}
