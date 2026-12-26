package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.ThorFall;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Thor blazes like a meteor while he falls out of the sky: a glow around him, and behind him a band of light with bolts in it. The band still hangs in the air for a moment after he has landed. */
final class ThorFallTrail {
    /** How long each piece of it can be seen, in ticks. */
    static final double FADE = 13.0D;
    private static final int PIECES = 22;
    private static final int BOLTS = 6;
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
        LightBand.draw(buffer, matrix, eye, band(yaw, ticksLeft, newest, oldest, 2.6D, 0.55F), LightBand.GLOW);
        LightBand.draw(buffer, matrix, eye, band(yaw, ticksLeft, newest, oldest, 0.8D, 0.9F), LightBand.LIGHT);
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
            LightBand.glow(buffer, matrix, behind, look, (2.4D + 4.6D * far) * flicker, LightBand.GLOW, 0.25F + 0.55F * far);
            LightBand.glow(buffer, matrix, behind, look, (1.2D + 1.8D * far) * flicker, LightBand.LIGHT, 0.20F + 0.75F * far);
        }
    }

    private static Vec3 place(double ticksLeft, float yaw) {
        return ThorFall.offset(ticksLeft, yaw).add(CHEST);
    }

    /** He was at this place some ticks ago; from 1 there and then down to 0. */
    private static float strength(double place, double ticksLeft) {
        return (float) Mth.clamp(1.0D - (place - ticksLeft) / FADE, 0.0D, 1.0D);
    }

    /** The older, the thinner and weaker. */
    private static List<LightBand.Point> band(float yaw, double ticksLeft, double newest, double oldest, double width, float alpha) {
        List<LightBand.Point> points = new ArrayList<>();
        for (int i = 0; i <= PIECES; i++) {
            double ticks = Mth.lerp((double) i / PIECES, newest, oldest);
            Vec3 along = place(ticks + 0.2D, yaw).subtract(place(Math.max(0.0D, ticks - 0.2D), yaw));
            float strength = strength(ticks, ticksLeft);
            points.add(new LightBand.Point(place(ticks, yaw), along, width * (0.25D + 0.75D * strength),
                    alpha * strength * strength * (float) Math.min(1.0D, (ticks - newest) / 1.2D))); // no hard edge where it begins
        }
        return points;
    }
}
