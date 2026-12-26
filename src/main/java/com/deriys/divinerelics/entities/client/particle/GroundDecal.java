package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.entities.entity.GroundSurface;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Draws plain colours, among them things that lie on the ground and follow it over steps. */
@OnlyIn(Dist.CLIENT)
final class GroundDecal {
    private GroundDecal() {
    }

    /** The same place, but exactly on the ground: the slightest bit lower, and the ground would hide what lies on it. */
    static Vec3 onGround(Level level, Vec3 place) {
        return place.add(0.0D, height(level, place, place.x, place.z), 0.0D);
    }

    /** How high the ground is around a place, compared with the place itself: at {@code corners} points on a circle. */
    static float[] heights(Level level, Vec3 place, double radius, int corners) {
        float[] heights = new float[corners];
        for (int i = 0; i < corners; i++) {
            double angle = Mth.TWO_PI * i / corners;
            heights[i] = height(level, place, place.x + Math.cos(angle) * radius, place.z + Math.sin(angle) * radius);
        }
        return heights;
    }

    /** 0 over holes and inside of walls, where there is nothing to lie on. */
    static float height(Level level, Vec3 place, double x, double z) {
        double ground = GroundSurface.nearest(level, x, z, place.y, 1, 2);
        return Double.isInfinite(ground) ? 0.0F : (float) (ground - place.y);
    }

    /**
     * A disc on the ground, fading from the middle to its rim.
     *
     * @param middle   seen from the camera
     * @param heights  see {@link #heights}, measured at the distance {@code measured} from the middle
     */
    static void disc(VertexConsumer buffer, Vec3 middle, float[] heights, double radius, double measured, double lift, int color, float alpha, int rimColor, float rimAlpha) {
        double part = Math.min(1.0D, radius / measured);
        for (int i = 0; i < heights.length; i++) {
            int next = (i + 1) % heights.length;
            Vec3 centre = middle.add(0.0D, lift, 0.0D);
            quad(buffer, centre, centre, rim(middle, heights, next, radius, part, lift), rim(middle, heights, i, radius, part, lift), color, alpha, rimColor, rimAlpha);
        }
    }

    private static Vec3 rim(Vec3 middle, float[] heights, int corner, double radius, double part, double lift) {
        double angle = Mth.TWO_PI * corner / heights.length;
        return middle.add(Math.cos(angle) * radius, heights[corner] * part + lift, Math.sin(angle) * radius);
    }

    /** The first two corners have the first colour, the last two the second one. */
    static void quad(VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, float alpha, int otherColor, float otherAlpha) {
        vertex(buffer, a, color, alpha);
        vertex(buffer, b, color, alpha);
        vertex(buffer, c, otherColor, otherAlpha);
        vertex(buffer, d, otherColor, otherAlpha);
    }

    private static void vertex(VertexConsumer buffer, Vec3 place, int color, float alpha) {
        buffer.vertex(place.x, place.y, place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F))).endVertex();
    }
}
