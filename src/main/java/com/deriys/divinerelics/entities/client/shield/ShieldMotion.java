package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** The movements of the arm that holds the Guardian Shield. They begin and end exactly as the game holds a raised shield and an item. */
@OnlyIn(Dist.CLIENT)
enum ShieldMotion {
    /** The shield swings up, and opens on the way. */
    RAISE(Keys.RAISE),
    /** It folds where everybody can see it, held still, and only then the arm goes down with it. At the same time it would look as if pieces were missing. */
    LOWER(Keys.LOWER),
    /**
     * A backhand: the forearm folds across the body, then the fist swings out to its own side. The face of the shield leads, so it is the face that strikes the weapon
     * aside. After that it folds and goes down as always.
     */
    PARRY(Keys.PARRY);

    /** So many ticks after the click the shield is completely open. It protects from the click on, so a parry may well begin while it still opens. */
    static final int OPEN_TICKS = 5;

    private final double[][] keys;
    private final float[][] curves = new float[ShieldPose.OPEN][];

    /** @param keys poses: the tick, then the values of {@link ShieldPose} in their order */
    ShieldMotion(double[][] keys) {
        this.keys = keys;
        for (int value = 0; value < this.curves.length; value++) {
            this.curves[value] = Curves.track(keys, (int) Math.ceil(this.length() * Curves.STEPS) + 1, value + 1, 0.01D);
        }
    }

    double length() {
        return this.keys[this.keys.length - 1][0];
    }

    double[] at(double tick) {
        double[] values = new double[ShieldPose.VALUES];
        for (int value = 0; value < this.curves.length; value++) {
            values[value] = Curves.at(this.curves[value], tick);
        }
        values[ShieldPose.OPEN] = this.open(tick);
        return values;
    }

    /** When a movement that only folds the shield has folded it so far. */
    double whenOpen(double open) {
        for (int next = 1; next < this.keys.length; next++) {
            double[] from = this.keys[next - 1];
            double[] to = this.keys[next];
            if (to[ShieldPose.VALUES] <= open && to[ShieldPose.VALUES] < from[ShieldPose.VALUES]) {
                return Mth.clampedLerp(from[0], to[0], (from[ShieldPose.VALUES] - open) / (from[ShieldPose.VALUES] - to[ShieldPose.VALUES]));
            }
        }
        return 0.0D;
    }

    /** This one runs straight on from key to key: the parts of the shield have curves of their own. */
    private double open(double tick) {
        int next = 1;
        while (next < this.keys.length - 1 && tick > this.keys[next][0]) {
            next++;
        }
        double[] from = this.keys[next - 1];
        double[] to = this.keys[next];
        return Mth.clampedLerp(from[ShieldPose.VALUES], to[ShieldPose.VALUES], (tick - from[0]) / (to[0] - from[0]));
    }

    private static final class Keys {
        private static final double[][] RAISE = {
                {0.0, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58, 0.00},
                {1.5, -36, 14, 5, 4, 0.0, 0.10, -0.18, 0.03, -10, -18, 50, 0.30},
                {3.2, -65, -19, -3, -2, 1.0, -0.11, 0.16, -0.05, 4, 4, 14, 0.64},
                {5.0, -60, -34, -2, -2, 0.6, -0.10, 0.12, -0.04, 4, 3, -8, 1.00},
                {9.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0, 1.00}};
        private static final double[][] LOWER = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0, 1.00},
                {1.2, -55, -30, 0, 0, 0.0, -0.08, 0.09, -0.05, 2, 2, -1, 0.80},
                {4.2, -46, -17, 0, 1, 0.0, -0.14, 0.15, -0.09, 2, 2, 6, 0.12},
                {5.4, -39, -10, 0, 1, 0.0, -0.10, 0.07, -0.05, -1, 0, 15, 0.00},
                {9.5, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58, 0.00}};
        private static final double[][] PARRY = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0, 1.00},
                {1.0, -66, -42, 0, -7, 0.6, -0.46, 0.18, -0.24, 4, 10, 26, 1.00},
                {2.9, -82, 46, 0, 17, 0.0, 0.03, 0.22, -0.28, 3, 50, -14, 1.00},
                {4.9, -80, 58, 0, 18, 0.0, 0.05, 0.22, -0.27, 2, 57, -18, 1.00},
                {8.2, -54, 30, 2, 9, 0.0, -0.13, 0.20, -0.25, 3, 32, 2, 0.25},
                {9.6, -42, 16, 1, 5, 0.0, -0.08, 0.08, -0.14, 0, 20, 17, 0.00},
                {13.5, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58, 0.00}};
    }
}
