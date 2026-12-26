package com.deriys.divinerelics.entities.client.render;

/**
 * How the loose end of the cloth on a flying Draupnir Spear lies. The spear turns around its shaft and takes the cloth along:
 * it leaves the shaft along one side, lags behind the turn in a wide bend, and the wind of the flight blows it back. When the
 * spear hits, it swings on and winds itself up. Everything is seen from the turning spear, in model units.
 */
final class SpearWhirl {
    /** Units of cloth that can be wound up: one per strip, see {@link SpearCloth#STRIPS}. */
    static final int LENGTH = SpearCloth.STRIPS;
    /** Radius of the bend at the shaft, and how much wider it gets with every unit of cloth. */
    private static final double BEND = 2.6D;
    private static final double OPENING = 0.45D;
    /** How far a unit of cloth is blown back. */
    private static final double BLOWN_BACK = 0.5D;
    /** Where the cloth leaves the wound part, from the middle of the shaft. */
    private static final double START_X = 0.75D;
    private static final double START_Z = -0.5D;
    /** Wound cloth lies this much deeper, so its faces do not flicker with those of the part that is always wound. */
    private static final double WOUND_DEPTH = 0.02D;
    private static final int STEPS = 10;

    private SpearWhirl() {
    }

    /**
     * Where one strip is.
     *
     * @param x     its edge nearer to the shaft, from the middle of the shaft
     * @param z     the same
     * @param angle the way it points from there, in radians from x towards z
     * @param up    how far it is moved towards the tip
     */
    record Strip(double x, double z, double angle, double up) {
    }

    /** All strips after so many seconds, of which {@code wound} units are wound up already; null for those that are gone. */
    static Strip[] strips(double seconds, double wound) {
        double[][] line = new double[LENGTH * STEPS + 1][];
        double x = START_X;
        double z = START_Z;
        line[0] = new double[]{x, z};
        for (int i = 1; i < line.length; i++) {
            double angle = bend((i - 0.5D) / STEPS, seconds);
            x += Math.cos(angle) / STEPS;
            z += Math.sin(angle) / STEPS;
            line[i] = new double[]{x, z};
        }
        Strip[] strips = new Strip[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            double near = i - wound;
            if (near + 1.0D <= 0.0D) {
                continue;
            }
            double[] from = point(line, near);
            double[] to = point(line, near + 1.0D);
            strips[i] = new Strip(from[0], from[1], Math.atan2(to[1] - from[1], to[0] - from[0]), up(near + 0.5D, seconds));
        }
        return strips;
    }

    /** The way the cloth points, {@code distance} units from the shaft. */
    private static double bend(double distance, double seconds) {
        double share = distance / LENGTH;
        return Math.log(1.0D + OPENING * distance / BEND) / OPENING
                + 0.2D * share * wave(2.3D * seconds - 0.11D * distance, 0.0D)
                + 0.1D * share * wave(3.7D * seconds - 0.17D * distance, 1.0D);
    }

    private static double up(double distance, double seconds) {
        if (distance <= 0.0D) {
            return 0.0D;
        }
        double share = distance / LENGTH;
        return -BLOWN_BACK * distance * (0.55D + 0.45D * share)
                + share * (0.55D * wave(2.9D * seconds - 0.13D * distance, 2.0D) + 0.3D * wave(4.3D * seconds - 0.2D * distance, 0.0D));
    }

    private static double wave(double turns, double start) {
        return Math.sin(2.0D * Math.PI * turns + start);
    }

    /** The point of the cloth {@code distance} units from the shaft; less than 0 is inside the wound part. */
    private static double[] point(double[][] line, double distance) {
        if (distance <= 0.0D) {
            return new double[]{START_X + distance, START_Z + WOUND_DEPTH};
        }
        int step = Math.min((int) (distance * STEPS), line.length - 2);
        double part = distance * STEPS - step;
        double[] from = line[step];
        double[] to = line[step + 1];
        return new double[]{from[0] + (to[0] - from[0]) * part, from[1] + (to[1] - from[1]) * part};
    }
}
