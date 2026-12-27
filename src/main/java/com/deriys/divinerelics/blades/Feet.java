package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Feet that stand where they stand. When the body has moved on too far, one of them takes a step, then the other one. Places are seen from above. */
public final class Feet {
    /** The length of a leg in blocks. */
    public static final double LEG = 12.0D * Motion.PIXEL;
    private static final double HALF_APART = 2.0D * Motion.PIXEL;
    private static final double TOO_FAR = 0.17D;
    private static final double LIFT = 0.045D;

    public final Foot right = new Foot(-1.0D);
    public final Foot left = new Foot(1.0D);
    private double lastX;
    private double lastZ;
    private double speedX;
    private double speedZ;
    private boolean moved;

    public static final class Foot {
        private final double side;
        private double x;
        private double z;
        private double fromX;
        private double fromZ;
        /** How far the step has got, less than 0 if there is none. */
        private double step = -1.0D;
        private double stepTicks;
        private double away;
        private double homeX;
        private double homeZ;
        /** How the leg is turned towards the foot: ahead and to the right, in degrees. */
        public double ahead;
        public double aside;
        public double lift;
        /** How much of the weight rests on it: a foot in the middle of its step carries nothing. */
        public double weight = 1.0D;

        private Foot(double side) {
            this.side = side;
        }

        private void home(double x, double z, double yaw, double stance) {
            double sin = Math.sin(yaw * Mth.DEG_TO_RAD);
            double cos = Math.cos(yaw * Mth.DEG_TO_RAD);
            this.homeX = x + cos * this.side * HALF_APART + sin * this.side * stance;
            this.homeZ = z - sin * this.side * HALF_APART + cos * this.side * stance;
        }

        private void turnLeg(double x, double z, double yaw) {
            double sin = Math.sin(yaw * Mth.DEG_TO_RAD);
            double cos = Math.cos(yaw * Mth.DEG_TO_RAD);
            double toX = this.x - x - cos * this.side * HALF_APART;
            double toZ = this.z - z + sin * this.side * HALF_APART;
            this.ahead = calmly(Math.asin(Mth.clamp((toX * sin + toZ * cos) / LEG, -0.74D, 0.74D)) * Mth.RAD_TO_DEG, 28.0D);
            this.aside = calmly(Math.asin(Mth.clamp((toX * cos - toZ * sin) / LEG, -0.4D, 0.4D)) * Mth.RAD_TO_DEG, 16.0D);
            this.weight = this.step < 0.0D ? 1.0D : 1.0D - Math.sin(Math.PI * Math.min(1.0D, this.step));
        }

        /** Legs never spread much further than when a player walks: in a fast step the foot slides a little instead, as it does in the game all the time. */
        private static double calmly(double angle, double most) {
            return most * Math.tanh(angle / most);
        }

        public Turn turn() {
            return Turn.x(-this.ahead).times(Turn.z(this.aside));
        }
    }

    /** Stands still at once. */
    public void stand(double x, double z, double yaw) {
        for (Foot foot : new Foot[]{this.right, this.left}) {
            foot.home(x, z, yaw, 0.0D);
            foot.x = foot.homeX;
            foot.z = foot.homeZ;
            foot.step = -1.0D;
            foot.lift = 0.0D;
            foot.turnLeg(x, z, yaw);
        }
        this.lastX = x;
        this.lastZ = z;
        this.moved = false;
    }

    /**
     * The hips move on.
     *
     * @param stance how far the left foot should be ahead of them, and the right one behind
     */
    public void follow(double x, double z, double yaw, double stance, double ticks) {
        double vx = (x - this.lastX) / ticks;
        double vz = (z - this.lastZ) / ticks;
        double speed = Math.sqrt(vx * vx + vz * vz);
        this.lastX = x;
        this.lastZ = z;
        this.speedX = this.moved ? Mth.lerp(0.25D, this.speedX, vx) : vx;
        this.speedZ = this.moved ? Mth.lerp(0.25D, this.speedZ, vz) : vz;
        this.moved = true;
        for (Foot foot : new Foot[]{this.right, this.left}) {
            foot.home(x, z, yaw, stance);
            foot.away = Math.hypot(foot.x - foot.homeX, foot.z - foot.homeZ);
        }
        this.step(this.right, this.left, speed, ticks);
        this.step(this.left, this.right, speed, ticks);
        this.right.turnLeg(x, z, yaw);
        this.left.turnLeg(x, z, yaw);
    }

    private void step(Foot foot, Foot other, double speed, double ticks) {
        if (foot.step < 0.0D && other.step < 0.0D && foot.away > TOO_FAR && foot.away >= other.away - 0.001D) {
            foot.fromX = foot.x;
            foot.fromZ = foot.z;
            foot.step = 0.0D;
            foot.stepTicks = Mth.clamp(3.5D - speed * 7.0D, 2.1D, 3.5D);
        }
        if (foot.step >= 0.0D) {
            foot.step += ticks / foot.stepTicks;
            double done = Math.min(1.0D, foot.step);
            double part = done * done * done * (10.0D - 15.0D * done + 6.0D * done * done);
            double left = foot.stepTicks * (1.0D - done) + 0.8D;
            foot.x = Mth.lerp(part, foot.fromX, foot.homeX + this.speedX * left);
            foot.z = Mth.lerp(part, foot.fromZ, foot.homeZ + this.speedZ * left);
            foot.lift = Math.sin(Math.PI * done);
            if (foot.step >= 1.0D) {
                foot.step = -1.0D;
                foot.lift = 0.0D;
            }
        }
    }

    private static double reach(double ahead, double aside) {
        return Math.cos(ahead * Mth.DEG_TO_RAD) * Math.cos(aside * Mth.DEG_TO_RAD);
    }

    /** How far the hips come down so that the foot that carries them really touches the ground. */
    public double sink() {
        double right = (1.0D - reach(this.right.ahead, this.right.aside)) * this.right.weight;
        double left = (1.0D - reach(this.left.ahead, this.left.aside)) * this.left.weight;
        return LEG * Math.max(0.0D, Math.max(right, left));
    }

    /** How a leg stands: how it is turned, and how much of its length is left. */
    public record Leg(Turn turn, double length) {
        public Leg mirrored() {
            return new Leg(this.turn.mirrored(), this.length);
        }
    }

    /**
     * A leg below hips that have come down. It has no knee to bend, so it gets as short as the way to its foot, which stays where it is. At its full length its upper
     * end would stick out of the back of a body that leans.
     *
     * @param turn   how it is turned at its full length
     * @param raised how far it would then stand above the hips
     */
    public static Leg leg(Turn turn, double raised) {
        Vec3 whole = turn.apply(0.0D, -LEG, 0.0D);
        Vec3 foot = whole.add(0.0D, raised, 0.0D);
        return new Leg(Turn.between(whole, foot).times(turn), foot.length() / LEG);
    }

    /** How far a foot would be in the ground if the leg kept its full length; a foot in a step is lifted a little. */
    public double raise(Foot foot, double sink) {
        return Math.max(0.0D, LEG * reach(foot.ahead, foot.aside) - (LEG - sink) + foot.lift * LIFT);
    }

    /** Is held like the other ones from now on. */
    public void copy(Feet other) {
        this.between(other, other, 1.0D);
    }

    /** Between two moments, for drawing. The places are not needed for that and are not set. */
    public void between(Feet before, Feet after, double part) {
        for (int i = 0; i < 2; i++) {
            Foot foot = i == 0 ? this.right : this.left;
            Foot a = i == 0 ? before.right : before.left;
            Foot b = i == 0 ? after.right : after.left;
            foot.ahead = Mth.lerp(part, a.ahead, b.ahead);
            foot.aside = Mth.lerp(part, a.aside, b.aside);
            foot.lift = Mth.lerp(part, a.lift, b.lift);
            foot.weight = Mth.lerp(part, a.weight, b.weight);
        }
    }
}
