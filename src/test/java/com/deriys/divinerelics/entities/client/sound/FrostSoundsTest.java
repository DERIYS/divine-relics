package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.sound.RelicSound;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** LA-22: what one hears of the ice of a charged axe. */
class FrostSoundsTest {
    @Test
    void oneHearsHowTheIceGoes() {
        assertEquals(RelicSound.LEVIATHAN_FROST_BREAK, FrostSounds.of(IceGrip.End.BREAKS));
        assertEquals(RelicSound.LEVIATHAN_FROST_SHATTER, FrostSounds.of(IceGrip.End.SHATTERS));
        assertEquals(RelicSound.LEVIATHAN_FROST_MELT, FrostSounds.of(IceGrip.End.MELTS));
        assertEquals(IceGrip.End.values().length, Arrays.stream(IceGrip.End.values()).map(FrostSounds::of).distinct().count());
    }

    /** The recording of the growing ice closes after half a second. Until then nothing else crackles. */
    @Test
    void theIceCracklesOnlyWhenAllOfItIsThere() {
        assertFalse(FrostSounds.isWhole(-2.0D), "the axe is still on its way there");
        assertFalse(FrostSounds.isWhole(11.0D));
        assertTrue(FrostSounds.isWhole(12.0D));
        assertTrue(FrostSounds.isWhole(199.0D));
    }

    @Test
    void whoComesLaterDoesNotHearTheHit() {
        assertTrue(FrostSounds.isNews(0.0D));
        assertFalse(FrostSounds.isNews(6.0D), "they only see the ice");
    }
}
