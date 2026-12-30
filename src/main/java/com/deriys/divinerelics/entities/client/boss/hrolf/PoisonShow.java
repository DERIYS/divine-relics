package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.Cloud;
import com.deriys.divinerelics.entities.client.particle.GroundCracks;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Supplier;

import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.bit;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.glint;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.nearby;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.smoke;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.soul;
import static com.deriys.divinerelics.entities.client.boss.hrolf.KingShapes.wall;
import static com.deriys.divinerelics.entities.client.runic.Shapes.around;
import static com.deriys.divinerelics.entities.client.runic.Shapes.both;
import static com.deriys.divinerelics.entities.client.runic.Shapes.dust;
import static com.deriys.divinerelics.entities.client.runic.Shapes.some;

/** The pool of poison: how it spreads and seethes, and how it bursts out of the ground when the maul falls into it. */
@OnlyIn(Dist.CLIENT)
final class PoisonShow {
    private static final double RADIUS = HrolfMoves.POOL_RADIUS;

    private PoisonShow() {
    }

    /** All round him the ground turns to poison. */
    static void spreads(Vec3 ground, double lasts, Supplier<Boolean> alive) {
        KingPool.warns(ground, RADIUS, lasts, KingPool.POISON, 0.88D, true, alive);
        wall(ground, 0.3D, RADIUS, 0.5D, 7.0D);
        for (int i = 0; i < 22; i++) {
            Vec3 place = spot(ground, i, 22);
            RunicEffects.after(0.45D * place.distanceTo(ground), () -> smoke(below(place).add(0.0D, 0.15D, 0.0D), 1, Cloud.of(0.3D, 0.22D)));
        }
    }

    private static Vec3 below(Vec3 place) {
        return KingShapes.below(place, place.y, 3);
    }

    /** Places spread evenly over the pool. */
    private static Vec3 spot(Vec3 ground, int number, int count) {
        return ground.add(around((number + 0.5D) * 2.39996D).scale(RADIUS * 0.96D * Math.sqrt((number + 0.5D) / count)));
    }

    /** Little things that go on in it. The numbers say how likely each of them is. */
    static void seethes(Vec3 place, double glints, double smokes, double bubbles) {
        Vec3 ground = below(place).add(0.0D, 0.08D, 0.0D);
        if (some() < glints) {
            glint(ground, 1, 0.1D, 0.07D);
        }
        if (some() < smokes) {
            smoke(ground, 1, new Cloud(0.1D, 0.17D, 0.04D, 0.02D, 16.0D, 0.45D, 2.0D));
        }
        if (some() < bubbles) {
            bubble(ground);
        }
    }

    /** A bubble that swells on the poison and bursts. */
    private static void bubble(Vec3 place) {
        double radius = 0.10D + 0.14D * some();
        double life = 6.0D + 5.0D * some();
        KingShapes.light(life, 0.0D, (brush, age, part) -> {
            double grown = radius * Curves.smooth(part * 1.3D);
            for (double[] ring : new double[][]{{0.0D, 1.0D}, {0.55D, 0.82D}, {0.9D, 0.42D}}) {
                Vec3[] way = new Vec3[9];
                for (int i = 0; i < way.length; i++) {
                    way[i] = place.add(around(Mth.TWO_PI * i / 8.0D).scale(grown * ring[1])).add(0.0D, grown * ring[0], 0.0D);
                }
                brush.line(way, 0.022D, 0.8D, KingLight.KING);
            }
        });
        RunicEffects.after(life, () -> glint(place.add(0.0D, radius, 0.0D), 2, radius, 0.06D));
    }

    /** Poison that shoots up out of the ground and falls back. */
    private static void jet(Vec3 place, double height, double width) {
        double x = 0.35D * both();
        double z = 0.35D * both();
        KingShapes.light(9.0D, 0.0D, (brush, age, part) -> {
            double rise = Math.min(0.5D, part * 1.5D + 0.08D);
            double high = height * 4.0D * rise * (1.0D - rise) * (1.0D - Curves.smooth((part - 0.45D) / 0.55D));
            Vec3[] way = new Vec3[6];
            for (int i = 0; i < way.length; i++) {
                double up = i / 5.0D;
                way[i] = place.add(x * up * up * high, 0.04D + high * up, z * up * up * high);
            }
            brush.line(way, width * (1.0D - 0.4D * part), at -> (1.0D - 0.55D * at) * Math.sqrt(1.0D - part), KingLight.KING, 0.15D);
        });
    }

    /** After how many ticks the wave of jets has run so far from the middle. */
    private static double arrives(double far) {
        return 0.4D + 0.62D * far;
    }

    /** The maul falls into it: a wave of jets runs outwards, and then it dries up. */
    static void bursts(Vec3 ground, Vec3 maul, int stays, Supplier<Boolean> alive) {
        double radius = RADIUS;
        KingPool.dries(ground, stays, alive);
        KingShapes.thud(maul, 1.6D);
        GroundCracks.open(maul, 3.4D, 8, KingLight.KING.bright());
        for (int i = 0; i < 9; i++) {
            Vec3 place = ground.add(around(i * 2.4D + 0.5D).scale(radius * (i % 2 == 1 ? 0.78D : 0.50D)));
            RunicEffects.after(arrives(place.distanceTo(ground)), () -> GroundCracks.open(below(place), 1.3D + 0.5D * some(), 6, KingLight.KING.bright()));
        }
        wall(ground, 1.2D, radius + 0.9D, 2.4D, 16.0D, KingLight.CREST, 1.0D, 0.0D);
        wall(ground, 0.6D, radius * 0.6D, 1.1D, 11.0D, KingLight.KING, 0.8D, 3.0D);
        KingShapes.jaggedRing(ground, 1.0D, radius, 18.0D);
        KingShapes.shines(ground, radius + 2.0D, 0.8D, 14.0D, KingLight.KING);
        for (int i = 0; i < 8; i++) {
            Vec3 out = around(i / 8.0D * Mth.TWO_PI + 0.2D);
            soul(ground.add(out.scale(2.4D)).add(0.0D, 0.2D, 0.0D), out.scale(0.14D).add(0.0D, 0.10D, 0.0D), 20.0D + 6.0D * some(), 1.1D, 3.0D * some());
        }
        for (int i = 0; i < 34; i++) { // a wave of jets runs outwards
            Vec3 place = spot(ground, i, 34);
            double far = place.distanceTo(ground);
            double strong = 1.0D - 0.35D * far / radius;
            RunicEffects.after(arrives(far) + 1.2D * some(), () -> {
                Vec3 foot = below(place);
                smoke(foot.add(0.0D, 0.35D, 0.0D), 2, Cloud.of(0.3D, 0.28D * strong).rises(0.07D).lasts(15.0D));
                for (int j = 0; j < 2; j++) {
                    bit(foot, new Vec3(0.06D * both(), (0.24D + 0.24D * some()) * strong, 0.06D * both()), 9.0D, 0.95D, 0.013D, 2.2D, 0.034D, KingLight.KING);
                }
                jet(foot, (1.5D + 1.5D * some()) * strong, 0.13D * strong);
            });
        }
        for (double part : new double[]{0.34D, 0.62D, 0.9D}) {
            RunicEffects.after(arrives(radius * part), () -> {
                int count = (int) Math.round(5.0D + 9.0D * part);
                for (int i = 0; i < count; i++) {
                    Vec3 place = below(ground.add(around((i + 0.5D * some()) / count * Mth.TWO_PI).scale(radius * part)));
                    Shapes.rubble(place, 1, 0.26D, 0.34D * (1.15D - 0.4D * part), 0.05D);
                    if (i % 2 == 1) {
                        dust(place, 0.5D);
                    }
                }
            });
        }
        RunicEffects.every(Math.max(1, stays - 6), age -> {
            if (alive.get()) {
                seethes(nearby(ground, radius * 0.92D), 0.4D, 0.35D, 0.25D);
            }
        });
    }
}
