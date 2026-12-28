package com.deriys.divinerelics.motosignir;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How far the wave of Motosignir is (promises MO-8 and MO-9). */
class SoundWaveTest {
    /** Whatever the settings say, it ends exactly there, and on the way it neither stops nor turns back. */
    @ParameterizedTest
    @ValueSource(doubles = {0.0D, 0.5D, 3.0D, 10.0D, 30.0D})
    void endsExactlyAtTheRadius(double radius) {
        SoundWave wave = new SoundWave(radius);
        assertEquals(0.0D, wave.front(0.0D));
        double before = 0.0D;
        for (double ticks = 0.1D; ticks < wave.lasts(); ticks += 0.1D) {
            double front = wave.front(ticks);
            assertTrue(front > before || radius == 0.0D, "it does not move at " + ticks);
            assertTrue(front <= radius, "it is too far at " + ticks);
            before = front;
        }
        assertEquals(radius, wave.front(wave.lasts()));
        assertEquals(radius, wave.front(1000.0D));
    }

    /** With the usual radius: less than half a second, fast at first and slower at the end. */
    @Test
    void racesOutwards() {
        SoundWave wave = new SoundWave(10.0D);
        assertEquals(9.0D, wave.lasts(), 1.0E-9D);
        assertTrue(wave.front(2.0D) > 4.0D);
        assertTrue(wave.front(9.0D) - wave.front(7.0D) < 0.5D);
    }
}
