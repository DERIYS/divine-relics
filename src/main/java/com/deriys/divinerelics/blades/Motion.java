package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.blades.Curves.STEP;
import static com.deriys.divinerelics.blades.Curves.smooth;

/**
 * A finished movement: what body, arms, chains and blades of a player do in one attack, at any moment. It takes the place of an animation file. The player stands at
 * 0 and looks along +z; see {@link Turn}. Working one out takes about a millisecond, so {@link Motions} keeps them.
 */
public final class Motion {
    /** The size of a pixel of the player's skin. */
    public static final double PIXEL = 0.9375D / 16.0D;
    /** From the shoulder to the fist, and to the wrist where the chain begins. */
    public static final double HAND = 9.0D * PIXEL;
    public static final double WRIST = 5.4D * PIXEL;
    /** From the fist to the end of the grip, where the chain is fixed. */
    public static final double GRIP = 0.211D;
    /** In how many parts a chain is worked out. */
    public static final int LINKS = 22;
    /** A blade cuts with this part of its length, seen from the fist. */
    private static final double CUTTING = 0.8D;
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private final Attack attack;
    /** Where a hook sticks if everything goes as expected. */
    @Nullable
    private final Target target;
    private final int entries;
    private final float[] ahead;
    private final float[] up;
    private final float[] stance;
    private final float[] turn;
    private final float[] lean;
    private final float[] tilt;
    private final float[] nod;
    private final float[] rightLeg;
    private final float[] leftLeg;
    private final float[] heat;
    private final float[] flames;
    private final float[] crouch;
    private final float[] shrug;
    private final float[] slide;
    @Nullable
    private final float[] shaft;
    private final float[] drop;
    private final Side right;
    private final Side left;

    /** One side of the movement. */
    private static final class Side {
        /** 1 for the left one, which is at +x. */
        private final double sign;
        private final Attack.Side keys;
        private final float[] armYaw;
        private final float[] armPitch;
        private final float[] bladeYaw;
        private final float[] bladePitch;
        private final float[] length;
        private final float[] chainYaw;
        private final float[] chainPitch;
        private final float[] sag;
        private final float[] wave;
        private final Vec3[] edge;
        private final float[] speed;
        private final float[] cutting;
        @Nullable
        private Own own;

        private Side(Attack.Side keys, boolean isRight, int entries) {
            this.sign = isRight ? -1.0D : 1.0D;
            this.keys = keys;
            this.armYaw = Curves.flow(keys.arm, entries, 1, 0.62D, 2);
            this.armPitch = Curves.flow(keys.arm, entries, 2, 0.62D, 2);
            this.bladeYaw = Curves.flow(keys.blade, entries, 1, 0.62D, 2);
            this.bladePitch = Curves.flow(keys.blade, entries, 2, 0.62D, 2);
            this.length = Curves.track(keys.length, entries, 1, 0.4D);
            double[][] chain = keys.chain == null ? keys.blade : keys.chain;
            this.chainYaw = Curves.track(chain, entries, 1, 0.55D);
            this.chainPitch = Curves.track(chain, entries, 2, 0.55D);
            this.sag = Curves.track(keys.sag, entries, 1, 0.55D);
            this.wave = Curves.track(keys.wave, entries, 1, 0.55D);
            this.edge = new Vec3[entries];
            this.speed = new float[entries];
            this.cutting = new float[entries];
        }

        private Vec3 chainDirection(double tick) {
            double from = Math.max(0.0D, tick);
            return Turn.direction(Curves.at(this.chainYaw, from), Curves.at(this.chainPitch, from));
        }
    }

    /** The movement through the player's own eyes. */
    private record Own(float[] x, float[] y, float[] z, Vec3[] blade, Vec3[] edge, float[] speed, float[] cutting) {
    }

    /** Where the hook sticks at a moment. */
    public interface Target {
        Vec3 at(double tick);
    }

    public Motion(Attack attack, @Nullable Target target) {
        this.attack = attack;
        this.target = target;
        this.entries = (int) Math.ceil((attack.duration + 2.0D) / STEP) + 1;
        int n = this.entries;
        this.ahead = Curves.flow(attack.ahead, n, 1, 0.8D, 0);
        this.up = Curves.track(attack.up, n, 1, 0.55D);
        this.stance = Curves.flow(attack.stance, n, 1, 0.7D, 0);
        this.turn = Curves.flow(attack.turn, n, 1, 0.7D, 0);
        this.lean = Curves.flow(attack.lean, n, 1, 0.7D, 0);
        this.tilt = Curves.flow(attack.tilt, n, 1, 0.7D, 0);
        this.nod = Curves.flow(attack.nod, n, 1, 0.7D, 0);
        this.rightLeg = Curves.track(attack.rightLeg, n, 1, 0.55D);
        this.leftLeg = Curves.track(attack.leftLeg, n, 1, 0.55D);
        this.heat = Curves.track(attack.heat, n, 1, 0.55D);
        this.flames = Curves.track(attack.flames, n, 1, 0.55D);
        this.crouch = Curves.track(attack.crouch, n, 1, 0.55D);
        this.shrug = Curves.track(attack.shrug, n, 1, 0.55D);
        this.slide = Curves.flow(attack.slide, n, 1, 0.45D, 0);
        this.shaft = attack.shaft == null ? null : Curves.track(attack.shaft.holds(), n, 1, 0.5D);
        this.drop = new float[n];
        Feet feet = new Feet();
        feet.stand(0.0D, this.ahead[0], 0.0D);
        for (int i = 0; i < n; i++) {
            feet.follow(0.0D, this.ahead[i], 0.0D, this.stance[i], STEP);
            this.drop[i] = (float) this.dropAt(i * STEP, feet.sink());
        }
        this.right = new Side(attack.right, true, n);
        this.left = new Side(attack.left, false, n);
        this.turnEdges(this.right);
        this.turnEdges(this.left);
    }

    // ---------------------------------------------------------------- the edges, worked out once

    private void turnEdges(Side side) {
        int n = this.entries;
        Hand[] hands = new Hand[n];
        double[] on = new double[n];
        for (int i = 0; i < n; i++) {
            double tick = i * STEP;
            hands[i] = new Hand(side, tick, this.body(tick).shoulder(side == this.right), side.keys.stuckAt == null ? this.expected(tick) : side.keys.stuckAt, 0.0D, null, 1.0D, this.slideOf(side, tick));
            double cut = this.cuttingAt(side, tick);
            boolean out = hands[i].out > 0.5D;
            on[i] = Math.max(cut, this.attack.onlyCuts || !out ? 0.0D : 1.0D) * (1.0D - hands[i].stuck);
            side.cutting[i] = (float) Math.max(on[i], out ? 1.0D - hands[i].stuck * 0.6D : 0.0D);
        }
        Vec3[] places = new Vec3[n];
        Vec3[] blades = new Vec3[n];
        Vec3[] rests = new Vec3[n];
        for (int i = 0; i < n; i++) {
            places[i] = hands[i].grip;
            blades[i] = hands[i].blade;
            rests[i] = this.restEdge(side, i * STEP, hands[i].out);
        }
        turnAlong(places, blades, rests, on, side.edge);
        speeds(places, blades, side.speed);
        if (side.keys.ownHand != null) {
            float[] x = Curves.flow(side.keys.ownHand, n, 1, 0.6D, 3);
            float[] y = Curves.flow(side.keys.ownHand, n, 2, 0.6D, 3);
            float[] z = Curves.flow(side.keys.ownHand, n, 3, 0.6D, 3);
            float[] yaw = Curves.flow(side.keys.ownBlade, n, 1, 0.6D, 2);
            float[] pitch = Curves.flow(side.keys.ownBlade, n, 2, 0.6D, 2);
            Own own = new Own(x, y, z, new Vec3[n], new Vec3[n], new float[n], new float[n]);
            for (int i = 0; i < n; i++) {
                places[i] = new Vec3(x[i], y[i], z[i]);
                own.blade[i] = inPicture(yaw[i], pitch[i]);
                rests[i] = inPicture(yaw[i], pitch[i] - 90.0D);
                on[i] = this.cuttingAt(side, i * STEP);
                own.cutting[i] = (float) on[i];
            }
            turnAlong(places, own.blade, rests, on, own.edge);
            speeds(places, own.blade, own.speed);
            side.own = own;
        }
    }

    /** In the player's own view the first number is to the right, up, and ahead. */
    static Vec3 inPicture(double yaw, double pitch) {
        Vec3 direction = Turn.direction(yaw, pitch);
        return new Vec3(-direction.x, direction.y, direction.z);
    }

    private double cuttingAt(Side side, double tick) {
        double most = 0.0D;
        for (double[] cut : this.attack.cutsOf(side.keys)) {
            double from = this.attack.onlyCuts ? cut[0] : cut[0] - 1.0D;
            most = Math.max(most, smooth((tick - from + 1.0D) / 1.5D) * smooth((cut[1] + 1.0D - tick) / 1.5D));
        }
        return most;
    }

    private Vec3 restEdge(Side side, double tick, double out) {
        Vec3 inHand = Turn.direction(Curves.at(side.bladeYaw, tick), Curves.at(side.bladePitch, tick) - 90.0D);
        double late = Math.max(0.0D, tick - side.keys.lag);
        Vec3 onChain = Turn.direction(Curves.at(side.chainYaw, late), Curves.at(side.chainPitch, late) - 90.0D);
        Vec3 edge = inHand.lerp(onChain, out);
        return edge.length() < 0.3D ? out > 0.5D ? onChain : inHand : edge;
    }

    /**
     * Turns a blade along its way so that the edge faces where it moves. Where it hardly moves it turns on smoothly, so the edge is already in front when the blow
     * begins.
     *
     * @param on how much of a cut each moment is
     */
    private static void turnAlong(Vec3[] places, Vec3[] blades, Vec3[] rests, double[] on, Vec3[] edges) {
        int n = places.length;
        double[] wanted = new double[n];
        double[] weight = new double[n];
        Vec3[] zero = new Vec3[n];
        Vec3 reference = null;
        double last = 0.0D;
        for (int i = 0; i < n; i++) {
            Vec3 blade = blades[i];
            int before = Math.max(0, i - 1);
            int after = Math.min(n - 1, i + 1);
            if (reference == null) {
                reference = Math.abs(blade.y) < 0.9D ? UP : new Vec3(1.0D, 0.0D, 0.0D);
            }
            reference = across(reference, blade).normalize();
            zero[i] = reference;
            Vec3 way = across(places[after].add(blades[after].scale(0.6D)).subtract(places[before].add(blades[before].scale(0.6D))).scale(0.5D / STEP), blade);
            Vec3 rest = across(rests[i], blade);
            double end = Math.min(i, n - 1 - i) * STEP;
            double restWeight = (end < 1.6D ? 6.0D : 0.05D) * rest.length() + 1.0E-4D;
            double wayWeight = end < 1.6D ? 0.0D : Mth.clamp((way.lengthSqr() * on[i] - 0.05D) * 2.4D, 0.0D, 6.0D);
            Vec3 edge = wayWeight > restWeight ? way : rest;
            double angle = Math.atan2(edge.dot(blade.cross(reference)), edge.dot(reference));
            angle += 2.0D * Math.PI * Math.round((last - angle) / (2.0D * Math.PI));
            last = angle;
            wanted[i] = angle;
            weight[i] = Math.max(wayWeight, restWeight);
        }
        float[] angles = settle(wanted, weight);
        for (int i = 0; i < n; i++) {
            edges[i] = zero[i].scale(Math.cos(angles[i])).add(blades[i].cross(zero[i]).scale(Math.sin(angles[i])));
        }
    }

    private static Vec3 across(Vec3 v, Vec3 axis) {
        return v.subtract(axis.scale(v.dot(axis)));
    }

    /** The smoothest angles that are close to the wanted ones where those count. */
    private static float[] settle(double[] wanted, double[] weight) {
        int n = wanted.length;
        double stiffness = 22.0D;
        double[] a = new double[n];
        double[] b = new double[n];
        for (int i = 0; i < n; i++) {
            double left = i > 0 ? stiffness : 0.0D;
            double right = i < n - 1 ? stiffness : 0.0D;
            double middle = weight[i] + left + right - (i > 0 ? left * a[i - 1] : 0.0D);
            a[i] = right / middle;
            b[i] = (weight[i] * wanted[i] + (i > 0 ? left * b[i - 1] : 0.0D)) / middle;
        }
        float[] angles = new float[n];
        for (int i = n - 1; i >= 0; i--) {
            angles[i] = (float) (b[i] + (i < n - 1 ? a[i] * angles[i + 1] : 0.0D));
        }
        angles = Curves.blur(angles, 0.5D);
        int part = Math.min(n, (int) Math.round(4.0D / STEP));
        for (int end = 0; end < 2; end++) { // exactly right in the ready position at both ends
            int at = end == 0 ? 0 : n - 1;
            int step = end == 0 ? 1 : -1;
            double off = wanted[at] - angles[at];
            for (int j = 0; j < part; j++) {
                angles[at + step * j] += (float) (off * (1.0D - smooth((double) j / part)));
            }
        }
        return angles;
    }

    private static void speeds(Vec3[] places, Vec3[] blades, float[] speed) {
        int n = places.length;
        for (int i = 0; i < n; i++) {
            int before = Math.max(0, i - 1);
            int after = Math.min(n - 1, i + 1);
            speed[i] = (float) (places[after].add(blades[after].scale(CUTTING)).distanceTo(places[before].add(blades[before].scale(CUTTING))) / ((after - before) * STEP));
        }
    }

    // ---------------------------------------------------------------- what the game asks for

    /** How long the attack takes until the blades are ready again, in ticks. */
    public double duration() {
        return this.attack.duration;
    }

    /** Where the hook sticks if everything goes as expected, seen from the player at the beginning. */
    @Nullable
    Vec3 expected(double tick) {
        return this.target == null ? null : this.target.at(tick);
    }

    /** How far the player has gone ahead since the beginning. */
    public double ahead(double tick) {
        return Curves.at(this.ahead, tick);
    }

    /** How far the left foot should be ahead of the hips, and the right one behind them. */
    public double stance(double tick) {
        return Curves.at(this.stance, tick);
    }

    public double heat(double tick) {
        return Curves.at(this.heat, tick);
    }

    /** How high the flames on the blades are, from 0 to 1. */
    public double flames(double tick) {
        return Curves.at(this.flames, tick);
    }

    /** How high the player is above the ground: 0 in every attack but the flight to a heavy target. */
    public double up(double tick) {
        return Curves.at(this.up, tick);
    }

    /** How much of a jump it is right now: 0 with both feet on the ground, 1 in the air. */
    public double air(double tick) {
        return smooth((this.up(tick) - 0.03D) / 0.22D);
    }

    /** How far the hips come down. In the air the legs decide, on the ground the feet, see {@link Feet#sink()}. */
    public double dropAt(double tick, double sink) {
        double highest = Math.max(Math.cos(Curves.at(this.rightLeg, tick) * Mth.DEG_TO_RAD), Math.cos(Curves.at(this.leftLeg, tick) * Mth.DEG_TO_RAD));
        return Mth.lerp(this.air(tick), sink, Feet.LEG * (1.0D - highest)) + this.crouch(tick);
    }

    /** How far the knees give way for the attack itself, whatever the feet do. */
    public double crouch(double tick) {
        return Curves.at(this.crouch, tick);
    }

    /** How a leg is held in the air. */
    public Turn legInAir(boolean isRight, double tick) {
        return Turn.x(-Curves.at(isRight ? this.rightLeg : this.leftLeg, tick));
    }

    /** The body as the attack was worked out: on even ground, with the player really moving as they should. */
    public Body body(double tick) {
        Body onGround = this.body(tick, Curves.at(this.drop, tick), this.ahead(tick));
        return new Body(onGround.hip.add(0.0D, this.up(tick), 0.0D), onGround.chest, onGround.head, onGround.shrug);
    }

    /**
     * @param drop  how far the hips have come down
     * @param ahead where the body is, seen from the place that counts as 0
     */
    public Body body(double tick, double drop, double ahead) {
        double turn = Curves.at(this.turn, tick);
        double lean = Curves.at(this.lean, tick);
        Turn chest = Turn.y(turn).times(Turn.x(lean)).times(Turn.z(Curves.at(this.tilt, tick)));
        Turn head = Turn.y(turn * 0.3D).times(Turn.x(Curves.at(this.nod, tick) + lean * 0.3D));
        return new Body(new Vec3(0.0D, Feet.LEG - drop, ahead), chest, head, Curves.at(this.shrug, tick));
    }

    /** The hips, how the chest is turned and how the head, and how many pixels the shoulders are lifted. */
    public record Body(Vec3 hip, Turn chest, Turn head, double shrug) {
        public Vec3 neck() {
            return this.hip.add(this.chest.apply(0.0D, 12.0D * PIXEL, 0.0D));
        }

        /** Out of the crouch (0) up onto straight legs (1), for somebody who walks off. */
        public Body upright(double share) {
            return new Body(this.hip.add(0.0D, (Feet.LEG - this.hip.y) * share, 0.0D), this.chest, this.head, this.shrug);
        }

        /** Somewhere between this one (0) and another one (1). */
        public Body towards(Body other, double share) {
            return share >= 1.0D ? other : new Body(this.hip.lerp(other.hip, share), this.chest.towards(other.chest, share), this.head.towards(other.head, share),
                    Mth.lerp(share, this.shrug, other.shrug));
        }

        public Vec3 shoulder(boolean right) {
            return this.hip.add(this.chest.apply((right ? -6.0D : 6.0D) * PIXEL, (10.0D + this.shrug) * PIXEL, 0.0D));
        }
    }

    /** Where the right or left arm points. */
    public Vec3 arm(boolean isRight, double tick) {
        Side side = isRight ? this.right : this.left;
        return Turn.direction(Curves.at(side.armYaw, tick), Curves.at(side.armPitch, tick));
    }

    /**
     * One arm with its chain and blade.
     *
     * @param stick where the hook sticks right now, if it does
     * @param floor how high the ground is; the chain slides along it instead of sinking in
     */
    public Hand hand(boolean isRight, double tick, Vec3 shoulder, @Nullable Vec3 stick, double floor) {
        Side side = isRight ? this.right : this.left;
        return new Hand(side, tick, shoulder, stick, floor, null, 1.0D, this.slideOf(side, tick));
    }

    private double slideOf(Side side, double tick) {
        return side == this.right ? Curves.at(this.slide, tick) : 0.0D;
    }

    /** Where this blade is stuck, if the attack always has it in the same place. */
    @Nullable
    public Vec3 stuckAt(boolean isRight) {
        return (isRight ? this.right : this.left).keys.stuckAt;
    }

    /** How firmly the left hand holds the shaft of the weapon in the right one, from 0 to 1. */
    public double holdsShaft(double tick) {
        return this.shaft == null ? 0.0D : Curves.at(this.shaft, tick);
    }

    /** Where the left arm points when that hand may be on the shaft of the weapon in the right one. */
    public Vec3 leftArm(double tick, Vec3 shoulder, Hand right) {
        Vec3 free = this.arm(false, tick);
        double holds = this.holdsShaft(tick);
        return holds <= 0.001D ? free : free.lerp(right.fist.add(right.inHand.scale(this.attack.shaft.along())).subtract(shoulder).normalize(), holds).normalize();
    }

    /**
     * The same while one movement goes over into another one.
     *
     * @param before the hand in the movement before
     * @param share  how much of this one there is already
     */
    public Hand hand(boolean isRight, double tick, Vec3 shoulder, @Nullable Vec3 stick, double floor, Hand before, double share) {
        Side side = isRight ? this.right : this.left;
        return new Hand(side, tick, shoulder, stick, floor, before, share, this.slideOf(side, tick));
    }

    /** Whether the player sees a movement of its own through their eyes. Otherwise the hands rest. */
    public boolean hasOwnView() {
        return this.right.own != null && this.left.own != null;
    }

    /** What the player sees of one side: everything to the right, up and ahead of the eyes. */
    public OwnHand ownHand(boolean isRight, double tick) {
        Own own = (isRight ? this.right : this.left).own;
        if (own == null) {
            double[] hand = isRight ? Moves.RIGHT_OWN_HAND : Moves.LEFT_OWN_HAND;
            double[] blade = isRight ? Moves.RIGHT_OWN_BLADE : Moves.LEFT_OWN_BLADE;
            return new OwnHand(new Vec3(hand[0], hand[1], hand[2]), inPicture(blade[0], blade[1]), inPicture(blade[0], blade[1] - 90.0D), 0.0D, 0.0D, 0.0D);
        }
        double place = Mth.clamp(tick / STEP, 0.0D, this.entries - 1.001D);
        int entry = (int) place;
        double part = place - entry;
        Vec3 fist = new Vec3(Curves.at(own.x, tick), Curves.at(own.y, tick), Curves.at(own.z, tick));
        double holds = isRight ? 0.0D : this.holdsShaft(tick);
        if (holds > 0.001D) {
            OwnHand weapon = this.ownHand(true, tick);
            fist = fist.lerp(weapon.fist.add(weapon.blade.scale(this.attack.shaft.ownAlong())), holds);
        }
        return new OwnHand(fist, own.blade[entry].lerp(own.blade[entry + 1], part).normalize(),
                own.edge[entry].lerp(own.edge[entry + 1], part).normalize(), Curves.at(own.speed, tick), Curves.at(own.cutting, tick), isRight ? Curves.at(this.slide, tick) : 0.0D);
    }

    /** @param slide how far the weapon has slid through the fist */
    public record OwnHand(Vec3 fist, Vec3 blade, Vec3 edge, double speed, double cutting, double slide) {
        /** Where the weapon would be held if it had not slid. */
        public Vec3 grip() {
            return this.fist.add(this.blade.scale(this.slide));
        }
    }

    /** An arm, its chain and its blade at one moment. */
    public static final class Hand {
        private final Side side;
        private final double tick;
        public final Vec3 shoulder;
        public final Vec3 arm;
        public final Vec3 fist;
        public final Vec3 wrist;
        /** How far the blade hangs out on its chain: 0 in the hand, 1 on the chain. */
        public final double out;
        public final double length;
        /** How firmly it sticks in something. */
        public final double stuck;
        /** Where the grip is held or would be held, where the tip points, and where the cutting edge is. */
        public final Vec3 grip;
        public final Vec3 blade;
        public final Vec3 edge;
        /** How fast it is, in blocks per tick, and how much of a cut this is. */
        public final double speed;
        public final double cutting;
        private final Vec3 inHand;
        private final double floor;
        private final Vec3 pulled;
        private final Vec3 end;
        private final Vec3 corrected;

        private Hand(Side side, double tick, Vec3 shoulder, @Nullable Vec3 stick, double floor, @Nullable Hand old, double share, double slide) {
            this.side = side;
            this.tick = tick;
            this.shoulder = shoulder;
            this.floor = floor + 0.05D;
            Vec3 pointing = Turn.direction(Curves.at(side.armYaw, tick), Curves.at(side.armPitch, tick));
            this.arm = old == null ? pointing : old.arm.lerp(pointing, share).normalize();
            this.fist = shoulder.add(this.arm.scale(HAND));
            this.wrist = shoulder.add(this.arm.scale(WRIST));
            Vec3 held = Turn.direction(Curves.at(side.bladeYaw, tick), Curves.at(side.bladePitch, tick));
            this.inHand = old == null ? held : old.inHand.lerp(held, share).normalize();
            double hangs = Math.max(0.0D, Curves.at(side.length, tick));
            this.length = old == null ? hangs : Mth.lerp(share, old.length, hangs);
            this.out = smooth(this.length / 0.6D);
            double strength = side.keys.stick == null || stick == null ? 0.0D : side.keys.stick.strength(tick);
            this.stuck = strength;
            if (this.out <= 0.0D && strength <= 0.0D) {
                this.pulled = Vec3.ZERO;
                this.blade = this.inHand;
                this.grip = slide == 0.0D ? this.fist : this.fist.add(this.blade.scale(slide));
                this.end = this.grip.subtract(this.blade.scale(GRIP));
                this.corrected = Vec3.ZERO;
            } else {
                Vec3 last = this.loose(LINKS);
                if (strength > 0.0D) {
                    Vec3 way = last.subtract(this.loose(LINKS - 2)).normalize();
                    this.pulled = stick.subtract(last.add(way.scale(side.keys.stick.before()))).scale(strength);
                } else {
                    this.pulled = Vec3.ZERO;
                }
                last = this.onGround(LINKS);
                Vec3 onChain = last.subtract(this.onGround(LINKS - 2)).normalize();
                this.blade = this.inHand.lerp(onChain, this.out).normalize();
                this.grip = this.fist.lerp(last.add(this.blade.scale(GRIP)), this.out);
                this.end = this.grip.subtract(this.blade.scale(GRIP));
                this.corrected = this.end.subtract(last);
            }
            if (side.edge[0] == null) { // not known yet
                this.edge = UP;
                this.speed = 0.0D;
                this.cutting = 0.0D;
            } else {
                double place = Mth.clamp(tick / STEP, 0.0D, side.edge.length - 1.001D);
                int entry = (int) place;
                Vec3 facing = side.edge[entry].lerp(side.edge[entry + 1], place - entry);
                Vec3 between = across(old == null ? facing : old.edge.lerp(facing, share), this.blade);
                this.edge = between.lengthSqr() < 1.0E-6D ? across(Math.abs(this.blade.y) < 0.9D ? UP : new Vec3(1.0D, 0.0D, 0.0D), this.blade).normalize() : between.normalize();
                this.speed = Curves.at(side.speed, tick);
                this.cutting = Curves.at(side.cutting, tick);
            }
        }

        /** The chain as it is flung, without any obstacle. Its end is where the hand was a little earlier, like a whip. */
        private Vec3 loose(int link) {
            double part = (double) link / LINKS;
            double bow = 4.0D * part * (1.0D - part);
            Vec3 point = this.fist.add(this.side.chainDirection(this.tick - this.side.keys.lag * part * Math.min(1.0D, this.length / 2.0D)).scale(this.length * part))
                    .subtract(0.0D, Curves.at(this.side.sag, this.tick) * bow, 0.0D);
            double wave = Curves.at(this.side.wave, this.tick);
            if (wave != 0.0D) {
                Vec3 aside = this.side.chainDirection(this.tick).cross(new Vec3(0.0D, 1.0D, 0.001D)).normalize();
                point = point.add(aside.scale(wave * bow * Math.sin(part * 9.0D - this.tick * 1.5D)));
            }
            return point;
        }

        private Vec3 onGround(int link) {
            Vec3 point = this.loose(link).add(this.pulled.scale((double) link / LINKS));
            double above = point.y - this.floor;
            return link == 0 || above >= 0.5D ? point : new Vec3(point.x, this.floor + 0.5D * Math.log1p(Math.exp((above - 0.12D) * 7.0D)) / Math.log1p(Math.exp(0.38D * 7.0D)), point.z);
        }

        /** The chain from the wrist (0) to the end of the grip ({@link #LINKS}). */
        public Vec3 link(int link) {
            double part = (double) link / LINKS;
            Vec3 hanging = this.wrist.lerp(this.end, part).subtract(0.0D, 0.4D * part * (1.0D - part), 0.0D);
            return this.out <= 0.0D ? hanging : hanging.lerp(this.onGround(link).add(this.corrected.scale(part)), this.out);
        }
    }
}
