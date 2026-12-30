package com.deriys.divinerelics.entities.client;

/**
 * Smooths one bone over a change of animation.
 * <p>
 * The new animation plays at its own pace from the start, so an attack still hits when it should. Only the difference to
 * the pose the bone was in is added on top, and fades out. It carries on at the speed the bone was moving at, so neither
 * its position nor its speed jumps.
 */
final class PoseBlend {
    /** Rotation x, y, z in radians, then position x, y, z in pixels. */
    static final int CHANNELS = 6;
    private static final int ROTATIONS = 3;
    /** After so many ticks about 90% of the difference is gone, unless somebody says otherwise. */
    static final double USUAL = 4.0D;
    /** How fast the difference fades, per tick, if it is to be gone after one. */
    private static final double FADE = 3.8D;
    /** The difference is too small to see after so many times as long. */
    private static final double LENGTH = 2.5D;
    /** Fastest movement carried over, per tick: a strike must not fling a limb far past the new pose. */
    static final double MAX_ROTATION_SPEED = 0.3D;
    private static final double MAX_POSITION_SPEED = 0.6D;

    /** How far the bone is turned around y in its resting pose, to which the angles here are added. */
    private final double restingYaw;
    private final double[] value = new double[CHANNELS];
    private final double[] speed = new double[CHANNELS];
    private final double[] difference = new double[CHANNELS];
    private final double[] differenceSpeed = new double[CHANNELS];
    private final double[] startTarget = new double[CHANNELS];
    private boolean known;
    /** Ticks since the new animation started, or a negative value while there is nothing to fade out. */
    private double age = -1.0D;
    /** After so many ticks about 90% of the difference is gone. */
    private double lasts = USUAL;
    /** The fastest turn that is carried over now. */
    private double fastest = MAX_ROTATION_SPEED;
    /** Frames until the speed of the new animation itself is known: it only shows on its second frame. */
    private int framesUntilSpeedKnown;

    PoseBlend() {
        this(0.0D);
    }

    PoseBlend(double restingYaw) {
        this.restingYaw = restingYaw;
    }

    /** Whether this bone has been in a pose to blend from. */
    boolean isKnown() {
        return this.known;
    }

    /** Whether what {@link #next} returns differs from the animation itself. */
    boolean isBlending() {
        return this.age >= 0.0D;
    }

    double value(int channel) {
        return this.value[channel];
    }

    /** Starts fading from the current pose to an animation that is at {@code target} now. */
    void start(double[] target) {
        this.start(target, USUAL, MAX_ROTATION_SPEED);
    }

    void start(double[] target, double lasts) {
        this.start(target, lasts, MAX_ROTATION_SPEED);
    }

    /**
     * @param lasts   after so many ticks about 90% of the difference is gone
     * @param fastest the fastest turn that is carried over, in radians per tick
     */
    void start(double[] target, double lasts, double fastest) {
        this.lasts = lasts;
        this.fastest = fastest;
        this.writeLike(target);
        for (int i = 0; i < CHANNELS; i++) {
            double jump = this.value[i] - target[i];
            this.difference[i] = i < ROTATIONS ? wrap(jump) : jump;
            this.differenceSpeed[i] = this.limit(i, this.speed[i]);
            this.startTarget[i] = target[i];
        }
        this.age = 0.0D;
        this.framesUntilSpeedKnown = 2;
    }

    /**
     * Every pose can be written with two sets of angles: with half a turn more around x and z, and y counted from the other side. If the old pose is written in the other way than the new one, each angle
     * would go its own long way round, and a whole body would turn upside down in between. After King Hrolf's whirl it did.
     */
    private void writeLike(double[] target) {
        double[] other = {this.value[0] + Math.PI, Math.PI - this.value[1] - 2.0D * this.restingYaw, this.value[2] + Math.PI};
        double far = 0.0D;
        double otherFar = 0.0D;
        for (int i = 0; i < ROTATIONS; i++) {
            far += Math.abs(wrap(this.value[i] - target[i]));
            otherFar += Math.abs(wrap(other[i] - target[i]));
        }
        if (otherFar < far - 1.0E-6D) {
            System.arraycopy(other, 0, this.value, 0, ROTATIONS);
            this.speed[1] = -this.speed[1];
        }
    }

    /** Moves on by {@code ticks} to where the animation is at {@code target}; {@link #value} is the pose to show. */
    void next(double[] target, double ticks) {
        if (!this.known) {
            System.arraycopy(target, 0, this.value, 0, CHANNELS);
            this.known = true;
            return;
        }
        if (this.age >= 0.0D) {
            this.age += ticks;
            if (this.age > LENGTH * this.lasts) {
                this.age = -1.0D;
            } else if (this.framesUntilSpeedKnown > 0 && ticks > 0.0D && --this.framesUntilSpeedKnown == 0) {
                for (int i = 0; i < CHANNELS; i++) {
                    double moved = target[i] - this.startTarget[i];
                    double speedOfAnimation = (i < ROTATIONS ? wrap(moved) : moved) / ticks;
                    this.differenceSpeed[i] = this.limit(i, this.differenceSpeed[i] - speedOfAnimation);
                }
            }
        }
        double rate = FADE / this.lasts;
        double fade = this.age >= 0.0D ? Math.exp(-rate * this.age) : 0.0D;
        for (int i = 0; i < CHANNELS; i++) {
            // A critically damped spring: the quickest way to settle without swinging back and forth.
            double left = fade == 0.0D ? 0.0D
                    : (this.difference[i] + (this.differenceSpeed[i] + rate * this.difference[i]) * this.age) * fade;
            double shown = target[i] + left;
            if (ticks > 1.0E-4D) {
                double moved = shown - this.value[i];
                this.speed[i] = (i < ROTATIONS ? wrap(moved) : moved) / ticks;
            }
            this.value[i] = shown;
        }
    }

    private double limit(int channel, double speed) {
        double max = channel < ROTATIONS ? this.fastest : MAX_POSITION_SPEED;
        return Math.max(-max, Math.min(max, speed));
    }

    /** The same angle between -half a turn and half a turn: the short way round. */
    private static double wrap(double angle) {
        return angle - 2.0D * Math.PI * Math.rint(angle / (2.0D * Math.PI));
    }
}
