package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.DoubleFunction;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * Sigrun's own light. Everything of hers is made of feathers, crescents and lines. It covers what is behind it instead of being added to it, so it stays gold on a bright ground too. The strokes
 * are those of her demo; places are in blocks, lives in ticks.
 */
@OnlyIn(Dist.CLIENT)
final class SigrunLight {
    /** What is fainter than that the game leaves out. */
    private static final double FAINTEST = 0.1D;
    /** From so far away a feather is drawn with fewer corners. */
    private static final double FAR_AWAY = 11.0D;
    /** The outline of a feather, like the blades of her wings: how far along it, and how wide it is there. */
    private static final double[][] LEAF = {{0.0D, 0.012D}, {0.14D, 0.035D}, {0.26D, 0.10D}, {0.45D, 0.135D}, {0.68D, 0.12D}, {0.86D, 0.06D}, {1.0D, 0.0D}};
    private static final double[][] SIMPLE_LEAF = {{0.0D, 0.02D}, {0.36D, 0.13D}, {0.74D, 0.11D}, {1.0D, 0.0D}};

    private SigrunLight() {
    }

    /** Three colours from the middle outwards. */
    record Glow(int white, int bright, int deep) {
        static final Glow GLORY = new Glow(0xFFFFF2, 0xFFE380, 0xDB9126);
        /** Her scythe. */
        static final Glow MOON = new Glow(0xFFFFF2, 0xFAF0AD, 0xC2A852);
        /** Her fury and her fire. */
        static final Glow BLAZE = new Glow(0xFFF7CC, 0xFFA82E, 0xDB3D0D);
        static final Glow RIME = new Glow(0xF7FFFF, 0xADE3FF, 0x478FE6);
        /** The rift she comes out of. */
        static final Glow VIOLET = new Glow(0xFFF2FF, 0xD1A3FF, 0x8552E0);
    }

    /** One number for every place along a line, from 0 to 1. */
    @FunctionalInterface
    interface Along {
        double at(double part);
    }

    // ---------------------------------------------------------------- the smallest pieces

    /** Close to one's own eyes nothing of it may cover the view. */
    private static double near(Canvas canvas, Vec3 place) {
        return canvas.view.firstPerson ? Curves.smooth((place.distanceTo(canvas.view.eye) - 0.35D) / 1.5D) : 1.0D;
    }

    private static void corner(Canvas canvas, VertexConsumer buffer, double x, double y, double z, int color, double strong) {
        buffer.vertex(canvas.view.pose, (float) (x - canvas.view.eye.x), (float) (y - canvas.view.eye.y), (float) (z - canvas.view.eye.z))
                .uv((FireRenderType.WHITE.x() + 2.0F) / 512.0F, (FireRenderType.WHITE.y() + 2.0F) / 512.0F)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * Mth.clamp(strong, 0.0D, 1.0D))).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /** Four corners in one colour, each as strong as it says. */
    static void quad(Canvas canvas, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double strongA, double strongB, double strongC, double strongD) {
        if (Math.max(Math.max(strongA, strongB), Math.max(strongC, strongD)) < FAINTEST) {
            return;
        }
        VertexConsumer buffer = canvas.buffers().getBuffer(FireRenderType.SOFT);
        corner(canvas, buffer, a.x, a.y, a.z, color, strongA);
        corner(canvas, buffer, b.x, b.y, b.z, color, strongB);
        corner(canvas, buffer, c.x, c.y, c.z, color, strongC);
        corner(canvas, buffer, d.x, d.y, d.z, color, strongD);
    }

    /** A soft light in the air. */
    static void glimmer(Canvas canvas, Vec3 place, double size, double strong, Glow glow) {
        double strength = Math.min(1.0D, strong * near(canvas, place));
        if (strength < FAINTEST || size < 0.02D) {
            return;
        }
        disc(canvas, place, size, glow.deep, strength * 0.55D);
        disc(canvas, place, size * 0.72D, glow.bright, strength * 0.8D);
        disc(canvas, place, size * 0.4D, glow.white, strength);
    }

    /** A soft puff of mist: no light of its own. */
    static void cloud(Canvas canvas, Vec3 place, double half, double strong, int color, int light) {
        disc(canvas, place, half, color, strong * near(canvas, place), light);
        disc(canvas, place, half * 0.62D, color, strong * near(canvas, place), light);
    }

    private static void disc(Canvas canvas, Vec3 place, double half, int color, double strong) {
        disc(canvas, place, half, color, strong, LightTexture.FULL_BRIGHT);
    }

    private static void disc(Canvas canvas, Vec3 place, double half, int color, double strong, int light) {
        Vec3 middle = place.subtract(canvas.view.eye);
        Vec3 a = canvas.view.left.scale(half);
        Vec3 b = canvas.view.up.scale(half);
        FireRenderType.picture(canvas.buffers().getBuffer(FireRenderType.SOFT), canvas.view.pose, FireRenderType.GLOW, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b),
                color, (float) strong, light);
    }

    /**
     * A bright line through many points that always shows its broad side.
     *
     * @param thin how much of its width is left at its end
     */
    static void ray(Canvas canvas, Vec3[] points, double width, Along strong, Glow glow, double thin) {
        int count = points.length;
        Vec3[] sides = new Vec3[count];
        double[] strength = new double[count];
        for (int i = 0; i < count; i++) {
            double part = (double) i / (count - 1);
            Vec3 seen = points[i].subtract(canvas.view.eye);
            double wide = Math.max(width * (1.0D - (1.0D - thin) * part), seen.length() * 0.0012D);
            sides[i] = points[Math.min(count - 1, i + 1)].subtract(points[Math.max(0, i - 1)]).cross(seen).normalize().scale(wide);
            strength[i] = strong.at(part) * near(canvas, points[i]);
        }
        band(canvas, points, sides, strength, 2.5D, glow.deep, 0.38D);
        band(canvas, points, sides, strength, 1.45D, glow.bright, 0.85D);
        band(canvas, points, sides, strength, 0.62D, glow.white, 1.0D);
    }

    static void ray(Canvas canvas, Vec3[] points, double width, double strong, Glow glow, double thin) {
        ray(canvas, points, width, part -> strong, glow, thin);
    }

    private static void band(Canvas canvas, Vec3[] points, Vec3[] sides, double[] strength, double wide, int color, double strong) {
        for (int i = 1; i < points.length; i++) {
            Vec3 a = sides[i - 1].scale(wide);
            Vec3 b = sides[i].scale(wide);
            quad(canvas, points[i - 1].subtract(a), points[i - 1].add(a), points[i].add(b), points[i].subtract(b), color, strength[i - 1] * strong, strength[i - 1] * strong, strength[i] * strong, strength[i] * strong);
        }
    }

    /**
     * A feather of light, shaped like the blades of her wings.
     *
     * @param root where it is held
     * @param way  where its point goes
     * @param flat what its broad side faces
     * @param dark one of the black ones
     */
    static void quill(Canvas canvas, Vec3 root, Vec3 way, Vec3 flat, double size, double strong, Glow glow, boolean dark) {
        feather(canvas, root, way, flat, size, strong * near(canvas, root), glow, dark);
    }

    /** The same right before one's own eyes, where nothing else of her light may be. */
    static void feather(Canvas canvas, Vec3 root, Vec3 way, Vec3 flat, double size, double strength, Glow glow, boolean dark) {
        if (strength < FAINTEST || size < 0.02D) {
            return;
        }
        Vec3 along = way.normalize().scale(size);
        Vec3 across = flat.cross(way).normalize().scale(size);
        int inside = dark ? 0x171217 : glow.white;
        int rim = dark ? 0x473329 : glow.bright;
        double[][] leaf = root.distanceToSqr(canvas.view.eye) > FAR_AWAY * FAR_AWAY ? SIMPLE_LEAF : LEAF;
        VertexConsumer buffer = canvas.buffers().getBuffer(FireRenderType.SOFT);
        for (int i = 1; i < leaf.length; i++) {
            double[] a = leaf[i - 1];
            double[] b = leaf[i];
            leafPart(canvas, buffer, root, along, across, a[0], b[0], -0.6D * a[1], 0.6D * a[1], 0.6D * b[1], -0.6D * b[1], inside, strength);
            for (int side = -1; side <= 1; side += 2) {
                leafPart(canvas, buffer, root, along, across, a[0], b[0], 0.6D * a[1] * side, a[1] * side, b[1] * side, 0.6D * b[1] * side, rim, strength * 0.92D);
            }
        }
        leafPart(canvas, buffer, root, along, across, -0.14D, 0.92D, -0.012D, 0.012D, 0.007D, -0.007D, dark ? glow.bright : glow.deep, strength);
    }

    /** From {@code a} to {@code b} along a feather, and from one side of it to the other at both ends. */
    private static void leafPart(Canvas canvas, VertexConsumer buffer, Vec3 root, Vec3 along, Vec3 across, double a, double b, double a0, double a1, double b1, double b0, int color, double strong) {
        corner(canvas, buffer, root.x + along.x * a + across.x * a0, root.y + along.y * a + across.y * a0, root.z + along.z * a + across.z * a0, color, strong);
        corner(canvas, buffer, root.x + along.x * a + across.x * a1, root.y + along.y * a + across.y * a1, root.z + along.z * a + across.z * a1, color, strong);
        corner(canvas, buffer, root.x + along.x * b + across.x * b1, root.y + along.y * b + across.y * b1, root.z + along.z * b + across.z * b1, color, strong);
        corner(canvas, buffer, root.x + along.x * b + across.x * b0, root.y + along.y * b + across.y * b0, root.z + along.z * b + across.z * b0, color, strong);
    }

    /**
     * The points of a jagged line that looks different with every other seed.
     *
     * @param wild how far it leaves the straight way, as a part of its length
     */
    static Vec3[] zigzag(Vec3 from, Vec3 to, double seed, double wild) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        Vec3[] axes = across(length < 1.0E-4D ? UP : way.scale(1.0D / length));
        Vec3[] points = new Vec3[Mth.clamp((int) (length * 2.0D) + 3, 4, 14)];
        for (int i = 0; i < points.length; i++) {
            double part = (double) i / (points.length - 1);
            double aside = wild * length * Math.sin(part * Math.PI);
            points[i] = from.add(way.scale(part)).add(axes[0].scale(aside * (FireColors.noise(seed * 7.3D + i * 1.9D, 3.0D) * 2.0D - 1.0D))).add(axes[1].scale(aside * (FireColors.noise(seed * 5.1D + i * 2.3D, 9.0D) * 2.0D - 1.0D)));
        }
        return points;
    }

    // ---------------------------------------------------------------- light that stays or moves with her

    /** A soft light on a moving place that spreads and goes out. */
    static void glimmerOn(Supplier<Vec3> place, double size, double life, double strong, Glow glow) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> glimmer(canvas, place.get(), size * (0.6D + 0.5D * (1.0D - (1.0D - part) * (1.0D - part))), strong * Math.pow(1.0D - part, 1.2D), glow));
    }

    /** A light that grows on a moving place while something gathers there, or until there is no place any more. */
    static void grows(Supplier<Vec3> place, double life, double size, double more, double strong, double stronger, Glow glow) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            Vec3 middle = place.get();
            if (middle != null) {
                glimmer(canvas, middle, size + more * part, strong + stronger * part, glow);
            }
        });
    }

    /**
     * Rays that break out of a light and turn slowly.
     *
     * @param out whether they shoot out and go out; otherwise they grow
     */
    static void rays(Supplier<Vec3> place, double life, double radius, int count, double strong, Glow glow, boolean out) {
        double[] turned = new double[count];
        double[] far = new double[count];
        double[] wide = new double[count];
        for (int i = 0; i < count; i++) {
            turned[i] = (i + 0.6D * some()) / count * Mth.TWO_PI;
            far[i] = 0.55D + 0.6D * some();
            wide[i] = 0.030D + 0.045D * some();
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            Vec3 middle = place.get();
            if (middle == null) {
                return;
            }
            double strength = strong * Curves.smooth(age / 3.0D) * (out ? Math.pow(1.0D - part, 1.3D) : Math.min(1.0D, 0.25D + part)) * near(canvas, middle);
            double grown = out ? 0.5D + 0.7D * (1.0D - (1.0D - part) * (1.0D - part)) : 0.35D + 0.65D * part;
            for (int i = 0; i < count && strength > 0.03D; i++) {
                double angle = turned[i] + canvas.now() * 0.018D * (i % 2 == 0 ? -1.3D : 1.0D);
                double length = radius * far[i] * grown * (0.96D + 0.06D * Math.sin(canvas.now() * 1.7D + i * 2.3D));
                double half = length * wide[i];
                Vec3 end = middle.add(canvas.view.left.scale(Math.cos(angle) * length)).add(canvas.view.up.scale(Math.sin(angle) * length));
                Vec3 side = canvas.view.left.scale(-Math.sin(angle) * half).add(canvas.view.up.scale(Math.cos(angle) * half));
                quad(canvas, middle.add(side.scale(0.25D)), end.add(side), end.subtract(side), middle.subtract(side.scale(0.25D)), glow.bright, strength * 0.75D, 0.0D, 0.0D, strength * 0.75D);
                quad(canvas, middle.add(side.scale(0.1D)), end.add(side.scale(0.4D)), end.subtract(side.scale(0.4D)), middle.subtract(side.scale(0.1D)), glow.white, strength, 0.0D, 0.0D, strength);
            }
        });
    }

    /** The air in front of something very fast: a cone of light round its point. */
    static void bow(Supplier<Vec3> tip, Supplier<Vec3> way, double life, double size, double strong, Glow glow) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            Vec3 point = tip.get();
            Vec3 ahead = way.get();
            if (ahead.lengthSqr() < 1.0E-6D) {
                return;
            }
            ahead = ahead.normalize();
            Vec3[] axes = across(ahead);
            double strength = Curves.smooth(age / 2.0D) * strong * near(canvas, point);
            for (int shell = 0; shell < 3; shell++) {
                double radius = size * (0.22D + 0.24D * shell);
                Vec3 top = point.add(ahead.scale(size * (0.45D - 0.12D * shell)));
                Vec3 base = point.subtract(ahead.scale(size * (0.55D + 0.95D * shell)));
                double shown = strength * (0.62D - 0.16D * shell);
                Vec3 last = base.add(axes[0].scale(radius));
                for (int i = 1; i <= 14; i++) {
                    double angle = i / 14.0D * Mth.TWO_PI;
                    Vec3 next = base.add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
                    quad(canvas, top, top, next, last, shell == 0 ? glow.white : glow.bright, shown, shown, 0.0D, 0.0D);
                    last = next;
                }
            }
            for (int line = 0; line < 2; line++) {
                Vec3[] points = new Vec3[15];
                for (int i = 0; i < points.length; i++) {
                    double along = i / 14.0D;
                    double angle = line * Math.PI + along * 7.0D + canvas.now() * 1.4D;
                    double radius = size * (0.06D + 0.5D * along);
                    points[i] = point.add(ahead.scale(size * (0.4D - 2.6D * along))).add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
                }
                ray(canvas, points, 0.028D * size, along -> strength * (1.0D - along) * 0.9D, glow, 0.3D);
            }
        });
    }

    /**
     * What a fast point leaves in the air: a line that curls up behind it.
     *
     * @param when  where it was so many ticks after this began
     * @param clock how many ticks ago this began, now
     * @param lasts for how many ticks it leaves something
     */
    static void vortex(DoubleFunction<Vec3> when, Supplier<Double> clock, double lasts, double life, double width, double grow, double strong, Glow glow) {
        double start = some() * Mth.TWO_PI;
        RunicEffects.light(lasts + life, 0.0D, (canvas, age, part) -> {
            double now = clock.get();
            double from = Math.max(0.0D, now - life);
            double to = Math.min(lasts, now);
            if (to - from < 0.15D) {
                return;
            }
            Vec3[] points = new Vec3[19];
            for (int i = 0; i < points.length; i++) {
                double tick = to + (from - to) * i / (points.length - 1);
                double curls = grow * (now - tick);
                double angle = start + tick * 1.15D;
                points[i] = when.apply(tick).add(Math.cos(angle) * curls, Math.sin(angle) * curls, 0.0D);
            }
            ray(canvas, points, 0.017D * width, along -> {
                double old = (now - to - (from - to) * along) / life;
                return Math.pow(Math.max(0.0D, 1.0D - old), 1.3D) * Math.min(1.0D, along * 8.0D + 0.2D) * strong;
            }, glow, 0.4D);
        });
    }

    // ---------------------------------------------------------------- feathers and crescents that fly

    /** How a flung feather looks and ends. */
    record Flight(double size, Glow glow, boolean dark, double stays, boolean shrinks, double spin, double trail) {
    }

    /**
     * A feather that is flung. It turns about its shaft, draws a thin line of light, and may stick where it lands.
     *
     * @param leaves with which speed it leaves, and {@code arrives}: with which it gets there, in blocks for the whole way
     * @param late   in how many ticks it flies off, and {@code lasts}: how long it flies
     */
    static void fling(Vec3 from, Vec3 to, Vec3 leaves, Vec3 arrives, double late, double lasts, Flight look) {
        double turned = some() * Mth.TWO_PI;
        double time = Math.max(1.0D, lasts);
        DoubleFunction<Vec3> way = part -> {
            double p2 = part * part;
            double p3 = p2 * part;
            return from.scale(2.0D * p3 - 3.0D * p2 + 1.0D).add(leaves.scale(p3 - 2.0D * p2 + part)).add(to.scale(3.0D * p2 - 2.0D * p3)).add(arrives.scale(p3 - p2));
        };
        RunicEffects.light(time + look.stays, late, (canvas, age, part) -> {
            double flown = Math.min(1.0D, age / time);
            Vec3 place = way.apply(flown);
            Vec3 ahead = way.apply(Math.min(1.0D, flown + 0.02D)).subtract(way.apply(Math.max(0.0D, flown - 0.02D))).normalize();
            Vec3[] axes = across(ahead);
            double angle = turned + look.spin * Math.min(age, time);
            double rests = age > time ? (age - time) / Math.max(1.0D, look.stays) : 0.0D;
            double strong = age > time ? Math.pow(1.0D - rests, 0.8D) : Curves.smooth(age / 1.2D + 0.3D);
            quill(canvas, place.subtract(ahead.scale(look.size * 0.8D)), ahead, axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle))), look.size * (look.shrinks ? 1.0D - 0.6D * rests : 1.0D), strong, look.glow, look.dark);
            if (look.trail > 0.0D && age < time + 3.0D) {
                double left = age > time ? 1.0D - (age - time) / 3.0D : 1.0D;
                Vec3[] points = new Vec3[8];
                for (int i = 0; i < points.length; i++) {
                    points[i] = way.apply(Math.max(0.0D, flown - i * 0.014D * look.trail)).subtract(ahead.scale(look.size * 0.8D));
                }
                ray(canvas, points, 0.014D * look.trail, along -> Math.pow(1.0D - along, 1.5D) * 0.7D * left, look.glow, 0.2D);
            }
        });
    }

    /** Feathers burst out of a place on all sides. */
    static void plumage(Vec3 place, int count, double far, double up, double size, Glow glow, double dark) {
        int feathers = many(count);
        for (int i = 0; i < feathers; i++) {
            Vec3 way = around((i + some() * 0.6D) / feathers * Mth.TWO_PI).add(0.0D, up + both() * 0.35D, 0.0D).normalize();
            burst(place, way, far, size, glow, dark);
        }
    }

    /** The same in a fan ahead, {@code half} of it so many degrees wide. */
    static void fan(Vec3 place, Vec3 ahead, double half, int count, double far, double up, double size, Glow glow, double dark) {
        int feathers = many(count);
        Vec3 middle = ahead.normalize();
        Vec3 side = UP.cross(middle).normalize();
        for (int i = 0; i < feathers; i++) {
            double angle = ((i + 0.5D) / feathers * 2.0D - 1.0D) * half * Mth.DEG_TO_RAD;
            burst(place, middle.scale(Math.cos(angle)).add(side.scale(Math.sin(angle))).add(0.0D, up + both() * 0.22D, 0.0D).normalize(), far, size, glow, dark);
        }
    }

    private static void burst(Vec3 place, Vec3 way, double far, double size, Glow glow, double dark) {
        double length = far * (0.7D + 0.5D * some());
        fling(place.add(way.scale(0.25D)), place.add(way.scale(length)), way.scale(length * 2.2D), way.scale(length * 0.12D), 0.24D * some(), 6.0D + 3.2D * some(),
                new Flight(size * (0.7D + 0.6D * some()), glow, some() < dark, 7.0D, true, 0.4D, 1.0D));
    }

    /**
     * Loose feathers that drift down, or up.
     *
     * @param wide how far around the place they come loose, and {@code out} how fast they drift aside
     * @param over they do not all come loose at once, but within so many ticks
     */
    static void moult(Vec3 place, int count, double wide, double out, double up, double life, double size, double over, Glow glow, double dark) {
        for (int i = 0; i < many(count); i++) {
            Vec3 from = place.add(both() * wide, both() * wide * 0.7D, both() * wide);
            Vec3 speed = new Vec3(both() * out, up + both() * 0.012D, both() * out);
            double seed = some() * Mth.TWO_PI;
            double large = size * (0.7D + 0.6D * some());
            double sways = 0.10D + 0.10D * some();
            boolean black = some() < dark;
            RunicEffects.light(life * (0.7D + 0.6D * some()), some() * over, (canvas, age, part) -> {
                double gone = (1.0D - Math.pow(0.90D, age)) / 0.10D;
                Vec3 now = from.add(speed.x * gone + 0.10D * Math.sin(age * sways + seed), speed.y * age, speed.z * gone + 0.10D * Math.cos(age * sways * 0.9D + seed));
                double turned = seed + age * sways * 0.8D;
                quill(canvas, now, new Vec3(Math.cos(turned), 0.25D * Math.sin(age * sways * 1.4D), Math.sin(turned)), new Vec3(0.35D * Math.sin(age * sways + seed), 1.0D, 0.35D * Math.cos(age * sways)), large,
                        Math.min(1.0D, age / 2.0D) * Math.pow(1.0D - part, 0.7D), glow, black);
            });
        }
    }

    static void moult(Vec3 place, int count, double wide, double out, Glow glow) {
        moult(place, count, wide, out, -0.012D, 26.0D, 0.24D, 2.0D, glow, 0.0D);
    }

    /** What a crescent looks like: its radius at first and at last, how far it flies, how broad its edge is, and half of its angle in degrees. */
    record Sickle(double from, double to, double far, double wide, double half, double life) {
        static Sickle of(double from, double to, double far, double wide) {
            return new Sickle(from, to, far, wide, 78.0D, 8.0D);
        }
    }

    /** A crescent that flies on from a blow. {@code tilt}: 0 lies flat, 90 stands upright. */
    static void sickle(Vec3 middle, Vec3 way, double tilt, Sickle look, Glow glow) {
        Vec3 ahead = way.normalize();
        Vec3 flat = UP.cross(ahead).normalize();
        Vec3 aside = flat.scale(Math.cos(tilt * Mth.DEG_TO_RAD)).add(ahead.cross(flat).scale(Math.sin(tilt * Mth.DEG_TO_RAD)));
        Vec3 up = ahead.cross(aside);
        double half = look.half * Mth.DEG_TO_RAD;
        int count = (int) Math.round(14.0D + half * 10.0D);
        double[] rims = {1.6D, 0.62D, 0.16D, 0.0D};
        RunicEffects.light(look.life, 0.0D, (canvas, age, part) -> {
            double eased = 1.0D - (1.0D - part) * (1.0D - part);
            double radius = Mth.lerp(eased, look.from, look.to);
            Vec3 now = middle.add(ahead.scale(look.far * eased - radius * 0.55D));
            double strong = Math.pow(1.0D - part, 0.85D);
            Vec3[] last = null;
            double lastStrong = 0.0D;
            for (int i = 0; i <= count; i++) {
                double along = (double) i / count * 2.0D - 1.0D;
                double wide = look.wide * (half > 3.0D ? 1.0D : 1.0D - along * along) * (1.0D - 0.45D * part) + 0.004D;
                Vec3 out = ahead.scale(Math.cos(along * half)).add(aside.scale(Math.sin(along * half)));
                Vec3[] places = new Vec3[6];
                for (int k = 0; k < rims.length; k++) {
                    places[k] = now.add(out.scale(radius - wide * rims[k]));
                }
                places[4] = places[2].add(up.scale(wide * 0.16D));
                places[5] = places[2].subtract(up.scale(wide * 0.16D));
                double shown = strong * near(canvas, places[3]);
                if (last != null) {
                    quad(canvas, last[0], last[1], places[1], places[0], glow.deep, 0.0D, lastStrong * 0.5D, shown * 0.5D, 0.0D);
                    quad(canvas, last[1], last[2], places[2], places[1], glow.bright, lastStrong * 0.5D, lastStrong * 0.95D, shown * 0.95D, shown * 0.5D);
                    quad(canvas, last[2], last[3], places[3], places[2], glow.white, lastStrong, lastStrong, shown, shown);
                    for (int k = 4; k < 6; k++) {
                        quad(canvas, last[k], last[3], places[3], places[k], glow.white, lastStrong * 0.8D, lastStrong, shown, shown * 0.8D);
                    }
                }
                last = places;
                lastStrong = shown;
            }
        });
    }

    // ---------------------------------------------------------------- light that rises from the ground

    /** Light on the ground that fades outwards. */
    static void pool(Vec3 ground, double radius, double life, double strong, Glow glow) {
        double[][] rings = {{0.0D, 0.7D}, {0.3D, 0.55D}, {0.65D, 0.22D}, {1.0D, 0.0D}};
        Vec3 middle = SigrunRunes.lifted(ground);
        Vec3[] rim = new Vec3[25]; // seen from the middle, on the ground there
        for (int i = 0; i < rim.length; i++) {
            Vec3 out = middle.add(around(i / 24.0D * Mth.TWO_PI).scale(radius));
            rim[i] = SigrunRunes.lifted(out).subtract(middle);
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double strength = strong * Math.pow(1.0D - part, 1.2D);
            double grown = 0.55D + 0.45D * (1.0D - Math.pow(1.0D - part, 3.0D));
            for (int i = 1; i < rim.length; i++) {
                for (int k = 1; k < rings.length; k++) {
                    double in = rings[k - 1][0] * grown;
                    double out = rings[k][0] * grown;
                    quad(canvas, middle.add(rim[i - 1].scale(in)), middle.add(rim[i - 1].scale(out)), middle.add(rim[i].scale(out)), middle.add(rim[i].scale(in)), k == 1 ? glow.white : glow.bright,
                            rings[k - 1][1] * strength, rings[k][1] * strength, rings[k][1] * strength, rings[k - 1][1] * strength);
                }
            }
        });
    }

    /** A column of light over a place, with three lines that wind around it. */
    static void column(Vec3 ground, double height, double life, double width, double wide, Glow glow) {
        double seed = some() * 9.0D;
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double strong = Math.pow(1.0D - part, 1.1D);
            double high = height * Math.min(1.0D, (age + 1.0D) / 2.5D);
            Vec3[] points = new Vec3[9];
            for (int i = 0; i < points.length; i++) {
                points[i] = ground.add(0.03D * Math.sin(i * 2.0D + canvas.now()), high * i / 8.0D, 0.03D * Math.cos(i * 1.7D + canvas.now()));
            }
            ray(canvas, points, width * (1.0D - 0.7D * part), along -> strong * Math.pow(1.0D - along, 0.8D), glow, 0.35D);
            for (int line = 0; line < 3; line++) {
                Vec3[] winds = new Vec3[17];
                for (int i = 0; i < winds.length; i++) {
                    double along = i / 16.0D;
                    double angle = seed + line * Mth.TWO_PI / 3.0D + along * 5.0D + age * 0.5D;
                    winds[i] = ground.add(around(angle).scale((0.35D + 0.5D * part) * (1.0D - 0.5D * along) * wide)).add(0.0D, high * 0.85D * along, 0.0D);
                }
                ray(canvas, winds, 0.028D, along -> strong * (1.0D - along) * 0.9D, glow, 0.4D);
            }
        });
    }
}
