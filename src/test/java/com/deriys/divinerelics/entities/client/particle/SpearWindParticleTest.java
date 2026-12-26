package com.deriys.divinerelics.entities.client.particle;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SpearWindParticleTest {
    /** The game does not draw the back of a particle: seen from the camera, the corners have to go round against the clock. */
    @Test
    void linesShowTheirFrontToTheCamera() {
        Random random = new Random(3L);
        for (int i = 0; i < 1000; i++) {
            Vec3 from = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(8.0D);
            Vec3 to = from.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.3D));
            Vec3[] corners = WindLineParticle.corners(from, to, 0.015D);
            Vec3 front = corners[1].subtract(corners[0]).cross(corners[2].subtract(corners[0]));
            assertTrue(front.dot(corners[0]) < 0.0D, "line " + i + " shows its back and is invisible");
        }
    }
}
