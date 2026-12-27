package com.deriys.divinerelics.bounce;

import com.deriys.divinerelics.recall.ReturnPath;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * How the Leviathan Axe bounces off somebody it was thrown at: up and back, slower and slower, almost still for a moment, then down much
 * faster than anything else falls, until its head sticks in the ground. It tumbles end over end all the time, slowest at the top.
 * <p>
 * The heavy point of the axe, close to its head, follows this way and everything else whirls around it. It was made in the demonstration
 * (blockbench/remodel/bounce_demo).
 */
public final class AxeBounce implements Bounce {
    /** How many different bounces the server tries out in a narrow place. The later ones are shorter and lower. */
    private static final int TRIES = 16;
    /** How much room the heavy point keeps to the ceiling. */
    private static final double HEADROOM = 0.45D;
    /** The end of the handle, seen from the point that the entity stands for. */
    private static final double HANDLE_ALONG = 0.356D;
    private static final double HANDLE_UP = 1.75D;
    /** The heavy point, seen from the point that the entity stands for. */
    private static final double HEAVY_ALONG = 0.356D;
    private static final double HEAVY_UP = 0.42D;
    /** The middle of the edge, seen from the same point. The handle quivers around it when the axe has landed. */
    private static final double EDGE_ALONG = -0.254D;
    private static final double EDGE_UP = 0.27D;
    /** The upper corner of the blade, the lowest one when the axe stands on its head. */
    private static final double CORNER_ALONG = -0.208D;
    private static final double CORNER_UP = -0.029D;
    /** How deep that corner sinks into the ground. */
    private static final double BITE = 0.2D;
    /** How the axe is turned when its edge hits somebody. */
    public static final float EDGE_FIRST = 140.0F;
    /** How long it stays where it hit, in ticks. */
    public static final int HOLD = 1;
    /** How long the handle quivers, in ticks. */
    public static final int QUIVER = 14;
    /** Degrees per tick, on average. */
    private static final double SPIN = 34.0D;

    /**
     * What differs from bounce to bounce.
     *
     * @param yaw     the direction, in degrees, opposite to the one in which it bounces
     * @param tilt    how far the handle leans in the end, in degrees; 0 is upright
     * @param forward whether it goes on turning the way it was thrown, or the hit turns it around
     * @param share   which part of the turning happens on the way up
     * @param slow    the slowest turning, in degrees per tick
     * @param lean    how far it leans to the side in the middle of the way
     * @param twist   in which direction it turns around its handle on the way, 1 or -1. Otherwise it would hit the ground with its back.
     */
    public record Dice(float yaw, double back, double rise, double hurryUp, double hurryDown, float tilt, boolean forward, double share, double slow, double lean, int twist) {
        /** @param thrown the direction of the throw, in degrees */
        public static Dice roll(RandomSource random, float thrown) {
            int side = random.nextBoolean() ? 1 : -1;
            return new Dice(WeaponPose.whole(thrown + side * between(random, 12.0D, 65.0D)), between(random, 0.9D, 2.3D), between(random, 1.4D, 2.7D),
                    between(random, 0.95D, 1.12D), between(random, 0.95D, 1.12D), WeaponPose.whole(between(random, 10.0D, 38.0D)), random.nextFloat() < 0.35F,
                    between(random, 0.5D, 0.62D), between(random, 6.0D, 12.0D), side * between(random, 6.0D, 18.0D), random.nextBoolean() ? 1 : -1);
        }

        private static double between(RandomSource random, double least, double most) {
            return least + (most - least) * random.nextDouble();
        }

        /** The same bounce, but not farther than this, and only a part (0 to 1) as far and as high. */
        Dice smaller(double farthest, double part) {
            return new Dice(this.yaw, Math.min(this.back, farthest) * part, this.rise * part, this.hurryUp, this.hurryDown, this.tilt, this.forward, this.share, this.slow, this.lean, this.twist);
        }
    }

    private final WeaponPose start;
    private final Vec3 end;
    private final Dice dice;
    /** The heavy point in the beginning and in the end, and how high it gets. */
    private final Vec3 from;
    private final Vec3 to;
    private final double top;
    private final double up;
    private final double down;
    private final int spin;
    private final double slow;
    private final double fastUp;
    private final double fastDown;

    /**
     * @param start how the axe is turned when it hits, and where
     * @param end   where it sticks in the ground, see {@link #sticking}
     * @param top   how high its heavy point gets
     */
    public AxeBounce(WeaponPose start, Vec3 end, double top, Dice dice) {
        this.start = start;
        this.end = end;
        this.dice = dice;
        this.from = heavy(start);
        this.to = end.add(WeaponPose.turn(this.restingYaw(), 0.0D, dice.tilt, 0.0D, HEAVY_ALONG, HEAVY_UP));
        this.top = Math.max(top, Math.max(this.from.y, this.to.y) + 0.005D);
        this.up = Math.max(3.0D, 9.0D * Math.sqrt((this.top - this.from.y) / 1.9D) * dice.hurryUp);
        this.down = Math.max(4.0D, 4.0D * Math.sqrt(this.top - this.to.y) * dice.hurryDown);
        this.spin = dice.forward ? -1 : 1;
        double wanted = SPIN * this.duration();
        double turn = Mth.positiveModulo(this.spin * (this.endAngle() - start.angle()), 360.0D);
        turn += 360.0D * Math.max(0L, Math.round((wanted - turn) / 360.0D));
        this.slow = Math.min(dice.slow, 0.5D * turn / this.duration());
        double rest = turn - this.slow * this.duration();
        this.fastUp = dice.share * rest * 2.6D / this.up;
        this.fastDown = (1.0D - dice.share) * rest * 2.5D / this.down;
    }

    /** Rolls the dice until there is a way without walls. {@code null} if there is none, for example over the void: then the axe just falls. */
    @Nullable
    public static AxeBounce choose(Projectile axe, WeaponPose start, RandomSource random) {
        double farthest = BounceFlight.upToTheOwner(axe);
        for (int i = 0; i < TRIES; i++) {
            double part = i < TRIES / 2 ? 1.0D : 2.0D * (TRIES - i) / (TRIES + 2.0D);
            Dice dice = Dice.roll(random, start.yaw()).smaller(farthest, part);
            AxeBounce bounce = find(axe, start, dice);
            // In the first half of the tries there also has to be room for the handle.
            if (bounce != null && bounce.isFree(axe, i < TRIES / 2)) {
                return bounce;
            }
        }
        return null;
    }

    /** The bounce with these dice under the ceiling and onto the ground that are there, or {@code null} without any ground. */
    @Nullable
    private static AxeBounce find(Projectile axe, WeaponPose start, Dice dice) {
        Vec3 heavy = heavy(start);
        double room = BounceFlight.clip(axe, heavy, heavy.add(0.0D, dice.rise() + HEADROOM, 0.0D)).getLocation().y - heavy.y;
        double top = heavy.y + Math.max(room - HEADROOM, Math.min(0.1D, 0.5D * room));
        double direction = dice.yaw() * Mth.DEG_TO_RAD;
        Vec3 above = new Vec3(heavy.x - Math.sin(direction) * dice.back(), top, heavy.z - Math.cos(direction) * dice.back());
        BlockHitResult ground = BounceFlight.clip(axe, above, above.subtract(0.0D, BounceFlight.DEEPEST, 0.0D));
        if (ground.getType() == HitResult.Type.MISS || ground.isInside() || ground.getDirection() != Direction.UP) {
            return null;
        }
        return new AxeBounce(start, ground.getLocation().add(0.0D, sticking(dice.tilt()), 0.0D), top, dice);
    }

    private boolean isFree(Projectile axe, boolean withHandle) {
        Vec3 from = this.heavy(0.0D);
        for (double age = 1.0D; age < this.duration() + 1.0D; age++) {
            Vec3 to = this.heavy(age);
            if (BounceFlight.clip(axe, from, to).getType() != HitResult.Type.MISS) {
                return false;
            }
            from = to;
        }
        return !withHandle || BounceFlight.clip(axe, from, this.still().point(HANDLE_ALONG, HANDLE_UP)).getType() == HitResult.Type.MISS;
    }

    /** Where the point that the entity stands for has to be, above the ground, when the head has sunk in. It is a little below the surface. */
    static double sticking(float tilt) {
        return -BITE - CORNER_ALONG * Math.sin(tilt * Mth.DEG_TO_RAD) - CORNER_UP * Math.cos(tilt * Mth.DEG_TO_RAD);
    }

    static Vec3 heavy(WeaponPose pose) {
        return pose.point(HEAVY_ALONG, HEAVY_UP);
    }

    @Override
    public double duration() {
        return this.up + this.down;
    }

    @Override
    public int hold() {
        return HOLD;
    }

    @Override
    public int quiver() {
        return QUIVER;
    }

    @Override
    public Vec3 surface() {
        return this.end.subtract(0.0D, sticking(this.dice.tilt()), 0.0D);
    }

    /** The point that the entity stands for has sunk in as well. */
    @Override
    public Vec3 inTheGround() {
        return this.end;
    }

    public Dice dice() {
        return this.dice;
    }

    /** The direction in which the axe stands in the ground. If the hit has turned it around, it has shown its other side at the top. */
    public float restingYaw() {
        return Mth.wrapDegrees(this.dice.forward ? this.dice.yaw : this.dice.yaw + 180.0F);
    }

    private float endAngle() {
        return this.dice.forward ? this.dice.tilt : -this.dice.tilt;
    }

    /** The heavy point after {@code age} ticks. */
    Vec3 heavy(double age) {
        double along = 1.0D - Math.pow(1.0D - Mth.clamp(age / this.duration(), 0.0D, 1.0D), 2.0D);
        double high = age < this.up ? Mth.lerp(1.0D - Math.pow(1.0D - Math.max(0.0D, age / this.up), 2.3D), this.from.y, this.top)
                : Mth.lerp(Math.pow(Math.min(1.0D, (age - this.up) / this.down), 2.4D), this.top, this.to.y);
        return new Vec3(Mth.lerp(along, this.from.x, this.to.x), high, Mth.lerp(along, this.from.z, this.to.z));
    }

    /** How far it has turned after {@code age} ticks. */
    private double turned(double age) {
        double rising = this.fastUp * this.up / 2.6D * (1.0D - Math.pow(1.0D - Mth.clamp(age / this.up, 0.0D, 1.0D), 2.6D));
        double falling = this.fastDown * this.down / 2.5D * Math.pow(Mth.clamp((age - this.up) / this.down, 0.0D, 1.0D), 2.5D);
        return this.slow * age + rising + falling;
    }

    @Override
    public WeaponPose pose(double age) {
        if (age <= 0.0D) {
            return this.start;
        }
        if (age >= this.duration()) {
            return this.resting(age - this.duration());
        }
        double time = age / this.duration();
        float yaw = this.start.yaw() + Mth.wrapDegrees(this.dice.yaw - this.start.yaw()) * smooth(age / Math.min(9.0D, 0.6D * this.duration()));
        float lean = (float) (this.dice.lean * Math.sin(Math.PI * time));
        float angle = (float) (this.start.angle() + this.spin * this.turned(age));
        float twist = this.dice.forward ? 0.0F : this.dice.twist * 180.0F * smooth((age - 0.12D * this.duration()) / (0.84D * this.duration()));
        Vec3 position = this.heavy(age).subtract(WeaponPose.turn(yaw, lean, angle, twist, HEAVY_ALONG, HEAVY_UP));
        return new WeaponPose(position, yaw, lean, angle, twist);
    }

    /** How the axe stands in the ground when its handle has stopped quivering. */
    @Override
    public WeaponPose still() {
        return new WeaponPose(this.end, this.restingYaw(), 0.0F, this.dice.tilt, 0.0F);
    }

    private WeaponPose resting(double since) {
        WeaponPose still = this.still();
        if (since >= QUIVER) {
            return still;
        }
        float angle = this.dice.tilt - this.spin * (float) (7.0D * Math.exp(-since / 3.2D) * Math.sin(since * Math.PI * 2.0D / 4.4D));
        return new WeaponPose(still.point(EDGE_ALONG, EDGE_UP).subtract(WeaponPose.turn(still.yaw(), 0.0D, angle, 0.0D, EDGE_ALONG, EDGE_UP)), still.yaw(), 0.0F, angle, 0.0F);
    }

    static float smooth(double part) {
        double x = Mth.clamp(part, 0.0D, 1.0D);
        return (float) (x * x * (3.0D - 2.0D * x));
    }

    @Override
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ReturnPath.put(tag, "Start", this.start.position());
        tag.putFloat("StartYaw", this.start.yaw());
        tag.putFloat("StartAngle", this.start.angle());
        ReturnPath.put(tag, "End", this.end);
        tag.putDouble("Top", this.top);
        tag.putFloat("Yaw", this.dice.yaw);
        tag.putDouble("HurryUp", this.dice.hurryUp);
        tag.putDouble("HurryDown", this.dice.hurryDown);
        tag.putFloat("Tilt", this.dice.tilt);
        tag.putBoolean("Forward", this.dice.forward);
        tag.putDouble("Share", this.dice.share);
        tag.putDouble("Slow", this.dice.slow);
        tag.putDouble("Lean", this.dice.lean);
        tag.putInt("Twist", this.dice.twist);
        return tag;
    }

    /** @param start how the axe is turned on this screen when it comes off, or {@code null} to begin as it did on the server */
    public static AxeBounce load(CompoundTag tag, @Nullable WeaponPose start) {
        WeaponPose begin = start != null ? start : new WeaponPose(ReturnPath.get(tag, "Start"), tag.getFloat("StartYaw"), 0.0F, tag.getFloat("StartAngle"), 0.0F);
        Dice dice = new Dice(tag.getFloat("Yaw"), 0.0D, 0.0D, tag.getDouble("HurryUp"), tag.getDouble("HurryDown"), tag.getFloat("Tilt"), tag.getBoolean("Forward"),
                tag.getDouble("Share"), tag.getDouble("Slow"), tag.getDouble("Lean"), tag.getInt("Twist"));
        return new AxeBounce(begin, ReturnPath.get(tag, "End"), tag.getDouble("Top"), dice);
    }
}
