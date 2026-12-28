package com.deriys.divinerelics.entities.client.motosignir;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lines of Motosignir's wave (promise MO-9): however they swing, none of them is ever farther out than the wave, so nobody outside of them is hurt without being told. */
class RingingShellTest {
    @ParameterizedTest
    @ValueSource(doubles = {0.05D, 0.4D, 3.0D, 10.0D, 30.0D})
    void linesStayInsideTheWave(double radius) {
        Vec3 middle = new Vec3(-120.5D, 64.0D, 7.25D);
        double farthest = 0.0D;
        for (double age = 0.0D; age < 40.0D; age += 0.13D) {
            for (Vec3[] strand : RingingShell.string(middle, radius, 0.95D, 8, 0.10D + 0.05D * radius, age)) {
                for (Vec3 place : strand) {
                    farthest = Math.max(farthest, place.subtract(middle).horizontalDistance());
                    assertEquals(0.95D, place.y - middle.y, 1.0E-9D);
                }
            }
        }
        assertTrue(farthest <= radius + 1.0E-6D, "a line is " + farthest + " blocks away");
        assertTrue(farthest > radius * 0.98D || radius < 0.1D, "no line gets to the edge");
    }
}
