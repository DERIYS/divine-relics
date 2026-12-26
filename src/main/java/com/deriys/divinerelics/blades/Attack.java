package com.deriys.divinerelics.blades;

import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/**
 * An attack as poses: what the body, both arms and both blades do, in ticks since it began. {@link Motion} makes a movement out of it. Every table may be missing,
 * then that part keeps still.
 */
public final class Attack {
    private static final double[][] STILL = {{0.0D, 0.0D, 0.0D}};

    public double duration;
    public double[][] ahead = STILL;
    /** How high the player is above the ground. Only the flight to a heavy target has a hop. */
    public double[][] up = STILL;
    /** How far the left foot is in front of the right one, half of it each. */
    public double[][] stance = STILL;
    public double[][] turn = STILL;
    public double[][] lean = STILL;
    public double[][] tilt = STILL;
    public double[][] nod = STILL;
    /** How far the knees give way, in blocks. What the feet need comes on top of it. */
    public double[][] crouch = STILL;
    /** How many pixels the shoulders lift: only so do arms without elbows get over the head. */
    public double[][] shrug = STILL;
    /** Only used in the air. */
    double[][] rightLeg = STILL;
    double[][] leftLeg = STILL;
    public double[][] heat = STILL;
    /** How high the flames on a blade of chaos are, from 0 to 1, however much charge it has. */
    public double[][] flames = STILL;
    /** How far a weapon in the right hand slides through the fist, towards its tip and in blocks. */
    public double[][] slide = STILL;
    /** Where the left hand holds the shaft of that weapon; nothing if it never does. */
    public Shaft shaft;
    public final Side right = new Side();
    public final Side left = new Side();
    /** When a blade cuts: {from, to}. Only then its edge has to be in front. */
    public double[][] cuts = {};
    /** Whether {@link #cuts} are the only times. Otherwise a blade on its chain cuts as well. */
    public boolean onlyCuts;

    public static final class Side {
        public double[][] arm = STILL;
        public double[][] blade = STILL;
        public double[][] length = STILL;
        /** Where the chain goes; nothing if it follows the blade in the hand. */
        public double[][] chain;
        /** How many ticks the end of the chain is behind the hand. */
        public double lag = 1.2D;
        double[][] sag = STILL;
        double[][] wave = STILL;
        /** The same movement as the player themself sees it: the hand to the right, up and ahead of the eyes, and the blade in the picture. Nothing: the hands rest. */
        public double[][] ownHand;
        public double[][] ownBlade;
        double[][] cuts;
        public Stick stick;
        /** Where the blade is stuck if that is always the same place, seen from the player. Otherwise only the game knows it. */
        public Vec3 stuckAt;

        void warp(DoubleUnaryOperator clock) {
            this.arm = warped(this.arm, clock);
            this.blade = warped(this.blade, clock);
            this.length = warped(this.length, clock);
            this.chain = this.chain == null ? null : warped(this.chain, clock);
            this.sag = warped(this.sag, clock);
            this.wave = warped(this.wave, clock);
            this.ownHand = this.ownHand == null ? null : warped(this.ownHand, clock);
            this.ownBlade = this.ownBlade == null ? null : warped(this.ownBlade, clock);
            this.stick = this.stick == null ? null : new Stick(clock.applyAsDouble(this.stick.from), clock.applyAsDouble(this.stick.fast), clock.applyAsDouble(this.stick.until),
                    this.stick.fade, this.stick.before);
        }
    }

    /**
     * The blade is stuck in something: it goes there between {@code from} and {@code fast} and comes loose after {@code until}.
     *
     * @param before how far from there the fist would be
     */
    public record Stick(double from, double fast, double until, double fade, double before) {
        double strength(double tick) {
            return Curves.smooth((tick - this.from) / (this.fast - this.from)) * (1.0D - Curves.smooth((tick - this.until) / this.fade));
        }
    }

    /**
     * The left hand on the shaft of a weapon.
     *
     * @param along    how far it is from the right fist, towards the tip and in blocks
     * @param ownAlong the same in the player's own view
     * @param holds    from 0 (not at all) to 1
     */
    public record Shaft(double along, double ownAlong, double[][] holds) {
    }

    // ---------------------------------------------------------------- tables

    /** Everything before a moment. */
    static double[][] before(double[][] keys, double tick) {
        return Arrays.stream(keys).filter(key -> key[0] < tick).toArray(double[][]::new);
    }

    static double[][] with(double[][] keys, double[]... more) {
        double[][] all = Arrays.copyOf(keys, keys.length + more.length);
        System.arraycopy(more, 0, all, keys.length, more.length);
        return all;
    }

    /** Breaks the movement off at a moment and leads it back to a pose. */
    static double[][] broken(double[][] keys, double tick, double until, double... pose) {
        double[] end = new double[pose.length + 1];
        end[0] = until;
        System.arraycopy(pose, 0, end, 1, pose.length);
        return with(before(keys, tick), end);
    }

    static double[][] warped(double[][] keys, DoubleUnaryOperator clock) {
        return Arrays.stream(keys).map(key -> {
            double[] moved = key.clone();
            moved[0] = clock.applyAsDouble(key[0]);
            return moved;
        }).toArray(double[][]::new);
    }

    /** Every number of a column changed. */
    static double[][] mapped(double[][] keys, DoubleUnaryOperator change) {
        return Arrays.stream(keys).map(key -> new double[]{key[0], change.applyAsDouble(key[1])}).toArray(double[][]::new);
    }

    /** Stretches parts of the attack in time. */
    Attack warp(DoubleUnaryOperator clock) {
        this.duration = clock.applyAsDouble(this.duration);
        this.ahead = warped(this.ahead, clock);
        this.up = warped(this.up, clock);
        this.stance = warped(this.stance, clock);
        this.turn = warped(this.turn, clock);
        this.lean = warped(this.lean, clock);
        this.tilt = warped(this.tilt, clock);
        this.nod = warped(this.nod, clock);
        this.rightLeg = warped(this.rightLeg, clock);
        this.leftLeg = warped(this.leftLeg, clock);
        this.heat = warped(this.heat, clock);
        this.right.warp(clock);
        this.left.warp(clock);
        for (Side side : new Side[]{this.right, this.left}) {
            if (side.cuts != null) {
                side.cuts = Arrays.stream(side.cuts).map(cut -> new double[]{clock.applyAsDouble(cut[0]), clock.applyAsDouble(cut[1])}).toArray(double[][]::new);
            }
        }
        return this;
    }

    /** When this blade cuts. */
    double[][] cutsOf(Side side) {
        return this.onlyCuts ? this.cuts : side.cuts == null ? new double[0][] : side.cuts;
    }
}
