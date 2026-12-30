package com.deriys.divinerelics.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PullDelayTest {
    /** The hammer is as many blocks away as the pull is old. So many ticks have passed on the server, and it has heard of so many steps. */
    private static PullDelay after(int ticks, int steps) {
        PullDelay delay = new PullDelay();
        for (int tick = 1; tick <= ticks; tick++) {
            delay.remember(new HammerSpot(new Vec3(0.0D, 0.0D, tick), Vec3.ZERO, false, false));
        }
        for (int step = 0; step < steps; step++) {
            delay.step();
        }
        return delay;
    }

    private static List<Double> seen(PullDelay delay) {
        return delay.seen().stream().map(spot -> spot.place().z).toList();
    }

    @Test
    void asLongAsNothingHasBeenHeardThereIsNoDelay() {
        PullDelay delay = after(12, 0);
        assertEquals(0, delay.ticks());
        assertFalse(delay.isSlow());
        assertEquals(List.of(12.0D), seen(delay));
    }

    @Test
    void aGoodConnectionIsNotSlow() {
        assertFalse(after(12, 11).isSlow());
        assertFalse(after(12, 10).isSlow());
        assertTrue(after(12, 9).isSlow());
    }

    @Test
    void theHammerIsStillWhereItWasAtThatStep() {
        PullDelay delay = after(12, 8);
        assertEquals(4, delay.ticks());
        assertEquals(List.of(8.0D, 9.0D, 10.0D, 11.0D, 12.0D), seen(delay));
    }

    @Test
    void moreThanASecondOfDelayDoesNotCount() {
        PullDelay delay = after(60, 5);
        assertEquals(PullDelay.LONGEST, delay.ticks());
        assertEquals(40.0D, seen(delay).get(0));
    }

    @Test
    void whoeverCountsTooFastGetsNothingForIt() {
        PullDelay delay = after(3, 50);
        assertEquals(0, delay.ticks());
        assertEquals(List.of(3.0D), seen(delay));
    }
}
