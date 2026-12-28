package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** How far its leap goes: so that its jaws come down where its enemy stood when it took off, but never through a wall. */
final class DrekiLeap {
    /** The way that belongs to the animation, in blocks. Shorter and longer leaps are the same one, stretched. */
    static final double USUAL = 4.75D;
    /** Between these it still looks like a leap. */
    private static final double SHORTEST = 1.5D;
    private static final double LONGEST = 7.0D;
    /** From then on nothing changes any more. */
    private static final int TAKES_OFF = BossMove.ticks(0.70D);
    /** So high it flies over whatever lies on the ground. */
    private static final double CLEARS = 0.9D;
    private static final double STEP = 0.5D;
    /** It does not leap at somebody who stands higher or lower than that. */
    private static final double CLIMBS = 1.3D;

    private final Dreki dreki;
    private double blocks = USUAL;

    DrekiLeap(Dreki dreki) {
        this.dreki = dreki;
    }

    /** Which part of the usual leap it covers. As long as it has not taken off it still takes aim. */
    double stride(int tick, LivingEntity target) {
        if (tick <= TAKES_OFF) {
            this.blocks = target == null ? USUAL : this.towards(target);
        }
        return this.blocks / USUAL;
    }

    private double towards(LivingEntity target) {
        return Math.min(Math.max(SHORTEST, Math.min(LONGEST, wanted(target))), this.free(this.dreki.forward(), LONGEST));
    }

    private double wanted(LivingEntity target) {
        double jaws = DrekiBody.at(DrekiBody.Place.MOUTH, DrekiMoves.GRAB.getName(), DrekiMoves.GRAB.getHit(0)).z;
        return target.position().subtract(this.dreki.position()).horizontalDistance() - jaws;
    }

    /** Whether it would get to them, without a wall in the way. */
    boolean reaches(LivingEntity target) {
        double wanted = wanted(target);
        Vec3 way = target.position().subtract(this.dreki.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        return Math.abs(target.getY() - this.dreki.getY()) <= CLIMBS && wanted >= SHORTEST && wanted <= LONGEST && this.free(way, wanted) >= wanted;
    }

    /** How many blocks its body can fly this way. */
    private double free(Vec3 way, double most) {
        AABB body = this.dreki.getBoundingBox().deflate(0.1D, 0.0D, 0.1D).move(0.0D, CLEARS, 0.0D);
        for (double far = STEP; far <= most; far += STEP) {
            if (!this.dreki.level.noCollision(this.dreki, body.move(way.scale(far)))) {
                return far - STEP;
            }
        }
        return most;
    }
}
