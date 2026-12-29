package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.entities.client.gauntlet.Bifrost;
import com.deriys.divinerelics.entities.client.gauntlet.BifrostBrush;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.runic.Shapes.UP;
import static com.deriys.divinerelics.entities.client.runic.Shapes.around;
import static com.deriys.divinerelics.entities.client.runic.Shapes.many;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** The light of the Bifrost that he draws out of the field and lets break out of him, with the colours and the brush of Heimdall's Gauntlet. */
@OnlyIn(Dist.CLIENT)
final class BifrostBurst {
    private static final int BANDS = 7;
    private static final double RADIUS = HrolfMoves.BIFROST_RADIUS;
    private static final KingLight[] TINTS = {KingLight.BIFROST, KingLight.BIFROST, KingLight.CYAN, KingLight.ROSE};

    private BifrostBurst() {
    }

    // ---------------------------------------------------------------- lines

    private static void hoop(BifrostBrush brush, Vec3 middle, Vec3 x, Vec3 y, double radius, double width, int color, double strong) {
        Vec3[] way = new Vec3[65];
        for (int i = 0; i < way.length; i++) {
            double angle = Mth.TWO_PI * i / 64.0D;
            way[i] = middle.add(x.scale(Math.cos(angle) * radius)).add(y.scale(Math.sin(angle) * radius));
        }
        brush.line(way, part -> width, part -> color, part -> strong);
    }

    /** A hairline ring, split into colours. */
    private static void splitRing(BifrostBrush brush, Vec3 middle, Vec3 x, Vec3 y, double radius, double width, double strong) {
        hoop(brush, middle, x, y, radius * 1.022D + 0.9D * width, width, Bifrost.hue(0.02D), 0.75D * strong);
        hoop(brush, middle, x, y, radius, width, Bifrost.pale(Bifrost.hue(0.4D), 0.45D), strong);
        hoop(brush, middle, x, y, radius * 0.978D - 0.9D * width, width, Bifrost.hue(1.0D), 0.7D * strong);
    }

    /** The same on the ground, following it. */
    private static void groundRing(KingBrush brush, Vec3 middle, double radius, double width, double strong) {
        BifrostBrush glass = BifrostBrush.inWorld(brush.canvas());
        double[][] parts = {{1.022D, 0.02D, 0.0D, 0.75D}, {1.0D, 0.4D, 0.45D, 1.0D}, {0.978D, 1.0D, 0.0D, 0.7D}};
        for (double[] part : parts) {
            int color = Bifrost.pale(Bifrost.hue(part[1]), part[2]);
            glass.line(brush.circle(middle, radius * part[0], 72, 0.06D), at -> width, at -> color, at -> strong * part[3]);
        }
    }

    /** A bridge of seven bands side by side from one place to another. {@code from} and {@code to} say which part of it is there. */
    private static void bridge(BifrostBrush brush, Vec3 start, Vec3 end, double high, double wide, double from, double to, double strong, double width, boolean lying) {
        if (to - from < 0.02D || strong < 0.03D) {
            return;
        }
        Vec3 way = end.subtract(start);
        Vec3 aside = Math.abs(way.normalize().y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : way.cross(UP).normalize();
        for (int band = 0; band < BANDS; band++) {
            double hue = (double) band / (BANDS - 1);
            Vec3[] line = new Vec3[23];
            for (int i = 0; i < line.length; i++) {
                double along = Mth.lerp(i / 22.0D, from, to);
                double bow = Math.sin(along * Math.PI);
                Vec3 off = lying ? aside.scale((0.5D - hue) * wide * (0.35D + 0.65D * Math.min(1.0D, along * 2.4D))) : UP.scale((0.5D - hue) * wide * bow);
                line[i] = start.add(way.scale(along)).add(0.0D, high * bow, 0.0D).add(off);
            }
            brush.line(line, at -> width * (0.45D + 0.55D * Math.sin(Math.min(1.0D, at * 1.5D + 0.1D) * Math.PI / 2.0D)), at -> Bifrost.pale(Bifrost.hue(0.02D + 0.88D * hue), 0.08D + 0.25D * at * at),
                    at -> strong * Curves.smooth(at * 5.0D + 0.15D) * (0.55D + 0.45D * at));
        }
    }

    // ---------------------------------------------------------------- he gathers it

    /** Two rings that stand round him while he gathers the light, turning slowly, never in an even beat. */
    static void halo(Supplier<Vec3> middle, double lasts, double radius, Supplier<Boolean> alive) {
        RunicEffects.light(lasts, 0.0D, (canvas, age, part) -> {
            if (!alive.get()) {
                return;
            }
            BifrostBrush brush = BifrostBrush.inWorld(canvas);
            double strong = Math.min(1.0D, age / 7.0D) * (1.0D - Curves.smooth((part - 0.93D) / 0.07D));
            double pull = 1.0D - 0.75D * Curves.smooth((part - 0.80D) / 0.20D);
            for (int i = 0; i < 2; i++) {
                double turned = age * (i == 0 ? 0.026D : -0.036D) + 0.7D * Math.sin(age * 0.031D + i * 5.0D);
                double tipped = (i == 0 ? 0.42D : 0.30D) + 0.10D * Math.sin(age * 0.05D + i * 2.0D);
                Vec3 x = new Vec3(Math.cos(turned), 0.0D, Math.sin(turned));
                Vec3 y = new Vec3(-Math.sin(turned) * Math.cos(tipped), Math.sin(tipped), Math.cos(turned) * Math.cos(tipped)).normalize();
                splitRing(brush, middle.get(), x, y, radius * (i == 0 ? 1.0D : 0.80D) * pull * (0.6D + 0.4D * strong), 0.027D, strong);
            }
        });
    }

    /** The light runs up to his hands from the edge, along the ground and up. */
    static void drawn(Vec3 ground, Supplier<Vec3> right, Supplier<Vec3> left, double lasts, Supplier<Boolean> alive) {
        KingShapes.light(lasts, 0.0D, (brush, age, part) -> {
            if (!alive.get()) {
                return;
            }
            groundRing(brush, ground, RADIUS * 0.93D * (1.0D - 0.86D * Curves.smooth((part - 0.72D) / 0.28D)), 0.034D, 0.9D * Math.min(1.0D, part * 5.0D));
            BifrostBrush glass = BifrostBrush.inWorld(brush.canvas());
            for (int i = 0; i < 6 && part <= 0.80D; i++) {
                double runs = Mth.frac(age * 0.045D + i / 6.0D);
                double angle = i / 6.0D * Mth.TWO_PI + 0.8D;
                Vec3 hand = (i % 2 == 0 ? right : left).get();
                Vec3[] way = new Vec3[17];
                for (int j = 0; j < way.length; j++) {
                    double along = runs * 1.35D - 0.35D * (1.0D - j / 16.0D);
                    if (along >= 0.0D && along <= 1.0D) {
                        double radius = RADIUS * 0.9D * Math.pow(1.0D - along, 1.15D);
                        way[j] = ground.add(around(angle + 1.7D * along).scale(radius)).add(0.0D, 0.05D, 0.0D).lerp(hand, Math.pow(along, 2.2D)).add(0.0D, 0.55D * Math.sin(along * Math.PI), 0.0D);
                    }
                }
                Vec3[] there = Arrays.stream(way).filter(Objects::nonNull).toArray(Vec3[]::new);
                if (there.length > 2) {
                    int color = Bifrost.hue(0.06D + 0.76D * i / 5.0D);
                    double strong = Math.min(1.0D, part * 6.0D);
                    glass.line(there, at -> 0.045D * at + 0.010D, at -> Bifrost.pale(color, 0.10D + 0.30D * at), at -> Math.min(1.0D, 0.15D + at) * strong);
                }
            }
        });
    }

    /** A bridge stands between his hands, and shuts right before it breaks out. */
    static void betweenHands(Supplier<Vec3> right, Supplier<Vec3> left, double lasts, Supplier<Boolean> alive) {
        RunicEffects.light(lasts, 0.0D, (canvas, age, part) -> {
            if (!alive.get()) {
                return;
            }
            BifrostBrush brush = BifrostBrush.inWorld(canvas);
            double shut = Curves.smooth((part - 0.70D) / 0.30D);
            double high = (2.35D + 0.15D * Math.sin(age * 0.12D)) * (1.0D - shut) * (0.4D + 0.6D * Math.min(1.0D, part * 4.0D));
            double run = Curves.smooth(part * 2.2D) * 0.5D;
            bridge(brush, right.get(), left.get(), high, 0.95D * (1.0D - 0.7D * shut), 0.0D, run, 1.0D - 0.3D * shut, 0.058D, false);
            bridge(brush, left.get(), right.get(), high, 0.95D * (1.0D - 0.7D * shut), 0.0D, run, 1.0D - 0.3D * shut, 0.058D, false);
        });
    }

    /** Small squares of light that come off and sink slowly. */
    static void flecks(Vec3 place, int count, double far, double life) {
        for (int i = 0; i < many(count); i++) {
            Vec3 way = Shapes.any(0.5D).add(0.0D, 0.14D, 0.0D).normalize().scale((0.05D + 0.15D * some()) * far);
            double size = 0.028D + 0.030D * some();
            int color = Bifrost.pale(Bifrost.hue(some()), 0.15D + 0.5D * some());
            double floor = place.y - 6.0D;
            KingShapes.light(life * (0.45D + 0.55D * some()), 1.6D * some(), (brush, age, part) -> {
                Vec3 now = place.add(way.scale((1.0D - Math.pow(0.82D, age)) / 0.18D)).subtract(0.0D, 0.0026D * age * age, 0.0D);
                now = brush.canvas().ground(now, now.y).y > now.y ? new Vec3(now.x, brush.canvas().ground(now, now.y).y + 0.04D, now.z) : now;
                BifrostBrush.inWorld(brush.canvas()).square(new Vec3(now.x, Math.max(floor, now.y), now.z), size * (part > 0.7D ? (1.0D - part) / 0.3D : 1.0D), color, 1.0D);
            });
        }
    }

    // ---------------------------------------------------------------- and it breaks out

    /** Bridges of light to all sides, one wave of seven bands over the ground, and glass that falls. */
    static void breaksOut(Vec3 heart, Vec3 ground) {
        KingShapes.light(6.0D, 0.0D, (brush, age, part) -> {
            brush.haze(heart, 2.55D * (0.6D + 0.7D * part), 0.95D * (1.0D - part), KingLight.BIFROST);
            BifrostBrush glass = BifrostBrush.inWorld(brush.canvas());
            glass.square(heart, 0.40D * (1.0D - part), 0xFFFFFF, 1.0D - part);
            Vec3 aside = brush.canvas().view.left.scale(4.3D * (0.4D + part));
            glass.line(new Vec3[]{heart.subtract(aside), heart, heart.add(aside)}, at -> 0.10D * (1.0D - Math.abs(at * 2.0D - 1.0D)), at -> Bifrost.pale(Bifrost.hue(0.2D), 0.6D),
                    at -> (1.0D - part) * (1.0D - 0.6D * Math.abs(at * 2.0D - 1.0D)));
        });
        for (int i = 0; i < 2; i++) {
            double far = i == 0 ? 4.8D : 3.6D;
            double strong = i == 0 ? 1.0D : 0.7D;
            RunicEffects.light(11.0D, 2.2D * i, (canvas, age, part) -> splitRing(BifrostBrush.inWorld(canvas), heart, canvas.view.left, canvas.view.up, Mth.lerp(KingShapes.out(part, 2.4D), 0.35D, far),
                    0.030D + 0.022D * (1.0D - part), strong * Math.min(1.0D, part * 8.0D) * Math.pow(1.0D - part, 1.1D)));
        }
        double turned = some() * Mth.TWO_PI;
        for (int i = 0; i < BANDS; i++) {
            Vec3 end = ground.add(around(turned + Mth.TWO_PI * i / BANDS).scale(RADIUS * (0.90D + 0.10D * some()))).add(0.0D, 0.06D, 0.0D);
            RunicEffects.light(15.0D, 0.25D * i, (canvas, age, part) -> bridge(BifrostBrush.inWorld(canvas), heart, end, 1.0D, 1.15D, Curves.smooth((age - 3.2D) / 9.0D), KingShapes.out(Math.min(1.0D, age / 4.2D), 2.0D),
                    0.95D * (1.0D - Curves.smooth((part - 0.55D) / 0.45D)), 0.040D, true));
        }
        KingShapes.light(15.0D, 0.0D, (brush, age, part) -> {
            double radius = Mth.lerp(KingShapes.out(part, 1.9D), 0.8D, RADIUS + 0.5D);
            double strong = Math.pow(1.0D - part, 0.7D) * Math.min(1.0D, age / 1.5D);
            BifrostBrush glass = BifrostBrush.inWorld(brush.canvas());
            for (int band = 0; band < BANDS; band++) {
                int color = Bifrost.pale(Bifrost.hue(0.02D + 0.88D * band / 6.0D), 0.10D);
                glass.line(brush.circle(ground, radius - 0.10D * band * (1.0D - part), 72, 0.07D + 0.21D * band * (1.0D - 0.65D * part)), at -> 0.044D * (1.0D - 0.4D * part), at -> color, at -> 0.95D * strong);
            }
        });
        KingShapes.wall(ground, 0.8D, RADIUS + 0.4D, 1.3D, 13.0D, KingLight.BIFROST, 0.55D, 0.0D);
        KingShapes.shines(ground, 10.5D, 1.0D, 20.0D, KingLight.BIFROST);
        shards(heart, ground, 30);
        for (int i = 0; i < 4; i++) {
            flecks(heart.add(Shapes.any(1.0D)), 12, 2.6D + 1.2D * i, 40.0D);
        }
        KingShapes.light(34.0D, 4.0D, (brush, age, part) -> groundRing(brush, ground, RADIUS * (0.985D + 0.015D * part), 0.020D, 0.75D * Math.pow(1.0D - part, 1.3D)));
    }

    /** Splinters of coloured light, long and flat, that fly out, stick in the ground and go out one by one. */
    private static void shards(Vec3 heart, Vec3 ground, int count) {
        int all = many(count);
        for (int i = 0; i < all; i++) {
            Vec3 out = around((i + some()) / all * Mth.TWO_PI);
            double steep = 0.10D + 0.55D * some();
            Vec3 lands = ground.add(out.scale(RADIUS * (0.35D + 0.65D * some()))).add(0.0D, 0.12D, 0.0D);
            KingLight light = some() < 0.55D ? KingLight.BIFROST : TINTS[1 + (int) (3.0D * some())];
            double length = 0.55D + 0.7D * some();
            double flies = 5.0D + 3.0D * some();
            double life = flies + 14.0D + 26.0D * some();
            double seed = some();
            Vec3 sticks = new Vec3(out.x * 0.5D, -1.0D, out.z * 0.5D).normalize();
            KingShapes.light(life, 0.0D, (brush, age, part) -> {
                if (age < flies) {
                    Vec3 now = flying(heart, lands, steep, age / flies);
                    splinter(brush, now, flying(heart, lands, steep, Math.min(1.0D, age / flies + 0.06D)).subtract(now).add(0.0D, 1.0E-4D, 0.0D).normalize(), length * 1.5D, 1.0D, light);
                } else {
                    double left = 1.0D - (age - flies) / (life - flies);
                    Vec3 foot = brush.onGround(lands, lands.y, 0.30D);
                    splinter(brush, foot, sticks, length, Math.pow(left, 0.7D) * (0.8D + 0.3D * KingShapes.chance(Math.floor(brush.canvas().now() / 2.0D), seed)), light);
                }
            });
        }
    }

    private static Vec3 flying(Vec3 from, Vec3 to, double steep, double part) {
        return from.lerp(to, part).add(0.0D, 1.3D * steep * 4.0D * part * (1.0D - part), 0.0D);
    }

    private static void splinter(KingBrush brush, Vec3 place, Vec3 way, double length, double strong, KingLight light) {
        Vec3 side = way.cross(place.subtract(brush.canvas().view.eye)).normalize().scale(0.10D);
        Vec3 tail = place.subtract(way.scale(length * 0.35D));
        Vec3 head = place.add(way.scale(length * 0.65D));
        brush.face(tail, place.add(side), head, place.subtract(side), light.bright(), 0.35D * strong, 0.8D * strong, 0.9D * strong, 0.8D * strong);
        brush.face(tail, place.add(side.scale(0.4D)), head, place.subtract(side.scale(0.4D)), light.core(), 0.2D * strong, 0.9D * strong, strong, 0.9D * strong);
    }
}
