package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import net.minecraft.util.Mth;

/**
 * How the light in the gauntlet burns. It lies in rows: the stone on the back of the hand, the band around the wrist, and the groove up the forearm. It runs out from the elbow towards
 * the stone and fills up again the same way back.
 *
 * @param filled how many rows burn
 * @param level  how brightly they burn, from 0 to 1
 * @param flash  how much brighter everything is for a moment
 */
record GauntletGlow(double filled, double level, double flash) {
    static final int ROWS = 10;
    /** The number of a glowing pixel in the model is its row times this, plus its place in the row. */
    static final int PLACES = 32;
    /** Nobody uses it, but it could be used. */
    static final GauntletGlow READY = new GauntletGlow(ROWS, 0.62D, 0.0D);
    private static final double RESTING = 0.34D;
    /** The last bit of light only goes out at the very end. */
    private static final double LEAST = 1.2D;
    /** For the last ticks of the protection it burns unsteadily. */
    private static final double FLICKERS = 26.0D;
    private static final int DARK = 0x100D24;
    private static final int BRIGHTEST = 0xF7F5FF;

    /**
     * While somebody is protected.
     *
     * @param ticks since the click
     * @param left  how much of the protection is left, from 0 to 1
     * @param last  so many ticks are left
     * @param dodge how many ticks ago the last blow was dodged
     */
    static GauntletGlow burning(double ticks, double left, double last, double dodge) {
        double since = ticks - GauntletMove.LIT;
        double struck = dodge >= 0.0D ? 0.7D * Math.exp(-dodge / 3.5D) : 0.0D;
        if (since < 0.0D) {
            return new GauntletGlow(ROWS, 0.62D + 0.3D * Curves.smooth(ticks / GauntletMove.LIT), Math.max(struck, 0.12D * Curves.smooth(ticks / GauntletMove.LIT)));
        }
        double level = last < FLICKERS ? 0.55D + 0.45D * Bifrost.drifting(ticks * 0.55D) : 1.0D;
        return new GauntletGlow(Math.max(LEAST, ROWS * left), level, Math.max(struck, 0.9D * Math.exp(-since / 2.6D)));
    }

    /**
     * After the protection, until the gauntlet can be used again.
     *
     * @param ticks since the end of the protection
     * @param rests how much of the waiting time is over, from 0 to 1
     */
    static GauntletGlow resting(double ticks, double rests) {
        return new GauntletGlow(ROWS * rests, RESTING, 0.8D * Math.exp(-ticks / 2.2D));
    }

    /** @param ticks since it could be used again */
    static GauntletGlow ready(double ticks) {
        return new GauntletGlow(ROWS, READY.level, 0.75D * Math.exp(-ticks / 3.2D));
    }

    /** The colour of one glowing pixel. */
    int tint(int number, double seconds) {
        int row = number / PLACES;
        int place = number % PLACES;
        double on = Mth.clamp(this.filled - row, 0.0D, 1.0D);
        double streams = FireColors.noise(row * 0.42D - place * 0.20D + seconds * 1.3D, place * 0.11D + 4.0D);
        double trembles = FireColors.noise(place * 0.9D + row * 1.7D, seconds * 2.1D);
        return burn(Bifrost.hue(0.10D + 0.85D * streams), on * this.level * (0.52D + 0.34D * streams + 0.16D * trembles) + this.flash * (0.55D + 0.4D * trembles));
    }

    /** From a dark engraving through the colour itself to almost white. */
    private static int burn(int color, double bright) {
        int half = Bifrost.between(0, color, 0.5D);
        double b = Mth.clamp(bright, 0.0D, 1.0D);
        return b < 0.3D ? Bifrost.between(DARK, half, b / 0.3D) : b < 0.68D ? Bifrost.between(half, color, (b - 0.3D) / 0.38D) : Bifrost.between(color, BRIGHTEST, (b - 0.68D) / 0.32D * 0.88D);
    }
}
