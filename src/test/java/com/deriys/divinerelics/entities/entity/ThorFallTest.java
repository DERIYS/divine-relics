package com.deriys.divinerelics.entities.entity;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThorFallTest {
    @Test
    void endsWhereHeLands() {
        assertEquals(Vec3.ZERO, ThorFall.offset(0.0D, 30.0F));
        assertEquals(Vec3.ZERO, ThorFall.offset(-3.0D, 30.0F));
        assertEquals(Vec3.ZERO, ThorFall.offset(Double.NEGATIVE_INFINITY, 30.0F));
        assertTrue(ThorFall.offset(0.01D, 30.0F).length() < 0.1D);
    }

    @Test
    void comesDownFasterAndFaster() {
        double lastStep = 0.0D;
        for (int left = ThorFall.TICKS; left > 0; left--) {
            double step = ThorFall.offset(left, 0.0F).y - ThorFall.offset(left - 1, 0.0F).y;
            assertTrue(step > lastStep, "He should never slow down, but falls " + step + " blocks " + left + " ticks before the landing");
            lastStep = step;
        }
    }

    /** With the usual field of view one sees 35 degrees up without raising the head. */
    @Test
    void canBeSeenByAPlayerInFrontOfHimWhoLooksStraightAhead() {
        for (double left = 1.0D; left <= ThorFall.TICKS; left++) {
            Vec3 way = ThorFall.offset(left, 0.0F); // he looks to +z
            double angle = Math.toDegrees(Math.atan2(way.y, 8.0D - way.z));
            assertTrue(way.z < 0.0D && angle < 35.0D, "He is " + angle + " degrees up " + left + " ticks before the landing");
        }
    }
}
