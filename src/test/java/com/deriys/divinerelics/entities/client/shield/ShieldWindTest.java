package com.deriys.divinerelics.entities.client.shield;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What one sees of the air while somebody falls behind the Guardian Shield (GS-15). */
class ShieldWindTest {
    /** After how many blocks of a free fall, as Minecraft does it, one sees the first of it, and after how many all of it. */
    private static double blocksUntil(ShieldWind.Growth growth, float amount) {
        ShieldWind wind = new ShieldWind();
        double speed = 0.0D;
        double fallen = 0.0D;
        while (growth.at(wind.speed()) < amount) {
            speed = (speed + 0.08D) * 0.98D;
            fallen += speed;
            wind.tick(speed);
        }
        return fallen;
    }

    @Test
    void comesOneAfterTheOther() {
        assertEquals(5.5D, blocksUntil(ShieldWind.AIR, 1.0E-6F), 1.0D, "streaks of air");
        assertEquals(12.5D, blocksUntil(ShieldWind.SPARKS, 1.0E-6F), 1.5D, "sparks");
        assertEquals(27.0D, blocksUntil(ShieldWind.HEAT, 1.0E-6F), 2.0D, "heat");
        assertEquals(108.0D, blocksUntil(ShieldWind.HEAT, 1.0F), 8.0D, "all of it");
        assertTrue(blocksUntil(ShieldWind.AIR, 1.0F) < 32.0D && blocksUntil(ShieldWind.SPARKS, 1.0F) < 66.0D);
    }

    @Test
    void growsLittleByLittle() {
        for (ShieldWind.Growth growth : new ShieldWind.Growth[]{ShieldWind.AIR, ShieldWind.SPARKS, ShieldWind.HEAT}) {
            float before = 0.0F;
            for (double speed = 0.0D; speed < 4.0D; speed += 0.05D) {
                float now = growth.at(speed);
                assertTrue(now >= before && now - before < 0.1F, "at " + speed + " it jumps from " + before + " to " + now);
                before = now;
            }
            assertEquals(1.0F, before);
        }
        assertEquals(1.0F, ShieldWind.shown(2, 10, 0.35F));
        assertEquals(0.5F, ShieldWind.shown(3, 10, 0.35F), 1.0E-4F, "the next one is only half there");
        assertEquals(0.0F, ShieldWind.shown(4, 10, 0.35F));
    }

    @Test
    void isGoneRightAfterTheLanding() {
        ShieldWind wind = new ShieldWind();
        assertFalse(wind.isVisible());
        for (int tick = 0; tick < 40; tick++) {
            wind.tick(3.0D);
        }
        assertTrue(wind.isVisible());
        for (int tick = 0; tick < 4; tick++) {
            wind.tick(0.0D);
        }
        assertFalse(wind.isVisible(), "a moment after the landing");
    }

    @Test
    void fadesInsteadOfVanishing() {
        ShieldWind wind = new ShieldWind();
        for (int tick = 0; tick < 20; tick++) {
            wind.tick(1.5D);
        }
        wind.tick(0.0D);
        assertEquals(0.0F, ShieldWind.AIR.at(wind.speed()), "this tick ends without it");
        assertTrue(wind.isVisible(), "but it still fades away until then");
    }

    @Test
    void somebodyWhoIsPutSomewhereElseIsNotFast() {
        ShieldWind wind = new ShieldWind();
        wind.tick(300.0D);
        assertTrue(wind.speed() < 4.0D);
    }

    @Test
    void theDiscIsSquareToTheFall() {
        for (Vec3 heading : new Vec3[]{new Vec3(0.0D, -1.0D, 0.0D), new Vec3(0.6D, -0.8D, 0.0D), new Vec3(0.0D, 0.0D, -1.0D)}) {
            ShieldWind.Disc disc = new ShieldWind.Disc(new Vec3(1.0D, 2.0D, 3.0D), heading, 0.8D, 3.0D, 1.0D);
            for (double angle = 0.0D; angle < 6.0D; angle += 0.7D) {
                assertEquals(0.0D, disc.out(angle).dot(heading), 1.0E-6D);
                assertEquals(1.0D, disc.out(angle).length(), 1.0E-6D);
            }
            assertEquals(0.5D, disc.place(Vec3.ZERO, 0.0D, 0.5D).subtract(disc.middle()).dot(heading), 1.0E-6D, "ahead is where the fall goes");
        }
    }
}
