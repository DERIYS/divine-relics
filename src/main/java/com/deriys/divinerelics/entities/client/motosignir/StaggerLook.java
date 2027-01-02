package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.motosignir.Stagger;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** How the world sways before the eyes of a staggering player, at which moment. Everything here is for full strength. Times are in ticks. */
@OnlyIn(Dist.CLIENT)
final class StaggerLook {
    /** It comes over them within so many ticks, and not with a jerk. */
    private static final double COMES = 3.0D;
    /** The largest turns of the view, in degrees. */
    static final double ROLL = 5.0D;
    static final double PITCH = 1.6D;
    static final double YAW = 2.2D;
    /** How far each of the two copies of the picture gets away from its place, as a share of the picture's height, and how far it turns, in degrees. */
    static final double APART = 0.030D;
    static final double TURNED = 1.3D;
    /** The fork beats once in so many ticks, and a ring needs so many for its way inwards. */
    private static final double BEAT = 12.0D;
    private static final double INWARDS = 20.0D;
    /** So many rings can be on their way at once. */
    static final int RINGS = 2;
    /** Where a ring begins and ends: 1 touches the edges of the picture, about 1.4 its corners. */
    private static final double OUTSIDE = 1.5D;
    private static final double INSIDE = 0.8D;

    private StaggerLook() {
    }

    /** @param before how much of an earlier one was left when this one began */
    static double strength(double age, double lasts, double before) {
        return Mth.lerp(Curves.smooth(age / COMES), before, 1.0D) * Stagger.left(age, lasts);
    }

    /** How many times as wide the game would show the picture if they did not stagger. It goes by how fast somebody is, compared with somebody who walks. @param share see {@link Stagger#share} */
    static double wider(double speed, double walks, double share) {
        return walks <= 0.0D ? 1.0D : (speed / share + walks) / (speed + walks);
    }

    static double roll(double time) {
        return ROLL * (0.75D * Math.sin(time * 0.115D) + 0.25D * Math.sin(time * 0.271D));
    }

    static double pitch(double time) {
        return PITCH * Math.sin(time * 0.163D);
    }

    static double yaw(double time) {
        return YAW * Math.sin(time * 0.094D);
    }

    /** The two copies drift apart and together, but are never in the same place. */
    static double apart(double time) {
        return APART * (0.65D + 0.35D * Math.sin(time * 0.21D));
    }

    /** To which side they drift apart, in radians: mostly to the left and right, like two eyes that do not work together. */
    static double aside(double time) {
        return 0.45D * Math.sin(time * 0.087D);
    }

    static double turned(double time) {
        return TURNED * Math.sin(time * 0.137D);
    }

    /** How far this ring is on its way, from 0 to 1, or -1 if it is not there. */
    static double way(double time, int ring) {
        double age = time - Math.floor(time / BEAT) * BEAT + ring * BEAT;
        return time < ring * BEAT || age >= INWARDS ? -1.0D : age / INWARDS;
    }

    /** Where it is then, see {@link #OUTSIDE}. */
    static double radius(double way) {
        return Mth.lerp(way * (2.0D - way), OUTSIDE, INSIDE);
    }

    /** It comes out of nothing and fades away. */
    static double bright(double way) {
        return Math.sin(Math.PI * way);
    }
}
