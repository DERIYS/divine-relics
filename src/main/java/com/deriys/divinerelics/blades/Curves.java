package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** Turns a few poses into a movement, as a table with {@link #STEPS} entries per tick. */
public final class Curves {
    public static final int STEPS = 5;
    public static final double STEP = 1.0D / STEPS;
    /** How far the least jerk couples the entries of a table with each other. */
    private static final int BAND = 3;
    private static final double[] JERK = {-1.0D, 3.0D, -3.0D, 1.0D};

    private Curves() {
    }

    /** Goes from 0 to 1, gently at both ends. */
    public static double smooth(double x) {
        double part = Mth.clamp(x, 0.0D, 1.0D);
        return part * part * (3.0D - 2.0D * part);
    }

    /** The value of a table at any moment. */
    public static double at(float[] table, double tick) {
        double place = Mth.clamp(tick * STEPS, 0.0D, table.length - 1.0D);
        int entry = Math.min(table.length - 2, (int) place);
        return table[entry] + (table[entry + 1] - table[entry]) * (place - entry);
    }

    /** The place or direction that three tables make together at any moment. */
    public static Vec3 at(float[][] tables, double tick) {
        return new Vec3(at(tables[0], tick), at(tables[1], tick), at(tables[2], tick));
    }

    /** One table for each number behind the tick, see {@link #track}. */
    public static float[][] tracks(double[][] keys, int entries, double blur) {
        float[][] tables = new float[keys[0].length - 1][];
        for (int i = 0; i < tables.length; i++) {
            tables[i] = track(keys, entries, i + 1, blur);
        }
        return tables;
    }

    /**
     * The way a body moves through a few poses: of all curves that come close to them, the one with the least jerk. So nothing hurries, stops and hurries on.
     *
     * @param column which number of the keys
     * @param values how many numbers belong to the pose; one more is how closely it has to be met. 0: all of them equally
     * @param ease   how much the curve may cut corners, in ticks
     */
    static float[] flow(double[][] keys, int entries, int column, double ease, int values) {
        double[][] matrix = new double[BAND + 1][entries];
        double[] value = new double[entries];
        double stiffness = Math.pow(ease, 5.0D) * Math.pow(STEPS, 5.0D);
        for (int i = 0; i + BAND < entries; i++) {
            for (int j = 0; j <= BAND; j++) {
                for (int k = 0; k <= j; k++) {
                    matrix[j - k][i + j] += stiffness * JERK[j] * JERK[k];
                }
            }
        }
        for (double[] key : keys) {
            pin(matrix, value, key[0], key[column], values > 0 && key.length > values + 1 ? key[values + 1] : 1.0D);
        }
        for (int i = 0; i < keys.length - 1; i++) { // where little is said for a long time, nothing may swing out by itself
            double gap = keys[i + 1][0] - keys[i][0];
            int parts = (int) Math.floor(gap / 2.6D);
            for (int j = 1; gap > 4.6D && j < parts; j++) {
                double part = (double) j / parts;
                pin(matrix, value, keys[i][0] + gap * part, keys[i][column] + (keys[i + 1][column] - keys[i][column]) * smooth(part), 0.35D);
            }
        }
        double[] first = keys[0];
        double[] last = keys[keys.length - 1];
        for (double tick = 0.0D; tick <= Math.max(0.6D, first[0]); tick += STEP) {
            pin(matrix, value, tick, first[column], 60.0D);
        }
        for (double tick = Math.min(last[0], (entries - 4) * STEP); tick < entries * STEP; tick += STEP) {
            pin(matrix, value, tick, last[column], 60.0D);
        }
        return solve(matrix, value);
    }

    private static void pin(double[][] matrix, double[] value, double tick, double wanted, double weight) {
        double place = Mth.clamp(tick * STEPS, 0.0D, value.length - 1.0001D);
        int entry = (int) place;
        double part = place - entry;
        matrix[0][entry] += weight * (1.0D - part) * (1.0D - part);
        matrix[0][entry + 1] += weight * part * part;
        matrix[1][entry + 1] += weight * part * (1.0D - part);
        value[entry] += weight * (1.0D - part) * wanted;
        value[entry + 1] += weight * part * wanted;
    }

    /** Cholesky, for a matrix that only has numbers close to its diagonal. */
    private static float[] solve(double[][] matrix, double[] value) {
        int entries = value.length;
        for (int i = 0; i < entries; i++) {
            for (int j = Math.max(0, i - BAND); j <= i; j++) {
                double rest = matrix[i - j][i];
                for (int k = Math.max(0, i - BAND); k < j; k++) {
                    rest -= matrix[i - k][i] * matrix[j - k][j];
                }
                matrix[i - j][i] = i == j ? Math.sqrt(Math.max(1.0E-9D, rest)) : rest / matrix[0][j];
            }
            double rest = value[i];
            for (int k = Math.max(0, i - BAND); k < i; k++) {
                rest -= matrix[i - k][i] * value[k];
            }
            value[i] = rest / matrix[0][i];
        }
        for (int i = entries - 1; i >= 0; i--) {
            double rest = value[i];
            for (int k = i + 1; k <= Math.min(entries - 1, i + BAND); k++) {
                rest -= matrix[k - i][k] * value[k];
            }
            value[i] = rest / matrix[0][i];
        }
        float[] table = new float[entries];
        for (int i = 0; i < entries; i++) {
            table[i] = (float) value[i];
        }
        return table;
    }

    /** A curve that never goes beyond its keys, for lengths and places; rounded off a little so that nothing starts or stops dead. */
    public static float[] track(double[][] keys, int entries, int column, double blur) {
        int count = keys.length;
        float[] table = new float[entries];
        if (count == 1) {
            Arrays.fill(table, (float) keys[0][column]);
            return table;
        }
        double[] length = new double[count - 1];
        double[] rise = new double[count - 1];
        for (int i = 0; i < count - 1; i++) {
            length[i] = keys[i + 1][0] - keys[i][0];
            rise[i] = (keys[i + 1][column] - keys[i][column]) / length[i];
        }
        double[] slope = new double[count];
        for (int i = 1; i < count - 1; i++) {
            if (rise[i - 1] * rise[i] > 0.0D) {
                slope[i] = 3.0D * (length[i - 1] + length[i]) / ((2.0D * length[i] + length[i - 1]) / rise[i - 1] + (length[i] + 2.0D * length[i - 1]) / rise[i]);
            }
        }
        int key = 0;
        for (int i = 0; i < entries; i++) {
            double tick = i * STEP;
            while (key < count - 2 && tick > keys[key + 1][0]) {
                key++;
            }
            if (tick <= keys[0][0]) {
                table[i] = (float) keys[0][column];
            } else if (tick >= keys[count - 1][0]) {
                table[i] = (float) keys[count - 1][column];
            } else {
                double u = (tick - keys[key][0]) / length[key];
                double u2 = u * u;
                double u3 = u2 * u;
                table[i] = (float) ((2.0D * u3 - 3.0D * u2 + 1.0D) * keys[key][column] + (u3 - 2.0D * u2 + u) * length[key] * slope[key]
                        + (3.0D * u2 - 2.0D * u3) * keys[key + 1][column] + (u3 - u2) * length[key] * slope[key + 1]);
            }
        }
        return blur(table, blur);
    }

    static float[] blur(float[] table, double ticks) {
        int reach = (int) Math.round(ticks * 3.0D * STEPS);
        double[] share = new double[2 * reach + 1];
        double sum = 0.0D;
        for (int j = -reach; j <= reach; j++) {
            double distance = j * STEP / ticks;
            sum += share[j + reach] = Math.exp(-0.5D * distance * distance);
        }
        float[] blurred = new float[table.length];
        for (int i = 0; i < table.length; i++) {
            double value = 0.0D;
            for (int j = -reach; j <= reach; j++) {
                value += share[j + reach] * table[Mth.clamp(i + j, 0, table.length - 1)];
            }
            blurred[i] = (float) (value / sum);
        }
        return blurred;
    }
}
