package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Soft light, in the blues of Mjölnir or any other colour, drawn with {@link UnshadedRenderType#LIGHTNING}: bands behind something fast, and round glows. */
public final class LightBand {
    static final int GLOW = 0x2B8FE0;
    static final int LIGHT = 0xBFE9FF;
    private static final int CORNERS = 20;

    private LightBand() {
    }

    /**
     * One place of a band.
     *
     * @param along the direction of the band there
     * @param width half its width there
     * @param alpha how bright its middle is there, 0 to 1
     */
    public record Point(Vec3 place, Vec3 along, double width, float alpha) {
    }

    /** A band that always turns to the eye, bright in its middle and soft at its edges. */
    public static void draw(VertexConsumer buffer, Matrix4f matrix, Vec3 eye, List<Point> points, int color) {
        Point last = null;
        Vec3 lastSide = null;
        for (Point now : points) {
            Vec3 across = now.along.cross(eye.subtract(now.place));
            Vec3 side = across.lengthSqr() < 1.0E-8D ? Vec3.ZERO : across.normalize().scale(now.width);
            if (last != null) {
                for (int edge = -1; edge <= 1; edge += 2) {
                    UnshadedRenderType.vertex(buffer, matrix, last.place, color, last.alpha);
                    UnshadedRenderType.vertex(buffer, matrix, last.place.add(lastSide.scale(edge)), color, 0.0F);
                    UnshadedRenderType.vertex(buffer, matrix, now.place.add(side.scale(edge)), color, 0.0F);
                    UnshadedRenderType.vertex(buffer, matrix, now.place, color, now.alpha);
                }
            }
            last = now;
            lastSide = side;
        }
    }

    /** A round light that turns to the eye. */
    static void glow(VertexConsumer buffer, Matrix4f matrix, Vec3 middle, Vec3 look, double radius, int color, float alpha) {
        Vec3 side = look.cross(Math.abs(look.y) < 0.95D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D)).normalize().scale(radius);
        Vec3 up = side.cross(look);
        for (int i = 0; i < CORNERS; i += 2) { // each quad is two slices of it
            UnshadedRenderType.vertex(buffer, matrix, middle, color, alpha);
            for (int corner = i; corner <= i + 2; corner++) {
                double angle = Mth.TWO_PI * corner / CORNERS;
                UnshadedRenderType.vertex(buffer, matrix, middle.add(side.scale(Math.cos(angle))).add(up.scale(Math.sin(angle))), color, 0.0F);
            }
        }
    }
}
