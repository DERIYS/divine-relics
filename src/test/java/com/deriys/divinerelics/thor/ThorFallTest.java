package com.deriys.divinerelics.thor;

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

    /** When he leaves: the other way round, and as fast as he came. */
    @Test
    void leavesFasterAndFasterUntilHeIsAsFastAsHeCame() {
        assertEquals(Vec3.ZERO, ThorFall.rise(0.0D, 30.0F));
        assertEquals(Vec3.ZERO, ThorFall.rise(Double.NEGATIVE_INFINITY, 30.0F));
        double lastStep = 0.0D;
        for (double ticks = 0.1D; ticks <= ThorDefeat.GONE - ThorDefeat.LEAVES; ticks += 0.1D) {
            double step = ThorFall.rise(ticks, 0.0F).subtract(ThorFall.rise(ticks - 0.1D, 0.0F)).length();
            assertTrue(step > lastStep - 1.0E-6D && step < lastStep + 0.2D, "He should never slow down or jump, but goes " + step + " blocks after " + ticks + " ticks");
            lastStep = step;
        }
        double came = ThorFall.offset(2.0D, 0.0F).subtract(ThorFall.offset(1.0D, 0.0F)).length();
        assertEquals(came, 10.0D * lastStep, 0.3D, "blocks per tick");
    }
}
