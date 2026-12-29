package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;

/** The light of the Bifrost: blue and violet, with cyan and rose only at its edges, like light in glass. */
public final class Bifrost {
    /** From one edge of the bridge to the other. */
    private static final int[] BRIDGE = {0x5CCCFF, 0x3D85FF, 0x3D4DFF, 0x6642FF, 0x9947FF, 0xD65CFF, 0xFF8FDB};
    public static final int MAIN = 0x664DFF;
    private static final int WHITE = 0xFFFFFF;

    private Bifrost() {
    }

    /** A colour of the bridge, from 0 to 1. */
    public static int hue(double part) {
        double place = Mth.clamp(part, 0.0D, 1.0D) * (BRIDGE.length - 1);
        int band = Math.min(BRIDGE.length - 2, (int) place);
        return between(BRIDGE[band], BRIDGE[band + 1], place - band);
    }

    public static int pale(int color, double share) {
        return between(color, WHITE, share);
    }

    public static int between(int a, int b, double share) {
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            color |= (int) Math.round(Mth.lerp(Mth.clamp(share, 0.0D, 1.0D), a >> shift & 255, b >> shift & 255)) << shift;
        }
        return color;
    }

    /** Between 0 and 1, always the same for the same seed and number. */
    static double some(double seed, double number) {
        return Mth.frac(Math.sin(seed * 127.1D + number * 311.7D + 0.5D) * 43758.5453D);
    }

    /** Between 0 and 1, without a beat that one would notice: about one hill or dip per unit of time. */
    static double drifting(double time) {
        double step = Math.floor(time);
        return Mth.lerp(Curves.smooth(time - step), some(step, 3.0D), some(step + 1.0D, 3.0D));
    }
}
