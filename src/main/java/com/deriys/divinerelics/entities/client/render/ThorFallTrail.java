package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThorFall;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Thor blazes like a meteor while he falls out of the sky: a glow around him, and behind him a band of light with bolts in it. The band still hangs in the air for a moment after he has landed. */
final class ThorFallTrail {
    private static final int GLOW = 0x2B8FE0;
    private static final int LIGHT = 0xBFE9FF;
    /** How long each piece of it can be seen, in ticks. */
    static final double FADE = 13.0D;
    private static final int PIECES = 22;
    private static final int BOLTS = 6;
    private static final int CORNERS = 20;
    /** The middle of his body. */
    private static final Vec3 CHEST = new Vec3(0.0D, 1.6D, 0.0D);

    private ThorFallTrail() {
    }

    /** @param poseStack at the place where he lands */
    static void render(ThorEntity thor, double ticksLeft, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (!(ticksLeft > -FADE && ticksLeft < ThorFall.TICKS)) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(thor.getPosition(partialTick));
        float yaw = thor.getYRot();
        double newest = Math.max(0.0D, ticksLeft);
        double oldest = Math.min(ThorFall.TICKS, ticksLeft + FADE);
        if (oldest <= newest) {
            return;
        }
        band(buffer, matrix, eye, yaw, ticksLeft, newest, oldest, 2.6D, GLOW, 0.55F);
        band(buffer, matrix, eye, yaw, ticksLeft, newest, oldest, 0.8D, LIGHT, 0.9F);
        long seed = thor.getId() * 104729L + thor.tickCount * 7919L;
        double length = oldest - newest;
        for (int i = 0; i < BOLTS; i++) {
            double from = newest + length * 0.6D * i / BOLTS;
            double to = Math.min(oldest, from + 3.0D);
            LightningArc.draw(buffer, matrix, place(from, yaw), place(to, yaw), seed + i, 0.14D, strength(from, ticksLeft));
        }
        if (ticksLeft > 0.0D) {
            // Far away he would only be a dot. The nearer he comes, the weaker it gets, so that one sees him and not only light.
            float far = (float) Mth.clamp((ticksLeft - 3.0D) / 14.0D, 0.0D, 1.0D);
            Vec3 middle = place(ticksLeft, yaw);
            Vec3 look = middle.subtract(eye).normalize();
            double flicker = 0.9D + 0.2D * Math.abs(Math.sin(thor.tickCount * 2.4D + partialTick * 2.4D));
            Vec3 behind = middle.add(look.scale(1.5D)); // or it would lie over him
            glow(buffer, matrix, behind, look, (2.4D + 4.6D * far) * flicker, GLOW, 0.25F + 0.55F * far);
            glow(buffer, matrix, behind, look, (1.2D + 1.8D * far) * flicker, LIGHT, 0.20F + 0.75F * far);
        }
    }

    /** A round light that turns to the eye. */
    private static void glow(VertexConsumer buffer, Matrix4f matrix, Vec3 middle, Vec3 look, double radius, int color, float alpha) {
        Vec3 side = look.cross(Math.abs(look.y) < 0.95D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D)).normalize().scale(radius);
        Vec3 up = side.cross(look);
        for (int i = 0; i < CORNERS; i += 2) { // each quad is two slices of it
            vertex(buffer, matrix, middle, color, alpha);
            for (int corner = i; corner <= i + 2; corner++) {
                double angle = Mth.TWO_PI * corner / CORNERS;
                vertex(buffer, matrix, middle.add(side.scale(Math.cos(angle))).add(up.scale(Math.sin(angle))), color, 0.0F);
            }
        }
    }

    private static Vec3 place(double ticksLeft, float yaw) {
        return ThorFall.offset(ticksLeft, yaw).add(CHEST);
    }

    /** He was at this place some ticks ago; from 1 there and then down to 0. */
    private static float strength(double place, double ticksLeft) {
        return (float) Mth.clamp(1.0D - (place - ticksLeft) / FADE, 0.0D, 1.0D);
    }

    /** A band that always turns to the eye, bright in its middle and soft at its edges; the older, the thinner and weaker. */
    private static void band(VertexConsumer buffer, Matrix4f matrix, Vec3 eye, float yaw, double ticksLeft, double newest, double oldest, double width, int color, float alpha) {
        Vec3 last = null;
        Vec3 lastSide = null;
        float lastAlpha = 0.0F;
        for (int i = 0; i <= PIECES; i++) {
            double ticks = Mth.lerp((double) i / PIECES, newest, oldest);
            Vec3 now = place(ticks, yaw);
            Vec3 along = place(ticks + 0.2D, yaw).subtract(place(Math.max(0.0D, ticks - 0.2D), yaw));
            Vec3 across = along.cross(eye.subtract(now));
            float strength = strength(ticks, ticksLeft);
            Vec3 side = across.lengthSqr() < 1.0E-8D ? Vec3.ZERO : across.normalize().scale(width * (0.25D + 0.75D * strength));
            float nowAlpha = alpha * strength * strength * (float) Math.min(1.0D, (ticks - newest) / 1.2D); // no hard edge where it begins
            if (last != null) {
                for (int edge = -1; edge <= 1; edge += 2) {
                    vertex(buffer, matrix, last, color, lastAlpha);
                    vertex(buffer, matrix, last.add(lastSide.scale(edge)), color, 0.0F);
                    vertex(buffer, matrix, now.add(side.scale(edge)), color, 0.0F);
                    vertex(buffer, matrix, now, color, nowAlpha);
                }
            }
            last = now;
            lastSide = side;
            lastAlpha = nowAlpha;
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, float alpha) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
    }
}
