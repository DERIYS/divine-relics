package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How its long body lies on uneven ground, on the players' side: on a step or a slope it leans, so that neither the forefeet nor the hind feet hang in the air.
 */
public final class DrekiFooting {
    /** Its feet are so far ahead of its middle and behind it. */
    private static final double FEET = 1.1D;
    private static final float STEEPEST = 20.0F;
    private static final double LOWEST = -0.7D;
    private static final double HIGHEST = 0.3D;
    /** How fast it leans, in degrees and in blocks a tick. */
    private static final float LEANS = 1.8F;
    private static final double SINKS = 0.06D;

    private final Dreki dreki;
    private float pitch;
    private float oldPitch;
    private double height;
    private double oldHeight;

    DrekiFooting(Dreki dreki) {
        this.dreki = dreki;
    }

    void tick(boolean leans) {
        this.oldPitch = this.pitch;
        this.oldHeight = this.height;
        float pitch = 0.0F;
        double height = 0.0D;
        if (leans && this.dreki.isOnGround()) {
            double ahead = this.ground(FEET);
            double behind = this.ground(-FEET);
            pitch = Mth.clamp((float) (Mth.atan2(ahead - behind, 2.0D * FEET) * Mth.RAD_TO_DEG), -STEEPEST, STEEPEST);
            height = Mth.clamp((ahead + behind) / 2.0D, LOWEST, HIGHEST);
        }
        this.pitch = Mth.approach(this.pitch, pitch, LEANS);
        this.height += Mth.clamp(height - this.height, -SINKS, SINKS);
    }

    /** How much higher the ground is there than where it stands. */
    private double ground(double ahead) {
        Vec3 place = this.dreki.place(ahead, 0.0D, 0.0D);
        double ground = GroundSurface.nearest(this.dreki.level, place.x, place.z, this.dreki.getY(), 1, 2);
        return Double.isInfinite(ground) ? 0.0D : ground - this.dreki.getY();
    }

    /** In degrees, more than 0 lifts its head. */
    public float pitch(float partialTick) {
        return Mth.lerp(partialTick, this.oldPitch, this.pitch);
    }

    /** By how many blocks its whole body is higher or lower. */
    public double height(float partialTick) {
        return Mth.lerp(partialTick, this.oldHeight, this.height);
    }

    /** Where a place of its body gets to when it leans. */
    Vec3 lean(Vec3 place, float partialTick) {
        float angle = this.pitch(partialTick) * Mth.DEG_TO_RAD;
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        return new Vec3(place.x, place.y * cos + place.z * sin + this.height(partialTick), place.z * cos - place.y * sin);
    }
}
