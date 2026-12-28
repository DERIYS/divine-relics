package com.deriys.divinerelics.bounce;

import com.deriys.divinerelics.recall.ReturnPath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * How Mjölnir leaves a block it was thrown at, in the moment in which it hits: its own thunder throws it up, slower and slower. It hangs at the
 * top for a while, spins there and gathers lightning. Then it straightens up, falls head first and stands on the ground.
 * <p>
 * The heavy point in the middle of its head follows this way and everything else turns around it. It was made in the demonstration
 * (blockbench/remodel/hammer_bounce).
 */
public final class HammerBounce implements Bounce {
    /** How many different bounces the server tries out. After the first ones they get shorter and lower. */
    private static final int TRIES = 30;
    private static final int FULL_SIZE = 14;
    /** So many of the tries off the ground have to end beside the hole of the explosion, not in it, where nobody would see the hammer. */
    private static final int OUT_OF_THE_HOLE = 20;
    /** How much lower than the hit the ground beside the hole may be. */
    private static final double BESIDE = 0.7D;
    /** How much room the heavy point keeps to the ceiling: up there the handle stands above it. */
    private static final double HEADROOM = 1.0D;
    /** Less than this it does not rise at all, but falls at once: it would only seem to hang there. */
    private static final double LEAST_RISE = 0.5D;
    /** From this height on it hangs at the top for the whole time, and there is time for one more somersault. */
    private static final double FULL_RISE = 1.5D;
    /** How long it hangs at the top, in ticks. */
    private static final double HANG = 9.0D;
    /** Half the thickness of the head, for the walls on the way. */
    private static final double HEAD = 0.24D;
    /** Seen from the point that the entity stands for, along the handle: the heavy point, the ridge of the head and the end of the handle. */
    private static final double HEAVY = 0.17D;
    private static final double RIDGE = -0.05D;
    private static final double HANDLE = 1.1D;
    /** How far that point is above the ground in the end. The ridge has sunk in then, but the game does not take the hammer for buried. */
    public static final double STANDING = 0.02D;
    /** How long it quivers after the landing, in ticks. */
    private static final int QUIVER = 11;

    /**
     * What differs from bounce to bounce.
     *
     * @param aside how far it leaves the straight way back, or on, in degrees
     * @param yaw   how far it turns to the side on the way, in degrees
     * @param tilt  how far the handle leans in the end, in degrees; 0 is upright
     * @param lean  how far it leans to the side in the middle of the way
     */
    private record Dice(double aside, double back, double rise, double hurryUp, double hurryDown, double yaw, float tilt, double lean) {
        /** @param out whether it has to get out of a hole in the ground @param part which part (0 to 1) as far and as high */
        private static Dice roll(RandomSource random, boolean out, double part) {
            return new Dice(between(random, -42.0D, 42.0D), out ? between(random, 2.7D, 3.7D) : between(random, 0.8D, 2.0D) * part, between(random, 2.3D, 3.4D) * part,
                    between(random, 0.94D, 1.08D), between(random, 0.94D, 1.06D), between(random, -32.0D, 32.0D), WeaponPose.whole(between(random, 4.0D, 16.0D)),
                    (random.nextBoolean() ? 1.0D : -1.0D) * between(random, 4.0D, 15.0D));
        }

        private static double between(RandomSource random, double least, double most) {
            return least + (most - least) * random.nextDouble();
        }
    }

    private final WeaponPose start;
    private final WeaponPose still;
    private final double hurryUp;
    private final double hurryDown;
    private final double lean;
    /** The heavy point in the beginning and in the end, and how high it gets. */
    private final Vec3 from;
    private final Vec3 to;
    private final double top;
    /** How long it takes to get to the top and hang there, and how long to fall, in ticks. */
    private final double up;
    private final double down;
    /** How much slower it gets on its way up: the longer it hangs at the top, the more, so that it always leaves the block at the same speed. */
    private final double slowing;
    /** How slowly the fall begins: from the top of a high bounce it does so gently, right under a ceiling it falls at once. */
    private final double ease;
    /** How far it turns, in degrees. */
    private final double turn;

    private HammerBounce(WeaponPose start, WeaponPose still, double top, double hurryUp, double hurryDown, double lean) {
        this.start = start;
        this.still = still;
        this.top = top;
        this.hurryUp = hurryUp;
        this.hurryDown = hurryDown;
        this.lean = lean;
        this.from = start.point(0.0D, HEAVY);
        this.to = still.point(0.0D, HEAVY);
        double rise = Math.max(0.0D, top - this.from.y);
        double climb = 9.6D * Math.sqrt(rise / 2.7D) * hurryUp;
        this.up = climb + Mth.clampedLerp(0.0D, HANG, rise / FULL_RISE) * hurryUp;
        this.slowing = climb > 0.0D ? 2.5D * this.up / climb : 1.0D;
        this.down = Math.max(4.5D, 4.6D * Math.sqrt(Math.max(0.2D, top - this.to.y)) * hurryDown);
        this.ease = Mth.clampedLerp(1.4D, 2.2D, rise / FULL_RISE);
        // Backwards: the blow throws its head up and back. Without room to rise, right under a ceiling, it takes the shorter way.
        double turn = Mth.positiveModulo(still.angle() - start.angle(), 360.0F);
        if (turn < 150.0D) {
            turn += 360.0D;
        }
        this.turn = rise >= FULL_RISE ? turn + 360.0D : rise < LEAST_RISE && turn > 200.0D ? turn - 360.0D : turn;
    }

    /**
     * Rolls the dice until there is a way without walls. {@code null} if there is none, for example over the void: then the hammer just falls.
     *
     * @param start how the hammer is turned when it hits, and where
     * @param face  the side of the block it hits
     * @param hole  whether the block has been blown up
     */
    @Nullable
    public static HammerBounce choose(Projectile hammer, WeaponPose start, Direction face, boolean hole, RandomSource random) {
        for (int i = 0; i < TRIES; i++) {
            boolean out = hole && face == Direction.UP && i < OUT_OF_THE_HOLE;
            Dice dice = Dice.roll(random, out, i < FULL_SIZE ? 1.0D : (TRIES + 1.0D - i) / (TRIES + 4.0D - FULL_SIZE));
            HammerBounce bounce = find(hammer, start, face, dice, out);
            // In the first tries there also has to be room for the handle.
            if (bounce != null && bounce.isFree(hammer, i < OUT_OF_THE_HOLE)) {
                return bounce;
            }
        }
        return null;
    }

    /** The bounce with these dice under the ceiling and onto the ground that are there, or {@code null} without any suitable ground. */
    @Nullable
    private static HammerBounce find(Projectile hammer, WeaponPose start, Direction face, Dice dice, boolean out) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, -start.yaw());
        // Off a wall it comes back, off the ground it goes on in the direction of the throw.
        Vec3 way = face == Direction.UP ? ahead : face == Direction.DOWN ? ahead.reverse() : Vec3.atLowerCornerOf(face.getNormal()).subtract(ahead).normalize();
        way = way.yRot((float) (dice.aside * (face == Direction.UP ? 0.6D : 1.0D)) * Mth.DEG_TO_RAD);
        double back = face == Direction.UP ? dice.back : Math.min(face == Direction.DOWN ? 0.5D * dice.back : dice.back, BounceFlight.upToTheOwner(hammer));
        Vec3 heavy = start.point(0.0D, HEAVY);
        double room = BounceFlight.clip(hammer, heavy, heavy.add(0.0D, dice.rise + HEADROOM, 0.0D)).getLocation().y - heavy.y;
        double rise = face == Direction.DOWN || room - HEADROOM < LEAST_RISE ? 0.0D : room - HEADROOM;
        double top = heavy.y + rise;
        Vec3 above = new Vec3(heavy.x + way.x * back, top, heavy.z + way.z * back);
        BlockHitResult ground = BounceFlight.clip(hammer, above, above.subtract(0.0D, BounceFlight.DEEPEST, 0.0D));
        if (ground.getType() == HitResult.Type.MISS || ground.isInside() || ground.getDirection() != Direction.UP || out && ground.getLocation().y < start.position().y - BESIDE) {
            return null;
        }
        if (!ground.getBlockPos().equals(new BlockPos(ground.getLocation().subtract(0.0D, 0.01D, 0.0D)))) {
            return null; // fences and walls are higher than their block, it would not stay up there
        }
        WeaponPose still = new WeaponPose(ground.getLocation().add(0.0D, STANDING, 0.0D), WeaponPose.whole(start.yaw() + dice.yaw), 0.0F, dice.tilt, 0.0F);
        return new HammerBounce(start, still, top, dice.hurryUp, dice.hurryDown, dice.lean);
    }

    private boolean isFree(Projectile hammer, boolean withHandle) {
        Vec3 from = this.from;
        for (double age = 0.5D; age < this.duration() + 0.5D; age += 0.5D) {
            Vec3 to = this.heavy(age);
            if (BounceFlight.clip(hammer, from, to).getType() != HitResult.Type.MISS
                    || age > 1.0D && !hammer.level.noCollision(hammer, new AABB(to, to).inflate(HEAD, 0.05D, HEAD))) {
                return false;
            }
            from = to;
        }
        return !withHandle || BounceFlight.clip(hammer, this.to, this.still.point(0.0D, HANDLE)).getType() == HitResult.Type.MISS;
    }

    /** It leaves at once: whoever throws it must not see it stop. */
    @Override
    public int hold() {
        return 0;
    }

    @Override
    public double duration() {
        return this.up + this.down;
    }

    @Override
    public int quiver() {
        return QUIVER;
    }

    @Override
    public Vec3 surface() {
        return this.still.position().subtract(0.0D, STANDING, 0.0D);
    }

    @Override
    public Vec3 inTheGround() {
        return this.surface().subtract(0.0D, 0.01D, 0.0D);
    }

    /** The heavy point after {@code age} ticks. */
    Vec3 heavy(double age) {
        double along = 1.0D - Math.pow(1.0D - Mth.clamp(age / (this.up + 0.4D * this.down), 0.0D, 1.0D), 2.3D);
        double high = age < this.up ? Mth.lerp(1.0D - Math.pow(1.0D - Math.max(0.0D, age / this.up), this.slowing), this.from.y, this.top)
                : Mth.lerp(Math.pow(Math.min(1.0D, (age - this.up) / this.down), this.ease), this.top, this.to.y);
        return new Vec3(Mth.lerp(along, this.from.x, this.to.x), high, Mth.lerp(along, this.from.z, this.to.z));
    }

    @Override
    public WeaponPose pose(double age) {
        if (age <= 0.0D) {
            return this.start;
        }
        if (age >= this.duration()) {
            return this.resting(age - this.duration());
        }
        double turned = Mth.clamp(age / (this.up + 0.55D * this.down), 0.0D, 1.0D);
        float yaw = this.start.yaw() + Mth.wrapDegrees(this.still.yaw() - this.start.yaw()) * AxeBounce.smooth(age / Math.max(3.0D, this.up));
        float lean = (float) (this.lean * Math.sin(Math.PI * turned));
        float angle = (float) (this.start.angle() + this.turn * (1.0D - Math.pow(1.0D - turned, 1.6D)));
        return new WeaponPose(this.heavy(age).subtract(WeaponPose.turn(yaw, lean, angle, 0.0D, 0.0D, HEAVY)), yaw, lean, angle, 0.0F);
    }

    @Override
    public WeaponPose still() {
        return this.still;
    }

    private WeaponPose resting(double since) {
        if (since >= QUIVER) {
            return this.still;
        }
        float angle = this.still.angle() - (float) (5.5D * Math.exp(-since / 2.7D) * Math.sin(since * Math.PI * 2.0D / 4.2D));
        return new WeaponPose(this.still.point(0.0D, RIDGE).subtract(WeaponPose.turn(this.still.yaw(), 0.0D, angle, 0.0D, 0.0D, RIDGE)), this.still.yaw(), 0.0F, angle, 0.0F);
    }

    /** How much lightning plays around its head, 0 to 1: a little when it comes off, all of it at the top and on the way down. */
    public float charge(double age) {
        return 0.3F + 0.7F * AxeBounce.smooth((age - 0.45D * this.up) / Math.max(1.5D, 0.55D * this.up)) * AxeBounce.smooth((this.duration() + 1.0D - age) / 1.5D);
    }

    /** Whether it falls head first by now. */
    public boolean isFalling(double age) {
        return age > this.up + 0.45D * this.down;
    }

    @Override
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ReturnPath.put(tag, "Start", this.start.position());
        tag.putFloat("StartYaw", this.start.yaw());
        tag.putFloat("StartAngle", this.start.angle());
        ReturnPath.put(tag, "End", this.still.position());
        tag.putFloat("Yaw", this.still.yaw());
        tag.putFloat("Tilt", this.still.angle());
        tag.putDouble("Top", this.top);
        tag.putDouble("HurryUp", this.hurryUp);
        tag.putDouble("HurryDown", this.hurryDown);
        tag.putDouble("Lean", this.lean);
        return tag;
    }

    public static HammerBounce load(CompoundTag tag) {
        return new HammerBounce(new WeaponPose(ReturnPath.get(tag, "Start"), tag.getFloat("StartYaw"), 0.0F, tag.getFloat("StartAngle"), 0.0F),
                new WeaponPose(ReturnPath.get(tag, "End"), tag.getFloat("Yaw"), 0.0F, tag.getFloat("Tilt"), 0.0F),
                tag.getDouble("Top"), tag.getDouble("HurryUp"), tag.getDouble("HurryDown"), tag.getDouble("Lean"));
    }
}
