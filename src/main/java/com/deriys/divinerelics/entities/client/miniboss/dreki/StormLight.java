package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The yellow lightning of the Dreki: thin jagged lines that take another shape every two ticks, between places of its body, in a dome around it, and as a net on the ground. */
@OnlyIn(Dist.CLIENT)
final class StormLight {
    static final int STORM = 0xDBEB47;
    private static final int BRIGHT = 0xFCFFC7;
    private static final int DEEP = 0x94A81F;
    static final Shapes.Tone TONE = new Shapes.Tone(new FireColors.Palette(new int[]{BRIGHT, 0xEFF587, STORM, 0xB8CA30, DEEP}, new double[]{0.80D, 0.56D, 0.36D, 0.20D}, 0.55D), BRIGHT, STORM, DEEP);
    /** The length of each straight part of a bolt, and the most of them. */
    private static final double KINK = 0.28D;
    private static final int MOST = 12;
    /** Between places that are farther apart nothing jumps. */
    private static final double JUMPS = 3.2D;

    private StormLight() {
    }

    /** Chance that stays the same for the same bolt until it takes another shape. */
    private static Random shape(Canvas canvas, long seed) {
        Random random = new Random(seed * 31L + Mth.lfloor(canvas.now() / 2.0D) * 7919L);
        random.nextLong(); // seeds that are close to one another begin with nearly the same number
        return random;
    }

    /** @param wild how far its kinks are off the straight way */
    private static Vec3[] jagged(Vec3 from, Vec3 to, Random random, double wild) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        int parts = Mth.clamp(Mth.ceil(length / KINK), 3, MOST);
        Vec3[] axes = length < 1.0E-3D ? new Vec3[]{Vec3.ZERO, Vec3.ZERO} : across(way.scale(1.0D / length));
        Vec3[] points = new Vec3[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double part = (double) i / parts;
            double off = i == 0 || i == parts ? 0.0D : wild * Math.min(1.4D, length);
            points[i] = from.add(way.scale(part)).add(axes[0].scale(off * random.nextGaussian())).add(axes[1].scale(off * random.nextGaussian()));
        }
        return points;
    }

    private static void line(Canvas canvas, Vec3[] points, double width, double strong) {
        canvas.ribbon(points, width * 3.7D, DEEP, 0.28D * strong, false);
        canvas.ribbon(points, width * 2.0D, STORM, 0.5D * strong, false);
        canvas.ribbon(points, width, BRIGHT, strong, false);
    }

    /** @param twigs how often it branches, from 0 to 1 */
    private static void bolt(Canvas canvas, Vec3 from, Vec3 to, Random random, double width, double strong, double twigs, double wild) {
        if (strong < 0.05D) {
            return;
        }
        Vec3[] points = jagged(from, to, random, wild);
        line(canvas, points, width, strong);
        Vec3 way = to.subtract(from).normalize().scale(0.4D);
        for (int i = 2; i < points.length - 1; i++) {
            if (random.nextDouble() < twigs) {
                Vec3 end = points[i].add(way).add((random.nextDouble() - 0.5D) * 0.9D, (random.nextDouble() - 0.5D) * 0.7D, (random.nextDouble() - 0.5D) * 0.9D);
                line(canvas, jagged(points[i], end, random, 0.15D), width * 0.5D, strong * 0.8D);
            }
        }
    }

    /** For a moment between two places that move. */
    static void jump(Supplier<Vec3> one, Supplier<Vec3> other, double width, double life) {
        long seed = random().nextLong();
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            Vec3 from = towardsEye(canvas, one.get());
            Vec3 to = towardsEye(canvas, other.get());
            if (from.distanceTo(to) < JUMPS) {
                bolt(canvas, from, to, shape(canvas, seed), width, 1.0D - part * part, 0.15D, 0.2D);
            }
        });
    }

    /** A little in front of the body, or it would run inside of it. */
    private static Vec3 towardsEye(Canvas canvas, Vec3 place) {
        return place.add(canvas.view.eye.subtract(place).normalize().scale(0.25D));
    }

    /** From a place that moves down to the ground. */
    static void toGround(Supplier<Vec3> from, Vec3 ground, double life, double width) {
        long seed = random().nextLong();
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> bolt(canvas, from.get(), canvas.ground(ground, ground.y).add(0.0D, 0.05D, 0.0D), shape(canvas, seed), width, Math.pow(1.0D - part, 0.6D), 0.25D, 0.14D));
    }

    /** Bolts burst out of a place in high arcs and strike the ground all round. */
    static void dome(Vec3 middle, Vec3 ground, double radius, double life, int count) {
        long seed = random().nextLong();
        flare(middle, radius * 0.6D, STORM, 4.0D, 0.85D);
        lights(ground, radius * 1.2D, STORM, 8.0D, 0.6D);
        crown(ground.add(0.0D, 0.05D, 0.0D), TONE, count * 3, radius * 0.6D, 0.45D, 0.4D, 0.034D, 0.7D, 8.0D);
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double strong = Math.pow(1.0D - part, 0.6D);
            for (int i = 0; i < count; i++) {
                Random random = shape(canvas, seed + i);
                if (age > 2.0D && random.nextDouble() < 0.3D) {
                    continue;
                }
                double angle = (i + random.nextDouble() * 0.7D) / count * Mth.TWO_PI;
                Vec3 out = around(angle).scale(radius * (0.6D + 0.4D * Curves.smooth(new Random(seed + i).nextDouble())));
                Vec3 top = ground.add(out.scale(0.55D)).add(0.0D, radius * (0.4D + 0.3D * random.nextDouble()), 0.0D);
                bolt(canvas, middle, top, random, 0.05D, strong, 0.2D, 0.12D);
                bolt(canvas, top, canvas.ground(ground.add(out), ground.y).add(0.0D, 0.05D, 0.0D), random, 0.045D, strong, 0.3D, 0.12D);
            }
        });
    }

    /**
     * Lightning that lies on the ground like a net.
     *
     * @param strong how strong it is at that age, from 0 to 1
     */
    static void net(Vec3 ground, double radius, double life, DoubleSupplier strong) {
        long seed = random().nextLong();
        int count = (int) Math.round(5.0D + radius * 2.4D);
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double power = strong.getAsDouble() * Curves.smooth((1.0D - part) * 3.0D);
            if (power < 0.05D) {
                return;
            }
            for (int i = 0; i < count; i++) {
                Random still = new Random(seed + i);
                Random random = shape(canvas, seed + i);
                if (random.nextDouble() < 0.18D) {
                    continue;
                }
                double angle = (i + 0.6D * still.nextDouble()) / count * Mth.TWO_PI;
                double far = radius * (0.65D + 0.35D * still.nextDouble()) * Curves.smooth((age + 2.0D) / 5.0D);
                Vec3[] strand = onGround(canvas, jagged(ground, ground.add(around(angle).scale(far)), random, 0.13D), ground.y, random);
                line(canvas, strand, 0.030D, power);
                Vec3 knot = strand[(int) (strand.length * 0.6D)];
                Vec3 next = ground.add(around(angle + Mth.TWO_PI / count).scale(far * 0.62D));
                line(canvas, onGround(canvas, jagged(knot, next, random, 0.13D), ground.y, random), 0.018D, 0.7D * power);
            }
        });
    }

    private static Vec3[] onGround(Canvas canvas, Vec3[] points, double height, Random random) {
        for (int i = 0; i < points.length; i++) {
            points[i] = canvas.ground(points[i], height).add(0.0D, 0.04D + 0.05D * random.nextDouble(), 0.0D);
        }
        return points;
    }
}
