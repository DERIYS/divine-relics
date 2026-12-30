package com.deriys.divinerelics.leviathan;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When a player with frozen legs counts as carried away. */
class FootholdTest {
    /** Their own game hears of the ice a few ticks late, and with a slow connection a runner gets far until then. */
    @Test
    void aRunnerMayStillStop() {
        Foothold foothold = new Foothold(Vec3.ZERO);
        double way = 0.0;
        for (int tick = 0; tick < 70; tick++) {
            way += tick < 9 ? 0.36 : 0.0;
            assertFalse(foothold.isLost(new Vec3(way, 0.0, 0.0)), "loose after " + tick + " ticks");
        }
    }

    @Test
    void anEnderPearlCarriesAwayAtAnyTime() {
        for (int when : new int[]{0, 5, 40}) {
            Foothold foothold = new Foothold(Vec3.ZERO);
            for (int tick = 0; tick < when; tick++) {
                assertFalse(foothold.isLost(Vec3.ZERO));
            }
            assertTrue(foothold.isLost(new Vec3(0.0, 0.0, 6.0)), "after " + when + " ticks");
        }
    }

    @Test
    void onlyTheWayAlongTheGroundCounts() {
        Foothold foothold = new Foothold(Vec3.ZERO);
        for (int tick = 0; tick < 40; tick++) {
            assertFalse(foothold.isLost(new Vec3(0.0, -tick, 0.0)), "whoever is hit in the air falls first");
        }
    }

    @Test
    void whoIsPulledSlowlyComesLooseAsWell() {
        Foothold foothold = new Foothold(Vec3.ZERO);
        boolean lost = false;
        for (int tick = 0; tick < 40; tick++) {
            lost |= foothold.isLost(new Vec3(tick * 0.2, 0.0, 0.0));
        }
        assertTrue(lost);
    }
}
