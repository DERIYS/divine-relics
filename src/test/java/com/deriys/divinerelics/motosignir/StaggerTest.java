package com.deriys.divinerelics.motosignir;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the stagger wears off. */
class StaggerTest {
    private static final double LASTS = 100.0D;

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
        assertTrue(Stagger.isTooMuchToSprint(Stagger.left(30.0D, LASTS)));
        assertFalse(Stagger.isTooMuchToSprint(0.5D));
        assertFalse(Stagger.isTooMuchToSprint(Stagger.left(45.0D, LASTS)));
    }
}
