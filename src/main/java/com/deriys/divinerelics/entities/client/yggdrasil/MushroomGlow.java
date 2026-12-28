package com.deriys.divinerelics.entities.client.yggdrasil;

import com.deriys.divinerelics.entities.client.render.RuneGlow;

/** How brightly the small mushrooms on the Yggdrasil Branch shine. Their picture is painted at full brightness, and the tint index of a mushroom is its number, counted from the first one. */
final class MushroomGlow {
    static final int MUSHROOMS = 4;
    private static final float[] STOPS = {0.0F, 1.0F};
    /** From a deep blue to the painted colour. */
    private static final int[] COLORS = {0x296BCC, 0xFFFFFF};
    private static final int WHOLE_BRANCH = 200;

    private MushroomGlow() {
    }

    static int tint(int mushroom, double seconds) {
        return RuneGlow.toTint(brightness(mushroom, seconds), STOPS, COLORS);
    }

    /** Between 0 and 1. A slow noise that wanders from one mushroom to the next, and a quicker one of its own for each. */
    static float brightness(int mushroom, double seconds) {
        float wandering = RuneGlow.noise(WHOLE_BRANCH, seconds / 2.2D - mushroom * 0.45D);
        float own = RuneGlow.noise(WHOLE_BRANCH + 1 + mushroom, seconds / 1.3D);
        return 0.55F + 0.3F * wandering + 0.15F * own;
    }
}
