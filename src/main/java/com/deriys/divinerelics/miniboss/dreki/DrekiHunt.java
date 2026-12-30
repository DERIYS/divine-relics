package com.deriys.divinerelics.miniboss.dreki;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where it goes between two attacks. It runs after its enemy and walks only the last blocks, stops as soon as it can bite, and now and then it runs off
 * and circles round its enemy for a moment before it comes back from another side.
 */
final class DrekiHunt {
    /** From so far on it runs, until it is so near, in blocks between the two bodies. Walking it is much slower than a player who walks, so it would never catch up with them. */
    private static final double FAR = 3.0D;
    private static final double NEAR = 2.0D;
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
    private static final int LONGEST_CIRCLE = 40;
    private static final int SHORTEST_CIRCLE = 25;
    /** When its enemy stays behind it for so long it does not go on turning round, but runs off and comes back. */
    private static final int PATIENCE = 22;
    private static final int MOST_ATTACKS = 10;
    private static final int FEWEST_ATTACKS = 7;

    /** What is so near around its enemy is not in its way, because it stops before. */
    private static final double LAST_STEPS = 1.8D;
    /** It looks in so many directions on either side for a place farther away, an eighth of a turn apart, and goes there if it gets so much farther. */
    private static final int RETREATS = 3;
    private static final double WORTH_IT = 0.5D;
    private static final double ARRIVED = 0.5D;
    /** Ticks until it looks again whether a way leads to somebody who is too high or too low, or away from them. */
    private static final int LOOKS_AGAIN = 20;

    private final Dreki dreki;
    private final DrekiWay way;
    private int untilWayThere;
    private boolean outOfReach;
    /** Where it can spit from. */
    @Nullable
    private Vec3 retreat;
    private int untilRetreat;
    /** Ticks it still circles. */
    private int circles;
    private int side = 1;
    private int attacksUntilCircle = FEWEST_ATTACKS;
    /** For so many ticks its enemy has been behind it. */
    private int behind;

    DrekiHunt(Dreki dreki) {
        this.dreki = dreki;
        this.way = new DrekiWay(dreki);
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
        if (this.attacksUntilCircle <= 0 && this.dreki.getStreak().next() == null || this.behind > PATIENCE) {
            this.behind = 0;
            this.attacksUntilCircle = Mth.nextInt(this.dreki.getRandom(), FEWEST_ATTACKS, MOST_ATTACKS);
            this.circles = Mth.nextInt(this.dreki.getRandom(), SHORTEST_CIRCLE, LONGEST_CIRCLE);
            this.side = this.dreki.getRandom().nextBoolean() ? 1 : -1;
            this.way.forget();
        }
        if (this.isOutOfReach(target)) {
            this.circles = 0;
            this.besiege(target);
        } else if (this.circles > 0) {
            this.circles--;
            this.circle(target);
        } else {
            this.approach(target);
        }
    }

    /** Whether somebody is too high or too low for it and no way leads there. Whoever is in the water it follows. */
    private boolean isOutOfReach(LivingEntity target) {
        if (this.dreki.isLevelWith(target) || target.isInWater()) {
            this.untilWayThere = 0;
            return false;
        }
        if (--this.untilWayThere <= 0) {
            this.untilWayThere = LOOKS_AGAIN;
            Path way = this.dreki.getNavigation().createPath(target, 1);
            this.outOfReach = way == null || !way.canReach();
        }
        return this.outOfReach;
    }

    private void circle(LivingEntity target) {
        this.dreki.setRunning(true);
        double angle = Mth.atan2(this.dreki.getZ() - target.getZ(), this.dreki.getX() - target.getX()) + this.side * ARC;
        if (!this.way.go(target.position().add(CIRCLE * Math.cos(angle), 0.0D, CIRCLE * Math.sin(angle)), 0.0D)) {
            this.circles = 0; // no room for that
        }
    }

    /** Its enemy stands on something it cannot climb, or in a hole: it keeps away so far that it can spit at them. */
    private void besiege(LivingEntity target) {
        double distance = this.dreki.distanceBetweenBodies(target);
        if (distance > SPITS_UNTIL || !this.dreki.hasLineOfSight(target)) {
            this.approach(target);
        } else if (distance < SPITS_FROM && this.retreats(target)) {
            this.dreki.setRunning(true);
            this.way.go(this.retreat, 0.0D);
        } else {
            this.watch(target);
        }
    }

    /** Whether there is a place where it gets farther away from its enemy, straight ahead in one of some directions. */
    private boolean retreats(LivingEntity target) {
        if (--this.untilRetreat <= 0 || this.retreat != null && this.retreat.subtract(this.dreki.position()).horizontalDistance() < ARRIVED) {
            this.untilRetreat = LOOKS_AGAIN;
            this.retreat = null;
            Vec3 from = this.dreki.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D);
            Vec3 away = from.lengthSqr() < 0.01D ? this.dreki.forward().reverse() : from.normalize();
            double farthest = from.length() + WORTH_IT;
            for (int i = -RETREATS; i <= RETREATS; i++) {
                Vec3 direction = away.yRot(i * Mth.HALF_PI / 2.0F);
                Vec3 there = from.add(direction.scale(this.way.open(direction, SPITS_UNTIL)));
                if (there.length() > farthest) {
                    farthest = there.length();
                    this.retreat = new Vec3(target.getX() + there.x, this.dreki.getY(), target.getZ() + there.z);
                }
            }
        }
        return this.retreat != null;
    }

    /** Stands there and turns to its enemy. */
    private void watch(LivingEntity target) {
        this.dreki.setRunning(false);
        this.dreki.getNavigation().stop();
        if (this.dreki.degreesAside(target) > ASIDE) {
            this.dreki.turnTowards(target.position());
        }
    }

    private void approach(LivingEntity target) {
        double distance = this.dreki.distanceBetweenBodies(target);
        this.dreki.setRunning(distance > (this.dreki.isRunning() ? NEAR : FAR));
        if (distance > BITES || !this.dreki.hasLineOfSight(target) || !this.dreki.isLevelWith(target)) {
            this.way.go(target.position(), LAST_STEPS);
            if (this.way.isDone() && this.dreki.degreesAside(target) > ASIDE) { // it does not get any nearer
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
