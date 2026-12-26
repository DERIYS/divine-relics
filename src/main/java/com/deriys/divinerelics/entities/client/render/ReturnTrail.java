package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.AxePose;
import com.deriys.divinerelics.entities.entity.ReturnFlight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

import java.util.function.DoubleFunction;
import java.util.function.ToDoubleFunction;

/**
 * The bright streaks behind a weapon on its way back, and behind the axe when it bounces off somebody. They need no memory: the
 * {@link ReturnPose} (or {@link AxePose}) tells for every moment where the weapon was, so each streak is simply the way of one point of
 * the weapon during the last few ticks.
 *
 * @param points where the streaks begin: along and up in the plane of the weapon, see {@link ReturnPose#point}
 * @param grip   how far those points move while the weapon goes from turning around its head to turning around its handle
 * @param color  red, green and blue, 0 to 255
 */
record ReturnTrail(double[][] points, double[] grip, int[] color) {
    /** How long a streak stays, in ticks. */
    private static final double LENGTH = 2.6D;
    private static final int PIECES = 12;
    private static final double HALF_WIDTH = 0.02D;

    void render(ReturnPose.Style style, ReturnFlight flight, ReturnPose now, Vec3 hand, double age, PoseStack poseStack, MultiBufferSource buffers) {
        // Comes with the speed, so the weapon breaks loose without streaks.
        float strength = ReturnPose.smooth((flight.path().time(age) - 0.2D) / 0.35D);
        if (strength <= 0.0F) {
            return;
        }
        Moment[] poses = new Moment[PIECES + 1];
        poses[0] = this.moment(now);
        for (int i = 1; i <= PIECES; i++) {
            poses[i] = this.moment(ReturnPose.earlier(style, flight, hand, age - LENGTH * i / PIECES));
        }
        this.draw(poses, point -> strength, now.position(), poseStack, buffers);
    }

    /**
     * The same streaks behind a weapon that moves in another way.
     *
     * @param earlier  how it was turned at a moment, see {@link #LENGTH}
     * @param age      the moment to draw
     * @param since    the moment in which the first streaks begin
     * @param strength how bright they are at most, 0 to 1; they also come and go with the speed of the weapon
     */
    void render(DoubleFunction<AxePose> earlier, double age, double since, float strength, PoseStack poseStack, MultiBufferSource buffers) {
        if (strength <= 0.0F) {
            return;
        }
        Moment[] moments = new Moment[PIECES + 1];
        AxePose now = earlier.apply(age);
        moments[0] = now::point;
        for (int i = 1; i <= PIECES; i++) {
            moments[i] = earlier.apply(Math.max(since, age - LENGTH * i / PIECES))::point;
        }
        this.draw(moments, point -> {
            double way = 0.0D;
            for (int i = 1; i <= PIECES; i++) {
                way += moments[i].point(point[0], point[1]).distanceTo(moments[i - 1].point(point[0], point[1]));
            }
            return strength * ReturnPose.smooth((way - 0.1D) / 0.9D);
        }, now.position(), poseStack, buffers);
    }

    /** Where a point of the weapon was at one moment. */
    @FunctionalInterface
    private interface Moment {
        Vec3 point(double along, double up);
    }

    private void draw(Moment[] moments, ToDoubleFunction<double[]> strengths, Vec3 origin, PoseStack poseStack, MultiBufferSource buffers) {
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.TRAIL);
        Matrix4f matrix = poseStack.last().pose();
        for (double[] point : this.points) {
            float strength = (float) strengths.applyAsDouble(point);
            for (int i = 0; i < PIECES; i++) {
                double width = HALF_WIDTH * (1.0D - 0.6D * i / PIECES);
                double nextWidth = HALF_WIDTH * (1.0D - 0.6D * (i + 1) / PIECES);
                int alpha = this.alpha(strength, i);
                int nextAlpha = this.alpha(strength, i + 1);
                this.vertex(buffer, matrix, origin, moments[i].point(point[0], point[1] - width), alpha);
                this.vertex(buffer, matrix, origin, moments[i].point(point[0], point[1] + width), alpha);
                this.vertex(buffer, matrix, origin, moments[i + 1].point(point[0], point[1] + nextWidth), nextAlpha);
                this.vertex(buffer, matrix, origin, moments[i + 1].point(point[0], point[1] - nextWidth), nextAlpha);
            }
        }
    }

    private Moment moment(ReturnPose pose) {
        return (along, up) -> pose.point(along + this.grip[0] * pose.grip(), up + this.grip[1] * pose.grip());
    }

    private int alpha(float strength, int piece) {
        double fresh = 1.0D - (double) piece / PIECES;
        return (int) (215.0D * strength * fresh * Math.sqrt(fresh));
    }

    private void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 origin, Vec3 place, int alpha) {
        Vec3 relative = place.subtract(origin);
        buffer.vertex(matrix, (float) relative.x, (float) relative.y, (float) relative.z).color(this.color[0], this.color[1], this.color[2], alpha).endVertex();
    }
}
