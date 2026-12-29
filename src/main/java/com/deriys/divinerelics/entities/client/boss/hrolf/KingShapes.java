package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.IntFunction;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.any;
import static com.deriys.divinerelics.entities.client.runic.Shapes.around;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.many;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/**
 * The shapes that King Hrolf's attacks are made of: flashes, sparks and smoke, walls of light that run outwards, his seal, antlers out of the ground, souls, flames. Each is called once and knows
 * by itself how it goes on.
 */
@OnlyIn(Dist.CLIENT)
final class KingShapes {
    /** The runes of his seal: lines from 0 to 1 to the right and up. */
    private static final double[][][] RUNES = {{{0.0D, 0.0D}, {0.0D, 1.0D}, {0.5D, 0.72D}, {0.0D, 0.45D}, {0.5D, 0.0D}}, {{0.0D, 0.0D}, {0.0D, 1.0D}}, {{0.0D, 0.0D}, {0.0D, 1.0D}, {0.5D, 0.7D}},
            {{0.0D, 1.0D}, {0.0D, 0.0D}}, {{0.0D, 0.0D}, {0.0D, 1.0D}, {0.45D, 0.6D}}, {{0.25D, 0.0D}, {0.25D, 1.0D}, {0.5D, 0.75D}}};
    private static final int RUNES_IN_SEAL = 14;

    private KingShapes() {
    }

    /** What something looks like at a moment. */
    interface Look {
        /**
         * @param age  in ticks
         * @param part how much of its life is over, from 0 to 1
         */
        void draw(KingBrush brush, double age, double part);
    }

    static void light(double life, double late, Look look) {
        RunicEffects.light(life, late, (canvas, age, part) -> look.draw(new KingBrush(canvas), age, part));
    }

    /** Always the same for the same two numbers, between 0 and 1. */
    static double chance(double seed, double number) {
        return Mth.frac(Math.sin(seed * 127.1D + number * 311.7D + 0.5D) * 43758.5453D);
    }

    /** Fast at first, then slower and slower: from 0 to 1. */
    static double out(double part, double power) {
        return 1.0D - Math.pow(1.0D - part, power);
    }

    // ---------------------------------------------------------------- sparks and smoke

    /** Sparks that rise slowly. */
    static void glint(Vec3 place, int count, double wide, double up, KingLight light) {
        for (int i = 0; i < many(count); i++) {
            KingPieces.spark(place.add(any(wide)), new Vec3(0.02D * both(), up * (0.6D + 0.8D * some()), 0.02D * both()), light.color((int) (3.0D * some())), 8.0D + 8.0D * some(), 0.0D, 0.94D, 0.0D, 1.2D, 0.022D);
        }
    }

    static void glint(Vec3 place, int count, double wide, double up) {
        glint(place, count, wide, up, KingLight.KING);
    }

    /** One pointed spark. */
    static void bit(Vec3 place, Vec3 speed, double life, double drag, double gravity, double length, double width, KingLight light) {
        if (many(1.0D) > 0) {
            KingPieces.spark(place, speed, light.color((int) (3.0D * some())), life, 0.0D, drag, gravity, length, width);
        }
    }

    /** Sparks that fly apart around a point. */
    static void burst(Vec3 place, double radius, int count, KingLight light, Vec3 way, double life) {
        for (int i = 0; i < many(count); i++) {
            Vec3 out = any(1.0D).normalize().add(way.scale(0.55D * some())).normalize();
            double speed = radius * (0.55D + 0.6D * some()) * 0.38D;
            KingPieces.spark(place.add(out.scale(0.14D * radius)), out.scale(speed), light.color(i), life * (0.6D + 0.5D * some()), 0.0D, 0.62D, 0.004D, 1.6D, 0.030D + 0.022D * some());
            if (i % 2 == 1) {
                KingPieces.spark(place.add(out.scale(0.7D * radius)), out.scale(0.06D + 0.08D * some()), light.color(i), 9.0D + 9.0D * some(), 3.0D + 3.0D * some(), 0.9D, 0.02D, 1.0D, 0.026D);
            }
        }
    }

    /** Sparks that are drawn to a point. */
    static void drawIn(Vec3 place, KingLight light, int count, double far) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = any(1.0D).normalize();
            double from = far * (0.6D + 0.6D * some());
            KingPieces.spark(place.add(way.scale(from)), way.scale(-from / 8.0D), light.color(i), 8.0D, 0.0D, 1.0D, 0.0D, 2.2D, 0.022D);
        }
    }

    /**
     * What a cloud of his smoke is like.
     *
     * @param wide  how far apart its pieces begin
     * @param size  of each
     * @param up    how fast they rise
     * @param out   how fast they drift apart, or together if it is less than 0
     * @param life  in ticks
     * @param dense from 0 to 1
     * @param over  they come one after the other, within so many ticks
     */
    record Cloud(double wide, double size, double up, double out, double life, double dense, double over) {
        static final Cloud USUAL = new Cloud(0.5D, 0.24D, 0.026D, 0.02D, 16.0D, 0.62D, 2.0D);

        static Cloud of(double wide, double size) {
            return new Cloud(wide, size, USUAL.up, USUAL.out, USUAL.life, USUAL.dense, USUAL.over);
        }

        Cloud rises(double up) {
            return new Cloud(this.wide, this.size, up, this.out, this.life, this.dense, this.over);
        }

        Cloud spreads(double out) {
            return new Cloud(this.wide, this.size, this.up, out, this.life, this.dense, this.over);
        }

        Cloud lasts(double life) {
            return new Cloud(this.wide, this.size, this.up, this.out, life, this.dense, this.over);
        }
    }

    /** His smoke: soft, green, half see-through, rising. */
    static void smoke(Vec3 place, int count, Cloud cloud) {
        for (int i = 0; i < many(count * 1.6D); i++) {
            Vec3 off = new Vec3(both() * cloud.wide, both() * cloud.wide * 0.9D, both() * cloud.wide);
            Vec3 speed = new Vec3(off.x * cloud.out + both() * 0.006D, cloud.up * (0.5D + some()) + off.y * cloud.out * 0.5D, off.z * cloud.out + both() * 0.006D);
            KingPieces.puff(place.add(off), speed, cloud.size * (0.85D + 0.8D * some()), cloud.dense, cloud.life * (0.7D + 0.7D * some()), some() * cloud.over);
        }
    }

    // ---------------------------------------------------------------- light

    static void flash(Vec3 place, double size, double strong, double life, KingLight light) {
        light(life, 0.0D, (brush, age, part) -> brush.haze(place, size * (0.6D + 0.5D * out(part, 2.0D)), strong * Math.pow(1.0D - part, 1.2D), light));
    }

    static void flash(Vec3 place, double size, double strong, double life) {
        flash(place, size, strong, life, KingLight.KING);
    }

    /** Light that flares up on the ground. */
    static void shines(Vec3 ground, double radius, double strong, double life, KingLight light) {
        light(life, 0.0D, (brush, age, part) -> brush.field(ground, radius * (0.6D + 0.4D * out(part, 3.0D)), strong * Math.pow(1.0D - part, 1.2D), light));
    }

    /** A blow that lands on somebody or something. */
    static void hit(Vec3 place, double strong, KingLight light) {
        flash(place, 0.75D * strong, 0.9D, 4.0D, light);
        light(3.0D, 0.0D, (brush, age, part) -> {
            Vec3 a = brush.canvas().view.left.scale(0.75D * strong * (1.0D - 0.5D * part));
            Vec3 b = brush.canvas().view.up.scale(0.75D * strong * (1.0D - 0.5D * part));
            for (Vec3 way : new Vec3[]{a, a.reverse(), b, b.reverse()}) {
                brush.needle(place, place.add(way), 0.06D * strong * (1.0D - part), 1.0D, light.core());
            }
        });
        burst(place, strong, (int) Math.round(14.0D * strong), light, new Vec3(0.0D, 0.4D, 0.0D), 7.0D);
        RunicEffects.shake(place, 0.5D * strong);
    }

    // ---------------------------------------------------------------- the ground

    /** Dust that rolls away from a place on the ground. */
    static void dust(Vec3 ground, double much) {
        Shapes.stones(ground, (int) Math.round(11.0D * much), 0.14D * Math.sqrt(much));
        Shapes.puffs(ground, (int) Math.round(9.0D * much), 0.15D * Math.sqrt(much));
    }

    /** Lumps of whatever the ground is made of. */
    static void rubble(Vec3 ground, int count, double size, double up, double out) {
        Shapes.lumps(ground, count, size, up, out, 0.6D, Shapes.earthAt(ground));
    }

    /** A clear ring that runs outwards over the ground. */
    static void ring(Vec3 middle, double from, double to, double life, KingLight light, double width, double strong) {
        light(life, 0.0D, (brush, age, part) -> brush.line(brush.circle(middle, Mth.lerp(out(part, 1.8D), from, to), 48, 0.05D), width, strong * Math.pow(1.0D - part, 0.8D), light));
    }

    /** A jagged ring that creeps outwards. */
    static void jaggedRing(Vec3 middle, double from, double to, double life, KingLight light) {
        double seed = some() * 90.0D;
        light(life, 0.0D, (brush, age, part) -> {
            double radius = Mth.lerp(part, from, to);
            double beat = Math.floor(brush.canvas().now() / 2.0D) * 0.31D + seed;
            Vec3[] way = new Vec3[45];
            for (int i = 0; i < 44; i++) {
                double far = radius * (1.0D + 0.10D * (chance(beat, i) - 0.5D) + 0.05D * (chance(seed, i + 60) - 0.5D));
                way[i] = brush.onGround(middle.add(around(Mth.TWO_PI * i / 44.0D).scale(far)), middle.y, 0.06D + 0.10D * chance(beat, i + 90));
            }
            way[44] = way[0];
            brush.line(way, 0.035D, 1.0D - part * part, light);
        });
    }

    /** A low wall of light that runs outwards, ragged at its top. */
    static void wall(Vec3 middle, double from, double to, double height, double life, KingLight light, double strong, double late) {
        double seed = some() * 90.0D;
        light(life, late, (brush, age, part) -> {
            double radius = Mth.lerp(out(part, 1.7D), from, to);
            int corners = Mth.clamp((int) Math.round(radius * 9.0D), 32, 90);
            double high = height * Math.pow(1.0D - part, 0.7D) * Math.min(1.0D, 0.4D + age / 2.0D);
            double alpha = strong * Math.pow(1.0D - part, 0.6D);
            double beat = Math.floor(brush.canvas().now() / 2.0D);
            Vec3[] foot = brush.circle(middle, radius, corners, 0.03D);
            Vec3 lastWaist = null;
            Vec3 lastTop = null;
            for (int i = 0; i <= corners; i++) {
                double top = high * (0.45D + 0.75D * chance(Math.floor((i % corners) / 2.0D) + seed, beat));
                Vec3 out = around(Mth.TWO_PI * (i % corners) / corners);
                Vec3 waist = foot[i].add(out.scale(0.05D)).add(0.0D, top * 0.45D, 0.0D);
                Vec3 end = foot[i].add(out.scale(0.14D)).add(0.0D, top, 0.0D);
                if (i > 0 && Math.abs(foot[i].y - foot[i - 1].y) < 1.1D) {
                    brush.face(foot[i - 1], lastWaist, waist, foot[i], light.bright(), 0.9D * alpha, 0.6D * alpha, 0.6D * alpha, 0.9D * alpha);
                    brush.face(lastWaist, lastTop, end, waist, light.deep(), 0.6D * alpha, 0.0D, 0.0D, 0.6D * alpha);
                }
                lastWaist = waist;
                lastTop = end;
            }
            brush.line(foot, 0.055D, alpha, light);
            brush.field(middle, radius + 0.6D, 0.35D * alpha, light);
        });
    }

    static void wall(Vec3 middle, double from, double to, double height, double life) {
        wall(middle, from, to, height, life, KingLight.KING, 1.0D, 0.0D);
    }

    /** A heavy blow into the ground: light, a crown of sparks, lumps of what the ground is made of, dust, smoke. */
    static void thud(Vec3 ground, double strong) {
        double root = Math.sqrt(strong);
        RunicEffects.shake(ground, strong);
        flash(ground.add(0.0D, 0.45D, 0.0D), 1.5D * strong, 1.0D, 5.0D);
        shines(ground, 4.5D * strong, 1.0D, 14.0D, KingLight.KING);
        for (int i = 0; i < many(18.0D * strong); i++) {
            Vec3 out = around(some() * Mth.TWO_PI);
            double steep = 0.35D + some();
            Vec3 way = out.scale(Math.cos(steep)).add(0.0D, Math.sin(steep), 0.0D);
            bit(ground.add(out.scale(0.4D)).add(0.0D, 0.05D, 0.0D), way.scale((0.42D + 0.42D * some()) * root), 8.0D + 7.0D * some(), 0.78D, 0.012D, 2.0D, 0.036D + 0.03D * some(), KingLight.KING);
        }
        rubble(ground, (int) Math.round(7.0D * strong), 0.24D * root, 0.33D * root, 0.13D * root);
        Shapes.stones(ground, (int) Math.round(5.0D * strong), 0.15D * root);
        dust(ground, strong);
        jaggedRing(ground, 0.4D, 2.9D * strong, 18.0D, KingLight.KING);
        ring(ground, 0.5D, 3.6D * strong, 11.0D, KingLight.KING, 0.08D, 0.8D);
        smoke(ground.add(0.0D, 0.25D, 0.0D), 12, new Cloud(0.8D * strong, 0.26D, 0.035D, 0.10D, 16.0D, 0.5D, 2.0D));
    }

    /**
     * His seal on the ground: rings and runes. It draws itself, glows up at the end, and fades.
     *
     * @param lasts until the blow it belongs to
     * @param after so many ticks later nothing of it is left
     * @param alive as long as this is so. If he is brought down before, it is gone
     */
    static void seal(Supplier<Vec3> middle, double radius, double lasts, double after, double strong, Supplier<Boolean> alive) {
        light(lasts + after, 0.0D, (brush, age, part) -> {
            if (age < lasts && !alive.get()) {
                return;
            }
            Vec3 ground = middle.get();
            double grown = age / lasts;
            double bright = strong * (grown < 1.0D ? 0.35D + 0.65D * grown : Math.pow(1.0D - (age - lasts) / after, 1.4D));
            double drawn = Curves.smooth(grown * 1.5D);
            double root = Math.sqrt(radius);
            for (int i = 0; i < RUNES_IN_SEAL && (double) i / RUNES_IN_SEAL <= drawn; i++) {
                double[][] rune = RUNES[i % RUNES.length];
                Vec3[] way = new Vec3[rune.length];
                for (int j = 0; j < way.length; j++) {
                    double angle = Mth.TWO_PI * i / RUNES_IN_SEAL + (rune[j][0] - 0.2D) * 0.16D;
                    way[j] = brush.onGround(ground.add(around(angle).scale(radius * (0.72D + 0.15D * rune[j][1]))), ground.y, 0.05D);
                }
                brush.line(way, 0.026D * root, bright, KingLight.KING);
            }
            for (double ring : new double[]{1.0D, 0.90D, 0.68D}) {
                int corners = (int) (48.0D * drawn);
                Vec3[] way = new Vec3[corners + 1];
                for (int j = 0; j <= corners; j++) {
                    way[j] = brush.onGround(ground.add(around(Mth.TWO_PI * j / 48.0D).scale(radius * ring)), ground.y, 0.05D);
                }
                brush.line(way, (ring == 1.0D ? 0.05D : 0.025D) * root, bright, KingLight.KING);
            }
            brush.field(ground, radius * 1.25D, 0.45D * bright, KingLight.KING);
        });
    }

    /** Antlers of light that shoot up out of the ground in a ring and sink back. */
    static void antlers(Vec3 middle, double radius, int count, double height, double life) {
        for (int i = 0; i < count; i++) {
            Vec3 out = around((i + 0.35D * both()) / count * Mth.TWO_PI);
            Vec3 side = new Vec3(-out.z, 0.0D, out.x);
            Vec3 foot = middle.add(out.scale(radius * (0.86D + 0.2D * some())));
            double high = height * (0.7D + 0.6D * some());
            double seed = some() * 9.0D;
            double root = Math.sqrt(height);
            light(life * (0.8D + 0.4D * some()), some() * 1.2D, (brush, age, part) -> {
                double grown = Math.min(1.0D, 0.2D + age / 2.2D) * (1.0D - Curves.smooth((part - 0.55D) / 0.45D));
                double strong = Math.pow(1.0D - part, 0.4D);
                if (grown < 0.05D) {
                    return;
                }
                Vec3[] stem = new Vec3[5];
                for (int j = 0; j < stem.length; j++) {
                    double up = 0.25D * j;
                    stem[j] = tine(foot, out, side, high, up * grown, 0.0D, 0.05D * Math.sin(up * 4.0D + seed));
                }
                brush.line(stem, 0.085D * root, at -> strong, KingLight.KING, 0.12D);
                brush.line(new Vec3[]{tine(foot, out, side, high, 0.42D * grown, 0.0D, 0.0D), tine(foot, out, side, high, 0.62D * grown, 0.10D, 0.20D * grown)}, 0.05D * root, at -> strong, KingLight.KING, 0.1D);
                brush.line(new Vec3[]{tine(foot, out, side, high, 0.62D * grown, 0.0D, 0.0D), tine(foot, out, side, high, 0.88D * grown, -0.02D, -0.20D * grown)}, 0.045D * root, at -> strong, KingLight.KING, 0.1D);
            });
        }
    }

    private static Vec3 tine(Vec3 foot, Vec3 out, Vec3 side, double high, double up, double farther, double aside) {
        return foot.add(0.0D, up * high, 0.0D).add(out.scale((0.30D * up + farther) * high * 0.8D)).add(side.scale(aside * high));
    }

    // ---------------------------------------------------------------- what he is made of

    /** One of the souls he is made of: a pale head with two dark eyes, and a tail. */
    static void soul(Vec3 place, Vec3 speed, double life, double size, double late) {
        double seed = some() * 9.0D;
        Vec3 side = new Vec3(speed.z + 0.01D, 0.0D, -speed.x).normalize();
        light(life, late, (brush, age, part) -> {
            double strong = Math.min(1.0D, age / 3.0D) * Math.pow(1.0D - part, 0.7D);
            Vec3[] way = new Vec3[9];
            for (int i = 0; i < way.length; i++) {
                double then = Math.max(0.0D, age - i * 1.05D);
                way[i] = place.add(speed.scale(then)).add(side.scale(0.22D * size * Math.sin(then * 0.42D + seed) * Math.min(1.0D, then / 6.0D)));
            }
            brush.line(way, 0.085D * size, at -> strong * Math.pow(1.0D - at, 1.2D), KingLight.KING, 0.1D);
            brush.haze(way[0], 0.30D * size, 0.8D * strong, KingLight.KING);
            Canvas canvas = brush.canvas();
            if (!canvas.view.firstPerson || way[0].distanceTo(canvas.view.eye) > 1.5D) {
                for (int eye = -1; eye <= 1; eye += 2) {
                    Vec3 middle = way[0].add(canvas.view.left.scale(eye * 0.055D * size)).add(canvas.view.up.scale(0.02D * size)).subtract(canvas.view.ahead.scale(0.05D));
                    Vec3 a = canvas.view.left.scale(0.026D * size);
                    Vec3 b = canvas.view.up.scale(0.026D * size);
                    brush.face(middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), 0x031F12, strong, strong, strong, strong);
                }
            }
        });
    }

    /** Tongues of fire on the ground. */
    static void flames(IntFunction<Vec3> where, int count, double height, double life, KingLight light, double over) {
        for (int i = 0; i < many(count); i++) {
            Vec3 foot = where.apply(i);
            double tall = height * (0.6D + 0.8D * some());
            double seed = some() * 99.0D;
            boolean shines = i % 3 == 0;
            light(life * (0.6D + 0.6D * some()), some() * over, (brush, age, part) -> {
                double beat = Math.floor(brush.canvas().now() / 2.0D);
                double high = tall * Math.min(1.0D, age / 2.5D) * Math.pow(1.0D - part, 0.6D) * (0.75D + 0.5D * chance(beat, seed));
                if (high < 0.05D) {
                    return;
                }
                double bends = 0.2D * tall * (chance(beat + 7.0D, seed) - 0.5D);
                double wide = 0.15D * Math.sqrt(tall);
                double strong = Math.sqrt(1.0D - part);
                Vec3 left = brush.canvas().view.left.multiply(1.0D, 0.0D, 1.0D).normalize();
                Vec3 base = foot.add(0.0D, 0.02D, 0.0D);
                tongue(brush, base, left, high, bends, wide, 1.0D, 1.0D, light.deep(), 0.75D * strong);
                tongue(brush, base, left, high, bends, wide, 0.62D, 0.72D, light.bright(), 0.9D * strong);
                tongue(brush, base, left, high, bends, wide, 0.30D, 0.40D, light.core(), 0.8D * strong);
                if (shines) {
                    brush.field(foot, 0.7D, 0.35D * (1.0D - part), light);
                }
            });
        }
    }

    private static void tongue(KingBrush brush, Vec3 base, Vec3 left, double high, double bends, double wide, double part, double tall, int color, double strong) {
        Vec3 foot = left.scale(wide * 0.7D * part);
        Vec3 waist = base.add(left.scale(bends * 0.32D * tall)).add(0.0D, high * 0.32D * tall, 0.0D);
        Vec3 belly = left.scale(wide * part);
        Vec3 top = base.add(left.scale(bends * tall)).add(0.0D, high * tall, 0.0D);
        brush.face(base.subtract(foot), base.add(foot), waist.add(belly), waist.subtract(belly), color, strong, strong, strong, strong);
        brush.face(waist.subtract(belly), waist.add(belly), top, top, color, strong, strong, strong, strong);
    }

    // ---------------------------------------------------------------- blows

    /**
     * A crescent that lets go of the blade and flies on.
     *
     * @param way   where it flies
     * @param along its length
     */
    static void crescent(Vec3 place, Vec3 way, Vec3 along, double radius, double far, double life) {
        Vec3 ahead = way.normalize();
        Vec3 aside = along.normalize();
        KingLight light = KingLight.KING;
        light(life, 0.0D, (brush, age, part) -> {
            Vec3 middle = place.add(ahead.scale(far * out(part, 1.8D)));
            double strong = Math.pow(1.0D - part, 0.8D);
            double grown = radius * (1.0D + 0.35D * part);
            Vec3[] outer = new Vec3[19];
            Vec3 inner = null;
            for (int i = 0; i < outer.length; i++) {
                double angle = (i / 18.0D - 0.5D) * 2.3D;
                double broad = Math.pow(Math.max(0.0D, Math.cos(angle / 2.3D * Math.PI)), 0.8D);
                outer[i] = middle.add(aside.scale(Math.sin(angle) * grown)).add(ahead.scale((Math.cos(angle) - 1.0D) * grown * 0.8D));
                Vec3 now = outer[i].subtract(ahead.scale(0.55D * broad * (1.0D + 0.35D * part)));
                if (i > 0) {
                    brush.face(inner, outer[i - 1], outer[i], now, light.bright(), 0.0D, 0.75D * strong, 0.75D * strong, 0.0D);
                }
                inner = now;
            }
            brush.line(outer, 0.06D, at -> strong * Math.pow(Math.sin(Mth.clamp(at, 0.05D, 0.95D) * Math.PI), 0.6D), light, 1.0D);
        });
    }

    /** Rings that run ahead of a blow, one after the other, wider and wider. */
    static void pushRings(Vec3 place, Vec3 way, double far, double radius, KingLight light, int count) {
        Vec3 ahead = way.normalize();
        Vec3[] axes = Shapes.across(ahead);
        for (int i = 0; i < count; i++) {
            double goes = far * (i + 0.5D) / count;
            double wide = radius * (0.35D + 0.65D * (i + 1.0D) / count);
            light(8.0D, i * 1.1D, (brush, age, part) -> {
                Vec3 middle = place.add(ahead.scale(goes * out(part, 2.0D)));
                double now = wide * out(part, 2.2D);
                Vec3[] ring = new Vec3[33];
                for (int j = 0; j < ring.length; j++) {
                    double angle = Mth.TWO_PI * j / 32.0D;
                    ring[j] = middle.add(axes[0].scale(Math.cos(angle) * now)).add(axes[1].scale(Math.sin(angle) * now));
                }
                brush.line(ring, 0.075D * (1.0D - 0.6D * part), Math.pow(1.0D - part, 0.7D), light);
            });
        }
    }

    /** Air that is dragged around with him. It turns the way he does, to his right. */
    static void whirl(Supplier<Vec3> middle, double lasts, double radius, double height, double strong, Supplier<Boolean> alive) {
        double[][] threads = new double[7][];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new double[]{some() * Mth.TWO_PI, 0.7D + 0.35D * some(), some()};
        }
        light(lasts, 0.0D, (brush, age, part) -> {
            if (!alive.get()) {
                return;
            }
            Vec3 ground = middle.get();
            double now = strong * Curves.smooth(part * 4.0D) * Curves.smooth((1.0D - part) * 4.0D);
            for (int i = 0; i < threads.length; i++) {
                double head = threads[i][0] + age * (0.62D + 0.16D * (i / 7.0D));
                Vec3[] way = new Vec3[10];
                for (int j = 0; j < way.length; j++) {
                    double angle = head - j * 0.13D;
                    double far = radius * threads[i][1] * (1.0D - 0.02D * j);
                    way[j] = ground.add(-Math.sin(angle) * far, 0.10D + height * threads[i][2] * (0.9D + 0.02D * j), Math.cos(angle) * far);
                }
                brush.line(way, 0.045D, at -> now * (1.0D - at), KingLight.KING, 0.2D);
            }
        });
    }

    /** A shout: rings of air out of his mouth. */
    static void shout(Vec3 mouth, Vec3 way, double strong) {
        for (int i = 0; i < 3; i++) {
            Shapes.windRing(mouth.add(way.scale(0.3D * i)), way.normalize(), 0.15D, 1.5D * strong, 9.0D, 2.0D * i, KingLight.KING.bright());
        }
        RunicEffects.shake(mouth, 0.5D * strong);
    }

    // ---------------------------------------------------------------- lightning

    /** A jagged way from one place to another. */
    static Vec3[] jagged(Vec3 from, Vec3 to, double seed, double wild) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.05D) {
            return new Vec3[]{from, to};
        }
        int count = Mth.clamp((int) Math.ceil(length / 0.32D), 3, 30);
        Vec3[] axes = Shapes.across(way.scale(1.0D / length));
        Vec3[] points = new Vec3[count + 1];
        points[0] = from;
        points[count] = to;
        for (int i = 1; i < count; i++) {
            double part = (double) i / count;
            double much = wild * Math.min(2.0D, length) * (0.45D + Math.sin(Math.PI * part)) * 1.5D;
            points[i] = from.add(way.scale(part)).add(axes[0].scale(much * (chance(seed, i * 3) + chance(seed + 3.7D, i * 3) - 1.0D)))
                    .add(axes[1].scale(much * (chance(seed, i * 3 + 1) + chance(seed + 3.7D, i * 3 + 1) - 1.0D)));
        }
        return points;
    }

    /** Lightning out of the sky that covers what is behind it. */
    static void bolt(Vec3 from, Vec3 to, double life, double width) {
        double seed = some() * 99.0D;
        light(life, 0.0D, (brush, age, part) -> {
            double now = seed + Math.floor(brush.canvas().now()) * 1.9D;
            double strong = Math.sqrt(1.0D - part);
            Vec3[] way = jagged(from, to, now, 0.14D);
            brush.line(way, width, at -> strong, KingLight.LIGHTNING, 0.7D);
            for (int i = 2; i < way.length - 1; i++) {
                if (chance(now + 9.0D, i) < 0.16D) {
                    Vec3 end = way[i].add((chance(now, i + 40) - 0.5D) * 2.4D, -1.2D * chance(now, i + 50), (chance(now, i + 60) - 0.5D) * 2.4D);
                    brush.line(jagged(way[i], end, now + i * 7.0D, 0.15D), width * 0.45D, at -> strong * 0.9D, KingLight.LIGHTNING, 0.2D);
                }
            }
        });
    }

    /** A little spark of lightning between two places that may move. */
    static void arc(Supplier<Vec3> from, Supplier<Vec3> to, double life, double width, double strong, KingLight light) {
        double seed = some() * 99.0D;
        light(life, 0.0D, (brush, age, part) -> brush.line(jagged(from.get(), to.get(), seed + Math.floor(brush.canvas().now()) * 3.1D, 0.12D), width, at -> strong * Math.sqrt(1.0D - part), light, 0.6D));
    }

    /** The ground there, or that height if there is none close to it. */
    static Vec3 below(Vec3 place, double height, int down) {
        ClientLevel level = Minecraft.getInstance().level;
        double ground = level == null ? GroundSurface.NONE : GroundSurface.nearest(level, place.x, place.z, height, 1, down);
        return new Vec3(place.x, Double.isInfinite(ground) ? height : ground, place.z);
    }

    /** Somewhere around a place. */
    static Vec3 nearby(Vec3 middle, double radius) {
        return middle.add(around(some() * Mth.TWO_PI).scale(radius * Math.sqrt(some())));
    }
}
