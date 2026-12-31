package com.deriys.divinerelics.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PullProgressTest {
    private static final Vec3 AHEAD = new Vec3(0.0D, 0.0D, 1.0D);

    /** In which tick the pull is given up if the player is at {@code place} in every tick, or -1 if it goes on for ten seconds. */
    private static int givenUp(java.util.function.IntFunction<Vec3> place) {
        PullProgress progress = new PullProgress();
        for (int tick = 1; tick <= 200; tick++) {
            if (progress.hangs(place.apply(tick), AHEAD)) {
                return tick;
            }
        }
        return -1;
    }

    @Test
    void whoeverStaysWhereTheyAreHangsForTwoSeconds() {
        assertEquals(PullProgress.LONGEST_HANG, givenUp(tick -> Vec3.ZERO));
        assertEquals(40, PullProgress.LONGEST_HANG);
    }

    @Test
    void whoeverIsPutBackAgainAndAgainHangsAsWell() {
        assertEquals(PullProgress.LONGEST_HANG, givenUp(tick -> AHEAD.scale(0.4D * (tick % 2))));
        int back = givenUp(tick -> AHEAD.scale(3.0D * (tick % 2)));
        assertFalse(back < 0 || back > PullProgress.LONGEST_HANG + 1, "three blocks ahead and back again leads nowhere, but it was given up in tick " + back);
    }

    @Test
    void whoeverOnlyMovesToTheSideHangs() {
        assertEquals(PullProgress.LONGEST_HANG, givenUp(tick -> new Vec3(tick, 0.0D, 0.0D)));
    }

    @Test
    void whoeverComesCloserDoesNotHang() {
        assertEquals(-1, givenUp(tick -> AHEAD.scale(0.05D * tick)), "slowly");
        assertEquals(-1, givenUp(tick -> AHEAD.scale(tick / 30 * 10.0D)), "in jumps, as over a bad connection");
        assertEquals(-1, givenUp(tick -> AHEAD.scale(3.0D * Math.max(0, tick - 38))), "after a long pause at the beginning");
    }
}
