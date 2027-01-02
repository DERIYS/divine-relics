package com.deriys.divinerelics.entities.client.shield;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What one sees of the air while somebody falls behind the Guardian Shield (GS-15). */
class ShieldWindTest {
    /** How fast somebody falls in Minecraft after so many blocks, in blocks per tick. */
    private static double speedAfter(double blocks) {
        double speed = 0.0D;
        for (double fallen = 0.0D; fallen < blocks; fallen += speed) {
            speed = (speed + 0.08D) * 0.98D;
        }
        return speed;
    }

    @Test
    void comesOneAfterTheOther() {
        double small = speedAfter(4.0D);
        assertEquals(0.0F, ShieldWind.AIR.at(small), "nothing after a small drop");
        double roof = speedAfter(9.0D);
        assertTrue(ShieldWind.AIR.at(roof) > 0.0F && ShieldWind.SPARKS.at(roof) == 0.0F, "only air from the height of a roof");
        double tower = speedAfter(24.0D);
        assertTrue(ShieldWind.SPARKS.at(tower) > 0.0F && ShieldWind.HEAT.at(tower) == 0.0F, "sparks from a tower, but no heat yet");
        double mountain = speedAfter(110.0D);
        assertTrue(ShieldWind.AIR.at(mountain) == 1.0F && ShieldWind.SPARKS.at(mountain) == 1.0F && ShieldWind.HEAT.at(mountain) == 1.0F, "all of it from a mountain");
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
        for (int tick = 0; tick < 3; tick++) {
            wind.tick(0.0D);
        }
        assertFalse(wind.isVisible(), "three ticks after the landing");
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
