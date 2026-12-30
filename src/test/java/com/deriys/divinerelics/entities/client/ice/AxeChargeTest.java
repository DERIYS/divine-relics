package com.deriys.divinerelics.entities.client.ice;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How one sees that the axe is charged: the two circles at its handle, and the frost on its head. */
class AxeChargeTest {
    private static final double CHARGED = 40.0;

    /** Whoever holds it for only half a second sees nothing of it. */
    @Test
    void aShortThrowLooksAsBefore() {
        for (double ticks = 0.0; ticks <= 12.0; ticks += 0.25) {
            assertFalse(AxeCharge.held(ticks, CHARGED, 1).isSeen(), "after " + ticks + " ticks");
        }
    }

    @Test
    void theCirclesFlareUpWhenItIsCharged() {
        for (double ticks = 0.0; ticks < CHARGED; ticks += 0.25) {
            assertTrue(AxeCharge.held(ticks, CHARGED, 1).glow() <= 0.3, "too bright after " + ticks + " ticks");
            assertEquals(0.0, AxeCharge.held(ticks, CHARGED, 1).frost());
        }
        assertTrue(AxeCharge.held(CHARGED + 1.5, CHARGED, 1).glow() > 1.5, "one should see the moment");
        assertEquals(1.0, AxeCharge.held(CHARGED + 40.0, CHARGED, 1).glow(), 0.01);
        assertEquals(1.0, AxeCharge.held(CHARGED + 9.0, CHARGED, 1).frost(), 1.0E-6);
    }

    /** A setting may be shorter than the usual time. */
    @Test
    void worksWithAnySetting() {
        for (double charged : new double[]{1.0, 12.0, 400.0}) {
            for (double ticks = 0.0; ticks < charged + 20.0; ticks += 0.5) {
                AxeCharge charge = AxeCharge.held(ticks, charged, 1);
                assertTrue(charge.glow() >= 0.0 && charge.glow() < 3.0 && charge.frost() >= 0.0 && charge.frost() <= 1.0, charged + " " + ticks + " " + charge);
                assertEquals(ticks >= charged, charge.glow() >= 1.0, charged + " " + ticks + " " + charge);
            }
        }
    }

    @Test
    void theFrostNeverReachesTheCircles() {
        for (Vec3 circle : ChargedAxeModel.CIRCLES) {
            for (double chance = 0.0; chance <= 1.0; chance += 0.01) {
                assertTrue(ChargedAxeModel.freezesAt(Math.hypot(circle.x + 0.05 - 0.66, circle.y - 0.34), chance) > 1.0);
            }
        }
        assertTrue(ChargedAxeModel.freezesAt(0.05, 0.1) < 0.5, "the edge of the blade freezes first");
    }
}
