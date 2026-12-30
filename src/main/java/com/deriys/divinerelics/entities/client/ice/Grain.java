package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;

/** Chance for places in space: the same place always gives the same number. */
final class Grain {
    private Grain() {
    }

    /** From 0 to 1. */
    static double at(int x, int y, int z) {
        int mixed = x * 374761393 + y * 668265263 + z * 506952119;
        mixed = (mixed ^ mixed >>> 13) * 1274126177;
        return ((mixed ^ mixed >>> 16) & 0xFFFFFFFFL) / 4294967296.0D;
    }

    /** Soft hills, from 0 to 1. */
    static double hills(double x, double y, double z) {
        int i = Mth.floor(x);
        int j = Mth.floor(y);
        int k = Mth.floor(z);
        double a = Curves.smooth(x - i);
        double b = Curves.smooth(y - j);
        double low = Mth.lerp(b, Mth.lerp(a, at(i, j, k), at(i + 1, j, k)), Mth.lerp(a, at(i, j + 1, k), at(i + 1, j + 1, k)));
        double high = Mth.lerp(b, Mth.lerp(a, at(i, j, k + 1), at(i + 1, j, k + 1)), Mth.lerp(a, at(i, j + 1, k + 1), at(i + 1, j + 1, k + 1)));
        return Mth.lerp(Curves.smooth(z - k), low, high);
    }
}
