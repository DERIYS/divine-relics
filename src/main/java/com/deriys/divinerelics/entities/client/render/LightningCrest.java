package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.util.GroundRun;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** The front of a wave of lightning that runs over the ground: a wall of light that leans ahead, higher in the middle, with bolts in it. */
public final class LightningCrest {
    private static final int COLUMNS = GroundRun.COLUMNS;
    private static final int GLOW = 0x2B8FE0;
    private static final int LIGHT = 0xBFE9FF;
    /** Its height in the middle, and how much of that is left at its sides. */
    private static final double HEIGHT = 2.9D;
    private static final double SIDES = 0.5D;
    /** The middle runs ahead of the sides, and the top ahead of the foot. */
    private static final double BEND = 0.9D;
    private static final double LEAN = 0.7D;
    private static final int SHEETS = 3;

    private LightningCrest() {
    }

    /**
     * @param middle  of the wave
     * @param heights how high the ground is below each column, compared with the middle
     * @param half    half its width
     * @param strong  how bright each column is, from 0 to 1
     * @param tall    how much of its height is left for each column
     */
    public static void draw(VertexConsumer buffer, Matrix4f matrix, Random random, Vec3 middle, Vec3 forward, double half, double[] heights, float[] strong, double[] tall) {
        List<LightningArc.Piece> pieces = new ArrayList<>();
        grow(buffer, matrix, pieces, random, middle, forward, half, heights, strong, tall);
        finish(buffer, matrix, pieces);
    }

    /** The same for a wave that is equally strong everywhere, but its bolts are only collected, for {@link #finish}. */
    static void grow(VertexConsumer buffer, Matrix4f matrix, List<LightningArc.Piece> pieces, Random random, Vec3 forward, double half, double[] heights, float strength) {
        float[] strong = new float[COLUMNS];
        double[] tall = new double[COLUMNS];
        Arrays.fill(strong, strength);
        Arrays.fill(tall, strength);
        grow(buffer, matrix, pieces, random, Vec3.ZERO, forward, half, heights, strong, tall);
    }

    static void finish(VertexConsumer buffer, Matrix4f matrix, List<LightningArc.Piece> pieces) {
        LightningArc.drawGlow(buffer, matrix, pieces, 3.0D, GLOW, 0.32F);
        LightningArc.drawCore(buffer, matrix, pieces);
    }

    private static void grow(VertexConsumer buffer, Matrix4f matrix, List<LightningArc.Piece> pieces, Random random, Vec3 middle, Vec3 forward, double half, double[] heights, float[] strong, double[] tall) {
        Vec3[] feet = new Vec3[COLUMNS];
        Vec3[] tops = new Vec3[COLUMNS];
        for (int i = 0; i < COLUMNS; i++) {
            double aside = GroundRun.aside(i, half);
            double outside = Math.abs(aside) / half;
            double ahead = BEND * (0.5D - outside * outside);
            double height = HEIGHT * (1.0D - (1.0D - SIDES) * outside * outside) * (0.65D + 0.5D * random.nextDouble()) * tall[i];
            feet[i] = middle.add(forward.x * ahead - forward.z * aside, heights[i] + 0.04D, forward.z * ahead + forward.x * aside);
            tops[i] = feet[i].add(forward.x * LEAN, height, forward.z * LEAN);
        }
        for (int i = 0; i < COLUMNS - 1; i++) {
            // Several sheets one behind the other, the farther back the lower: together they look like a solid wave.
            for (int sheet = SHEETS - 1; sheet >= 0; sheet--) {
                Vec3 back = forward.scale(-0.34D * sheet);
                curtain(buffer, matrix, feet[i].add(back), tops[i].add(back), feet[i + 1].add(back), tops[i + 1].add(back), 1.0D - 0.22D * sheet, GLOW, 0.60F * strong[i], 0.60F * strong[i + 1]);
            }
            curtain(buffer, matrix, feet[i], tops[i], feet[i + 1], tops[i + 1], 0.62D, LIGHT, 0.95F * strong[i], 0.95F * strong[i + 1]);
        }
        for (int i = 0; i < COLUMNS; i++) {
            jagged(pieces, random, feet[i], tops[i], 6, 0.17D, 0.042D, strong[i]);
            if (i > 0) {
                jagged(pieces, random, feet[i - 1].add(0.0D, 0.1D, 0.0D), feet[i].add(0.0D, 0.1D + 0.5D * random.nextDouble(), 0.0D), 3, 0.10D, 0.032D, Math.min(strong[i - 1], strong[i]));
            }
        }
    }

    /** One piece of the wall of light: bright at the ground, and gone at the top. */
    private static void curtain(VertexConsumer buffer, Matrix4f matrix, Vec3 foot, Vec3 top, Vec3 nextFoot, Vec3 nextTop, double part, int color, float alpha, float nextAlpha) {
        vertex(buffer, matrix, foot, color, alpha);
        vertex(buffer, matrix, foot.lerp(top, part), color, 0.0F);
        vertex(buffer, matrix, nextFoot.lerp(nextTop, part), color, 0.0F);
        vertex(buffer, matrix, nextFoot, color, nextAlpha);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, float alpha) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
    }

    private static void jagged(List<LightningArc.Piece> pieces, Random random, Vec3 from, Vec3 to, int parts, double wild, double width, float alpha) {
        Vec3 last = from;
        for (int i = 1; i <= parts; i++) {
            double part = (double) i / parts;
            Vec3 next = from.lerp(to, part);
            if (i < parts) {
                next = next.add(wild * random.nextGaussian(), 0.5D * wild * random.nextGaussian(), wild * random.nextGaussian());
            }
            pieces.add(new LightningArc.Piece(last, next, width * (1.0D - 0.6D * (part - 1.0D / parts)), width * (1.0D - 0.6D * part), alpha, i % 3 == 0));
            last = next;
        }
    }
}
