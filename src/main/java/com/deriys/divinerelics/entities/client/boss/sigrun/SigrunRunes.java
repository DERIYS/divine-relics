package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * Her sign on the ground: the rune of victory, cut twice into one staff, in a ring of eight small runes that read "valkyrja". Her name means "rune of victory". It is drawn as if by a hand, stroke after
 * stroke, burns, and dims to embers.
 */
@OnlyIn(Dist.CLIENT)
final class SigrunRunes {
    /** So high above the ground it lies. */
    private static final double ABOVE = 0.05D;
    /** Strokes in a box one high: x sideways, y upwards, from one end to the other. */
    private static final double[][] VICTORY = {{0.0D, -0.50D, 0.0D, 0.54D}, {0.0D, 0.54D, 0.28D, 0.24D}, {0.0D, 0.54D, -0.28D, 0.24D}, {0.0D, 0.28D, 0.28D, -0.02D}, {0.0D, 0.28D, -0.28D, -0.02D}, {-0.15D, -0.34D, 0.15D, -0.20D}};
    private static final double[][] W = {{0.0D, 0.0D, 0.0D, 1.0D}, {0.0D, 1.0D, 0.42D, 0.76D}, {0.42D, 0.76D, 0.0D, 0.52D}};
    private static final double[][] A = {{0.0D, 0.0D, 0.0D, 1.0D}, {0.0D, 1.0D, 0.42D, 0.74D}, {0.0D, 0.70D, 0.42D, 0.44D}};
    private static final double[][] L = {{0.0D, 0.0D, 0.0D, 1.0D}, {0.0D, 1.0D, 0.42D, 0.68D}};
    private static final double[][] K = {{0.34D, 1.0D, -0.12D, 0.5D}, {-0.12D, 0.5D, 0.34D, 0.0D}};
    private static final double[][] J = {{-0.05D, 0.92D, -0.38D, 0.66D}, {-0.38D, 0.66D, -0.05D, 0.40D}, {0.05D, 0.60D, 0.38D, 0.34D}, {0.38D, 0.34D, 0.05D, 0.08D}};
    private static final double[][] R = {{-0.2D, 0.0D, -0.2D, 1.0D}, {-0.2D, 1.0D, 0.24D, 0.76D}, {0.24D, 0.76D, -0.2D, 0.52D}, {-0.2D, 0.52D, 0.28D, 0.0D}};
    private static final double[][][] VALKYRJA = {W, A, L, K, J, R, J, A};

    private final Vec3 middle;
    private final Vec3 ahead;
    private final Vec3 left;
    private final List<Stroke> strokes = new ArrayList<>();

    /**
     * One straight line.
     *
     * @param side   half of its width goes this way
     * @param begins at which age it is begun, and {@code takes}: how long the hand needs for it
     */
    private record Stroke(Vec3 from, Vec3 to, Vec3 side, double begins, double takes) {
    }

    private SigrunRunes(Vec3 middle, Vec3 ahead) {
        this.middle = middle;
        this.ahead = ahead;
        this.left = new Vec3(ahead.z, 0.0D, -ahead.x);
    }

    /** The ground below a place that may be high up in the air. */
    static Vec3 below(Vec3 place) {
        ClientLevel level = Minecraft.getInstance().level;
        double ground = level == null ? place.y : GroundSurface.nearest(level, place.x, place.z, place.y, 1, 12);
        return new Vec3(place.x, Double.isInfinite(ground) ? place.y : ground, place.z);
    }

    /** The place on the ground there, just above it. Where there is none it stays at its height. */
    static Vec3 lifted(Vec3 place) {
        ClientLevel level = Minecraft.getInstance().level;
        double ground = level == null ? place.y : GroundSurface.nearest(level, place.x, place.z, place.y, 1, 2);
        return new Vec3(place.x, (Double.isInfinite(ground) ? place.y : ground) + ABOVE, place.z);
    }

    private void stroke(double x0, double z0, double x1, double z1, double width, double begins, double takes) {
        Vec3 from = lifted(this.middle.add(this.left.scale(x0)).add(this.ahead.scale(z0)));
        Vec3 to = lifted(this.middle.add(this.left.scale(x1)).add(this.ahead.scale(z1)));
        Vec3 way = to.subtract(from).multiply(1.0D, 0.0D, 1.0D).normalize().scale(width);
        this.strokes.add(new Stroke(from.subtract(way.scale(0.5D)), to.add(way.scale(0.5D)), new Vec3(-way.z, 0.0D, way.x), begins, takes));
    }

    private void circle(double radius, double width, double turned, double begins, double takes) {
        int parts = (int) Math.round(20.0D + radius * 14.0D);
        for (int i = 0; i < parts; i++) {
            double a = turned + i * Mth.TWO_PI / parts;
            double b = turned + (i + 1.04D) * Mth.TWO_PI / parts;
            // It is drawn all the way round, evenly: every part of it at its own time.
            this.stroke(Math.cos(a) * radius, Math.sin(a) * radius, Math.cos(b) * radius, Math.sin(b) * radius, width, begins + takes * i / parts, takes / parts);
        }
    }

    /** The whole sign, for where she lands and strikes. */
    static void sign(Vec3 ground, Vec3 ahead, double radius, double life, double strong, Glow glow) {
        SigrunRunes sign = new SigrunRunes(ground, ahead);
        double width = 0.045D * Math.max(0.55D, Math.pow(radius, 0.8D));
        sign.circle(radius, width, Mth.HALF_PI, -2.0D, 5.0D);
        sign.circle(radius * 0.66D, width * 0.7D, -Mth.HALF_PI, -1.0D, 5.0D);
        double high = radius * 0.21D;
        for (int i = 0; i < VALKYRJA.length; i++) {
            double angle = Mth.HALF_PI - i / 8.0D * Mth.TWO_PI;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double foot = radius * 0.725D;
            for (double[] line : VALKYRJA[i]) { // each stands on the inner ring
                sign.stroke(cos * (foot + line[1] * high) + sin * line[0] * high, sin * (foot + line[1] * high) - cos * line[0] * high, cos * (foot + line[3] * high) + sin * line[2] * high,
                        sin * (foot + line[3] * high) - cos * line[2] * high, width * 0.55D, -0.5D + i * 0.35D, 2.2D);
            }
        }
        sign.victory(radius * 0.98D, width);
        sign.burn(radius, life, strong, glow);
    }

    /** Only the rune, in one ring, for where she leaves the ground. */
    static void small(Vec3 ground, Vec3 ahead, double radius, double life, double strong, Glow glow) {
        SigrunRunes sign = new SigrunRunes(ground, ahead);
        double width = 0.045D * Math.max(0.55D, Math.pow(radius, 0.8D));
        sign.circle(radius, width, Mth.HALF_PI, -2.0D, 5.0D);
        sign.victory(radius * 1.25D, width);
        sign.burn(radius, life, strong, glow);
    }

    private void victory(double size, double width) {
        for (int i = 0; i < VICTORY.length; i++) {
            double[] line = VICTORY[i];
            this.stroke(line[0] * size, line[1] * size, line[2] * size, line[3] * size, width * 1.35D, -2.0D + i * 0.55D, 2.4D);
        }
    }

    private void burn(double radius, double life, double strong, Glow glow) {
        RunicEffects.light(life, 0.0D, (canvas, age, part) -> {
            double hot = Math.max(0.0D, 1.0D - age / 10.0D);
            double strength = strong * (part < 0.3D ? 1.0D : Math.pow(1.0D - (part - 0.3D) / 0.7D, 1.15D));
            int inside = mix(glow.bright(), glow.white(), 0.35D + 0.65D * hot);
            int outside = mix(glow.deep(), glow.bright(), hot);
            for (Stroke stroke : this.strokes) {
                double drawn = Curves.smooth((age - stroke.begins) / stroke.takes);
                if (drawn > 0.0D) {
                    Vec3 to = stroke.from.lerp(stroke.to, drawn);
                    line(canvas, stroke, to, 2.6D, outside, strength * 0.2D);
                    line(canvas, stroke, to, 1.35D, outside, strength * 0.62D);
                    line(canvas, stroke, to, 0.62D, inside, strength);
                }
            }
        });
        RunicEffects.every((int) (life * 0.6D), age -> { // sparks rise out of its strokes
            for (int i = 0; i < many(age % 2); i++) {
                Stroke stroke = this.strokes.get(random().nextInt(this.strokes.size()));
                RunicEffects.dash(stroke.from.lerp(stroke.to, some()), new Vec3(0.0D, 0.03D + 0.03D * some(), 0.0D), glow.bright(), 9.0D, 0.0D, 0.97D, 0.0D, 1.4D, 0.018D * Math.sqrt(radius));
            }
        });
    }

    private static void line(Canvas canvas, Stroke stroke, Vec3 to, double wide, int color, double strong) {
        Vec3 side = stroke.side.scale(wide);
        SigrunLight.quad(canvas, stroke.from.subtract(side), stroke.from.add(side), to.add(side), to.subtract(side), color, strong, strong, strong, strong);
    }

    private static int mix(int a, int b, double part) {
        int red = (int) Mth.lerp(part, a >> 16 & 255, b >> 16 & 255);
        int green = (int) Mth.lerp(part, a >> 8 & 255, b >> 8 & 255);
        int blue = (int) Mth.lerp(part, a & 255, b & 255);
        return red << 16 | green << 8 | blue;
    }
}
