package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes the Dreki to a place: straight if nothing is in the way. Otherwise the game looks for a way, but that leads from block to block, and so long a body would
 * weave along it with sliding feet.
 */
final class DrekiWay {
    /** Ticks between two looks for a new way. */
    private static final int LOOKS_AGAIN = 6;
    /** How far ahead it looks whether the way is open, in steps. */
    private static final double LOOKS_AHEAD = 14.0D;
    private static final double STEP = 0.75D;
    /** So high it climbs without a jump, and so much of the bottom does not matter when it swims. */
    private static final double CLIMBS = 1.05D;
    private static final double SWIMS_OVER = 0.2D;

    private final Dreki dreki;
    private int untilLook;
    /** Whether the way was open when it looked last. */
    private boolean straight;

    DrekiWay(Dreki dreki) {
        this.dreki = dreki;
    }

    /**
     * Every tick on its way.
     *
     * @param spare how many blocks before the place it stops anyway, so that nothing there matters
     * @return whether there is a way
     */
    boolean go(Vec3 place, double spare) {
        boolean isWay = true;
        if (--this.untilLook <= 0) {
            this.untilLook = LOOKS_AGAIN;
            Vec3 way = place.subtract(this.dreki.position()).multiply(1.0D, 0.0D, 1.0D);
            double length = Math.min(LOOKS_AHEAD, way.length() - spare);
            this.straight = this.open(way.normalize(), length) >= length;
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

    /** Whether it does not get any nearer. */
    boolean isDone() {
        return !this.straight && this.dreki.getNavigation().isDone();
    }

    /** Looks for a new way at once. */
    void forget() {
        this.untilLook = 0;
    }

    /** How many blocks it can go in this direction, up to so many: no wall, no hole, no lava. */
    double open(Vec3 way, double most) {
        Vec3 from = this.dreki.position();
        boolean swims = this.dreki.swims();
        double height = from.y;
        double far = 0.0D;
        while (far < most) {
            double next = Math.min(most, far + STEP);
            Vec3 place = from.add(way.scale(next));
            if (!swims) {
                height = GroundSurface.at(this.dreki.level, place.x, place.z, height, 1.0D, 1);
                if (Double.isInfinite(height) || this.dreki.level.getFluidState(new BlockPos(place.x, height - 0.1D, place.z)).is(FluidTags.LAVA)) {
                    return far;
                }
            }
            AABB body = this.dreki.getDimensions(Pose.STANDING).makeBoundingBox(place.x, height, place.z);
            if (!this.dreki.level.noCollision(this.dreki, body.setMinY(height + (swims ? SWIMS_OVER : CLIMBS)))) {
                return far;
            }
            far = next;
        }
        return far;
    }
}
