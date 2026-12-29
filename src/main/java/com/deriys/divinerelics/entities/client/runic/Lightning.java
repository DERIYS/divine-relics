package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.particle.FrostParticle;
import com.deriys.divinerelics.entities.client.render.LightningArc;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.runic.Wave;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The lightning of the runic attacks of Mjölnir, and of Thor when he leaves: bolts that jump to another shape every two ticks, and what they do where they strike. */
@OnlyIn(Dist.CLIENT)
public final class Lightning {
    public static final int VOLT = 0x9CEBFF;
    public static final int CORE = 0xEDFCFF;
    private static final double SKY = 26.0D;
    /** Bolts that are longer than this get larger kinks. */
    private static final double LONG = 3.2D;

    private Lightning() {
    }

    // ---------------------------------------------------------------- chance that stays the same for the same number

    /** Between 0 and 1. */
    public static double chance(long seed) {
        long mixed = (seed + 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 30) * 0x94D049BB133111EBL;
        return ((mixed ^ mixed >>> 31) >>> 11) * 0x1.0p-53D;
    }

    /** Between -1 and 1. */
    static double sway(long seed) {
        return chance(seed) * 2.0D - 1.0D;
    }

    /** Another number every two ticks. */
    public static long shape(Canvas canvas, long seed) {
        return seed + Mth.lfloor(canvas.now() / 2.0D) * 7919L;
    }

    private static double flicker(long shape) {
        return chance(shape) < 0.25D ? 0.3D : 1.0D;
    }

    // ---------------------------------------------------------------- bolts

    /** @param width half its thickness where it begins; it gets thinner towards its end */
    public static void bolt(Canvas canvas, Vec3 from, Vec3 to, long seed, double width, double strong) {
        Vec3 a = from.subtract(canvas.view.eye);
        Vec3 b = to.subtract(canvas.view.eye);
        double alpha = strong;
        double half = Math.max(width, 0.0012D * b.length());
        if (canvas.view.firstPerson) { // one's own lightning must not hide what is in front of the eyes
            double far = nearest(a, b);
            alpha *= Curves.smooth((far - 0.2D) / 1.3D);
            half *= Math.min(1.0D, 0.2D + 0.2D * far);
        }
        if (alpha > 0.03D) {
            long shape = Double.doubleToLongBits(chance(seed));
            if (a.distanceTo(b) > LONG) {
                LightningArc.drawLong(canvas.buffers().getBuffer(UnshadedRenderType.LIGHTNING), canvas.view.pose, a, b, shape, half, (float) Math.min(1.0D, alpha));
            } else {
                LightningArc.draw(canvas.buffers().getBuffer(UnshadedRenderType.LIGHTNING), canvas.view.pose, a, b, shape, half, (float) Math.min(1.0D, alpha));
            }
        }
    }

    /** How far a straight line is from the eyes. Its ends would not do: a bolt right in front of them can begin up in the clouds. */
    private static double nearest(Vec3 a, Vec3 b) {
        Vec3 way = b.subtract(a);
        double part = way.lengthSqr() < 1.0E-6D ? 0.0D : Mth.clamp(-a.dot(way) / way.lengthSqr(), 0.0D, 1.0D);
        return a.add(way.scale(part)).length();
    }

    /** @param strands how many bolts come down next to each other */
    static void sky(Vec3 place, double width, int strands, double life) {
        if (!RunicEffects.isNear(place)) {
            return;
        }
        long seed = random().nextLong();
        Vec3 top = place.add(2.0D * both(), SKY, 2.0D * both());
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            long shape = shape(canvas, seed);
            double strong = age < 1.6D ? 1.0D : flicker(shape) * Math.pow(1.0D - part, 0.7D);
            for (int i = 0; i < strands; i++) {
                Vec3 aside = i == 0 ? Vec3.ZERO : new Vec3(1.6D * sway(seed + i), 0.0D, 1.6D * sway(seed - i));
                bolt(canvas, top.add(aside), place, shape + i * 31L, i == 0 ? width : width * 0.55D, i == 0 ? strong : strong * 0.75D);
            }
        });
    }

    /** Small bolts that run over the ground away from a place. */
    public static void arcs(Vec3 place, int count, double far, double life, double width) {
        long seed = random().nextLong();
        int bolts = many(count);
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            for (int i = 0; i < bolts; i++) {
                long shape = shape(canvas, seed) + i * 131L;
                double angle = (i + 0.7D * chance(seed + i)) / bolts * Mth.TWO_PI + 0.5D * chance(shape + 1);
                double out = far * (0.5D + 0.6D * chance(seed - i)) * Curves.smooth((age + 1.5D) / 3.5D);
                Vec3 way = around(angle);
                bolt(canvas, place.add(way.scale(0.18D * out * Math.min(1.0D, age / 3.0D))).add(0.0D, 0.06D, 0.0D), canvas.ground(place.add(way.scale(out)), place.y).add(0.0D, 0.06D + 0.25D * chance(shape + 2), 0.0D),
                        shape, width, flicker(shape + 3) * Math.pow(1.0D - part, 0.7D));
            }
        });
    }

    /** Between two who are both full of lightning. */
    static void between(Supplier<Vec3> one, Supplier<Vec3> other, double width, double life) {
        long seed = random().nextLong();
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> bolt(canvas, one.get(), other.get(), shape(canvas, seed), width * (1.0D - 0.6D * part), Math.pow(1.0D - part, 0.6D)));
    }

    /** Bolts lick round the head of the hammer, and are drawn with it so that they stay on it. */
    static void lick(Canvas canvas, Vec3 head, double strong, double size) {
        if (strong <= 0.02D) {
            return;
        }
        canvas.glow(head, (0.45D + 0.75D * strong) * size, VOLT, 0.30D + 0.55D * strong);
        if (strong > 0.55D) {
            canvas.glow(head, 0.42D * strong * size, PURE, 0.5D * strong);
        }
        for (int i = 0; i < Math.round(1.0D + 6.0D * strong); i++) {
            long shape = shape(canvas, i * 131L);
            if (chance(shape) >= 0.25D) {
                Vec3 out = new Vec3(sway(shape + 1), sway(shape + 2) + 0.16D, sway(shape + 3)).normalize();
                Vec3 root = new Vec3(sway(shape + 4), sway(shape + 5), sway(shape + 6)).normalize();
                bolt(canvas, head.add(root.scale(0.17D * size)), head.add(out.scale((0.35D + 0.55D * strong) * (0.6D + 0.6D * chance(shape + 7)) * size)), shape, 0.020D * (0.7D + 0.6D * strong) * size, 0.95D);
            }
        }
    }

    // ---------------------------------------------------------------- what it does to the world around it

    /**
     * The hammer, or lightning, hits the ground: light, a crown of sparks, earth.
     *
     * @param scar whether glowing cracks stay in the ground for a while
     */
    public static void quake(Vec3 place, double power, boolean scar) {
        if (!RunicEffects.isNear(place)) {
            return;
        }
        flare(place.add(0.0D, 0.4D, 0.0D), 2.6D * power, VOLT, 7.0D, 1.0D);
        flare(place.add(0.0D, 0.3D, 0.0D), 1.2D * power, PURE, 4.0D, 1.0D);
        lights(place, 4.4D * power, VOLT, 13.0D, 0.95D);
        crown(place.add(0.0D, 0.05D, 0.0D), Tone.LIGHTNING, (int) Math.round(64.0D * power), 2.7D * power, 0.85D, 0.3D, 0.045D, 1.05D * power, 11.0D);
        lumps(place, (int) Math.round(9.0D * power), 0.24D, 0.34D * Math.sqrt(power), 0.13D, 0.3D, earthAt(place));
        stones(place, (int) Math.round(9.0D * power), 0.16D * power);
        puffs(place, (int) Math.round(8.0D * power), 0.16D * power);
        windRing(place.add(0.0D, 0.12D, 0.0D), UP, 0.4D, 3.2D * power, 8.0D, 0.0D, VOLT);
        arcs(place, (int) Math.round(7.0D * power), 2.4D * power, 9.0D, 0.035D);
        if (scar) {
            scar(place, 1.5D * power, 60.0D);
        }
    }

    /** Cracks in the ground that go on glowing for a while. */
    public static void scar(Vec3 place, double radius, double life) {
        int count = many(5.0D + 2.2D * radius);
        Vec3[][] cracks = new Vec3[count][7];
        for (int i = 0; i < count; i++) {
            double angle = (i + 0.7D * some()) / count * Mth.TWO_PI;
            double far = radius * (0.55D + 0.6D * some());
            for (int k = 0; k < cracks[i].length; k++) {
                double part = k / 6.0D;
                cracks[i][k] = RunicEffects.onGround(place.add(around(angle + 0.24D * both() * Math.min(1.0D, 3.0D * part)).scale(far * (0.12D + 0.88D * part)))).add(0.0D, 0.03D, 0.0D);
            }
        }
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            for (int i = 0; i < count; i++) {
                double strong = Math.pow(1.0D - part, 1.6D) * (0.65D + 0.35D * Math.sin(canvas.now() * 0.7D + 2.0D * i));
                canvas.ribbon(cracks[i], 0.030D, 0x2B8FE0, 0.55D * strong, true);
                canvas.ribbon(cracks[i], 0.013D, VOLT, 0.9D * strong, true);
            }
        });
    }

    /** What a {@link Wave} of lightning looks like: a faint wave of light with bolts all along its front. */
    static void wave(Vec3 middle, Vec3 ahead, Wave.Shape shape, double height) {
        Shapes.wave(middle, ahead, shape, Tone.LIGHTNING, 0.75D * height, 0.0D, 1.0D, 0.42D, 5);
        double life = (shape.far() - shape.from()) / shape.speed() + 3.0D;
        boolean whole = shape.half() >= 179.0D;
        double start = Mth.atan2(ahead.x, ahead.z);
        long seed = random().nextLong();
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double radius = shape.from() + shape.speed() * age;
            double power = Curves.smooth(3.0D * (1.0D - part));
            int count = (int) Math.round((whole ? 10.0D : 5.0D) + radius * (whole ? 2.6D : 1.1D));
            Vec3[] front = new Vec3[count + 1];
            for (int i = 0; i <= count; i++) {
                double angle = start + ((double) i / count * 2.0D - 1.0D) * shape.half() * Mth.DEG_TO_RAD;
                front[i] = canvas.ground(middle.add(new Vec3(Math.sin(angle), 0.0D, Math.cos(angle)).scale(radius)), middle.y).add(0.0D, 0.10D, 0.0D);
            }
            for (int i = 0; i < count; i++) {
                long bolt = shape(canvas, seed) + i * 131L;
                bolt(canvas, front[i], front[i + 1], bolt, 0.050D, power);
                Vec3 out = front[i].subtract(middle).multiply(1.0D, 0.0D, 1.0D).normalize();
                if (chance(bolt + 1) < 0.75D) {
                    bolt(canvas, front[i], front[i].lerp(front[i + 1], chance(bolt + 2)).subtract(out.scale(0.25D + 0.5D * chance(bolt + 4))).add(0.0D, height * (0.45D + 0.85D * chance(bolt + 5)), 0.0D), bolt + 6, 0.042D, power);
                }
                if (chance(bolt + 7) < 0.30D) {
                    bolt(canvas, front[i], canvas.ground(front[i].subtract(out.scale(Math.min(radius - 0.2D, 1.3D + 1.2D * chance(bolt + 8)))), middle.y).add(0.0D, 0.05D, 0.0D), bolt + 9, 0.024D, 0.8D * power);
                }
            }
        });
    }

    /**
     * Dark clouds that turn above a place, with a glow in them now and then.
     *
     * @param below gives {@code null} as soon as there is no reason for them any more
     */
    static void clouds(Supplier<Vec3> below, double radius, double high, int life) {
        RunicEffects.every(life, age -> {
            Vec3 place = below.get();
            if (place == null || !RunicEffects.isNear(place)) {
                return;
            }
            for (int i = 0; i < many(age < 8 ? 9.0D : 4.0D); i++) {
                Vec3 out = around(some() * Mth.TWO_PI).scale(radius * (0.25D + 0.85D * Math.sqrt(some())));
                FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), place.add(out).add(0.0D, high + 0.65D * both(), 0.0D), new Vec3(-out.z, 0.0D, out.x).scale(0.03D), 9.0F);
            }
            if (age > 6 && some() < 0.2D) {
                Vec3 inside = place.add(around(some() * Mth.TWO_PI).scale(radius * 0.6D)).add(0.0D, high - 0.3D, 0.0D);
                Vec3 end = inside.add(2.0D * both(), -0.6D, 2.0D * both());
                long seed = random().nextLong();
                RunicEffects.light(3.0D, 0.0D, (canvas, over, part) -> bolt(canvas, inside, end, shape(canvas, seed), 0.05D, 1.0D - part));
                flare(inside, 2.6D, VOLT, 4.0D, 0.5D);
            }
        });
    }

}
