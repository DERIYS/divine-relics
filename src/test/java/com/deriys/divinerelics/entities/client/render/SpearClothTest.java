package com.deriys.divinerelics.entities.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SpearClothTest {
    /** The strips are 0.5 units thick: further apart than that, one could look between them. */
    private static final float THICKNESS = 0.5F;
    private static final int TICKS = 20 * 60 * 30;

    @Test
    void clothStaysClosedAndOnTheSpear() {
        for (int tick = 0; tick < TICKS; tick++) {
            float[] before = SpearCloth.offset(0, tick / 20.0D);
            assertTrue(Math.abs(before[0]) < 0.25F && Math.abs(before[1]) < 0.25F, "the cloth leaves the shaft at tick " + tick);
            for (int strip = 1; strip < SpearCloth.STRIPS; strip++) {
                float[] offset = SpearCloth.offset(strip, tick / 20.0D);
                assertTrue(Math.abs(offset[1] - before[1]) < THICKNESS * 0.95F, "a gap beside strip " + strip + " at tick " + tick);
                assertTrue(Math.abs(offset[0] - before[0]) < 2.0F, "strip " + strip + " is torn off at tick " + tick);
                before = offset;
            }
        }
    }

    @Test
    void clothNeverJumps() {
        for (int strip = 0; strip < SpearCloth.STRIPS; strip++) {
            float[] before = SpearCloth.offset(strip, 0.0D);
            for (int tick = 1; tick < TICKS; tick++) {
                float[] offset = SpearCloth.offset(strip, tick / 20.0D);
                assertTrue(Math.abs(offset[0] - before[0]) < 0.55F && Math.abs(offset[1] - before[1]) < 0.35F, "strip " + strip + " jumps at tick " + tick);
                before = offset;
            }
        }
    }
}
