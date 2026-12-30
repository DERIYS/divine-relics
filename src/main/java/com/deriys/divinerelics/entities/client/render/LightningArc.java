package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A small jagged bolt made of thin beams, so it is solid from every side. It has the three blues of Mjölnir's painted lightning and is
 * drawn with {@link UnshadedRenderType#LIGHTNING}: always in exactly these colours, no matter how dark it is.
 */
public final class LightningArc {
    private static final int BRIGHT = 0xE6FAFF;
    private static final int LIGHT = 0x9CEBFF;
    private static final int BLUE = 0x4CC3F8;
    private static final int GLOW = 0x2B8FE0;
    /**
     * How a bolt is bent.
     *
     * @param kink the length of each straight part
     * @param most how many of them there are at most
     * @param wild how far a kink is off the straight line
     * @param twig how long the branches are
     */
    private record Style(double kink, int most, double wild, double twig) {
        private static final Style SHORT = new Style(0.26D, 12, 0.13D, 1.0D);
        private static final Style LONG = new Style(0.80D, 34, 0.24D, 2.4D);
    }

    private LightningArc() {
    }

    /**
     * @param matrix where to draw, or {@code null} if the places already are what the camera sees
     * @param seed   the same seed always gives the same bolt
     * @param width  half the thickness at its root; it gets thinner towards the end
     * @param alpha  0 to 1
     */
    public static void draw(VertexConsumer buffer, @Nullable Matrix4f matrix, Vec3 from, Vec3 to, long seed, double width, float alpha) {
        draw(buffer, matrix, from, to, seed, width, alpha, Style.SHORT);
    }

    /** The same for a bolt that is many blocks long, up to the clouds: with larger kinks, or it would look like a thread. */
    public static void drawLong(VertexConsumer buffer, @Nullable Matrix4f matrix, Vec3 from, Vec3 to, long seed, double width, float alpha) {
        draw(buffer, matrix, from, to, seed, width, alpha, Style.LONG);
    }

    private static void draw(VertexConsumer buffer, @Nullable Matrix4f matrix, Vec3 from, Vec3 to, long seed, double width, float alpha, Style style) {
        List<Piece> pieces = new ArrayList<>();
        grow(pieces, from, to, new Random(seed), width, alpha, true, style);
        // First all of the glow, then the bright core on top of it. The other way round the glow in front would make the bolt look dull.
        drawGlow(buffer, matrix, pieces, 2.4D, GLOW, 0.30F);
        drawCore(buffer, matrix, pieces);
    }

    static void drawGlow(VertexConsumer buffer, @Nullable Matrix4f matrix, List<Piece> pieces, double width, int color, float strength) {
        for (Piece piece : pieces) {
            beam(buffer, matrix, piece, width, color, color, strength);
        }
    }

    static void drawCore(VertexConsumer buffer, @Nullable Matrix4f matrix, List<Piece> pieces) {
        for (Piece piece : pieces) {
            beam(buffer, matrix, piece, 1.0D, piece.dim ? LIGHT : BRIGHT, piece.dim ? BLUE : LIGHT, 1.0F);
        }
    }

    /** One straight part of a bolt, with half its thickness at both ends. */
    record Piece(Vec3 from, Vec3 to, double start, double end, float alpha, boolean dim) {
    }

    private static void grow(List<Piece> pieces, Vec3 from, Vec3 to, Random random, double width, float alpha, boolean branches, Style style) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.05D || alpha <= 0.02F) {
            return;
        }
        Vec3 side = across(way.scale(1.0D / length));
        Vec3 up = way.cross(side).normalize();
        int parts = Math.max(3, Math.min(style.most, (int) Math.ceil(length / style.kink)));
        Vec3 last = from;
        for (int i = 1; i <= parts; i++) {
            double part = (double) i / parts;
            // The root sits on the hammer; the farther away, the wilder. Bent all together to one side, it would look like a rope.
            double wild = style.wild * Math.min(1.0D, length) * (0.6D + part);
            Vec3 next = from.add(way.scale(part)).add(side.scale(wild * random.nextGaussian())).add(up.scale(wild * random.nextGaussian()));
            double start = width * (1.0D - 0.65D * (i - 1) / parts);
            double end = width * (1.0D - 0.65D * part);
            pieces.add(new Piece(last, next, start, end, alpha, i % 3 == 0 || alpha < 0.65F)); // turns blue when it fades, not grey
            if (branches && i > 1 && i < parts && random.nextFloat() < 0.3F) {
                Vec3 aside = way.scale(0.35D / length).add(side.scale(random.nextGaussian() * 0.4D)).add(up.scale(random.nextGaussian() * 0.4D));
                grow(pieces, next, next.add(aside.scale(Math.min(1.0D, length) * style.twig)), random, end * 0.7D, alpha * 0.85F, false, Style.SHORT);
            }
            last = next;
        }
    }

    /** A beam with a square cross-section. Its two pairs of sides have different blues, so it looks solid without any shading. */
    private static void beam(VertexConsumer buffer, @Nullable Matrix4f matrix, Piece piece, double thickness, int color, int sideColor, float strength) {
        double start = piece.start * thickness;
        double end = piece.end * thickness;
        float alpha = piece.alpha * strength;
        Vec3 to = piece.to;
        Vec3 way = to.subtract(piece.from).normalize();
        Vec3 side = across(way);
        Vec3 up = way.cross(side);
        Vec3 from = piece.from.subtract(way.scale(start * 0.6D)); // overlaps a little, or the kinks would have gaps
        for (int i = 0; i < 4; i++) {
            Vec3 out = i == 0 ? side : i == 1 ? up : i == 2 ? side.reverse() : up.reverse();
            Vec3 along = i % 2 == 0 ? up : side;
            int shade = i % 2 == 0 ? sideColor : color;
            vertex(buffer, matrix, from.add(out.subtract(along).scale(start)), shade, alpha);
            vertex(buffer, matrix, from.add(out.add(along).scale(start)), shade, alpha);
            vertex(buffer, matrix, to.add(out.add(along).scale(end)), shade, alpha);
            vertex(buffer, matrix, to.add(out.subtract(along).scale(end)), shade, alpha);
        }
    }

    private static Vec3 across(Vec3 way) {
        return way.cross(Math.abs(way.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D)).normalize();
    }

    private static void vertex(VertexConsumer buffer, @Nullable Matrix4f matrix, Vec3 place, int color, float alpha) {
        if (matrix != null) {
            UnshadedRenderType.vertex(buffer, matrix, place, color, alpha);
        } else {
            buffer.vertex(place.x, place.y, place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
        }
    }
}
