package com.deriys.divinerelics.entities.client.yggdrasil;

import com.deriys.divinerelics.entities.client.render.RuneGlow;

/** The light wind in the leaves of the Yggdrasil Branch. Every cloud of leaves is one solid piece that is only shifted a little, never turned, so it stays on its twig. */
final class LeafWind {
    /** How far a cloud can be shifted aside, up and forward (or the other way), in model units. */
    static final float[] REACH = {0.225F, 0.35F, 0.175F};
    /** How often a cloud turns back, in hills or dips per second. */
    private static final double[] SPEED = {1.1D, 1.4D, 0.9D};
    private static final int GUSTS = 7;
    private static final int FIRST_CLOUD = 100;

    private LeafWind() {
    }

    /** Where cloud number {@code cloud} is after so many seconds, in model units: {aside, up, forward}. Noise instead of a cycle, so there is no repetition to notice. */
    static float[] offset(int cloud, double seconds) {
        float strength = 0.5F + 0.5F * RuneGlow.noise(GUSTS, seconds * 0.45D);
        float[] offset = new float[REACH.length];
        for (int i = 0; i < offset.length; i++) {
            offset[i] = strength * REACH[i] * (2.0F * RuneGlow.noise(FIRST_CLOUD + cloud * REACH.length + i, seconds * SPEED[i]) - 1.0F);
        }
        return offset;
    }
}
