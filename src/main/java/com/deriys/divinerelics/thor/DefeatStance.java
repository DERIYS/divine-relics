package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where Thor stands while he takes his defeat, and which way he looks. He talks to whoever has beaten him, and they may walk about meanwhile, so all of him has to turn with them.
 * With both feet on the ground nobody can do that: he turns on one foot while the other one is in the air, in the steps of his movement or in small ones of his own. What is left
 * of the way, his waist and his head have to do.
 * <p>
 * Server and clients work this out for themselves, tick by tick, from the same numbers. All moments are seconds of his movement, all places are in blocks from where he was
 * struck: ahead and to the right, as he looks there at the beginning.
 */
public final class DefeatStance {
    private static final double TICK = 0.05D;

    /** A place on the ground. */
    private record Spot(double ahead, double right) {
        private Vec3 turned(float yaw) {
            double sin = Math.sin(yaw * Mth.DEG_TO_RAD);
            double cos = Math.cos(yaw * Mth.DEG_TO_RAD);
            return new Vec3(-sin * this.ahead - cos * this.right, 0.0D, cos * this.ahead - sin * this.right);
        }
    }

    /** A step of his movement: one foot is in the air, and he stands on the other. {@code most}: how far he can turn in it, in degrees. */
    private record Step(double from, double to, boolean left, Spot standsOn, double most) {
    }

    /** He stands, so he can take steps of his own. {@code toLeft}, {@code toRight}: how far aside waist and head reach without one. */
    private record Stand(double from, double until, Spot left, Spot right, boolean isStride, double toLeft, double toRight) {
    }

    private static final Step[] STEPS = {
            new Step(0.05D, 0.42D, true, new Spot(0.01D, 0.40D), 90.0D),
            new Step(0.55D, 0.92D, false, new Spot(-0.90D, -0.34D), 90.0D),
            new Step(2.30D, 2.65D, true, new Spot(0.49D, 0.44D), 60.0D),
            new Step(5.15D, 5.60D, true, new Spot(0.49D, 0.44D), 75.0D),
            new Step(5.75D, 6.20D, false, new Spot(0.10D, -0.44D), 75.0D),
            new Step(8.35D, 8.75D, true, new Spot(0.63D, 0.14D), 60.0D),
            new Step(8.85D, 9.35D, false, new Spot(-0.20D, -0.23D), 60.0D)};
    private static final Stand[] STANDS = {
            new Stand(2.70D, 5.10D, new Spot(0.27D, -0.42D), new Spot(0.49D, 0.44D), false, 38.0D, 38.0D),
            new Stand(6.22D, 8.30D, new Spot(0.10D, -0.44D), new Spot(0.63D, 0.14D), false, 24.0D, 24.0D),
            // He looks back over his shoulder in the middle of a stride. Farther to the right his neck does not go.
            new Stand(9.40D, 10.92D, new Spot(-0.21D, -0.24D), new Spot(-0.21D, -0.98D), true, 45.0D, 10.0D)};
    /** The first two steps are those with which he stumbles out of the blow. Whoever comes down on his knee right away does not take them. */
    private static final double STUMBLES_UNTIL = 1.0D;
    /** How long a step of his own takes, how far he turns in it at most, and how high he lifts the foot. */
    private static final double OWN_STEP = 0.35D;
    private static final double OWN_TURN = 45.0D;
    private static final double LIFT = 0.13D;

    /** Time, and where his eyes are then: ahead, to the right, up. In between they go straight on. */
    private static final double[][] EYES = {{0.0D, 0.14D, 0.02D, 2.83D}, {0.15D, -0.5D, 0.06D, 2.74D}, {0.3D, -0.55D, -0.09D, 2.7D}, {0.45D, -0.36D, -0.12D, 2.71D},
            {0.75D, 0.39D, 0.04D, 2.51D}, {1.05D, 1.01D, 0.07D, 1.97D}, {1.2D, 1.13D, 0.07D, 1.81D}, {1.84D, 1.1D, 0.06D, 1.9D}, {2.4D, 1.21D, -0.08D, 2.1D},
            {2.85D, 1.12D, -0.04D, 2.5D}, {3.3D, 0.54D, 0.0D, 2.79D}, {4.6D, 0.41D, 0.0D, 2.82D}, {5.1D, 0.69D, 0.32D, 2.71D}, {5.7D, 0.34D, -0.01D, 2.76D},
            {6.2D, 0.22D, -0.25D, 2.8D}, {7.2D, 0.42D, -0.09D, 2.82D}, {8.4D, 0.62D, -0.08D, 2.73D}, {9.0D, 0.01D, -0.44D, 2.77D}, {9.6D, -0.22D, -0.79D, 2.77D},
            {10.9D, -0.16D, -0.74D, 2.76D}, {11.4D, -0.91D, -1.39D, 2.36D}, {11.85D, -1.24D, -1.27D, 2.03D}, {12.15D, -0.82D, -1.15D, 2.9D}};
    /** The same for the middle of his body. */
    private static final double[][] BODY = {{0.0D, 0.0D, 0.0D, 1.24D}, {0.4D, -0.28D, -0.03D, 1.12D}, {1.05D, 0.0D, 0.03D, 0.81D}, {1.9D, 0.02D, 0.03D, 0.82D}, {2.8D, 0.38D, 0.08D, 1.1D}, {3.4D, 0.28D, 0.01D, 1.22D},
            {4.6D, 0.27D, -0.02D, 1.23D}, {5.2D, 0.34D, 0.26D, 1.19D}, {5.5D, 0.3D, 0.23D, 1.2D}, {6.0D, 0.1D, -0.23D, 1.2D}, {7.6D, 0.36D, 0.01D, 1.22D}, {8.4D, 0.45D, 0.1D, 1.16D}, {9.6D, -0.15D, -0.65D, 1.18D}, {10.9D, -0.2D, -0.71D, 1.17D},
            {11.5D, -0.43D, -0.84D, 0.86D}, {11.9D, -0.47D, -0.87D, 0.82D}, {12.1D, -0.58D, -0.95D, 1.3D}, {12.3D, -0.64D, -0.99D, 1.44D}};
    /** Time, and how much he looks at whoever has beaten him: 0 while he wipes his mouth and while he walks away. */
    private static final double[][] LOOKS = {{1.2D, 0.0D}, {1.9D, 1.0D}, {4.05D, 1.0D}, {4.4D, 0.0D}, {5.25D, 0.0D}, {5.65D, 1.0D}, {8.3D, 1.0D}, {8.7D, 0.0D}, {9.55D, 0.0D}, {10.0D, 1.0D}, {10.95D, 1.0D}, {11.25D, 0.0D}};
    /** Time, and which way his face looks in his movement: degrees to the right of his body as it was in the beginning. At the end that is as far as his neck goes back over his shoulder. */
    private static final double[][] GAZE = {{1.2D, 12.0D}, {1.9D, 11.0D}, {2.3D, 5.0D}, {3.5D, 2.5D}, {4.05D, 0.0D}, {5.6D, 3.0D}, {8.3D, 2.5D}, {8.9D, -12.0D}};
    /** Whoever he turns to in a step he has to look at when it is over. */
    private static final double AHEAD = 0.6D;
    /** His movement looks at the eyes of somebody who stands there on the same ground, so many blocks away and so high. */
    private static final double THEIR_DISTANCE = 5.2D;
    private static final double THEIR_EYES = 1.62D;
    /** Somebody closer than this has no direction, in blocks. */
    private static final double TOO_CLOSE = 0.6D;
    /** How much of what is left he makes up for in a tick, and how many degrees at most. */
    private static final double FOLLOWS = 0.35D;
    private static final double FASTEST = 10.0D;
    private static final double LOWEST = -35.0D;
    private static final double HIGHEST = 30.0D;
    /** How fast he goes up and down with the ground under him, and how much higher or lower it may be. */
    private static final double CLIMBS = 0.12D;
    private static final double HIGHEST_STEP = 1.05D;

    private float yaw;
    private float yawBefore;
    /** From where he was struck to the beginning of his movement, which is not drawn there any more once he has turned. */
    private Vec3 shift = Vec3.ZERO;
    private Vec3 shiftBefore = Vec3.ZERO;
    /**
     * Client: how far he is drawn aside because of the pose he was struck in, see {@link #stand}. The server knows nothing of that, but his things have to lie where one sees him leave. So he comes
     * back from there little by little, always while he takes a step.
     */
    private Vec3 aside = Vec3.ZERO;
    private Vec3 asideBefore = Vec3.ZERO;
    /** How far it was at the end of that pose, and when. */
    private Vec3 mostAside = Vec3.ZERO;
    private double asideSince;
    private double aim;
    private double aimBefore;
    private double pitch;
    private double pitchBefore;
    /** The step in which he is turning. */
    @Nullable
    private Step step;
    private float stepYaw;
    private double stepTurn;
    private boolean isOwnStep;
    /** Which foot he has moved last. */
    private boolean leftLast;

    /** He is struck, and looks there. */
    public void begin(float yaw) {
        this.yaw = this.yawBefore = Mth.wrapDegrees(yaw);
        this.shift = this.shiftBefore = Vec3.ZERO;
        this.aside = this.asideBefore = this.mostAside = Vec3.ZERO;
        this.aim = this.aimBefore = this.pitch = this.pitchBefore = 0.0D;
        this.step = null;
    }

    /** While he is in the air nothing holds him: he turns to whoever has beaten him as he falls. */
    public void fall(Vec3 feet, @Nullable Vec3 eyes) {
        this.remember();
        if (eyes != null) {
            this.yaw += Mth.clamp((float) this.away(1.2D, feet, eyes), -15.0F, 15.0F);
        }
    }

    /**
     * One tick.
     *
     * @param seconds  how far his movement is
     * @param stumbles whether he has been struck while he stood on the ground
     * @param feet     where he was struck
     * @param eyes     of whoever has beaten him, or {@code null} if there is nobody
     * @param ground   how high the ground is at a place
     */
    public void tick(double seconds, boolean stumbles, Vec3 feet, @Nullable Vec3 eyes, Ground ground) {
        this.remember();
        this.aside = this.mostAside.scale(1.0D - walked(this.asideSince, seconds));
        float before = this.yaw;
        this.step(seconds, stumbles, eyes == null ? 0.0D : this.away(seconds + AHEAD, feet, eyes.add(this.aside))); // as if he were not aside, or he would go elsewhere than on the server
        this.look(seconds, this.yaw - before, feet, eyes);
        this.climb(seconds, feet, ground);
    }

    private void remember() {
        this.yawBefore = this.yaw;
        this.shiftBefore = this.shift;
        this.asideBefore = this.aside;
        this.aimBefore = this.aim;
        this.pitchBefore = this.pitch;
    }

    /** How high the ground is at a place, or {@link Double#NaN} if there is none near. */
    @FunctionalInterface
    public interface Ground {
        double at(Vec3 place);
    }

    // ---------------------------------------------------------------- his feet

    private void step(double seconds, boolean stumbles, double away) {
        if (this.step == null) {
            this.beginStep(seconds, stumbles, away);
        }
        if (this.step == null) {
            return;
        }
        double part = (seconds - this.step.from) / (this.step.to - this.step.from);
        this.turnOn(this.step.standsOn, (float) (this.stepYaw + this.stepTurn * Curves.smooth(part)));
        if (part >= 1.0D) {
            this.leftLast = this.step.left;
            this.step = null;
        }
    }

    private void beginStep(double seconds, boolean stumbles, double away) {
        for (Step one : STEPS) {
            if (seconds >= one.from && seconds < one.to - TICK && (stumbles || one.from > STUMBLES_UNTIL)) {
                this.turn(new Step(seconds, one.to, one.left, one.standsOn, one.most), away, false);
                return;
            }
        }
        for (Stand stand : STANDS) {
            if (seconds >= stand.from && seconds + OWN_STEP <= stand.until && (away < -stand.toLeft || away > stand.toRight)) {
                boolean left = stand.isStride || !this.leftLast;
                this.turn(new Step(seconds, seconds + OWN_STEP, left, left ? stand.right : stand.left, OWN_TURN), away, true);
                return;
            }
        }
    }

    private void turn(Step step, double away, boolean isOwn) {
        this.step = step;
        this.stepYaw = this.yaw;
        this.stepTurn = Mth.clamp(away, -step.most, step.most);
        this.isOwnStep = isOwn;
    }

    /** All of him turns around this foot. */
    private void turnOn(Spot foot, float yaw) {
        this.shift = this.shift.add(foot.turned(this.yaw)).subtract(foot.turned(yaw));
        this.yaw = yaw;
    }

    /** The foot he stands on would slide while the pose he was struck in fades out. So all of him is moved by that much instead. */
    public void stand(Vec3 slid, double seconds) {
        this.aside = this.asideBefore = this.mostAside = this.aside.add(slid);
        this.asideSince = seconds;
    }

    /** How much of all steps between that moment and the last one he has done at this moment, from 0 to 1. */
    private static double walked(double since, double seconds) {
        double done = 0.0D;
        double all = 0.0D;
        for (Step one : STEPS) {
            double from = Math.max(since, one.from);
            if (from < one.to) {
                all += one.to - from;
                done += (one.to - from) * Curves.smooth((seconds - from) / (one.to - from));
            }
        }
        return all == 0.0D ? 1.0D : done / all;
    }

    // ---------------------------------------------------------------- his eyes

    /** How many degrees farther to the right than his movement looks is whoever has beaten him? */
    private double away(double seconds, Vec3 feet, Vec3 eyes) {
        Vec3 way = eyes.subtract(this.eyes(seconds, feet));
        return way.horizontalDistance() < TOO_CLOSE ? 0.0D : Mth.wrapDegrees(yaw(way) - this.yaw - at(GAZE, seconds, 1));
    }

    /** What his feet have not done, waist and head have to do. @param turned how far all of him has turned in this tick */
    private void look(double seconds, double turned, Vec3 feet, @Nullable Vec3 eyes) {
        double away = eyes == null ? 0.0D : this.away(seconds, feet, eyes);
        double much = eyes == null ? 0.0D : at(LOOKS, seconds, 1);
        Stand last = STANDS[STANDS.length - 1];
        double right = seconds >= last.from ? 12.0D : 60.0D;
        this.aim = towards(this.aim - turned, much * Mth.clamp(away, -60.0D, right)); // his eyes stay where they are while he turns
        double wanted = 0.0D;
        if (much > 0.0D) {
            Vec3 way = eyes.subtract(this.eyes(seconds, feet));
            double inMovement = Mth.atan2(THEIR_EYES - at(EYES, seconds, 3), THEIR_DISTANCE) * Mth.RAD_TO_DEG;
            wanted = way.horizontalDistance() < TOO_CLOSE ? this.pitch / much : Mth.clamp(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG - inMovement, LOWEST, HIGHEST);
        }
        this.pitch = towards(this.pitch, much * wanted);
    }

    private static double towards(double from, double to) {
        return from + Mth.clamp((to - from) * FOLLOWS, -FASTEST, FASTEST);
    }

    static double yaw(Vec3 way) {
        return Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG - 90.0D;
    }

    // ---------------------------------------------------------------- the ground

    /** He walks a block away. If it goes up or down there, he does too. */
    private void climb(double seconds, Vec3 feet, Ground ground) {
        Vec3 body = this.own(BODY, seconds, feet);
        double high = ground.at(body) - feet.y;
        double wanted = Math.abs(high) <= HIGHEST_STEP ? high : 0.0D; // NaN is none of these
        this.shift = new Vec3(this.shift.x, this.shift.y + Mth.clamp(wanted - this.shift.y, -CLIMBS, CLIMBS), this.shift.z);
    }

    // ---------------------------------------------------------------- where he is

    private Vec3 own(double[][] track, double seconds, Vec3 feet) {
        return feet.add(this.shift).add(this.aside).add(new Spot(at(track, seconds, 1), at(track, seconds, 2)).turned(this.yaw)).add(0.0D, at(track, seconds, 3), 0.0D);
    }

    /** The middle of his body, without his flight at the end. */
    public Vec3 body(double seconds, Vec3 feet) {
        return this.own(BODY, seconds, feet);
    }

    public Vec3 eyes(double seconds, Vec3 feet) {
        return this.own(EYES, seconds, feet);
    }

    /** A place that belongs to his movement, in blocks. */
    Vec3 place(double ahead, double right, double up, Vec3 feet) {
        return feet.add(this.shift).add(this.aside).add(new Spot(ahead, right).turned(this.yaw)).add(0.0D, up, 0.0D);
    }

    public float yaw() {
        return this.yaw;
    }

    public float yaw(float partialTick) {
        return Mth.rotLerp(partialTick, this.yawBefore, this.yaw);
    }

    /** How far from where he was struck his movement is drawn. */
    public Vec3 shift(float partialTick) {
        return this.shiftBefore.add(this.asideBefore).lerp(this.shift.add(this.aside), partialTick);
    }

    /** What his waist and his head have to turn, in degrees to the right. */
    public double aim(float partialTick) {
        return Mth.lerp(partialTick, this.aimBefore, this.aim);
    }

    /** Which way his face looks, in degrees to the right of his body as it was in the beginning. */
    public double gaze(double seconds, float partialTick) {
        return at(GAZE, seconds, 1) + this.aim(partialTick);
    }

    /** What his head has to lift, in degrees. */
    public double pitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchBefore, this.pitch);
    }

    /** How high he lifts this foot in a step of his own, in blocks. */
    public double lift(boolean left, double seconds) {
        if (this.step == null || !this.isOwnStep || this.step.left != left) {
            return 0.0D;
        }
        double part = Mth.clamp((seconds - this.step.from) / (this.step.to - this.step.from), 0.0D, 1.0D);
        return LIFT * Math.sin(Math.PI * part);
    }

    static double at(double[][] track, double seconds, int column) {
        int i = 0;
        while (i < track.length - 2 && seconds > track[i + 1][0]) {
            i++;
        }
        double part = Mth.clamp((seconds - track[i][0]) / (track[i + 1][0] - track[i][0]), 0.0D, 1.0D);
        return Mth.lerp(part, track[i][column], track[i + 1][column]);
    }
}
