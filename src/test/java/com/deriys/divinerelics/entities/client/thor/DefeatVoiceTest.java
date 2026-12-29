package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.entities.client.sound.HeldSound;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TH-31 and TH-34: his last words go with him. */
class DefeatVoiceTest {
    private Vec3 mouth = new Vec3(10.0D, 66.8D, -4.0D);

    private static void expectAt(Vec3 place, HeldSound voice) {
        assertEquals(0.0D, place.distanceTo(new Vec3(voice.getX(), voice.getY(), voice.getZ())), 1.0E-6D);
    }

    @Test
    void hisVoiceComesFromWhereverHisMouthIs() throws Exception {
        HeldSound voice = DefeatShow.voice(new SoundEvent(new ResourceLocation("divinerelics", "thor_death_sound")), () -> this.mouth, () -> true);
        assertFalse(voice.isLooping());
        assertFalse(voice.isRelative(), "it would be in the player's ears, wherever he is");
        assertEquals(SoundSource.HOSTILE, voice.getSource());
        expectAt(this.mouth, voice);
        for (int tick = 0; tick < 230; tick++) {
            this.mouth = this.mouth.add(0.02D, 0.01D, -0.03D);
            voice.tick();
            expectAt(this.mouth, voice);
            assertFalse(voice.isStopped());
        }
        Field volume = AbstractSoundInstance.class.getDeclaredField("volume");
        volume.setAccessible(true);
        assertEquals(4.0F, volume.getFloat(voice), 1.0E-4F, "16 blocks times this is how far it is heard");
    }
}
