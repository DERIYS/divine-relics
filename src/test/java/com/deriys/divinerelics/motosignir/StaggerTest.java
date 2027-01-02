package com.deriys.divinerelics.motosignir;

import org.junit.jupiter.api.Test;

import java.util.function.IntToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the stagger wears off. */
class StaggerTest {
    private static final double LASTS = 100.0D;
    private static final double SLOWNESS = 0.65D;

    @Test
    void itIsStrongestAtOnceAndGoneInTheEnd() {
        assertEquals(1.0D, Stagger.left(0.0D, LASTS));
        assertEquals(0.354D, Stagger.left(LASTS / 2.0D, LASTS), 0.001D);
        assertEquals(0.0D, Stagger.left(LASTS, LASTS));
    }

    @Test
    void beforeAndAfterNothingElseHappens() {
        assertEquals(1.0D, Stagger.left(-1.0D, LASTS));
        assertEquals(0.0D, Stagger.left(LASTS + 50.0D, LASTS));
        assertEquals(0.0D, Stagger.left(0.0D, 0.0D));
    }

    @Test
    void itFallsInEveryTickAndEndsGently() {
        for (int tick = 1; tick <= LASTS; tick++) {
            double fell = Stagger.left(tick - 1, LASTS) - Stagger.left(tick, LASTS);
            assertTrue(fell > 0.0D && fell < 0.016D, "It fell by " + fell + " in tick " + tick);
        }
        assertTrue(Stagger.left(LASTS - 1.0D, LASTS) < 0.002D, "Nobody should notice the last moment");
    }

    @Test
    void oneCanSprintAgainWhenHalfOfItIsLeft() {
        assertTrue(Stagger.isTooMuchToSprint(30.0D, LASTS));
        assertFalse(Stagger.isTooMuchToSprint(45.0D, LASTS));
    }

    /** At 16 ticks a second the server has only come so far when the player's own game lets them sprint. */
    @Test
    void aServerThatIsBehindDoesNotTakeTheSprintBack() {
        int own = 0;
        while (Stagger.isTooMuchToSprint(own, LASTS)) {
            own++;
        }
        assertTrue(Stagger.isSprintTakenBack(0.0D, LASTS));
        assertFalse(Stagger.isSprintTakenBack(own * 16.0D / 20.0D, LASTS));
    }

    /** As Minecraft moves somebody who walks forwards all the time. Also where the sprint is allowed again nothing may leap. */
    @Test
    void whoeverWalksStartsAt35PercentAndGetsFasterWithoutAStep() {
        double walks = move(0.0D, 60, false, tick -> 1.0D);
        double speed = move(walks, 60, false, tick -> Stagger.share(0.0D, LASTS, SLOWNESS));
        assertEquals(0.35D, speed / walks, 0.01D);
        for (int tick = 0; tick < LASTS + 20; tick++) {
            double share = Stagger.share(tick - tick % 4, LASTS, SLOWNESS); // the server changes it every 4 ticks
            double next = move(speed, 1, false, now -> share);
            assertTrue(next >= speed - 1.0E-9D && next - speed < 0.025D * walks, "In tick " + tick + " the speed went from " + speed + " to " + next);
            speed = next;
        }
        assertEquals(walks, speed, 0.001D * walks);
    }

    /** What one steers in the air gets slower by the same share as what one walks. So hopping is as slow as it, and not faster. */
    @Test
    void whoeverHopsIsSlowerByTheSameShare() {
        double hops = move(0.0D, 240, true, tick -> 1.0D);
        for (double share : new double[]{0.35D, 0.6D, 0.9D}) {
            assertEquals(share, move(0.0D, 240, true, tick -> share) / hops, 0.001D);
        }
    }

    /** @return blocks per tick after so many ticks, in the air for 11 of 12 ticks if they hop */
    private static double move(double speed, int ticks, boolean hops, IntToDoubleFunction share) {
        double now = speed;
        for (int tick = 0; tick < ticks; tick++) {
            boolean isInAir = hops && tick % 12 != 0;
            boolean wasInAir = hops && tick % 12 != 1;
            now = now * (wasInAir ? 0.91D : 0.546D) + 0.98D * (isInAir ? Stagger.inTheAir(0.02F, share.applyAsDouble(tick)) : 0.1D * share.applyAsDouble(tick));
        }
        return now;
    }
}
