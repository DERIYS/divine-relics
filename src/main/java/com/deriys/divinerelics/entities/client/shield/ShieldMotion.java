package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.items.BrokenGuard;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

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
    PARRY(Keys.PARRY),
    /** A hard hit breaks the guard. This one goes away from the body: it tears the arm out and up, and the chest lies open. */
    TORN_ASIDE(Keys.TORN_ASIDE, Keys.TORN_ASIDE_BODY),
    /** One towards the body sweeps the shield across the chest, and the player turns after it. */
    SWEPT_ACROSS(Keys.SWEPT_ACROSS, Keys.SWEPT_ACROSS_BODY),
    /** One from above beats the shield down, and the player nearly onto the knees. */
    BEATEN_DOWN(Keys.BEATEN_DOWN, Keys.BEATEN_DOWN_BODY),
    /** One straight on rams the shield into the chest, the other arm flails, and one leg after the other catches the fall. */
    RAMMED_BACK(Keys.RAMMED_BACK, Keys.RAMMED_BACK_BODY);

    /** So many ticks after the click the shield is completely open. It protects from the click on, so a parry may well begin while it still opens. */
    static final int OPEN_TICKS = 5;

    /** Where the poses say how far the shield is open: behind the tick, the arm and one's own view. */
    private static final int OPEN = 1 + ShieldPose.ARM + ShieldPose.OPEN - ShieldPose.OWN_VIEW;

    private final double[][] keys;
    private final boolean breaksGuard;
    /** A value without a curve is always 0. */
    private final float[][] curves = new float[ShieldPose.OPEN][];

    /** @param keys poses: the tick, then the values of {@link ShieldPose} in their order, without the {@link ShieldPose.Stagger} */
    ShieldMotion(double[][] keys) {
        this(keys, null);
    }

    /**
     * @param keys here without how far the shield is open, because it always folds in the same way
     * @param body the tick, then the values of the {@link ShieldPose.Stagger}
     */
    ShieldMotion(double[][] keys, @Nullable double[][] body) {
        this.keys = keys;
        this.breaksGuard = body != null;
        for (int value = 0; value < this.curves.length; value++) {
            int ofBody = value - ShieldPose.ARM;
            if (ofBody < 0) {
                this.curves[value] = this.curve(keys, value + 1);
            } else if (ofBody >= ShieldPose.Stagger.VALUES) {
                this.curves[value] = this.curve(keys, value + 1 - ShieldPose.Stagger.VALUES);
            } else if (body != null) {
                this.curves[value] = this.curve(body, ofBody + 1);
            }
        }
    }

    private float[] curve(double[][] poses, int column) {
        return Curves.track(poses, (int) Math.ceil(this.length() * Curves.STEPS) + 1, column, 0.01D);
    }

    /** @param right whether the shield is on the right arm */
    static ShieldMotion of(BrokenGuard way, boolean right) {
        return switch (way) {
            case LEFT -> right ? SWEPT_ACROSS : TORN_ASIDE;
            case RIGHT -> right ? TORN_ASIDE : SWEPT_ACROSS;
            case DOWN -> BEATEN_DOWN;
            case BACK -> RAMMED_BACK;
        };
    }

    /** Whether the guard is broken. The shield folds from the first moment on then. */
    boolean breaksGuard() {
        return this.breaksGuard;
    }

    double length() {
        return this.keys[this.keys.length - 1][0];
    }

    double[] at(double tick) {
        double[] values = new double[ShieldPose.VALUES];
        for (int value = 0; value < this.curves.length; value++) {
            values[value] = this.curves[value] == null ? 0.0D : Curves.at(this.curves[value], tick);
        }
        values[ShieldPose.OPEN] = this.open(tick);
        return values;
    }

    /** When a movement that only folds the shield has folded it so far. */
    double whenOpen(double open) {
        for (int next = 1; next < this.keys.length; next++) {
            double[] from = this.keys[next - 1];
            double[] to = this.keys[next];
            if (to[OPEN] <= open && to[OPEN] < from[OPEN]) {
                return Mth.clampedLerp(from[0], to[0], (from[OPEN] - open) / (from[OPEN] - to[OPEN]));
            }
        }
        return 0.0D;
    }

    /** This one runs straight on from key to key: the parts of the shield have curves of their own. */
    private double open(double tick) {
        if (this.breaksGuard) {
            return LOWER.open(tick);
        }
        int next = 1;
        while (next < this.keys.length - 1 && tick > this.keys[next][0]) {
            next++;
        }
        double[] from = this.keys[next - 1];
        double[] to = this.keys[next];
        return Mth.clampedLerp(from[OPEN], to[OPEN], (tick - from[0]) / (to[0] - from[0]));
    }

    /**
     * The poses of all movements. Each row is one of them:
     * <pre>
     * tick, armForward, armOutward, armAside, bodyTurn, push, right, up, back, tilt, turn, roll, open
     * </pre>
     * and in the tables that end with BODY:
     * <pre>
     * tick, back, aside, forward, outward, raised, leg, otherLeg, chin
     * </pre>
     * What the words mean is said in {@link ShieldPose} and {@link ShieldPose.Stagger}.
     */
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
        private static final double[][] TORN_ASIDE = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0},
                {0.8, -46, -42, 0, 7, -1.6, -0.03, -0.02, 0.13, -8, -7, -7},
                {2.5, -114, 54, 0, 25, -1.6, 0.03, 0.21, -0.10, 10, 30, -26},
                {4.9, -106, 64, 4, 28, -1.6, 0.00, 0.18, -0.13, 8, 26, -20},
                {7.8, -72, 42, 6, 19, -1.0, -0.02, 0.06, -0.11, 2, 14, 4},
                {11.0, -30, 14, 2, 8, -0.4, 0.08, -0.34, 0.00, -10, 2, 32},
                {15.0, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58}};
        private static final double[][] TORN_ASIDE_BODY = {
                {0.0, 0, 0, 0, 0, 0, 0, 0, 0},
                {0.8, 5, -1, -6, 0, 6, 4, -2, 3},
                {2.5, 14, 6, -34, 8, 50, 27, -15, -5},
                {4.9, 15, 7, -28, 8, 60, 31, -19, -4},
                {7.8, 9, 4, -14, 4, 34, 20, -13, 2},
                {11.0, 4, 1.4, -2, 1, 14, 9, -6, 4},
                {15.0, 0, 0, 0, 0, 0, 0, 0, 0}};
        private static final double[][] SWEPT_ACROSS = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0},
                {0.8, -62, -48, 0, -9, 1.2, -0.18, 0.03, 0.06, -3, -10, -4},
                {2.5, -80, -62, 0, -27, 2.4, -0.64, 0.14, -0.02, 2, -32, 24},
                {4.9, -76, -58, 2, -29, 2.2, -0.54, 0.13, -0.06, 3, -28, 22},
                {8.2, -62, -38, 3, -15, 0.8, -0.24, 0.07, -0.10, 1, -10, 14},
                {9.6, -46, -20, 2, -8, 0.3, -0.13, 0.03, -0.10, 0, -2, 16},
                {12.4, -20, -4, 0, -2, 0.0, 0.07, -0.52, 0.03, -15, -7, 42},
                {16.5, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58}};
        private static final double[][] SWEPT_ACROSS_BODY = {
                {0.0, 0, 0, 0, 0, 0, 0, 0, 0},
                {0.8, 3, -2, 6, 0, 10, -6, 6, 3},
                {2.5, 11, -9, 34, 10, 36, -26, 24, -2},
                {4.9, 12, -10, 30, 10, 44, -29, 28, 0},
                {8.2, 7, -5, 12, 4, 26, -18, 18, 3},
                {9.6, 4, -3, 6, 2, 15, -11, 11, 4},
                {12.4, 1.6, -1, 2, 0, 6, -4, 4, 2},
                {16.5, 0, 0, 0, 0, 0, 0, 0, 0}};
        private static final double[][] BEATEN_DOWN = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0},
                {0.8, -40, -30, 0, -5, 1.0, -0.03, -0.12, 0.10, 16, 0, 5},
                {2.3, -24, -24, 3, -11, 2.4, -0.12, -0.05, 0.00, 20, 5, 17},
                {4.9, -22, -22, 3, -11, 2.3, -0.13, -0.03, -0.03, 17, 5, 18},
                {8.2, -38, -20, 2, -5, 1.0, -0.12, 0.00, -0.08, 14, 3, 12},
                {9.6, -38, -13, 1, -2, 0.5, -0.10, 0.00, -0.07, 4, 0, 17},
                {12.4, -26, -4, 0, 0, 0.0, 0.05, -0.50, 0.02, -14, -6, 42},
                {16.0, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58}};
        private static final double[][] BEATEN_DOWN_BODY = {
                {0.0, 0, 0, 0, 0, 0, 0, 0, 0},
                {0.8, -8, 1, 4, 0, 6, 8, -10, 12},
                {2.3, -22, 3, 22, 0, 22, 30, -34, 16},
                {4.9, -23, 3, 24, 0, 25, 33, -37, 14},
                {8.2, -12, 1, 10, 0, 16, 20, -22, 6},
                {9.6, -6, 0, 3, 0, 10, 12, -13, 3},
                {12.4, -2, 0, 0, 0, 3, 4, -4, 1},
                {16.0, 0, 0, 0, 0, 0, 0, 0, 0}};
        private static final double[][] RAMMED_BACK = {
                {0.0, -54, -30, 0, 0, 0.0, 0.00, 0.00, 0.00, 0, 0, 0},
                {0.7, -46, -52, 0, -7, -2.4, -0.18, 0.06, 0.20, -12, -9, -6},
                {2.3, -56, -60, 0, -9, -2.8, -0.27, 0.13, 0.26, -20, -15, -14},
                {4.9, -52, -54, 2, -5, -2.2, -0.22, 0.09, 0.21, -14, -9, -4},
                {8.2, -46, -32, 3, 4, -1.0, -0.14, 0.07, 0.00, -3, 2, 8},
                {9.6, -40, -18, 2, 5, -0.5, -0.09, 0.00, -0.04, -1, 2, 16},
                {12.8, -22, -4, 1, 2, 0.0, 0.07, -0.52, 0.05, -17, -7, 42},
                {17.0, -18, 0, 0, 0, 0.0, 0.16, -0.86, 0.10, -25, -10, 58}};
        private static final double[][] RAMMED_BACK_BODY = {
                {0.0, 0, 0, 0, 0, 0, 0, 0, 0},
                {0.7, 8, 0, -34, 0, 8, 2, -10, 8},
                {2.3, 20, -2, -70, 0, 34, 10, -30, 14},
                {4.9, 17, -3, -34, 0, 66, -22, 24, 10},
                {8.2, 10, -1, 16, 0, 46, 22, -16, 5},
                {9.6, 6, 0, 24, 0, 26, 10, -6, 3},
                {12.8, 2, 0, 10, 0, 8, -7, 6, 1},
                {17.0, 0, 0, 0, 0, 0, 0, 0, 0}};
    }
}
