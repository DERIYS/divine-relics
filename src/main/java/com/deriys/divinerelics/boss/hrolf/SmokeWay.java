package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Server: the way of the smoke that King Hrolf has become, low over the ground, to where he takes shape again. That is never behind the back of his enemy, and there is ground under him, room for
 * him and nothing between them.
 */
final class SmokeWay {
    /** At this tick he is there. He takes shape right after that. */
    static final int ARRIVES = 24;
    /** So far from his enemy he takes shape: from there his falling blow reaches them. */
    private static final double[] AWAY = {7.5D, 6.0D, 9.0D};
    private static final int DIRECTIONS = 16;
    /** At most so many blocks he glides in a tick. */
    private static final double FASTEST = 1.4D;
    /** So far aside from where his enemy looks he may take shape, in degrees. */
    private static final double IN_SIGHT = 100.0D;
    private static final double CLIMBS = 3.0D;
    /** Nothing may lie between the two at this height. */
    private static final double CHEST = 1.5D;

    private final Hrolf hrolf;
    @Nullable
    private Vec3 goal;

    SmokeWay(Hrolf hrolf) {
        this.hrolf = hrolf;
    }

    /** He begins something else. */
    void forget() {
        this.goal = null;
    }

    /**
     * He is smoke now.
     *
     * @param ahead whether he waits where his enemy is running to, or else as near as possible to where he is
     */
    void begin(@Nullable LivingEntity enemy, boolean ahead) {
        this.goal = enemy == null ? null : this.choose(enemy, ahead);
    }

    /** How far he goes in this tick. */
    Vec3 step(int tick) {
        if (tick >= ARRIVES || this.goal == null) {
            return Vec3.ZERO;
        }
        Vec3 way = this.goal.subtract(this.hrolf.position());
        double part = 1.0D / (ARRIVES - tick);
        double far = way.horizontalDistance() * part;
        double shorter = far > FASTEST ? FASTEST / far : 1.0D;
        // A little downwards as well: only whoever touches the ground climbs a step.
        return new Vec3(way.x * part * shorter, way.y * part - 0.1D, way.z * part * shorter);
    }

    @Nullable
    private Vec3 choose(LivingEntity enemy, boolean ahead) {
        Vec3 looks = Vec3.directionFromRotation(0.0F, enemy.getYRot());
        Vec3 runs = this.hrolf.soonAt(enemy, 10.0D).subtract(enemy.position()).multiply(1.0D, 0.0D, 1.0D);
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (double away : AWAY) {
            for (int i = 0; i < DIRECTIONS; i++) {
                double angle = Mth.TWO_PI * i / DIRECTIONS;
                Vec3 out = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
                if (out.dot(looks) < Math.cos(IN_SIGHT * Mth.DEG_TO_RAD)) {
                    continue;
                }
                Vec3 place = enemy.position().add(out.scale(away));
                double cost = ahead && runs.lengthSqr() > 1.0D ? -out.dot(runs.normalize()) : place.subtract(this.hrolf.position()).horizontalDistance();
                Vec3 free = cost < least ? this.onFreeGround(place, enemy) : null;
                if (free != null) {
                    least = cost;
                    best = free;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** Where he would stand there, or nothing if he cannot. */
    @Nullable
    private Vec3 onFreeGround(Vec3 place, LivingEntity enemy) {
        double ground = GroundSurface.nearest(this.hrolf.level, place.x, place.z, enemy.getY(), 3, 4);
        if (Double.isInfinite(ground) || Math.abs(ground - enemy.getY()) > CLIMBS) {
            return null;
        }
        Vec3 stands = new Vec3(place.x, ground, place.z);
        AABB room = this.hrolf.getDimensions(this.hrolf.getPose()).makeBoundingBox(stands).move(0.0D, 0.01D, 0.0D);
        boolean isFree = this.hrolf.level.noCollision(this.hrolf, room) && !this.hrolf.level.containsAnyLiquid(room);
        return isFree && this.isOpen(this.hrolf.position(), stands) && this.isOpen(stands, enemy.position()) ? stands : null;
    }

    private boolean isOpen(Vec3 from, Vec3 to) {
        return this.hrolf.level.clip(new ClipContext(from.add(0.0D, CHEST, 0.0D), to.add(0.0D, CHEST, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hrolf)).getType() == HitResult.Type.MISS;
    }
}
