package com.deriys.divinerelics.recall;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The way of a called weapon back into the hand of its owner, as in God of War: it comes loose slowly, gets faster and faster,
 * swings out to the side and whips into the hand. Only the numbers; {@link ReturnFlight} moves the weapon.
 * <p>
 * The hand may move all the time. The weapon always arrives after {@link #duration()} ticks, however fast its owner runs.
 */
public final class ReturnPath {
    /** The default of the "Returning Speed" settings, for which the times below are made. */
    private static final double NORMAL_SPEED = 3.0D;
    private static final int SAMPLES = 128;
    /**
     * The speed during the flight, set by hand in the demonstration (blockbench/remodel/recall_demo): pairs of time, from the call (0) to the
     * catch (1), and speed, as a part of the highest one. A smooth line goes through them.
     */
    private static final double[][] SPEED = {{0.0D, 0.0D}, {0.2D, 0.11D}, {0.4D, 0.29D}, {0.6D, 0.52D}, {0.8D, 0.77D}, {1.0D, 1.0D}};
    private static final int MOMENTS = 300;
    /** Which part of the curve lies behind the weapon at each of the evenly spread moments. */
    private static final double[] TRAVELLED = travelled();
    /** Makes the highest point of {@link #bend} 1. */
    private static final double BEND = 256.0D / 27.0D;

    private final Vec3 start;
    private final Vec3 bow;
    private final Vec3 momentum;
    private final double distance;
    private final int duration;
    /** How much of the whole curve lies before each of the evenly spread places on the straight line. */
    private final double[] covered = new double[SAMPLES + 1];

    /**
     * @param bow      how far, and to which side, the weapon swings out from the straight line
     * @param momentum the movement per tick it still has when it is called in the middle of a throw
     * @param distance how far away the hand was in the beginning
     */
    public ReturnPath(Vec3 start, Vec3 bow, Vec3 momentum, double distance, int duration) {
        this.start = start;
        this.bow = bow;
        this.momentum = momentum;
        this.distance = distance;
        this.duration = Math.max(1, duration);
        double step = distance / SAMPLES;
        double side = bow.length();
        for (int i = 1; i <= SAMPLES; i++) {
            double sideways = side * (bend((double) i / SAMPLES) - bend((i - 1.0D) / SAMPLES));
            this.covered[i] = this.covered[i - 1] + Math.sqrt(step * step + sideways * sideways);
        }
    }

    /** How many ticks the weapon needs, with the speed from the settings. */
    public static int duration(double distance, double speed) {
        return (int) Math.max(1L, Math.round(speed(distance, 1.0D) / Math.max(speed, 0.1D)));
    }

    /** The other way round: the speed with which it needs so many ticks. */
    public static double speed(double distance, double ticks) {
        return (7.4D + 0.45D * Math.pow(distance, 0.9D)) * NORMAL_SPEED / ticks;
    }

    /** How far it swings out at most: clearly to be seen, but not so far that it leaves the owner's view before they catch it. */
    public static double width(double distance) {
        return Math.min(0.08D * distance, 0.95D + 0.01D * distance);
    }

    /** The shape of the swing: almost straight in the beginning, widest after three quarters of the way, then a hook into the hand. */
    private static double bend(double way) {
        return BEND * way * way * way * (1.0D - way);
    }

    private static double bendSlope(double way) {
        return BEND * way * way * (3.0D - 4.0D * way);
    }

    /** The place on the curve after a part (0 to 1) of the straight way. */
    public static Vec3 point(Vec3 start, Vec3 hand, Vec3 bow, double way) {
        double bend = bend(way);
        return new Vec3(Mth.lerp(way, start.x, hand.x) + bow.x * bend, Mth.lerp(way, start.y, hand.y) + bow.y * bend, Mth.lerp(way, start.z, hand.z) + bow.z * bend);
    }

    /** Where the weapon is {@code age} ticks after it was called, if the hand is at {@code hand} then. */
    public Vec3 position(double age, Vec3 hand) {
        Vec3 point = point(this.start, hand, this.bow, this.way(age));
        double drift = this.drift(age);
        return drift == 0.0D ? point : point.add(this.momentum.scale(drift));
    }

    /** The direction of the flight, one block long. */
    public Vec3 heading(double age, Vec3 hand) {
        return hand.subtract(this.start).add(this.bow.scale(bendSlope(this.way(age)))).normalize();
    }

    /** The part of the time that has gone by, 0 to 1. */
    public double time(double age) {
        return Mth.clamp(age / this.duration, 0.0D, 1.0D);
    }

    private static double[] travelled() {
        double[] travelled = new double[MOMENTS + 1];
        for (int i = 1; i <= MOMENTS; i++) {
            // Never quite still, or the flight could get stuck.
            travelled[i] = travelled[i - 1] + Math.max(0.004D, (speed((i - 1.0D) / MOMENTS) + speed((double) i / MOMENTS)) / 2.0D);
        }
        double whole = travelled[MOMENTS];
        for (int i = 1; i <= MOMENTS; i++) {
            travelled[i] /= whole;
        }
        return travelled;
    }

    /** The smooth line through the points of {@link #SPEED}. It never swings beyond them (monotone cubic interpolation). */
    private static double speed(double time) {
        int i = 0;
        while (i < SPEED.length - 2 && time > SPEED[i + 1][0]) {
            i++;
        }
        double width = SPEED[i + 1][0] - SPEED[i][0];
        double x = (time - SPEED[i][0]) / width;
        double x2 = x * x;
        double x3 = x2 * x;
        return (2.0D * x3 - 3.0D * x2 + 1.0D) * SPEED[i][1] + (x3 - 2.0D * x2 + x) * width * tangent(i)
                + (3.0D * x2 - 2.0D * x3) * SPEED[i + 1][1] + (x3 - x2) * width * tangent(i + 1);
    }

    private static double tangent(int point) {
        if (point == 0) {
            return slope(0);
        }
        if (point == SPEED.length - 1) {
            return slope(point - 1);
        }
        double before = slope(point - 1);
        double after = slope(point);
        if (before * after <= 0.0D) {
            return 0.0D;
        }
        double left = SPEED[point][0] - SPEED[point - 1][0];
        double right = SPEED[point + 1][0] - SPEED[point][0];
        return 3.0D * (left + right) / ((2.0D * right + left) / before + (right + 2.0D * left) / after);
    }

    private static double slope(int part) {
        return (SPEED[part + 1][1] - SPEED[part][1]) / (SPEED[part + 1][0] - SPEED[part][0]);
    }

    /** The part of the straight way behind the weapon, so that its speed along the curve is the one of {@link #SPEED}. */
    private double way(double age) {
        double moment = this.time(age) * MOMENTS;
        int before = Math.min(MOMENTS - 1, (int) moment);
        double goal = Mth.lerp(moment - before, TRAVELLED[before], TRAVELLED[before + 1]) * this.covered[SAMPLES];
        if (goal <= 0.0D) {
            return 0.0D;
        }
        int low = 0;
        int high = SAMPLES;
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (this.covered[middle] < goal) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return Math.min(1.0D, (low + (goal - this.covered[low]) / (this.covered[high] - this.covered[low])) / SAMPLES);
    }

    /** Called back in the middle of a throw, the weapon flies on for a moment and turns, instead of stopping dead. */
    private double drift(double age) {
        double time = this.time(age);
        return this.momentum == Vec3.ZERO ? 0.0D : this.duration * time * Math.pow(1.0D - time, driftFade(this.duration));
    }

    private static double driftFade(int duration) {
        return Math.max(4.0D, duration / 3.5D);
    }

    /** How many ticks' worth of its old movement the weapon flies on before it turns. */
    static double longestDrift(int duration) {
        double fade = driftFade(duration);
        return duration / (fade + 1.0D) * Math.pow(fade / (fade + 1.0D), fade);
    }

    public Vec3 start() {
        return this.start;
    }

    public Vec3 bow() {
        return this.bow;
    }

    public double distance() {
        return this.distance;
    }

    public int duration() {
        return this.duration;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        put(tag, "Start", this.start);
        put(tag, "Bow", this.bow);
        put(tag, "Momentum", this.momentum);
        tag.putDouble("Distance", this.distance);
        tag.putInt("Duration", this.duration);
        return tag;
    }

    static ReturnPath load(CompoundTag tag, Vec3 start) {
        return new ReturnPath(start, get(tag, "Bow"), get(tag, "Momentum"), tag.getDouble("Distance"), tag.getInt("Duration"));
    }

    public static Vec3 get(CompoundTag tag, String name) {
        Vec3 vec = new Vec3(tag.getDouble(name + "X"), tag.getDouble(name + "Y"), tag.getDouble(name + "Z"));
        return vec.lengthSqr() == 0.0D ? Vec3.ZERO : vec;
    }

    public static void put(CompoundTag tag, String name, Vec3 vec) {
        tag.putDouble(name + "X", vec.x);
        tag.putDouble(name + "Y", vec.y);
        tag.putDouble(name + "Z", vec.z);
    }
}
