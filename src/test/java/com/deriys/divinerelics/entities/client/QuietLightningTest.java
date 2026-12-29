package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.entities.client.QuietLightning.Strike;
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
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** SO-10: Minecraft's thunder does not drown a recording that has the lightning in it, but one hears it. All other lightning thunders as usual. */
class QuietLightningTest {
    @Test
    void onlyTheBoltsOfThisStrikeAreInItsRecording() {
        Strike strike = new Strike(Vec3.ZERO, 1000, 1010);
        assertTrue(strike.has(Vec3.ZERO, 1000));
        assertTrue(strike.has(new Vec3(12.0D, 0.0D, 12.0D), 1002), "the bolts come down up to 12.5 blocks away to both sides");
        assertFalse(strike.has(new Vec3(40.0D, 0.0D, 0.0D), 1002), "somewhere else");
        assertFalse(strike.has(Vec3.ZERO, 1060), "much later");
        assertFalse(strike.has(Vec3.ZERO, 990), "before Thor lands the storm still thunders");
    }

    /** What is left of a sound of Minecraft with this volume so many blocks away. */
    private static SoundInstance quieter(float volume, double distance) {
        ResourceLocation name = new ResourceLocation("minecraft", "entity.lightning_bolt.thunder");
        WeighedSoundEvents recordings = new WeighedSoundEvents(name, null);
        recordings.addSound(new Sound("minecraft:ambient/weather/thunder1", ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1, Sound.Type.FILE, false, false, 16));
        SoundManager sounds = mock(SoundManager.class);
        when(sounds.getSoundEvent(name)).thenReturn(recordings);
        SoundInstance quieter = QuietLightning.quieter(new SimpleSoundInstance(new SoundEvent(name), SoundSource.WEATHER, volume, 0.9F, SoundInstance.createUnseededRandom(), 1.0D, 2.0D, 3.0D), sounds, distance);
        quieter.resolve(sounds);
        return quieter;
    }

    @Test
    void theThunderIsQuieterButCanBeHeard() {
        SoundInstance thunder = quieter(10000.0F, 60.0D); // that loud Minecraft plays it: one hears it from everywhere
        assertEquals(QuietLightning.QUIETER, thunder.getVolume(), 0.01F);
        assertEquals(0.9F, thunder.getPitch(), 1.0E-4F);
        assertEquals(3.0D, thunder.getZ(), "it still comes from the bolt");
        assertEquals(SoundInstance.Attenuation.NONE, thunder.getAttenuation(), "Minecraft would let it fade within 16 blocks");
        assertEquals(QuietLightning.QUIETER / 2.0F, quieter(2.0F, 16.0D).getVolume(), 0.01F, "the crack of a bolt reaches 32 blocks");
        assertEquals(0.0F, quieter(2.0F, 40.0D).getVolume(), 1.0E-4F);
    }

    @BeforeAll
    static void startTheRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
}
