package com.deriys.divinerelics.entities.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThorHammerLightningTest {
    /** The clock of a Thor who comes into view again starts at 0. Compared with the time of an earlier leap, this once made thousands of huge bolts. */
    @Test
    void flashNeverGetsStrongerThanAtTheLeapItself() {
        assertEquals(1.0F, ThorHammerLightning.flash(0.0D));
        assertEquals(0.0F, ThorHammerLightning.flash(4.0D));
        for (double ticks : new double[]{-100000.0D, -4000.0D, -1.0D, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN}) {
            assertEquals(0.0F, ThorHammerLightning.flash(ticks), "after " + ticks + " ticks");
        }
        assertTrue(ThorHammerLightning.flash(1.0D) > ThorHammerLightning.flash(3.0D));
    }
}
