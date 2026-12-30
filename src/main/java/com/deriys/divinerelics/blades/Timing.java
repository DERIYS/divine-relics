package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;

import java.util.function.DoubleUnaryOperator;

/** When something happens in an attack, in ticks since it began. Everything here only depends on how far away the target is and when a button was let go. */
public final class Timing {
    /** When each of the five cuts is over and the next one may follow. The first number is the beginning. */
    private static final double[] CUT_ENDS = {0.0D, 9.0D, 15.5D, 22.2D, 28.6D, 37.4D};
    private static final double[] CUT_MIDDLES = {0.0D, 5.5D, 12.0D, 18.5D, 25.0D, 34.2D};
    public static final int CUTS = 5;
    /** At most so many ticks before the middle of a cut its recording begins: one hears the blade come. After the click for it, it is 2 to 3.5. */
    public static final double WHOOSH_COMES = 4.0D;
    static final double ALL_CUTS = 48.0D;
    static final double BLADES_BACK = 8.5D;

    /** The hook sticks, the target arrives, in the times of the tables. */
    private static final double PULL_STICKS = 8.6D;
    private static final double PULL_ARRIVES = 21.6D;
    private static final double PULL_LIFTS_OFF = 13.0D;
    private static final double FLY_STICKS = 9.0D;
    private static final double FLY_LIFTS_OFF = 13.2D;
    private static final double FLY_ARRIVES = 22.0D;
    /** How long after sticking the blade needs until it has really cut, or until the second one has. */
    private static final double TO_CUT = 0.2D;

    /** The wheel strikes this long after it began, at the earliest and by itself. */
    public static final int SHORTEST_SPIN = 10;
    public static final int LONGEST_SPIN = 60;
    /** So many degrees before a turn is full, the blade is right beside the player. */
    private static final double WHIZZES = 60.0D;
    /** The ground glows for a moment before it goes off. */
    public static final int FUSE = 2;
    static final double MISS = 26.0D;
    /** The hook has found nobody and turns around. */
    static final double MISS_COMES_BACK = 11.0D;
    /** How far the spinning blade has turned after so many ticks: it gets faster for about a second. */
    private static final double[] SPUN = new double[LONGEST_SPIN + 21];

    static {
        double turned = -26.0D;
        for (int tick = 3; tick < SPUN.length; tick++) {
            turned -= Mth.lerp(Curves.smooth((tick - 3) / 22.0D), 34.0D, 76.0D) * (tick == 3 ? 0.4D : 1.0D);
            SPUN[tick] = turned;
        }
    }

    private Timing() {
    }

    // ---------------------------------------------------------------- the five cuts

    public static double cutEnd(int cut) {
        return CUT_ENDS[cut];
    }

    /** When a cut goes right through what is in front of the player. */
    public static double cutMiddle(int cut) {
        return CUT_MIDDLES[cut];
    }

    /** Whether the sound of a cut is due that begins so many ticks before its middle. The click for the cut may have come later than that: then it is due at once. */
    public static boolean cutIsHeard(int cut, double time, double before) {
        return time >= CUT_MIDDLES[cut] - before && time < CUT_MIDDLES[cut] + 1.0D;
    }

    // ---------------------------------------------------------------- pull and flight

    /** The time in a table, stretched to the distance: {in the table, in the game}. */
    private record Clock(double[][] parts) implements DoubleUnaryOperator {
        @Override
        public double applyAsDouble(double tick) {
            return this.convert(tick, 0, 1);
        }

        private double back(double tick) {
            return this.convert(tick, 1, 0);
        }

        private double convert(double tick, int from, int to) {
            int part = 0;
            while (part < this.parts.length - 2 && tick > this.parts[part + 1][from]) {
                part++;
            }
            double[] a = this.parts[part];
            double[] b = this.parts[part + 1];
            return a[to] + (tick - a[from]) / (b[from] - a[from]) * (b[to] - a[to]);
        }
    }

    private static Clock pullClock(double far) {
        double out = Mth.clamp((far - 1.0D) / 7.6D, 0.3D, 1.7D);
        double back = Mth.clamp(0.45D + 0.55D * (far - 2.3D) / 6.3D, 0.45D, 1.5D);
        double end = PULL_ARRIVES - 0.4D;
        double arrived = 9.6D + 3.4D * out + (end - PULL_LIFTS_OFF) * back;
        return new Clock(new double[][]{{-9.0D, -9.0D}, {5.2D, 5.2D}, {PULL_STICKS, 5.2D + 3.4D * out}, {PULL_LIFTS_OFF, 9.6D + 3.4D * out}, {end, arrived}, {end + 60.4D, arrived + 60.4D}});
    }

    private static Clock flyClock(double far) {
        double out = Mth.clamp((far - 1.0D) / 8.6D, 0.3D, 1.6D);
        double way = Mth.clamp(0.5D + 0.5D * (far - 2.0D) / 7.6D, 0.45D, 1.35D);
        double arrived = 9.4D + 3.8D * out + (FLY_ARRIVES - FLY_LIFTS_OFF) * way;
        return new Clock(new double[][]{{-9.0D, -9.0D}, {5.2D, 5.2D}, {FLY_STICKS, 5.2D + 3.8D * out}, {FLY_LIFTS_OFF, 9.4D + 3.8D * out}, {FLY_ARRIVES, arrived}, {FLY_ARRIVES + 60.0D, arrived + 60.0D}});
    }

    static DoubleUnaryOperator clock(boolean fly, double far) {
        return fly ? flyClock(far) : pullClock(far);
    }

    /** The moment in the tables at which the button was let go. Not before the blade has stuck: then there is nothing to let go of yet. */
    static double letGoInTable(boolean fly, double far, double letGo) {
        return fly ? Math.max(9.8D, flyClock(far).back(letGo)) : Math.max(9.6D, pullClock(far).back(letGo));
    }

    /** The first blade cuts and holds on. */
    public static double hookCuts(boolean fly, double far) {
        return clock(fly, far).applyAsDouble((fly ? FLY_STICKS : PULL_STICKS) - 1.0D);
    }

    static double sticks(boolean fly, double far) {
        return clock(fly, far).applyAsDouble(fly ? FLY_STICKS : PULL_STICKS);
    }

    /** The first tick at which letting go of the button breaks the attack off. */
    public static double mayLetGo(boolean fly, double far) {
        return Math.ceil(sticks(fly, far)) + 1.0D;
    }

    /** From here on the second cut can not be stopped any more. */
    public static double tooLateToLetGo(boolean fly, double far) {
        return clock(fly, far).applyAsDouble(fly ? FLY_ARRIVES : PULL_ARRIVES) - 1.2D;
    }

    /** The chain is pulled tight with a jerk. */
    public static double jerks(boolean fly, double far) {
        return clock(fly, far).applyAsDouble((fly ? FLY_LIFTS_OFF : PULL_LIFTS_OFF) - 2.0D);
    }

    /** The second blade cuts. */
    public static double secondCuts(boolean fly, double far) {
        return clock(fly, far).applyAsDouble((fly ? FLY_ARRIVES : PULL_ARRIVES) + TO_CUT);
    }

    /** From when until when the chain drags the target to the player. */
    public static int dragFrom(double far) {
        return (int) Math.round(pullClock(far).applyAsDouble(PULL_LIFTS_OFF));
    }

    public static int dragUntil(double far) {
        return (int) Math.round(pullClock(far).applyAsDouble(PULL_ARRIVES - 0.4D));
    }

    /** So long a pull and a flight take in the tables of {@link Moves}, and so long a pull goes on after the button was let go. */
    static final double PULL_LASTS = 46.0D;
    static final double FLY_LASTS = 54.0D;
    static final double PULL_AFTER_LETTING_GO = 14.0D;

    /** How long it takes until the blades are ready again. */
    static double hookDuration(boolean fly, double far, double letGo) {
        if (letGo <= 0.0D) {
            return clock(fly, far).applyAsDouble(fly ? FLY_LASTS : PULL_LASTS);
        }
        return fly ? Moves.coastDuration(far, letGo) : clock(false, far).applyAsDouble(letGoInTable(false, far, letGo) + PULL_AFTER_LETTING_GO);
    }

    // ---------------------------------------------------------------- the fire wheel

    /** How far the wheel has turned, in degrees; it turns forwards, so the number goes down. */
    static double spun(double tick) {
        double place = Mth.clamp(tick, 3.0D, SPUN.length - 1.001D);
        int entry = (int) place;
        return SPUN[entry] + (SPUN[entry + 1] - SPUN[entry]) * (place - entry);
    }

    /** Whether the blade has whizzed past the player between these two moments, which it does once a turn. */
    public static boolean whizzesPast(double before, double now) {
        return Math.floor((WHIZZES - spun(now)) / 360.0D) > Math.floor((WHIZZES - spun(before)) / 360.0D);
    }

    /** From the moment the button is let go: how far the blade still turns until it points at the ground in front of the player, and how long that takes. */
    record Strike(double end, double turn, double ticks) {
        static Strike after(double letGo) {
            double turned = spun(letGo);
            double end = -38.0D;
            while (turned - end < 250.0D) {
                end -= 360.0D;
            }
            return new Strike(end, turned - end, Mth.clamp((turned - end) / 76.0D, 4.4D, 7.4D));
        }

        /** Changes a moment of the table, where the button is let go at 26 and the blade hits the ground at 31.4. */
        double late(double tick, double letGo) {
            return tick <= 31.4D ? letGo + (tick - 26.0D) * this.ticks / 5.4D : letGo + this.ticks + tick - 31.4D;
        }
    }

    /** The blade of the wheel hits the ground. */
    public static int strikes(int letGo) {
        return (int) Math.round(letGo + Strike.after(letGo).ticks);
    }

    static double strikeDuration(double letGo) {
        return Strike.after(letGo).late(49.0D, letGo);
    }

    /** Let go too early: how long the wheel needs to stop. */
    static double stopTicks(double letGo) {
        double turned = spun(letGo);
        return Mth.clamp((turned - stopEnd(letGo)) / 60.0D, 2.5D, 6.0D);
    }

    static double stopEnd(double letGo) {
        double turned = spun(letGo);
        double end = -30.0D;
        while (turned - end < 110.0D) {
            end -= 360.0D;
        }
        return end;
    }

    static double stopDuration(double letGo) {
        return letGo + stopTicks(letGo) + 9.0D;
    }
}
