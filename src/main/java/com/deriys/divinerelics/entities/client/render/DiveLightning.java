package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Somebody who dives with Mjölnir comes down like a meteor, as Thor does: the head of the hammer blazes, bolts sweep back from it around the
 * player, and a band of light with more bolts hangs in the air behind them. All of it is drawn together with the player, from the head of the
 * hammer. Particles cannot do that: at two blocks per tick they are already behind the player's feet when they are first seen.
 */
@OnlyIn(Dist.CLIENT)
final class DiveLightning {
    /** How long each piece of the trail can be seen, in ticks. */
    private static final double FADE = 12.0D;
    /** The bolts around the player, each of which lives for a moment and then strikes somewhere else. */
    private static final int BOW_BOLTS = 11;
    private static final double BOLT_TICKS = 2.6D;
    private static final int TRAIL_BOLTS = 5;
    private static final int SPARKS = 7;
    /** It breaks loose with more force than it goes on, for this many ticks. */
    private static final double SURGE_TICKS = 7.0D;

    /** Where the head of the hammer was at the end of the last ticks, newest first. */
    private final Deque<Place> way = new ArrayDeque<>();
    private int ticks;
    private int began;
    private boolean diving;

    private record Place(Vec3 position, int tick) {
    }

    /** @param hammer where the head of the hammer is now, or {@code null} if the player does not dive */
    void tick(@Nullable Vec3 hammer) {
        this.ticks++;
        if (hammer != null && !this.diving) {
            this.began = this.ticks;
            this.way.clear();
        }
        this.diving = hammer != null;
        if (hammer != null) {
            this.way.addFirst(new Place(hammer, this.ticks));
        }
        while (!this.way.isEmpty() && this.ticks - this.way.peekLast().tick > FADE + 1.0D) {
            this.way.removeLast();
        }
    }

    boolean isVisible() {
        return this.diving || !this.way.isEmpty();
    }

    /** From 1.7 in the moment in which the dive begins down to 1. */
    private double surge(double time) {
        return 1.0D + 0.7D * Mth.clamp(1.0D - (time - this.began) / SURGE_TICKS, 0.0D, 1.0D);
    }

    /**
     * For everybody who sees the player.
     *
     * @param poseStack at the player's feet, not turned with them
     * @param feet      where that is in the world
     * @param hammer    where the head of the hammer is, seen from there
     * @param heading   where the dive goes, one block long
     */
    void render(PoseStack poseStack, MultiBufferSource buffers, Vec3 feet, Vec3 hammer, Vec3 heading, float partialTick) {
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(feet);
        double time = this.ticks - 1 + partialTick;
        this.trail(buffer, matrix, eye, feet, hammer, time);
        if (!this.diving) {
            return;
        }
        double surge = this.surge(time);
        Vec3 look = hammer.subtract(eye).normalize();
        double flicker = 0.9D + 0.2D * Math.abs(Math.sin(time * 2.4D));
        Vec3 behind = hammer.add(look.scale(0.9D)); // or it would lie over the player and the hammer
        LightBand.glow(buffer, matrix, behind, look, 2.3D * surge * flicker, LightBand.GLOW, 0.55F);
        LightBand.glow(buffer, matrix, behind, look, 1.1D * surge * flicker, LightBand.LIGHT, 0.85F);
        bow(buffer, matrix, hammer, heading, 1.25D * surge, 3.6D * surge, 0.045D, time);
        sparks(buffer, matrix, hammer, 0.75D * surge, 0.026D, time);
    }

    /**
     * Through the player's own eyes: the same bolts, which start at the hammer and burst past the player.
     *
     * @param poseStack where the eyes are the origin, looking against z
     * @param hammer    where the head of the hammer is
     */
    void renderInFront(PoseStack poseStack, MultiBufferSource buffers, Vec3 hammer, float partialTick) {
        if (!this.diving) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        double time = this.ticks - 1 + partialTick;
        double surge = this.surge(time);
        Vec3 look = hammer.normalize();
        LightBand.glow(buffer, matrix, hammer.add(look.scale(0.5D)), look, 0.75D * surge, LightBand.GLOW, 0.45F);
        bow(buffer, matrix, hammer, new Vec3(0.0D, 0.0D, -1.0D), 1.5D, 1.9D, 0.011D, time);
        sparks(buffer, matrix, hammer, 0.34D * surge, 0.008D, time);
    }

    /** Bolts that sweep back from the hammer to all sides, like the wave before the bow of a ship. */
    private static void bow(VertexConsumer buffer, Matrix4f matrix, Vec3 hammer, Vec3 heading, double wide, double back, double width, double time) {
        Vec3 side = heading.cross(Math.abs(heading.y) < 0.95D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D)).normalize();
        Vec3 up = side.cross(heading);
        for (int i = 0; i < BOW_BOLTS; i++) {
            double age = (time + BOLT_TICKS * i * 0.618D) / BOLT_TICKS;
            long seed = 7919L * i + (long) Math.floor(age) * 104729L;
            Random random = new Random(seed);
            double angle = Mth.TWO_PI * (i + random.nextDouble()) / BOW_BOLTS;
            Vec3 out = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double far = 0.65D + 0.6D * random.nextDouble();
            float alpha = (float) (1.0D - Math.pow(Mth.frac(age), 3.0D));
            Vec3 root = hammer.add(out.scale(0.12D * wide));
            Vec3 bend = hammer.add(out.scale(0.75D * wide * far)).subtract(heading.scale(0.28D * back * far));
            Vec3 end = hammer.add(out.scale(wide * far)).subtract(heading.scale(back * far));
            LightningArc.draw(buffer, matrix, root, bend, seed, width, alpha);
            LightningArc.draw(buffer, matrix, bend, end, seed + 1, width * 0.6D, alpha);
        }
    }

    /** Small bolts that play around the head of the hammer. */
    private static void sparks(VertexConsumer buffer, Matrix4f matrix, Vec3 hammer, double length, double width, double time) {
        Random random = new Random((long) Math.floor(time) * 15485863L);
        for (int i = 0; i < SPARKS; i++) {
            Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            LightningArc.draw(buffer, matrix, hammer.add(out.scale(0.3D * length)), hammer.add(out.scale(length * (0.7D + 0.6D * random.nextDouble()))), random.nextLong(), width, 1.0F);
        }
    }

    /** The way the hammer has just come. After the landing it still hangs in the air for a moment. */
    private void trail(VertexConsumer buffer, Matrix4f matrix, Vec3 eye, Vec3 feet, Vec3 hammer, double time) {
        List<Vec3> places = new ArrayList<>();
        List<Double> ages = new ArrayList<>();
        if (this.diving) {
            places.add(hammer);
            ages.add(0.0D);
        }
        for (Place place : this.way) {
            if (time - place.tick > 0.05D) { // the newest one is where the hammer only gets to at the end of this tick
                places.add(place.position.subtract(feet));
                ages.add(time - place.tick);
            }
        }
        List<LightBand.Point> wide = new ArrayList<>();
        List<LightBand.Point> narrow = new ArrayList<>();
        for (int i = 0; i < places.size(); i++) {
            Vec3 along = places.get(Math.max(0, i - 1)).subtract(places.get(Math.min(places.size() - 1, i + 1)));
            float strength = strength(ages.get(i));
            // It only begins behind the player, who has to be seen.
            float alpha = clear(places.get(i), eye) * strength * strength * (this.diving ? (float) Mth.clamp((ages.get(i) - 0.7D) / 1.0D, 0.0D, 1.0D) : 1.0F);
            wide.add(new LightBand.Point(places.get(i), along, 1.5D * (0.25D + 0.75D * strength), 0.6F * alpha));
            narrow.add(new LightBand.Point(places.get(i), along, 0.5D * (0.25D + 0.75D * strength), 0.95F * alpha));
        }
        LightBand.draw(buffer, matrix, eye, wide, LightBand.GLOW);
        LightBand.draw(buffer, matrix, eye, narrow, LightBand.LIGHT);
        for (int i = 0; i < TRAIL_BOLTS && places.size() > 2; i++) {
            int from = Math.min(places.size() - 2, 1 + i * 2);
            int to = Math.min(places.size() - 1, from + 3);
            LightningArc.draw(buffer, matrix, places.get(from), places.get(to), (long) Math.floor(time / 2.0D) * 7919L + i, 0.085D, strength(ages.get(from)) * Math.min(clear(places.get(from), eye), clear(places.get(to), eye)));
        }
    }

    /** Whoever watches themselves from behind looks right through their own trail, so it is not drawn close to the camera. */
    private static float clear(Vec3 place, Vec3 eye) {
        return (float) Mth.clamp((place.distanceTo(eye) - 4.0D) / 6.0D, 0.0D, 1.0D);
    }

    private static float strength(double age) {
        return (float) Mth.clamp(1.0D - age / FADE, 0.0D, 1.0D);
    }
}
