package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.render.RuneGlow;
import com.deriys.divinerelics.motosignir.SoundWave;

/**
 * What of Motosignir shines and trembles at a moment.
 *
 * @param filled how far up the runes burn, from 0 to {@link #RUNES}
 * @param flash  how much brighter than usual they are
 * @param gem    how much the gem shines by itself, from 0 to 1
 * @param swing  how far the prongs have swung apart, in blocks of the model
 */
record ForkGlow(double filled, double flash, double gem, double swing) {
    /** The runes are split into pieces, one above the other. The number of a piece in the model is how far up it is. */
    static final int RUNES = 20;
    static final ForkGlow READY = new ForkGlow(RUNES, 0.0D, 0.0D, 0.0D);
    /** For so many ticks the fork can be heard. */
    private static final double RINGS = 48.0D;
    private static final double LEAST_RING = 1.0D;
    private static final double SWING = 0.0133D;
    private static final double SWINGS = 15.0D;
    /** A dark engraving, embers, gold and almost white, and how brightly a rune burns for that. They are painted in the last colour, and a tint only makes them darker. */
    private static final float[] STOPS = {0.0F, 0.3F, 0.55F, 0.8F, 1.0F};
    private static final int[] GOLD = {0x211C16, 0x704212, 0xE09429, 0xFFD46B, 0xFFF7D6};

    /**
     * The runes flare up with the strike and go out from the tips down while the fork rings. Then they fill up again from below until it can be used once more.
     *
     * @param ticks    since the click
     * @param cooldown so many ticks after the click it is ready again
     */
    static ForkGlow after(double ticks, double cooldown) {
        double since = ticks - SoundWave.STRIKES;
        if (since < 0.0D) {
            double gathers = 0.25D * Curves.smooth(ticks / SoundWave.STRIKES);
            return new ForkGlow(RUNES, gathers, gathers, 0.0D);
        }
        double swing = SWING * Math.exp(-since / SWINGS) * Math.sin(since * 11.3D);
        double rest = Math.max(0.0D, cooldown - SoundWave.STRIKES);
        double rings = Math.min(RINGS, Math.max(LEAST_RING, rest / 2.0D));
        double part = since / rings;
        if (part < 1.0D) {
            double fades = Curves.smooth((since - rings / 12.0D) / (rings * 0.875D));
            return new ForkGlow(RUNES * (1.0D - fades), Math.min(1.0D, Math.exp(-since / 9.0D) + 0.35D * (1.0D - part)), Math.min(1.0D, 1.05D * Math.exp(-since / 16.0D)) * (1.0D - part * part), swing);
        }
        double full = rest <= rings ? 1.0D : Math.min(1.0D, (since - rings) / (rest - rings));
        double ready = (ticks - cooldown) / 6.0D;
        double shines = Math.exp(-ready * ready);
        return new ForkGlow(RUNES * full, 0.8D * shines, 0.5D * shines, swing);
    }

    /** The colour of one piece of the runes. */
    static int tint(int piece, double filled, double flash, double seconds) {
        double on = Math.max(0.0D, Math.min(1.0D, filled - piece));
        double burns = on * (0.50D + 0.13D * RuneGlow.noise(2, seconds * 0.9D - piece * 0.13D));
        double flares = flash * (on * 0.9D + 0.1D) * (0.86D + 0.14D * RuneGlow.noise(5, seconds * 14.0D - piece * 0.5D));
        return RuneGlow.toTint((float) Math.max(burns, flares), STOPS, GOLD);
    }

    int tint(int piece, double seconds) {
        return tint(piece, this.filled, this.flash, seconds);
    }

    /** How brightly the gem shines right now, as a grey tint for its bright picture. Without its own light it is as dark as everything around. */
    int gemTint(double around, double seconds) {
        double shines = this.gem * (0.85D + 0.15D * RuneGlow.noise(1, seconds * 13.0D));
        int grey = (int) Math.round(255.0D * Math.min(1.0D, around * 0.6D * (1.0D - shines) + shines));
        return grey << 16 | grey << 8 | grey;
    }
}
