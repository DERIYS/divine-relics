package com.deriys.divinerelics.leviathan;

import com.deriys.divinerelics.recall.ReturnPath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * What the thrown Leviathan Axe does after it has hit somebody: it follows a {@link BouncePath} into the ground. The server rolls the dice,
 * looks for a way without walls and tells the clients. Each client then moves the axe by itself, from where it is on that screen, as on
 * the way back (see {@link ReturnFlight}). It has no physics then, so it hits nobody else.
 */
public final class BounceFlight {
    /** How many different bounces the server tries out in a narrow place. The later ones are shorter and lower. */
    private static final int TRIES = 16;
    /** How far below the hit the ground may be. Below that the axe simply falls. */
    private static final double DEEPEST = 48.0D;
    /** How much room the heavy point keeps to the ceiling. */
    private static final double HEADROOM = 0.45D;
    /** It does not come closer to its owner than this. */
    private static final double KEEP_AWAY = 1.2D;
    /** The end of the handle, seen from the point that the entity stands for. */
    private static final double HANDLE_ALONG = 0.356D;
    private static final double HANDLE_UP = 1.75D;
    /** If the axe is farther than this from the place of the hit on a screen, it begins where the server says. */
    private static final double SAME_PLACE = 1.0D;
    /** Clients that see the axe for the first time and hear of a bounce that began longer ago than this (in ticks) join in the middle of it. */
    private static final int LATE = 5;

    private final ThrownLeviathanAxe weapon;
    private final EntityDataAccessor<CompoundTag> syncedPath;
    @Nullable
    private BouncePath path;
    private int age;
    /** This bounce is over: called back, or the ground is gone. */
    private boolean over;

    BounceFlight(ThrownLeviathanAxe weapon, EntityDataAccessor<CompoundTag> syncedPath) {
        this.weapon = weapon;
        this.syncedPath = syncedPath;
    }

    /** The server's part, when the axe has hit somebody. Without any way into the ground (over the void) it just falls. */
    void begin() {
        this.path = choose(this.weapon);
        this.over = this.path == null;
        this.age = -BouncePath.HOLD;
        if (this.path != null) {
            CompoundTag tag = this.path.save();
            tag.putLong("Since", this.weapon.level.getGameTime());
            this.weapon.getEntityData().set(this.syncedPath, tag);
        }
    }

    @Nullable
    private static BouncePath choose(ThrownLeviathanAxe weapon) {
        AxePose start = new AxePose(weapon.position(), weapon.getYRot(), 0.0F, BouncePath.EDGE_FIRST, 0.0F);
        double farthest = weapon.getOwner() == null ? Double.MAX_VALUE
                : Math.max(0.3D, weapon.getOwner().position().subtract(weapon.position()).horizontalDistance() - KEEP_AWAY);
        for (int i = 0; i < TRIES; i++) {
            double part = i < TRIES / 2 ? 1.0D : 2.0D * (TRIES - i) / (TRIES + 2.0D);
            BouncePath.Dice dice = BouncePath.Dice.roll(weapon.random(), start.yaw()).smaller(farthest, part);
            BouncePath path = find(weapon, start, dice);
            // In the first half of the tries there also has to be room for the handle.
            if (path != null && isFree(weapon, path, i < TRIES / 2)) {
                return path;
            }
        }
        return null;
    }

    /** The bounce with these dice under the ceiling and onto the ground that are there, or {@code null} without any ground. */
    @Nullable
    private static BouncePath find(ThrownLeviathanAxe weapon, AxePose start, BouncePath.Dice dice) {
        Vec3 heavy = BouncePath.heavy(start);
        double room = clip(weapon, heavy, heavy.add(0.0D, dice.rise() + HEADROOM, 0.0D)).getLocation().y - heavy.y;
        double top = heavy.y + Math.max(room - HEADROOM, Math.min(0.1D, 0.5D * room));
        double direction = dice.yaw() * Mth.DEG_TO_RAD;
        Vec3 above = new Vec3(heavy.x - Math.sin(direction) * dice.back(), top, heavy.z - Math.cos(direction) * dice.back());
        BlockHitResult ground = clip(weapon, above, above.subtract(0.0D, DEEPEST, 0.0D));
        if (ground.getType() == HitResult.Type.MISS || ground.isInside() || ground.getDirection() != Direction.UP) {
            return null;
        }
        return new BouncePath(start, ground.getLocation().add(0.0D, BouncePath.sticking(dice.tilt()), 0.0D), top, dice);
    }

    private static boolean isFree(ThrownLeviathanAxe weapon, BouncePath path, boolean withHandle) {
        Vec3 from = path.heavy(0.0D);
        for (double age = 1.0D; age < path.duration() + 1.0D; age++) {
            Vec3 to = path.heavy(age);
            if (clip(weapon, from, to).getType() != HitResult.Type.MISS) {
                return false;
            }
            from = to;
        }
        return !withHandle || clip(weapon, from, path.still().point(HANDLE_ALONG, HANDLE_UP)).getType() == HitResult.Type.MISS;
    }

    private static BlockHitResult clip(ThrownLeviathanAxe weapon, Vec3 from, Vec3 to) {
        return weapon.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, weapon));
    }

    /** Whether the axe is on its way into the ground. A client has to hear of it first. */
    boolean isFlying() {
        return (this.path != null || this.joinIn()) && this.age < this.path.duration();
    }

    /** Whether it has just landed and its handle still quivers. */
    private boolean isQuivering() {
        return this.path != null && this.age < this.path.duration() + BouncePath.QUIVER;
    }

    /** The client's part: takes over the bounce from the server. */
    private boolean joinIn() {
        if (this.over || !this.weapon.level.isClientSide) {
            return false;
        }
        CompoundTag tag = this.weapon.getEntityData().get(this.syncedPath);
        if (!tag.contains("Top")) {
            return false;
        }
        int elapsed = (int) (this.weapon.level.getGameTime() - tag.getLong("Since"));
        // Whoever has seen it fly also sees the whole bounce, even if the message was slow or the clocks do not agree.
        boolean late = elapsed > LATE && this.weapon.tickCount <= 1;
        AxePose start = null;
        if (!late) {
            // Usually the news is faster than the axe on this screen. Then it first flies the rest of the way, during the tick in which it is held.
            Vec3 hit = ReturnPath.get(tag, "Start");
            boolean isThere = this.weapon.position().distanceToSqr(hit) < SAME_PLACE * SAME_PLACE;
            start = new AxePose(isThere ? this.weapon.position() : hit, this.weapon.getYRot(), 0.0F, this.weapon.angleAtTheHit(), 0.0F);
        }
        this.path = BouncePath.load(tag, start);
        this.age = late ? elapsed - 1 - BouncePath.HOLD : -BouncePath.HOLD;
        return true;
    }

    /** The movement of the axe in this tick. Only while it {@link #isFlying}. */
    Vec3 step() {
        this.age++;
        return this.path.pose(this.age).position().subtract(this.weapon.position());
    }

    /** The time goes on for the quivering handle as well. */
    void quiver() {
        if (this.isQuivering()) {
            this.age++;
        }
    }

    boolean hasLanded() {
        return this.path != null && this.age >= this.path.duration();
    }

    /** The surface it sticks in, or {@code null} if somebody has taken it away in the meantime. */
    @Nullable
    BlockHitResult ground() {
        Vec3 end = this.path.end();
        BlockPos pos = new BlockPos(end);
        double surface = end.y - BouncePath.sticking(this.path.dice().tilt());
        return this.weapon.level.getBlockState(pos).getCollisionShape(this.weapon.level, pos).isEmpty() ? null
                : new BlockHitResult(new Vec3(end.x, surface, end.z), Direction.UP, pos, false);
    }

    /** It is called back. The clients find that out by themselves. */
    void stop() {
        this.path = null;
        this.over = true;
    }

    /** It falls down where it is now. */
    void cancel() {
        this.stop();
        if (!this.weapon.level.isClientSide) {
            this.weapon.getEntityData().set(this.syncedPath, new CompoundTag());
        }
    }

    /** The server has chosen another bounce, or none. */
    void onSyncedPathChanged() {
        if (this.weapon.level.isClientSide) {
            this.path = null;
            this.over = false;
        }
    }

    /** Whether the axe has to be drawn after {@link #pose}. Not yet while it is held where it hit, or flies there. */
    public boolean isShown() {
        return this.path != null && this.age > 0 && this.age <= this.path.duration() + BouncePath.QUIVER;
    }

    /** How the axe is turned {@code partialTick} after the last tick. */
    public AxePose pose(float partialTick) {
        return this.path.pose(this.time(partialTick));
    }

    /** How it was turned before that, for the streaks behind it. */
    public AxePose earlier(double time) {
        return this.path.pose(time);
    }

    /** Ticks since it came off; between two ticks it is on its way from the last one to this one. */
    public double time(float partialTick) {
        return this.age - 1 + partialTick;
    }

    /** Ticks since it landed, negative before that. */
    public double sinceLanding(float partialTick) {
        return this.time(partialTick) - this.path.duration();
    }

    /** How the axe is turned after this tick. */
    AxePose current() {
        return this.hasLanded() ? this.path.still() : this.path.pose(this.age);
    }
}
