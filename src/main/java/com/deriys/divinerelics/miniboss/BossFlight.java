package com.deriys.divinerelics.miniboss;

/**
 * A part of the way of a {@link BossMove} in which the boss goes right to its enemy, wherever they are. The time stays the same, so that blow and sound fit; only the way gets longer or shorter.
 *
 * @param from  the tick at which it takes off
 * @param to    and the one at which it is there
 * @param stop  so many blocks before its enemy, from middle to middle
 * @param looks from this tick on it turns towards them
 * @param lock  until then it still follows them. A late step aside gets one out of its way
 */
public record BossFlight(int from, int to, double stop, int looks, int lock) {
    /** So long before it arrives it does not change its way any more. */
    private static final double LAST_WORD = 0.15D;
    /** One that takes less time than that is aimed before it begins. */
    private static final double SHORT = 0.3D;
    /** Its turn is over after this part of the way. */
    private static final double TURNED = 0.4D;

    /** @param from seconds, like all times of a move */
    public static BossFlight of(double from, double to, double stop) {
        int start = BossMove.ticks(from);
        return new BossFlight(start, BossMove.ticks(to), stop, BossMove.ticks(from - 0.25D), to - from < SHORT ? start : BossMove.ticks(to - LAST_WORD));
    }

    public BossFlight looksFrom(double seconds) {
        return new BossFlight(this.from, this.to, this.stop, BossMove.ticks(seconds), this.lock);
    }

    /** When it has turned towards its enemy. */
    public int turnedAt() {
        return this.from + Math.max(1, (int) Math.round(TURNED * (this.to - this.from)));
    }

    public boolean isOn(int tick) {
        return tick >= this.from && tick < this.to;
    }
}
