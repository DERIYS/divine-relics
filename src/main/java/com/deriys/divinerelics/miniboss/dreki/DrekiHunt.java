package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where it goes between two attacks. It runs when its enemy is far away and walks when it is near, stops as soon as it can bite, and after a few attacks it
 * runs off and circles round its enemy for a while before it comes back from another side.
 */
final class DrekiHunt {
    /** Ticks between two looks for a new way. */
    private static final int LOOKS_FOR_WAY = 6;
    /** From so far on it runs, until it is so near, in blocks between the two bodies. */
    private static final double FAR = 6.0D;
    private static final double NEAR = 3.0D;
    /** From there its jaws are right in front of its enemy. */
    private static final double BITES = 1.9D;
    /** It turns on the spot when its enemy is farther aside, in degrees. */
    private static final double ASIDE = 12.0D;
    /** Between these distances it can spit at somebody it cannot reach. */
    private static final double SPITS_FROM = 5.0D;
    private static final double SPITS_UNTIL = 11.0D;
    private static final double CIRCLE = 7.0D;
    /** So far along the circle it looks for its way, in radians. */
    private static final double ARC = 0.9D;
    private static final int LONGEST_CIRCLE = 70;
    private static final int SHORTEST_CIRCLE = 45;
    /** When its enemy stays behind it for so long it does not go on turning round, but runs off and comes back. */
    private static final int PATIENCE = 30;
    private static final int MOST_ATTACKS = 5;
    private static final int FEWEST_ATTACKS = 3;

    /** How far ahead it looks whether the way is open, in steps, and so high it climbs without a jump. */
    private static final double LOOKS_AHEAD = 14.0D;
    private static final double STEP = 0.75D;
    private static final double CLIMBS = 1.05D;

    private final Dreki dreki;
    private int untilWay;
    /** Whether the way was open when it looked last. */
    private boolean straight;
    /** Ticks it still circles. */
    private int circles;
    private int side = 1;
    private int attacksUntilCircle = FEWEST_ATTACKS;
    /** For so many ticks its enemy has been behind it. */
    private int behind;

    DrekiHunt(Dreki dreki) {
        this.dreki = dreki;
    }

    /** It has begun an attack. */
    void attacks() {
        this.circles = 0;
        this.attacksUntilCircle--;
    }

    /** Whether it keeps away from its enemy right now and does not attack. */
    boolean isCircling() {
        return this.circles > 0;
    }

    /** Every tick without a move. */
    void tick(LivingEntity target) {
        this.behind = this.dreki.isBehind(target) ? this.behind + 1 : 0;
        if (this.attacksUntilCircle <= 0 || this.behind > PATIENCE) {
            this.behind = 0;
            this.attacksUntilCircle = Mth.nextInt(this.dreki.getRandom(), FEWEST_ATTACKS, MOST_ATTACKS);
            this.circles = Mth.nextInt(this.dreki.getRandom(), SHORTEST_CIRCLE, LONGEST_CIRCLE);
            this.side = this.dreki.getRandom().nextBoolean() ? 1 : -1;
            this.untilWay = 0;
        }
        if (!this.dreki.isLevelWith(target) && !this.dreki.swims()) {
            this.circles = 0;
            this.besiege(target);
        } else if (this.circles > 0) {
            this.circles--;
            this.circle(target);
        } else {
            this.approach(target);
        }
    }

    private void circle(LivingEntity target) {
        this.dreki.setRunning(true);
        double angle = Mth.atan2(this.dreki.getZ() - target.getZ(), this.dreki.getX() - target.getX()) + this.side * ARC;
        if (!this.go(target.position().add(CIRCLE * Math.cos(angle), 0.0D, CIRCLE * Math.sin(angle)))) {
            this.circles = 0; // no room for that
        }
    }

    /**
     * Straight to a place if nothing is in the way. Otherwise the game looks for a way, but that leads from block to block, and so long a body would weave along it.
     *
     * @return whether there is a way
     */
    private boolean go(Vec3 place) {
        boolean isWay = true;
        if (--this.untilWay <= 0) {
            this.untilWay = LOOKS_FOR_WAY;
            this.straight = this.isOpen(place);
            if (this.straight) {
                this.dreki.getNavigation().stop();
            } else {
                isWay = this.dreki.getNavigation().moveTo(place.x, place.y, place.z, 1.0D);
            }
        }
        if (this.straight) {
            this.dreki.getMoveControl().setWantedPosition(place.x, place.y, place.z, 1.0D);
        }
        return isWay;
    }

    /** Whether it can go there straight: no wall, no hole, no lava. */
    private boolean isOpen(Vec3 place) {
        Vec3 from = this.dreki.position();
        Vec3 way = place.subtract(from).multiply(1.0D, 0.0D, 1.0D);
        double length = Math.min(LOOKS_AHEAD, way.length());
        way = way.normalize();
        double height = from.y;
        for (double far = STEP; far < length; far += STEP) {
            Vec3 next = from.add(way.scale(far));
            if (!this.dreki.swims()) {
                height = GroundSurface.at(this.dreki.level, next.x, next.z, height, 1.0D, 1);
                if (Double.isInfinite(height) || this.dreki.level.getFluidState(new BlockPos(next.x, height - 0.1D, next.z)).is(FluidTags.LAVA)) {
                    return false;
                }
            }
            AABB body = this.dreki.getDimensions(Pose.STANDING).makeBoundingBox(next.x, height, next.z);
            if (!this.dreki.level.noCollision(this.dreki, body.setMinY(height + CLIMBS))) {
                return false;
            }
        }
        return true;
    }

    /** Its enemy stands on something it cannot climb, or in a hole: it keeps away so far that it can spit at them. */
    private void besiege(LivingEntity target) {
        double distance = this.dreki.distanceBetweenBodies(target);
        if (distance > SPITS_UNTIL || !this.dreki.hasLineOfSight(target)) {
            this.approach(target);
        } else if (distance < SPITS_FROM) {
            this.dreki.setRunning(true);
            Vec3 away = this.dreki.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D);
            Vec3 place = target.position().add((away.lengthSqr() < 0.01D ? this.dreki.forward() : away.normalize()).scale(SPITS_FROM + 4.0D));
            this.go(new Vec3(place.x, this.dreki.getY(), place.z));
        } else {
            this.watch(target);
        }
    }

    /** Stands there and turns to its enemy. */
    private void watch(LivingEntity target) {
        this.dreki.setRunning(false);
        this.dreki.getNavigation().stop();
        if (this.dreki.isAside(target) > ASIDE) {
            this.dreki.turnTowards(target.position());
        }
    }

    private void approach(LivingEntity target) {
        double distance = this.dreki.distanceBetweenBodies(target);
        this.dreki.setRunning(distance > (this.dreki.isRunning() ? NEAR : FAR));
        if (distance > BITES || !this.dreki.hasLineOfSight(target) || !this.dreki.isLevelWith(target)) {
            this.go(target.position());
            if (!this.straight && this.dreki.getNavigation().isDone() && this.dreki.isAside(target) > ASIDE) { // it does not get any nearer
                this.dreki.turnTowards(target.position());
            }
        } else {
            this.watch(target);
        }
    }

    /** It has no enemy any more. */
    void rest() {
        this.circles = 0;
        this.dreki.setRunning(false);
    }
}
