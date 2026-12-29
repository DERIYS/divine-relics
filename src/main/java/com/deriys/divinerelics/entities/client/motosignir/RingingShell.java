package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.motosignir.SoundWave;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The sound wave of Motosignir: a clear shell that races outwards with a ring on the ground. Its lines swing like struck strings, and two quieter rings ring on behind it. Nothing of it
 * ever gets farther than the wave itself.
 */
@OnlyIn(Dist.CLIENT)
final class RingingShell {
    /** So many ticks each of the two quieter rings lies behind. */
    private static final double BEHIND = 2.3D;
    /** It is gone after this part of its way once more. */
    private static final double FADES_ON = 1.3D;
    private static final double CHEST = 0.95D;
    /** How high up on the shell the second line is. */
    private static final double HIGH = Math.sin(40.0D * Mth.DEG_TO_RAD);
    private static final int AROUND = 72;
    private static final int UP = 30;
    /** Through one's own eyes: how fast its wall of light thins out upwards, how far apart the bands on it are, and how many of them pass in a tick. */
    private static final double THINS_OUT = 13.0D * Mth.DEG_TO_RAD;
    private static final double BANDS = 22.0D * Mth.DEG_TO_RAD;
    private static final double CLIMB = 0.4D;
    /** The ring on the ground is cut where the ground is so much higher or lower. */
    private static final double STEP = 0.6D;

    private final Vec3 middle;
    private final SoundWave wave;
    private final double lasts;

    private RingingShell(Vec3 middle, SoundWave wave) {
        this.middle = middle;
        this.wave = wave;
        this.lasts = wave.lasts();
    }

    /** The wave starts with the next tick. */
    static void start(Vec3 middle, double radius) {
        if (radius > 0.0D && RunicEffects.isNear(middle)) {
            RingingShell shell = new RingingShell(middle, new SoundWave(radius));
            RunicEffects.light(shell.lasts * FADES_ON + 2.0D * BEHIND, 1.0D, (canvas, age, part) -> shell.draw(GoldBrush.of(canvas), canvas.level, age));
        }
    }

    private double fading(double age) {
        return Curves.smooth(age / 0.8D) * (1.0D - Curves.smooth((age / this.lasts - 0.62D) / 0.62D));
    }

    private void draw(GoldBrush brush, ClientLevel level, double age) {
        double far = this.wave.front(age);
        double strong = this.fading(age);
        double calm = 1.0D - 0.55D * age / this.lasts;
        if (age <= this.lasts * FADES_ON) {
            this.ground(brush, level, far, strong * 0.95D);
            this.shell(brush, far, strong, age);
            double chest = this.across(far, CHEST);
            if (chest > 0.2D) {
                for (Vec3[] strand : string(this.middle, chest, CHEST, 8, (0.10D + 0.05D * chest) * calm, age)) {
                    brush.gilded(strand, 0.042D, strong);
                }
            }
            double high = this.across(far, far * HIGH);
            if (high > 0.2D) {
                for (Vec3[] strand : string(this.middle, high, far * HIGH, 12, (0.10D + 0.05D * high) * calm * 0.6D, age)) {
                    brush.loops(strand, new GoldBrush.Line(0.027D, GoldBrush.GOLD, strong * 0.62D));
                }
            }
        }
        for (int i = 1; i <= 2; i++) {
            double since = age - i * BEHIND;
            if (since > 0.0D && since <= this.lasts * FADES_ON) {
                double ring = this.wave.front(since);
                double swing = (0.10D + 0.045D * ring) * (1.0D - 0.55D * since / this.lasts) * (1.0D - 0.2D * i);
                for (Vec3[] strand : string(this.middle, ring, CHEST, 8 + 4 * i, swing, since)) {
                    brush.loops(strand, new GoldBrush.Line(0.030D, GoldBrush.GOLD, this.fading(since) * (i == 1 ? 0.7D : 0.45D)));
                }
            }
        }
    }

    /** How wide the shell is at a height. */
    private double across(double far, double height) {
        return Math.sqrt(Math.max(0.0D, far * far - height * height));
    }

    /** A ring that swings like a struck string: two strands, and between the points that stay they bulge apart. They swing inwards only, so none of them is ever farther out than the wave. */
    static Vec3[][] string(Vec3 middle, double radius, double height, int waves, double swing, double age) {
        int count = waves > 10 ? 160 : 128;
        double beat = Math.cos(age * 2.6D);
        Vec3[][] strands = new Vec3[2][count];
        for (int i = 0; i < count; i++) {
            double angle = Mth.TWO_PI * i / count;
            double bulge = beat * Math.sin(angle * waves);
            for (int j = 0; j < 2; j++) {
                double far = Math.max(0.0D, radius + swing * ((j == 0 ? bulge : -bulge) - 1.0D));
                strands[j][i] = middle.add(Math.cos(angle) * far, height, Math.sin(angle) * far);
            }
        }
        return strands;
    }

    /**
     * How strongly the shell shows at one of its places. It is clear, so only its rim does, where one looks along it. But from the middle one looks straight through it everywhere, and would
     * never see one's own wave: through a player's eyes it is a wall of light from the inside, which rises from the ground and thins out upwards, and bands run up on it over one's head.
     *
     * @param way from the middle to that place, one block long
     * @param eye as seen from the middle
     */
    static double shows(Vec3 way, double far, Vec3 eye, boolean firstPerson, double age) {
        Vec3 seen = way.scale(far).subtract(eye);
        double distance = Math.max(1.0E-3D, seen.length());
        double rim = 1.0D - Math.abs(way.dot(seen)) / distance;
        double shows = 0.52D * rim * rim * rim;
        if (firstPerson) {
            double up = Math.abs(Math.asin(Mth.clamp(way.y, -1.0D, 1.0D)));
            double band = 0.5D + 0.5D * Math.cos(Mth.TWO_PI * (up / BANDS - age * CLIMB));
            double wall = Math.exp(-up / THINS_OUT);
            double inside = 0.10D + 0.46D * wall + 0.30D * band * band * band * (1.0D - wall);
            shows = Math.max(shows * GoldBrush.near(far, 1.5D, 3.0D), inside * GoldBrush.near(far - eye.length(), 0.2D, 1.0D));
        }
        return shows * GoldBrush.near(distance, 0.8D, 2.5D);
    }

    private void shell(GoldBrush brush, double far, double strong, double age) {
        if (strong < GoldBrush.LEAST) {
            return;
        }
        Vec3 eye = brush.eye().subtract(this.middle);
        Vec3[] last = null;
        double[] lastStrong = null;
        for (int i = 0; i <= AROUND; i++) {
            double angle = Mth.TWO_PI * i / AROUND;
            Vec3[] places = new Vec3[2 * UP + 1];
            double[] strengths = new double[2 * UP + 1];
            for (int j = 0; j <= 2 * UP; j++) { // its lower half shows where the ground falls away
                double height = Mth.HALF_PI * (j - UP) / UP;
                Vec3 way = new Vec3(Math.cos(height) * Math.cos(angle), Math.sin(height), Math.cos(height) * Math.sin(angle));
                places[j] = this.middle.add(way.scale(far));
                strengths[j] = strong * shows(way, far, eye, brush.firstPerson(), age);
            }
            for (int j = 0; last != null && j < 2 * UP; j++) {
                if (Math.max(Math.max(lastStrong[j], lastStrong[j + 1]), Math.max(strengths[j], strengths[j + 1])) > 0.02D) {
                    brush.face(last[j], last[j + 1], places[j + 1], places[j], GoldBrush.PALE, lastStrong[j], lastStrong[j + 1], strengths[j + 1], strengths[j]);
                }
            }
            last = places;
            lastStrong = strengths;
        }
    }

    /** A flat ring on the ground: soft on the inside, a sharp edge outside. It follows the ground up and down, but does not climb walls. */
    private void ground(GoldBrush brush, ClientLevel level, double far, double strong) {
        if (far < 0.05D || strong < GoldBrush.LEAST) {
            return;
        }
        double[] bands = {Math.max(0.0D, far - 1.2D), Math.max(0.0D, far - 0.2D), Math.max(0.0D, far - 0.06D), far};
        double[] shares = {0.0D, 0.3D, 1.0D, 0.9D};
        int reach = 1 + (int) (far * 0.5D);
        Vec3[] last = null;
        double[] lastStrong = null;
        for (int i = 0; i <= AROUND; i++) {
            double angle = Mth.TWO_PI * i / AROUND;
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            double inside = this.heightAt(level, way.scale(bands[0]), reach);
            double outside = this.heightAt(level, way.scale(far), reach);
            Vec3[] places = new Vec3[bands.length];
            double[] strengths = new double[bands.length];
            for (int j = 0; j < bands.length; j++) {
                double height = j == 0 && Math.abs(inside - outside) < STEP ? inside : outside;
                boolean lies = !Double.isInfinite(height);
                places[j] = this.middle.add(way.x * bands[j], lies ? height + 0.03D : 0.0D, way.z * bands[j]);
                strengths[j] = lies ? strong * shares[j] * GoldBrush.near(places[j].distanceTo(brush.eye()), 1.7D, 2.0D) : 0.0D;
            }
            for (int j = 0; last != null && j < bands.length - 1; j++) {
                if (Math.abs(last[j].y - places[j].y) < STEP) {
                    brush.face(last[j], last[j + 1], places[j + 1], places[j], j == 2 ? GoldBrush.PALE : GoldBrush.GOLD, lastStrong[j], lastStrong[j + 1], strengths[j + 1], strengths[j]);
                }
            }
            last = places;
            lastStrong = strengths;
        }
    }

    /** How high the ground is there, compared with the middle, or infinite if there is none close to it. */
    private double heightAt(ClientLevel level, Vec3 aside, int reach) {
        double ground = GroundSurface.nearest(level, this.middle.x + aside.x, this.middle.z + aside.z, this.middle.y, reach, reach);
        return Double.isInfinite(ground) ? ground : ground - this.middle.y;
    }
}
