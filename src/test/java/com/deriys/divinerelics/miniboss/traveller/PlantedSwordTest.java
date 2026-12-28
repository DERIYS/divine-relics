package com.deriys.divinerelics.miniboss.traveller;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TR-6: the rings around the planted sword reach everybody within their range once, and can be jumped over. */
class PlantedSwordTest {
    /** Half as wide as a player. */
    private static final double HALF = 0.3D;
    /** For so many ticks of a jump one's feet are more than 0.4 blocks above the ground. */
    private static final int JUMP = 9;

    private static List<PlantedSword.Ring> rings() {
        List<PlantedSword.Ring> all = new ArrayList<>(PlantedSword.CREEPING);
        all.add(PlantedSword.BURST);
        return all;
    }

    /** At how many ticks of the movement the ring runs through somebody who stands so far away. */
    private static int ticksUnder(PlantedSword.Ring ring, double distance) {
        int ticks = 0;
        for (int tick = 0; tick < TravellerMoves.PLANTED.getDuration(); tick++) {
            ticks += ring.passes(tick, distance - HALF, distance + HALF) ? 1 : 0;
        }
        return ticks;
    }

    @Test
    void ringAndBurstBeginWhenTheAnimationStrikes() {
        assertEquals(TravellerMoves.PLANTED.getHit(0), PlantedSword.CREEPING.get(0).start());
        assertEquals(TravellerMoves.PLANTED.getHit(1), PlantedSword.BURST.start());
    }

    @Test
    void theyPassEverybodyWithinReachAndNobodyBeyond() {
        for (PlantedSword.Ring ring : rings()) {
            for (double distance = 0.0D; distance < ring.far(); distance += 0.1D) {
                assertTrue(ticksUnder(ring, distance) > 0, "nothing arrives " + distance + " blocks from the sword");
            }
            assertEquals(0, ticksUnder(ring, ring.far() + HALF + 0.05D));
        }
    }

    @Test
    void oneJumpIsLongEnough() {
        for (PlantedSword.Ring ring : rings()) {
            for (double distance = 1.0D; distance < ring.far() + HALF; distance += 0.1D) {
                assertTrue(ticksUnder(ring, distance) < JUMP, "the ring takes " + ticksUnder(ring, distance) + " ticks to pass below somebody " + distance + " blocks away");
            }
        }
    }

    @Test
    void theyRunOutwards() {
        for (PlantedSword.Ring ring : rings()) {
            assertEquals(ring.from(), ring.radius(0.0D), 1.0E-9D);
            assertEquals(ring.far(), ring.radius(ring.lasts()), 1.0E-9D);
            for (int age = 0; age < ring.lasts(); age++) {
                assertTrue(ring.radius(age + 1.0D) > ring.radius(age));
            }
        }
    }
}
