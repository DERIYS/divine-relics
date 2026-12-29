package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** SO-5: a recording of a hard landing is heard as it was made. */
class SoundSwitchTest {
    private static final ResourceLocation LANDING = new ResourceLocation("divinerelics", "mjolnir_dive_hit");

    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The sound that arrives from the server does not know yet which recording it will be, and nothing at all was heard because of that. */
    @Test
    void aLandingKeepsItsLoudnessAndPlaceButNotItsPitch() {
        WeighedSoundEvents recordings = new WeighedSoundEvents(LANDING, null);
        recordings.addSound(new Sound("divinerelics:mjolnir_dive_hit_1", ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), Recordings.WEIGHT, Sound.Type.FILE, false, false, 16));
        SoundManager sounds = mock(SoundManager.class);
        when(sounds.getSoundEvent(LANDING)).thenReturn(recordings);
        SoundInstance fromTheServer = new SimpleSoundInstance(new SoundEvent(LANDING), SoundSource.PLAYERS, 0.8F, 0.7F, SoundInstance.createUnseededRandom(), 1.0D, 2.0D, 3.0D);
        SoundInstance played = SoundSwitch.asRecorded(fromTheServer, sounds, 1.02F);
        played.resolve(sounds);
        assertEquals(LANDING, played.getLocation());
        assertEquals(0.8F, played.getVolume(), 1.0E-4F);
        assertEquals(1.02F, played.getPitch(), 1.0E-4F);
        assertEquals(3.0D, played.getZ());
        assertEquals(SoundSource.PLAYERS, played.getSource());
    }
}
