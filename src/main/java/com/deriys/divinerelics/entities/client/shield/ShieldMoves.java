package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * One movement of the shield after the other. A new one begins where and as fast as the last one was, so nothing jumps, however quickly the shield is raised and lowered.
 * It only covers the way that is left: somebody who raises a shield again that has hardly gone down does not swing it up from below. What does not fit into that fades out.
 * Only a parry and a broken guard are always whole, even if the arm has hardly been raised when the hit comes.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldMoves {
    /** How fast the rest of the last movement fades, per tick: a spring that comes to rest without swinging back. */
    private static final double FADE = 0.85D;
    /** The fastest movement that is carried over, per tick, in degrees and in blocks. */
    private static final double MAX_TURN = 18.0D;
    private static final double MAX_WAY = 0.3D;
    /** So many degrees count as much as one block. */
    private static final double DEGREES = 60.0D;
    private static final double MOMENT = 0.05D;
    private static final double LONG_AGO = 100.0D;
    private static final double HALF_OPEN = 0.5D;

    /** The shield is down at first. */
    private ShieldMotion motion = ShieldMotion.LOWER;
    /** Where the movement began: folding goes on where the shield is already folded so far. */
    private double begins;
    private double age = LONG_AGO;
    /** How much of the whole way is left at the beginning, for what others see and for one's own view. */
    private double bodyWay = 1.0D;
    private double ownWay = 1.0D;
    /** How much the shield still had to open at the beginning. */
    private double closed;
    private final double[] rest = new double[ShieldPose.VALUES];
    private final double[] speed = new double[ShieldPose.VALUES];

    void start(ShieldMotion next) {
        double[] now = this.values(0.0D);
        double[] before = this.values(-MOMENT);
        this.begins = next == ShieldMotion.LOWER ? next.whenOpen(now[ShieldPose.OPEN]) : 0.0D;
        double[] first = next.at(this.begins);
        double[] second = next.at(this.begins + MOMENT);
        double[] end = next.at(next.length());
        boolean whole = next == ShieldMotion.PARRY || next.breaksGuard();
        this.bodyWay = whole ? 1.0D : wayLeft(now, first, end, 0, ShieldPose.OWN_VIEW);
        this.ownWay = whole ? 1.0D : wayLeft(now, first, end, ShieldPose.OWN_VIEW, ShieldPose.OPEN);
        for (int i = 0; i < ShieldPose.OPEN; i++) {
            double way = this.way(i);
            double max = ShieldPose.isPlace(i) ? MAX_WAY : MAX_TURN;
            this.rest[i] = now[i] - Mth.lerp(way, end[i], first[i]);
            this.speed[i] = Mth.clamp((now[i] - before[i]) / MOMENT, -max, max) - way * (second[i] - first[i]) / MOMENT;
        }
        this.closed = 1.0D - now[ShieldPose.OPEN];
        this.motion = next;
        this.age = 0.0D;
    }

    /** How far it is to the end of a movement, compared with its whole way. */
    private static double wayLeft(double[] now, double[] first, double[] end, int from, int to) {
        double along = 0.0D;
        double whole = 0.0D;
        for (int i = from; i < to; i++) {
            double scale = ShieldPose.isPlace(i) ? DEGREES : 1.0D;
            double way = (first[i] - end[i]) * scale;
            along += (now[i] - end[i]) * scale * way;
            whole += way * way;
        }
        return Mth.clamp(along / whole, 0.0D, 1.0D);
    }

    private double way(int value) {
        return value < ShieldPose.OWN_VIEW ? this.bodyWay : this.ownWay;
    }

    void tick() {
        this.age++;
    }

    /**
     * Whether one hears the shield fold from this tick on. If it had not even opened half way, there is nothing to be heard.
     *
     * @param next the movement that is about to begin, or {@code null} if the last one goes on: after a parry the shield folds by itself
     */
    boolean foldsAloud(@Nullable ShieldMotion next) {
        if (next != null && next.breaksGuard() && this.motion == ShieldMotion.LOWER) {
            return false; // it folds already
        }
        if (next == ShieldMotion.LOWER || next != null && next.breaksGuard()) {
            return this.values(0.0D)[ShieldPose.OPEN] >= HALF_OPEN;
        }
        double folds = ShieldMotion.PARRY.whenOpen(0.99D);
        return next == null && this.motion == ShieldMotion.PARRY && this.age >= folds && this.age < folds + 1.0D;
    }

    /** Ticks since the movement began. */
    double age() {
        return this.age;
    }

    /** Whether the shield is down and stays there. */
    boolean isOver() {
        return this.motion != ShieldMotion.RAISE && this.begins + this.age > this.motion.length();
    }

    ShieldPose pose(double partialTick) {
        return ShieldPose.of(this.values(partialTick));
    }

    private double[] values(double partialTick) {
        double since = Math.max(0.0D, this.age + partialTick);
        double left = Math.exp(-FADE * since);
        double[] values = this.motion.at(this.begins + since);
        double[] end = this.motion.at(this.motion.length());
        for (int i = 0; i < ShieldPose.OPEN; i++) {
            values[i] = Mth.lerp(this.way(i), end[i], values[i]) + (this.rest[i] + (this.speed[i] + FADE * this.rest[i]) * since) * left;
        }
        double opened = since / ShieldMotion.OPEN_TICKS;
        if (this.motion == ShieldMotion.RAISE) { // what was half open goes on from there, and is ready in time
            values[ShieldPose.OPEN] = 1.0D - this.closed * Math.max(0.0D, 1.0D - opened);
        } else if (this.motion == ShieldMotion.PARRY) { // here it goes on as fast as it began
            values[ShieldPose.OPEN] = Math.min(values[ShieldPose.OPEN], 1.0D - this.closed + opened);
        } else if (this.motion.breaksGuard()) {
            values[ShieldPose.OPEN] = Math.min(values[ShieldPose.OPEN], 1.0D - this.closed);
            rattle(values, since);
        }
        return values;
    }

    /** The shield still trembles from the hit for a moment. */
    private static void rattle(double[] values, double since) {
        double left = Math.exp(-0.42D * since) * Curves.smooth(since / 1.4D);
        values[ShieldPose.ARM_FORWARD] += 5.0D * left * Math.sin(2.9D * since);
        values[ShieldPose.ARM_ASIDE] += 4.0D * left * Math.sin(3.4D * since + 0.6D);
        values[ShieldPose.TILT] += 7.0D * left * Math.sin(2.7D * since);
        values[ShieldPose.ROLL] += 9.0D * left * Math.sin(3.3D * since + 1.0D);
    }
}
