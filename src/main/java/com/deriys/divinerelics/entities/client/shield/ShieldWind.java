package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.Gradual;
import com.deriys.divinerelics.entities.client.render.LightBand;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The air that somebody tears along who falls fast behind the Guardian Shield. First pale streaks of it part at the shield, then the rim throws golden sparks back, and in the end
 * the air glows ahead of the shield. All of it grows with the speed, and not with the depth: a throw downwards is fast at once, and a fall that is slowed down is not fast however
 * deep it is. It is drawn together with the player. Particles cannot do that: at three blocks per tick they are already behind the player's feet when they are first seen.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldWind {
    /** A free fall is so fast after about 5 and 26 blocks. */
    static final Growth AIR = new Growth(0.8D, 1.7D);
    /** After about 12 and 58 blocks. */
    static final Growth SPARKS = new Growth(1.2D, 2.3D);
    /** After about 26 and 105 blocks. */
    static final Growth HEAT = new Growth(1.7D, 2.8D);

    private static final int PALE_AIR = 0xCFE2F5;
    private static final int GOLD = 0xFFB03A;
    private static final int WHITE_HOT = 0xFFF2B8;
    private static final int EMBER = 0xFF6A22;
    /** So many there are at most, and so many ticks each of them lives before it begins anew somewhere else. */
    private static final int STREAKS = 18;
    private static final double STREAK_TICKS = 5.0D;
    private static final int FLAMES = 15;
    private static final double FLAME_TICKS = 5.0D;
    private static final int MOST_SPARKS = 64;
    private static final double SPARK_TICKS = 6.0D;
    /** Right before somebody's eyes a spark would be as large as the shield, so it fades there. */
    private static final double TOO_CLOSE = 0.45D;
    private static final int PIECES = 7;
    private static final int RIM_PIECES = 28;
    private static final int RIBS = 7;

    private static final Vec3 EYE = Vec3.ZERO;
    /** Nobody falls faster in Minecraft. Who moves farther in a tick has been put somewhere else. */
    private static final double FASTEST = 4.0D;

    /** How fast the player falls, in blocks per tick. */
    private final Gradual speed = new Gradual();
    private int ticks;

    /** From which speed on something can be seen, and at which one there is all of it, in blocks per tick. */
    record Growth(double from, double full) {
        float at(double speed) {
            return (float) Curves.smooth(Mth.clamp((speed - this.from) / (this.full - this.from), 0.0D, 1.0D));
        }
    }

    /**
     * Where the shield is.
     *
     * @param middle  the middle of its disc
     * @param heading where the fall goes, one block long; the disc is square to it
     * @param radius  of the disc
     * @param behind  how far back the air can be seen
     * @param width   how wide everything is drawn: in front of one's own eyes it is close
     */
    record Disc(Vec3 middle, Vec3 heading, double radius, double behind, double width) {
        private static final Vec3 EAST = new Vec3(1.0D, 0.0D, 0.0D);

        /** A place beside the disc: so far from its middle, and so far ahead of it. */
        Vec3 place(Vec3 out, double far, double ahead) {
            return this.middle.add(out.scale(far)).add(this.heading.scale(ahead));
        }

        Vec3 out(double angle) {
            Vec3 side = this.heading.cross(EAST).normalize(); // a fall goes down by at least 40 degrees, so it never goes along this axis
            return side.scale(Math.cos(angle)).add(side.cross(this.heading).scale(Math.sin(angle)));
        }
    }

    /** Once per tick, with how far the player has moved, or 0 if they do not fall behind the shield. */
    void tick(double moved) {
        this.ticks++;
        this.speed.approach((float) Math.min(moved, FASTEST), moved > this.speed.now() ? 0.7F : 0.55F);
    }

    /** How fast the player falls as far as one can see, in blocks per tick. */
    double speed() {
        return this.speed.now();
    }

    /** Also for the tick in which it fades away. */
    boolean isVisible() {
        return AIR.at(Math.max(this.speed.now(), this.speed.at(0.0F))) > 0.0F;
    }

    /** @param disc seen from the eyes of whoever looks at it */
    void draw(PoseStack poseStack, MultiBufferSource buffers, Disc disc, float partialTick) {
        double fast = this.speed.at(partialTick);
        float air = AIR.at(fast);
        if (air <= 0.0F) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        double time = this.ticks - 1 + partialTick;
        float heat = HEAT.at(fast);
        if (heat > 0.0F) {
            rim(buffer, matrix, disc, heat, time);
            cap(buffer, matrix, disc, EMBER, 0.22F * heat, time);
            flames(buffer, matrix, disc, heat, time);
        }
        cap(buffer, matrix, disc, PALE_AIR, 0.07F * air * (1.0F - 0.7F * heat), time);
        streaks(buffer, matrix, disc, air, time);
        sparks(buffer, matrix, disc, SPARKS.at(fast), fast, time);
    }

    /** One more of them appears after the other, and none of them all at once. */
    static float shown(int index, int most, float amount) {
        return Mth.clamp(amount * most - index, 0.0F, 1.0F);
    }

    /** Chance that is the same in every picture of one life. */
    private static Random chance(int index, double lives, long kind) {
        return new Random(kind + 7919L * index + (long) Math.floor(lives) * 104729L);
    }

    /** Lines that come from ahead, part at the shield and go back past the player. */
    private static void streaks(VertexConsumer buffer, Matrix4f matrix, Disc disc, float amount, double time) {
        for (int i = 0; i < STREAKS; i++) {
            float shown = shown(i, STREAKS, amount);
            if (shown <= 0.0F) {
                return;
            }
            double lives = time / STREAK_TICKS + i * 0.618D;
            Random random = chance(i, lives, PALE_AIR);
            Vec3 out = disc.out(Mth.TWO_PI * random.nextDouble());
            double wide = disc.radius * (0.95D + 0.3D * random.nextDouble());
            double length = 0.35D + 0.3D * random.nextDouble();
            double front = Mth.frac(lives) * (1.0D + length);
            List<Vec3> places = new ArrayList<>();
            for (int piece = 0; piece <= PIECES; piece++) {
                places.add(flow(disc, out, wide, Mth.clamp(front - length * piece / PIECES, 0.0D, 1.0D)));
            }
            band(buffer, matrix, places, 0.03D * disc.width, PALE_AIR, piece -> Mth.sin(Mth.PI * piece / PIECES) * shown * 0.7F);
        }
    }

    /** Tongues of fire that lick back from the rim. They hang on to it, and only their ends flutter. */
    private static void flames(VertexConsumer buffer, Matrix4f matrix, Disc disc, float amount, double time) {
        for (int i = 0; i < FLAMES; i++) {
            float shown = shown(i, FLAMES, amount);
            if (shown <= 0.0F) {
                return;
            }
            double lives = time / FLAME_TICKS + i * 0.618D;
            Random random = chance(i, lives, EMBER);
            Vec3 out = disc.out(Mth.TWO_PI * (i + random.nextDouble()) / FLAMES);
            Vec3 aside = disc.heading.cross(out).scale((random.nextDouble() - 0.5D) * disc.radius);
            double age = Mth.frac(lives);
            double back = disc.behind * (0.3D + 0.3D * random.nextDouble()) * Math.sin(0.5D * Math.PI * Math.min(1.0D, 1.6D * age));
            List<Vec3> places = new ArrayList<>();
            for (int piece = 0; piece <= PIECES; piece++) {
                double way = 1.0D - (double) piece / PIECES;
                places.add(disc.place(out, disc.radius * (1.0D + 0.22D * Math.sin(2.2D * way)), 0.05D - back * way).add(aside.scale(way * way)));
            }
            float alpha = shown * Mth.sin(Mth.PI * (float) Math.min(1.0D, 0.15D + 0.85D * age));
            band(buffer, matrix, places, 0.12D * disc.width, EMBER, piece -> 0.6F * alpha * piece / PIECES);
            band(buffer, matrix, places, 0.05D * disc.width, GOLD, piece -> 0.8F * alpha * Mth.square((float) piece / PIECES));
        }
    }

    /** How bright one of the places along a line is. */
    private interface Brightness {
        float at(int piece);
    }

    private static void band(VertexConsumer buffer, Matrix4f matrix, List<Vec3> places, double width, int color, Brightness brightness) {
        List<LightBand.Point> band = new ArrayList<>();
        for (int piece = 0; piece < places.size(); piece++) {
            Vec3 along = places.get(Math.max(0, piece - 1)).subtract(places.get(Math.min(places.size() - 1, piece + 1)));
            band.add(new LightBand.Point(places.get(piece), along, width, brightness.at(piece)));
        }
        LightBand.draw(buffer, matrix, EYE, band, color);
    }

    /** The air is pushed outwards ahead of the shield and has to go around its rim. */
    private static Vec3 flow(Disc disc, Vec3 out, double wide, double way) {
        double ahead = 0.55D * disc.radius;
        double parted = Curves.smooth(Math.min(1.0D, way / 0.3D));
        return disc.place(out, wide * (0.35D + 0.75D * parted + 0.25D * way), ahead - (ahead + disc.behind) * way);
    }

    /** The rim throws them outwards and the air tears them back. The faster the fall, the longer they are. */
    private static void sparks(VertexConsumer buffer, Matrix4f matrix, Disc disc, float amount, double fast, double time) {
        for (int i = 0; i < MOST_SPARKS; i++) {
            float shown = shown(i, MOST_SPARKS, amount);
            if (shown <= 0.0F) {
                return;
            }
            double lives = time / SPARK_TICKS + i * 0.618D;
            Random random = chance(i, lives, GOLD);
            Vec3 out = disc.out(Mth.TWO_PI * random.nextDouble());
            double age = Mth.frac(lives);
            double aside = disc.radius * (0.25D + 0.75D * random.nextDouble());
            double back = disc.behind * (0.35D + 0.5D * random.nextDouble());
            Vec3 head = disc.place(out, disc.radius + aside * age, 0.03D - back * age * (0.5D + 0.5D * age));
            Vec3 way = out.scale(aside).subtract(disc.heading.scale(back * (0.5D + age)));
            Vec3 tail = head.subtract(way.normalize().scale(disc.radius * Mth.clamp(0.12D + 0.16D * fast, 0.25D, 0.7D)));
            float alpha = shown * (float) ((1.0D - age * age) * Mth.clamp((head.length() - TOO_CLOSE) / TOO_CLOSE, 0.0D, 1.0D));
            spark(buffer, matrix, head, tail, 0.05D * disc.width, GOLD, 0.85F * alpha);
            spark(buffer, matrix, head, tail, 0.02D * disc.width, WHITE_HOT, alpha);
        }
    }

    private static void spark(VertexConsumer buffer, Matrix4f matrix, Vec3 head, Vec3 tail, double width, int color, float alpha) {
        Vec3 along = head.subtract(tail);
        LightBand.draw(buffer, matrix, EYE, List.of(new LightBand.Point(head, along, 0.2D * width, alpha), new LightBand.Point(head.lerp(tail, 0.25D), along, width, alpha),
                new LightBand.Point(tail, along, 0.3D * width, 0.0F)), color);
    }

    private static void rim(VertexConsumer buffer, Matrix4f matrix, Disc disc, float heat, double time) {
        List<LightBand.Point> rim = new ArrayList<>();
        for (int i = 0; i <= RIM_PIECES; i++) {
            double angle = Mth.TWO_PI * (i % RIM_PIECES) / RIM_PIECES;
            float flicker = 0.75F + 0.25F * (float) (Math.sin(3.0D * angle + 1.7D * time) * Math.cos(5.0D * angle - 1.1D * time));
            rim.add(new LightBand.Point(disc.place(disc.out(angle), disc.radius, 0.05D), disc.out(angle + Mth.HALF_PI), 0.13D * disc.radius, 0.9F * heat * flicker));
        }
        LightBand.draw(buffer, matrix, EYE, rim, EMBER);
    }

    /** The air is pressed together ahead of the shield and stands there like a dome. */
    private static void cap(VertexConsumer buffer, Matrix4f matrix, Disc disc, int color, float alpha, double time) {
        for (int rib = 0; rib < RIBS; rib++) {
            Vec3 out = disc.out(Mth.PI * (rib + 0.5D) / RIBS);
            double ahead = disc.radius * (0.42D + 0.04D * Math.sin(2.1D * time + rib));
            List<Vec3> over = new ArrayList<>();
            for (int piece = 0; piece <= PIECES; piece++) {
                double around = Math.PI * piece / PIECES;
                over.add(disc.place(out, 1.05D * disc.radius * Math.cos(around), ahead * Math.sin(around)));
            }
            band(buffer, matrix, over, 0.3D * disc.radius, color, piece -> alpha);
        }
    }
}
