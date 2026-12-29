package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.ThorDefeat;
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
import java.util.function.DoubleFunction;

/** Thor blazes like a meteor while he falls out of the sky, and when he shoots up again: a glow around him, and behind him a band of light with bolts in it. The band still hangs in the air for a moment after he has landed. */
final class ThorFallTrail {
    /** How long each piece of it can be seen, in ticks. */
    static final double FADE = 13.0D;
    /** So many ticks after he has jumped off it is as wide as when he came. Before that it would be wider than it is long. */
    private static final double GROWS = 6.0D;
    private static final int PIECES = 22;
    private static final int BOLTS = 6;
    /** The middle of his body. */
    private static final Vec3 CHEST = new Vec3(0.0D, 1.6D, 0.0D);

    private ThorFallTrail() {
    }

    /** @param poseStack at the place where he lands */
    static void render(ThorEntity thor, double ticksLeft, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        if (ticksLeft > -FADE && ticksLeft < ThorFall.TICKS) {
            float yaw = thor.getYRot();
            // Far away he would only be a dot. The nearer he comes, the weaker it gets, so that one sees him and not only light.
            draw(thor, ago -> ThorFall.offset(ticksLeft + ago, yaw), Math.max(0.0D, -ticksLeft), ThorFall.TICKS - ticksLeft, (ticksLeft - 3.0D) / 14.0D, 1.0D, thor.getPosition(partialTick), partialTick, poseStack, buffers);
        }
    }

    /**
     * When he leaves.
     *
     * @param ticks     since he has jumped off
     * @param place     where he has
     * @param poseStack there
     */
    static void renderLeaving(ThorEntity thor, double ticks, Vec3 place, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        double flight = ThorDefeat.GONE - ThorDefeat.LEAVES;
        if (ticks > 0.0D && ticks < flight + FADE) {
            float yaw = thor.defeat().flightYaw();
            draw(thor, ago -> ThorFall.rise(ticks - ago, yaw), Math.max(0.0D, ticks - flight), ticks, (ticks - 3.0D) / 14.0D, Math.min(1.0D, ticks / GROWS), place, partialTick, poseStack, buffers);
        }
    }

    /**
     * @param way    where he was so many ticks ago
     * @param newest so many ticks ago he was on his way last
     * @param oldest and so many ticks ago he set out
     * @param far    0 while he is near the ground, 1 when he is far up
     * @param grown  how wide and bright it is already, from 0 to 1
     */
    private static void draw(ThorEntity thor, DoubleFunction<Vec3> way, double newest, double oldest, double far, double grown, Vec3 origin, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        double end = Math.min(oldest, FADE);
        if (end <= newest) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
        DoubleFunction<Vec3> chest = ago -> way.apply(ago).add(CHEST);
        LightBand.draw(buffer, matrix, eye, band(chest, newest, end, 2.6D * grown, 0.55F * (float) grown), LightBand.GLOW);
        LightBand.draw(buffer, matrix, eye, band(chest, newest, end, 0.8D * grown, 0.9F * (float) grown), LightBand.LIGHT);
        long seed = thor.getId() * 104729L + thor.tickCount * 7919L;
        double length = end - newest;
        for (int i = 0; i < BOLTS; i++) {
            double from = newest + length * 0.6D * i / BOLTS;
            double to = Math.min(end, from + 3.0D);
            LightningArc.draw(buffer, matrix, chest.apply(from), chest.apply(to), seed + i, 0.14D, strength(from));
        }
        if (newest <= 0.0D) {
            float part = (float) Mth.clamp(far, 0.0D, 1.0D);
            Vec3 middle = chest.apply(0.0D);
            Vec3 look = middle.subtract(eye).normalize();
            double flicker = 0.9D + 0.2D * Math.abs(Math.sin(thor.tickCount * 2.4D + partialTick * 2.4D));
            Vec3 behind = middle.add(look.scale(1.5D)); // or it would lie over him
            LightBand.glow(buffer, matrix, behind, look, (2.4D + 4.6D * part) * flicker, LightBand.GLOW, 0.25F + 0.55F * part);
            LightBand.glow(buffer, matrix, behind, look, (1.2D + 1.8D * part) * flicker, LightBand.LIGHT, 0.20F + 0.75F * part);
        }
    }

    /** From 1 where he is down to 0 where he was so many ticks ago. */
    private static float strength(double ago) {
        return (float) Mth.clamp(1.0D - ago / FADE, 0.0D, 1.0D);
    }

    /** The older, the thinner and weaker. */
    private static List<LightBand.Point> band(DoubleFunction<Vec3> place, double newest, double oldest, double width, float alpha) {
        List<LightBand.Point> points = new ArrayList<>();
        for (int i = 0; i <= PIECES; i++) {
            double ago = Mth.lerp((double) i / PIECES, newest, oldest);
            Vec3 along = place.apply(ago + 0.2D).subtract(place.apply(ago - 0.2D));
            float strength = strength(ago);
            points.add(new LightBand.Point(place.apply(ago), along, width * (0.25D + 0.75D * strength),
                    alpha * strength * strength * (float) Math.min(1.0D, (ago - newest) / 1.2D))); // no hard edge where it begins
        }
        return points;
    }
}
