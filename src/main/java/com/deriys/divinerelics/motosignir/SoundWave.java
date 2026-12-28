package com.deriys.divinerelics.motosignir;

/**
 * The sound wave of Motosignir: how far it is at which moment. The server hurts by it, and every client draws it by the same numbers, so whoever is hit is hit by what can be seen.
 *
 * @param radius where it ends, in blocks
 */
public record SoundWave(double radius) {
    /** So many ticks after the click the fork is struck, and the wave starts. */
    public static final int STRIKES = 5;
    /** So long it takes for every block of its radius. */
    private static final double TICKS_PER_BLOCK = 0.9D;
    private static final double SHORTEST = 2.0D;
    /** It starts fast and runs out like a wave on the shore. */
    private static final double SLOWS_DOWN = 2.2D;

    /** So many ticks after the strike it is over. */
    public double lasts() {
        return Math.max(SHORTEST, this.radius * TICKS_PER_BLOCK);
    }

    /** How far away its front is so many ticks after the strike. */
    public double front(double ticks) {
        if (ticks <= 0.0D) {
            return 0.0D;
        }
        double left = 1.0D - ticks / this.lasts();
        return left <= 0.0D ? this.radius : this.radius * (1.0D - Math.pow(left, SLOWS_DOWN));
    }
}
