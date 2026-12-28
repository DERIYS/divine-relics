package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.motosignir.SoundWave;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The runes and the gem of Motosignir (promise MO-10). */
class ForkGlowTest {
    private static int brightness(int color) {
        return (color >> 16 & 255) + (color >> 8 & 255) + (color & 255);
    }

    @Test
    void runesBurnWhileItIsReady() {
        for (int piece = 0; piece < ForkGlow.RUNES; piece++) {
            for (double seconds = 0.0D; seconds < 20.0D; seconds += 0.37D) {
                assertTrue(brightness(ForkGlow.READY.tint(piece, seconds)) > 300, "piece " + piece + " is dark after " + seconds + " s");
            }
        }
        assertEquals(0.0D, ForkGlow.READY.gem());
        assertEquals(0.0D, ForkGlow.READY.swing());
    }

    /** They flare up with the strike, go out from the tips down, and fill up again from below until the fork is ready. */
    @ParameterizedTest
    @ValueSource(ints = {60, 200, 400})
    void runesShowWhenItIsReadyAgain(int cooldown) {
        ForkGlow strike = ForkGlow.after(SoundWave.STRIKES, cooldown);
        assertEquals(1.0D, strike.flash(), 1.0E-6D);
        assertEquals(1.0D, strike.gem(), 1.0E-6D);
        assertEquals(ForkGlow.RUNES, strike.filled(), 1.0E-6D);
        double emptiest = ForkGlow.RUNES;
        double when = 0.0D;
        for (double ticks = SoundWave.STRIKES; ticks < cooldown; ticks += 0.5D) {
            double filled = ForkGlow.after(ticks, cooldown).filled();
            if (filled < emptiest) {
                emptiest = filled;
                when = ticks;
            }
            assertTrue(filled < ForkGlow.RUNES || ticks < 12.0D, "it looks ready at " + ticks);
        }
        assertTrue(emptiest < 0.2D, "the runes never go out");
        double before = 0.0D;
        for (double ticks = when; ticks <= cooldown; ticks += 0.5D) {
            double filled = ForkGlow.after(ticks, cooldown).filled();
            assertTrue(filled >= before - 1.0E-9D, "the runes go out again at " + ticks);
            before = filled;
        }
        assertEquals(ForkGlow.RUNES, ForkGlow.after(cooldown, cooldown).filled(), 1.0E-6D);
    }

    /** Nothing jumps from one picture to the next, except with the strike itself. */
    @ParameterizedTest
    @ValueSource(ints = {0, 3, 20, 60, 200, 400})
    void nothingJumps(int cooldown) {
        for (double ticks = 0.0D; ticks < cooldown + 80.0D; ticks += 0.25D) {
            ForkGlow now = ForkGlow.after(ticks, cooldown);
            ForkGlow then = ForkGlow.after(ticks + 0.25D, cooldown);
            for (double value : new double[]{now.filled(), now.flash(), now.gem(), now.swing()}) {
                assertTrue(Double.isFinite(value), "cooldown " + cooldown + " at " + ticks);
            }
            if (cooldown >= 60 && (ticks + 0.25D < SoundWave.STRIKES || ticks >= SoundWave.STRIKES)) {
                assertTrue(Math.abs(now.filled() - then.filled()) < 1.0D && Math.abs(now.flash() - then.flash()) < 0.12D && Math.abs(now.gem() - then.gem()) < 0.12D, "a jump at " + ticks);
            }
        }
    }

    @Test
    void prongsComeToRest() {
        double most = 0.0D;
        for (double ticks = SoundWave.STRIKES; ticks < 120.0D; ticks += 0.05D) {
            double swing = Math.abs(ForkGlow.after(ticks, 200).swing());
            most = Math.max(most, swing);
            assertTrue(swing < 0.02D, "the prongs would touch or fly apart");
            assertTrue(ticks < 90.0D || swing < 1.0E-4D, "they still tremble at " + ticks);
        }
        assertTrue(most > 0.01D);
    }
}
