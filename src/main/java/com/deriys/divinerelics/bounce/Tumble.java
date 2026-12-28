package com.deriys.divinerelics.bounce;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * How fast a thrown weapon moves and turns while it bounces: up and back, slower and slower, almost still for a moment, then down much faster
 * than anything else falls. It tumbles end over end all the time, slowest at the top.
 */
final class Tumble {
    /** Degrees per tick, on average. */
    private static final double SPIN = 34.0D;
    /** How strongly it slows down on its way up and speeds up on its way down: the movement, and the turning. */
    private static final double RISING = 2.3D;
    private static final double FALLING = 2.4D;
    private static final double FALLING_AT_ONCE = 1.4D;
    private static final double TURNING_UP = 2.6D;
    private static final double TURNING_DOWN = 2.5D;

    /**
     * What differs from bounce to bounce.
     *
     * @param share which part of the turning happens on the way up
     * @param slow  the slowest turning, in degrees per tick
     */
    record Tempo(double hurryUp, double hurryDown, double share, double slow) {
        static Tempo roll(RandomSource random) {
            return new Tempo(between(random, 0.95D, 1.12D), between(random, 0.95D, 1.12D), between(random, 0.5D, 0.62D), between(random, 6.0D, 12.0D));
        }

        void save(CompoundTag tag) {
            tag.putDouble("HurryUp", this.hurryUp);
            tag.putDouble("HurryDown", this.hurryDown);
            tag.putDouble("Share", this.share);
            tag.putDouble("Slow", this.slow);
        }

        static Tempo load(CompoundTag tag) {
            return new Tempo(tag.getDouble("HurryUp"), tag.getDouble("HurryDown"), tag.getDouble("Share"), tag.getDouble("Slow"));
        }
    }

    private final double from;
    private final double top;
    private final double to;
    private final double up;
    private final double down;
    private final double falling;
    private final double slow;
    private final double fastUp;
    private final double fastDown;

    /**
     * @param from how high the weapon is in the beginning
     * @param top  how high it gets. If that is no higher than in the beginning, it falls at once, instead of hanging there.
     * @param to   how high it is in the end
     * @param turn how far it has to turn at least, in degrees. It makes as many whole turns more as there is time for.
     */
    Tumble(double from, double top, double to, double turn, Tempo tempo) {
        this.from = from;
        this.top = top;
        this.to = to;
        boolean rises = top - from > 0.001D;
        this.up = rises ? Math.max(3.0D, 9.0D * Math.sqrt((top - from) / 1.9D) * tempo.hurryUp) : 0.0D;
        this.falling = rises ? FALLING : FALLING_AT_ONCE;
        this.down = Math.max(4.0D, 4.0D * Math.sqrt(Math.max(0.0D, top - to)) * tempo.hurryDown);
        double all = Mth.positiveModulo(turn, 360.0D);
        all += 360.0D * Math.max(0L, Math.round((SPIN * this.duration() - all) / 360.0D));
        this.slow = Math.min(tempo.slow, 0.5D * all / this.duration());
        double rest = all - this.slow * this.duration();
        this.fastUp = rises ? tempo.share * rest : 0.0D;
        this.fastDown = rest - this.fastUp;
    }

    static double between(RandomSource random, double least, double most) {
        return least + (most - least) * random.nextDouble();
    }

    double duration() {
        return this.up + this.down;
    }

    /** When it is at the top. */
    double up() {
        return this.up;
    }

    /** Which part of the way to the side it has gone after {@code age} ticks, 0 to 1. */
    double along(double age) {
        return 1.0D - Math.pow(1.0D - Mth.clamp(age / this.duration(), 0.0D, 1.0D), 2.0D);
    }

    /** How high it is after {@code age} ticks. */
    double height(double age) {
        return age < this.up ? Mth.lerp(1.0D - Math.pow(1.0D - Math.max(0.0D, age / this.up), RISING), this.from, this.top)
                : Mth.lerp(Math.pow(Math.min(1.0D, (age - this.up) / this.down), this.falling), this.top, this.to);
    }

    /** How far it has turned after {@code age} ticks, in degrees. */
    double turned(double age) {
        double rising = this.up > 0.0D ? this.fastUp * (1.0D - Math.pow(1.0D - Mth.clamp(age / this.up, 0.0D, 1.0D), TURNING_UP)) : 0.0D;
        double falling = this.fastDown * Math.pow(Mth.clamp((age - this.up) / this.down, 0.0D, 1.0D), TURNING_DOWN);
        return this.slow * age + rising + falling;
    }
}
