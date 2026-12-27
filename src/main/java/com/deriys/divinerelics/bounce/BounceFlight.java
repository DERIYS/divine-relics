package com.deriys.divinerelics.bounce;

import com.deriys.divinerelics.recall.ReturnPath;
import com.deriys.divinerelics.recall.ReturningWeapon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * What a thrown weapon does when it bounces off: it follows a {@link Bounce} into the ground. The server chooses the way and tells the
 * clients. Each client then moves the weapon by itself, from where it is on that screen, as on the way back (see
 * {@link com.deriys.divinerelics.recall.ReturnFlight}). It has no physics then, so it hits nobody else.
 */
public final class BounceFlight {
    /** How far below the hit the ground may be. Below that the weapon simply falls. */
    static final double DEEPEST = 48.0D;
    /** It does not come closer to its owner than this. */
    private static final double KEEP_AWAY = 1.2D;
    /** If the weapon is farther than this from the place of the hit on a screen, it begins where the server says. */
    private static final double SAME_PLACE = 1.0D;
    /** Clients that see the weapon for the first time and hear of a bounce that began longer ago than this (in ticks) join in the middle of it. */
    private static final int LATE = 5;

    private final ReturningWeapon weapon;
    private final EntityDataAccessor<CompoundTag> syncedPath;
    @Nullable
    private Bounce path;
    private int age;
    /** This bounce is over: called back, or the ground is gone. */
    private boolean over;
    /** How it leaned and twisted when it was called back in the middle of a bounce. The way back begins like that. */
    private float restLean;
    private float restTwist;

    public BounceFlight(ReturningWeapon weapon, EntityDataAccessor<CompoundTag> syncedPath) {
        this.weapon = weapon;
        this.syncedPath = syncedPath;
    }

    /** The server's part, when the weapon has hit something. @param bounce the way it takes, or {@code null}: then it just falls */
    public void begin(@Nullable Bounce bounce) {
        this.path = bounce;
        this.over = bounce == null;
        if (bounce != null) {
            this.age = -bounce.hold();
            CompoundTag tag = bounce.save();
            tag.putLong("Since", this.weapon.level.getGameTime());
            this.weapon.getEntityData().set(this.syncedPath, tag);
        }
    }

    /** How far it may bounce towards its owner. */
    static double upToTheOwner(Projectile weapon) {
        Entity owner = weapon.getOwner();
        return owner == null ? Double.MAX_VALUE : Math.max(0.3D, owner.position().subtract(weapon.position()).horizontalDistance() - KEEP_AWAY);
    }

    static BlockHitResult clip(Entity weapon, Vec3 from, Vec3 to) {
        return weapon.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, weapon));
    }

    /** Whether the weapon is on its way into the ground. A client has to hear of it first. */
    public boolean isFlying() {
        return (this.path != null || this.joinIn()) && this.age < this.path.duration();
    }

    /** Whether it has just landed and still quivers. */
    private boolean isQuivering() {
        return this.path != null && this.age < this.path.duration() + this.path.quiver();
    }

    /** The client's part: takes over the bounce from the server. */
    private boolean joinIn() {
        if (this.over || !this.weapon.level.isClientSide) {
            return false;
        }
        CompoundTag tag = this.weapon.getEntityData().get(this.syncedPath);
        if (!tag.contains("Since")) {
            return false;
        }
        int elapsed = (int) (this.weapon.level.getGameTime() - tag.getLong("Since"));
        // Whoever has seen it fly also sees the whole bounce, even if the message was slow or the clocks do not agree.
        boolean late = elapsed > LATE && this.weapon.tickCount <= 1;
        WeaponPose start = null;
        if (!late) {
            // Usually the news is faster than the weapon on this screen. Then it first flies the rest of the way, during the tick in which it is held.
            Vec3 hit = ReturnPath.get(tag, "Start");
            boolean isThere = this.weapon.position().distanceToSqr(hit) < SAME_PLACE * SAME_PLACE;
            start = new WeaponPose(isThere ? this.weapon.position() : hit, this.weapon.getYRot(), 0.0F, this.weapon.angleAtTheHit(), 0.0F);
        }
        this.path = this.weapon.loadBounce(tag, start);
        this.age = (late ? elapsed - 1 : 0) - this.path.hold();
        return true;
    }

    /** The movement of the weapon in this tick. Only while it {@link #isFlying}. */
    public Vec3 step() {
        this.age++;
        return this.path.pose(this.age).position().subtract(this.weapon.position());
    }

    /** The time goes on for a weapon that still quivers as well. */
    public void quiver() {
        if (this.isQuivering()) {
            this.age++;
        }
    }

    public boolean hasLanded() {
        return this.path != null && this.age >= this.path.duration();
    }

    /** The surface it stands on, or {@code null} if somebody has taken it away in the meantime. */
    @Nullable
    public BlockHitResult ground() {
        BlockPos pos = new BlockPos(this.path.inTheGround());
        return this.weapon.level.getBlockState(pos).getCollisionShape(this.weapon.level, pos).isEmpty() ? null
                : new BlockHitResult(this.path.surface(), Direction.UP, pos, false);
    }

    /** It is called back. The clients find that out by themselves. */
    public void stop() {
        this.path = null;
        this.over = true;
    }

    /** It falls down where it is now. */
    public void cancel() {
        this.stop();
        if (!this.weapon.level.isClientSide) {
            this.weapon.getEntityData().set(this.syncedPath, new CompoundTag());
        }
    }

    /** The server has chosen another bounce, or none. */
    public void onSyncedPathChanged() {
        if (this.weapon.level.isClientSide) {
            this.path = null;
            this.over = false;
        }
    }

    /** Whether the weapon has to be drawn after {@link #pose}. Not yet while it is held where it hit, or flies there. */
    public boolean isShown() {
        return this.path != null && this.age > 0 && this.age <= this.path.duration() + this.path.quiver();
    }

    /** How the weapon is turned {@code partialTick} after the last tick. */
    public WeaponPose pose(float partialTick) {
        return this.path.pose(this.time(partialTick));
    }

    /** How it was turned before that, for the streaks behind it. */
    public WeaponPose earlier(double time) {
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

    /** How the weapon is turned after this tick. */
    public WeaponPose current() {
        return this.hasLanded() ? this.path.still() : this.path.pose(this.age);
    }

    /** How it leans and twists in case it is called back now. */
    public void rest(float lean, float twist) {
        this.restLean = lean;
        this.restTwist = twist;
    }

    public float restLean() {
        return this.restLean;
    }

    public float restTwist() {
        return this.restTwist;
    }
}
