package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.motosignir.SoundWave;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Motosignir's wave (promise MO-9). However its lines swing, none of them is ever farther out than the wave, so nobody outside of them is hurt without being told. And its shell can be seen
 * through everybody's own eyes, also from the middle, where the user stands.
 */
class RingingShellTest {
    @ParameterizedTest
    @ValueSource(doubles = {0.05D, 0.4D, 3.0D, 10.0D, 30.0D})
    void linesStayInsideTheWave(double radius) {
        Vec3 middle = new Vec3(-120.5D, 64.0D, 7.25D);
        double farthest = 0.0D;
        for (double age = 0.0D; age < 40.0D; age += 0.13D) {
            for (Vec3[] strand : RingingShell.string(middle, radius, 0.95D, 8, 0.10D + 0.05D * radius, age)) {
                for (Vec3 place : strand) {
                    farthest = Math.max(farthest, place.subtract(middle).horizontalDistance());
                    assertEquals(0.95D, place.y - middle.y, 1.0E-9D);
                }
            }
        }
        assertTrue(farthest <= radius + 1.0E-6D, "a line is " + farthest + " blocks away");
        assertTrue(farthest > radius * 0.98D || radius < 0.1D, "no line gets to the edge");
    }

    private static final Vec3 OWN_EYES = new Vec3(0.0D, 1.62D, 0.0D);

    private static Vec3 way(double up, double around) {
        return new Vec3(Math.cos(Math.toRadians(up)) * Math.cos(Math.toRadians(around)), Math.sin(Math.toRadians(up)), Math.cos(Math.toRadians(up)) * Math.sin(Math.toRadians(around)));
    }

    /** The strongest place of the shell that somebody can see. */
    private static double strongest(double radius, double age, Vec3 eye, boolean firstPerson, double lowest, double highest) {
        double strongest = 0.0D;
        for (double up = lowest; up <= highest; up += 1.0D) {
            for (double around = 0.0D; around < 360.0D; around += 3.0D) {
                strongest = Math.max(strongest, RingingShell.shows(way(up, around), new SoundWave(radius).front(age), eye, firstPerson, age));
            }
        }
        return strongest;
    }

    /** One looks straight through a clear shell from its middle, so without help nobody would ever see the own wave. */
    @Test
    void ownWaveIsADomeAroundOneself() {
        for (double age = 2.0D; age <= 8.0D; age += 0.25D) {
            String when = " after " + age + " ticks";
            assertTrue(strongest(10.0D, age, OWN_EYES, true, 0.0D, 3.0D) > 0.3D, "no wall of light on the ground" + when);
            assertTrue(strongest(10.0D, age, OWN_EYES, true, 20.0D, 42.0D) > 0.2D, "no band above the wall of light" + when);
            for (double up = 0.0D; up <= 90.0D; up += 5.0D) {
                double shows = RingingShell.shows(way(up, 40.0D), new SoundWave(10.0D).front(age), OWN_EYES, true, age);
                assertTrue(shows > 0.05D, "a hole in the dome at " + up + " degrees" + when);
                assertTrue(shows < 0.7D, "nobody can look through the dome at " + up + " degrees" + when);
            }
        }
    }

    /** Also close to its edge, where it hardly gets past them. */
    @Test
    void whoeverItPassesSeesItFromInside() {
        for (double away : new double[]{4.0D, 7.0D, 8.5D}) {
            double strongest = 0.0D;
            for (double age = 1.0D; age <= 8.0D; age += 0.25D) {
                double far = new SoundWave(10.0D).front(age);
                if (far > away + 0.5D) {
                    strongest = Math.max(strongest, strongest(10.0D, age, new Vec3(away, 1.62D, 0.0D), true, 0.0D, 3.0D));
                }
            }
            assertTrue(strongest > 0.4D, "somebody " + away + " blocks away sees only " + strongest + " of the wall of light");
        }
    }

    /** Whoever is outside of it sees the clear shell with its rim: an onlooker through their own eyes, and the camera behind the user until the wave has passed it. Such a camera never sees the dome. */
    @Test
    void fromOutsideOnlyTheRimShows() {
        Vec3 camera = new Vec3(-4.0D, 2.9D, 0.0D);
        assertTrue(strongest(10.0D, 1.0D, camera, false, -90.0D, 90.0D) > 0.4D, "the camera behind the user sees no rim");
        Vec3 onlooker = new Vec3(14.0D, 1.62D, 0.0D);
        for (double age = 2.5D; age <= 8.0D; age += 0.5D) {
            double far = new SoundWave(10.0D).front(age);
            assertTrue(strongest(10.0D, age, onlooker, true, -90.0D, 90.0D) > 0.4D, "no rim after " + age + " ticks");
            assertEquals(0.0D, RingingShell.shows(new Vec3(1.0D, 0.0D, 0.0D), far, onlooker, true, age), 0.01D, "the shell should be clear where one looks straight at it");
            assertEquals(0.0D, RingingShell.shows(new Vec3(1.0D, 0.0D, 0.0D), far, camera, false, age), 0.02D, "the camera behind the user should not see the dome");
        }
    }
}
