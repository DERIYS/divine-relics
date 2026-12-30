package com.deriys.divinerelics.leviathan;

import com.deriys.divinerelics.blades.Turn;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How somebody in the ice stands: the blow has caught them in the middle of staggering, so the whole figure leans away from it, ice and axe included.
 *
 * @param feet  where they stand
 * @param lean  how far they lean, in degrees
 * @param turn  the same as a turn
 * @param pivot around which point, seen from between their feet
 */
public record Stance(Vec3 feet, double lean, Turn turn, Vec3 pivot) {
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    /**
     * @param yaw     where the blow goes, in degrees
     * @param degrees how far they lean
     * @param foot    how far behind the middle they stand on the ground then
     */
    public static Stance leaning(Vec3 feet, float yaw, double degrees, double foot) {
        Vec3 away = ahead(yaw);
        double lean = degrees * Mth.DEG_TO_RAD;
        return new Stance(feet, degrees, Math.abs(degrees) < 0.01D ? Turn.NONE : Turn.between(UP, away.scale(Math.sin(lean)).add(0.0D, Math.cos(lean), 0.0D)), away.scale(foot));
    }

    /** One block ahead in a direction in which weapons fly. */
    static Vec3 ahead(float yaw) {
        return new Vec3(Math.sin(yaw * Mth.DEG_TO_RAD), 0.0D, Math.cos(yaw * Mth.DEG_TO_RAD));
    }

    /** Where a point of the upright figure is in the world. @param place seen from between its feet */
    public Vec3 at(Vec3 place) {
        return this.feet.add(this.pivot).add(this.turn.apply(place.subtract(this.pivot)));
    }

    public Vec3 way(Vec3 direction) {
        return this.turn.apply(direction);
    }

    /** The other way around: which point of the upright figure is there. */
    public Vec3 inside(Vec3 place) {
        return this.turn.reversed().apply(place.subtract(this.feet).subtract(this.pivot)).add(this.pivot);
    }
}
