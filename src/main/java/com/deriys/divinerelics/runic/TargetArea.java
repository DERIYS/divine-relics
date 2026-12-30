package com.deriys.divinerelics.runic;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The area on the ground in which something will come down out of the sky. It locks on somebody in front of the player and goes with them until it has to stay where it is.
 */
public final class TargetArea {
    public static final double REACH = 12.0D;
    /** How much of the way to its enemy the area makes in a tick. */
    public static final double FOLLOWS = 0.55D;
    private static final double LEAST_FAR = 4.0D;
    private static final double IN_FRONT = 40.0D;

    private final Strike strike;
    private final RunicEvent.Kind moves;
    private final RunicEvent.Kind stays;
    private LivingEntity target;
    private Vec3 place = Vec3.ZERO;

    /**
     * @param moves what tells the clients where it is as long as it moves
     * @param stays the same when it does not move any more
     */
    public TargetArea(Strike strike, RunicEvent.Kind moves, RunicEvent.Kind stays) {
        this.strike = strike;
        this.moves = moves;
        this.stays = stays;
    }

    /** It appears below somebody in front of the player. */
    public void lock() {
        this.find();
        this.place = this.target == null ? this.lookedAt() : this.target.position();
        this.tell();
    }

    /** One tick. Whoever dies makes room for somebody else. */
    public void follow(int time) {
        if (this.target != null && !this.target.isAlive()) {
            this.find();
            this.tell();
        }
        this.place = this.place.lerp(this.target == null ? this.lookedAt() : this.target.position(), FOLLOWS);
        if (this.target == null && time % 4 == 0) {
            this.tell();
        }
    }

    /** @return where it is from now on */
    public Vec3 stay() {
        this.place = this.strike.wielder.onGround(this.place);
        this.strike.wielder.tell(this.stays, this.place, Vec3.ZERO, 0);
        return this.place;
    }

    private void find() {
        this.target = this.strike.lockOn(REACH, IN_FRONT);
    }

    private void tell() {
        this.strike.wielder.tell(new RunicEvent(this.moves, this.target == null ? RunicEvent.NOBODY : this.target.getId(), this.place, Vec3.ZERO, 0));
    }

    /** Without an enemy the area is where the player looks. */
    private Vec3 lookedAt() {
        Vec3 eye = this.strike.player.getEyePosition();
        BlockHitResult hit = this.strike.player.level.clip(new ClipContext(eye, eye.add(this.strike.player.getLookAngle().scale(REACH + 2.0D)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.strike.player));
        double far = hit.getLocation().subtract(eye).horizontalDistance();
        if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection().getAxis().isHorizontal()) {
            far -= Strike.BEFORE_WALLS; // right at the wall it would count as inside, and end up on top of a low one
        }
        if (far < LEAST_FAR) { // they look at their own feet, or at a wall
            return this.strike.groundAhead(LEAST_FAR);
        }
        return this.strike.wielder.onGround(this.strike.feet().add(Wielder.ahead(this.strike.player.getYRot()).scale(Math.min(far, REACH))));
    }
}
