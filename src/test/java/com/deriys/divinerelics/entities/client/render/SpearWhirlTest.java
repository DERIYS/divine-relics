package com.deriys.divinerelics.entities.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpearWhirlTest {
    private static final int TICKS = 20 * 60;
    /** The widest thing around the shaft that slides past the cloth reaches this far from its middle: the corner of a ring. */
    private static final double RING_CORNER = Math.hypot(0.75D, 0.75D);

    @Test
    void clothStaysClosed() {
        for (int tick = 0; tick < TICKS; tick++) {
            for (double wound = 0.0D; wound < SpearWhirl.LENGTH; wound += 1.3D) {
                SpearWhirl.Strip[] strips = SpearWhirl.strips(tick / 20.0D, wound);
                for (int i = 1; i < strips.length; i++) {
                    SpearWhirl.Strip before = strips[i - 1];
                    SpearWhirl.Strip strip = strips[i];
                    if (before == null) {
                        continue;
                    }
                    double gap = Math.hypot(before.x() + Math.cos(before.angle()) - strip.x(), before.z() + Math.sin(before.angle()) - strip.z());
                    assertTrue(gap < 0.06D, "a gap of " + gap + " beside strip " + i + " at tick " + tick);
                    assertTrue(Math.abs(strip.up() - before.up()) < 2.0D, "strip " + i + " is torn off at tick " + tick);
                }
            }
        }
    }

    @Test
    void clothStartsAtTheShaftAndStaysClearOfIt() {
        for (int tick = 0; tick < TICKS; tick++) {
            SpearWhirl.Strip[] strips = SpearWhirl.strips(tick / 20.0D, 0.0D);
            assertEquals(0.75D, strips[0].x(), 1.0E-9D);
            for (int i = 2; i < strips.length; i++) {
                assertTrue(Math.hypot(strips[i].x(), strips[i].z()) > RING_CORNER + 0.5D, "strip " + i + " touches the shaft at tick " + tick);
            }
        }
    }

    @Test
    void clothMovesWithoutJumps() {
        for (int step = 1; step < TICKS * 3; step++) {
            assertNoJump(SpearWhirl.strips((step - 1) / 60.0D, 0.0D), SpearWhirl.strips(step / 60.0D, 0.0D), 0.4D);
        }
    }

    @Test
    void clothWindsItselfUpCompletely() {
        SpearWhirl.Strip[] before = SpearWhirl.strips(5.0D, 0.0D);
        for (int step = 1; step <= 12; step++) {
            double seconds = step / 60.0D;
            SpearWhirl.Strip[] now = SpearWhirl.strips(5.0D + seconds, SpearWhirl.LENGTH * ThrownSpearDrawing.slidIn(seconds));
            assertNoJump(before, now, 1.3D);
            before = now;
        }
        for (SpearWhirl.Strip strip : before) {
            assertNull(strip, "the short spear still has loose cloth");
        }
        for (SpearWhirl.Strip strip : SpearWhirl.strips(5.0D, 0.0D)) {
            assertNotNull(strip);
        }
    }

    private static void assertNoJump(SpearWhirl.Strip[] before, SpearWhirl.Strip[] now, double most) {
        for (int i = 0; i < now.length; i++) {
            if (before[i] != null && now[i] != null) {
                double moved = Math.sqrt(Math.pow(now[i].x() - before[i].x(), 2) + Math.pow(now[i].z() - before[i].z(), 2) + Math.pow(now[i].up() - before[i].up(), 2));
                assertTrue(moved < most, "strip " + i + " jumps by " + moved);
            }
        }
    }
}
