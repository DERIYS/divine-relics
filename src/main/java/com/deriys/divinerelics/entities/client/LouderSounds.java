package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;

/**
 * What nobody may miss in the noise of a fight: a parry, which always sounds together with the blow it stops, what Thor says, and the end of a dive with Mjölnir. Minecraft plays nothing louder than it was recorded,
 * but OpenAL can.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class LouderSounds {
    /** How many times as loud as recorded: 2.5 are 8 decibels, 1.5 are 3.5. */
    static final float PARRY = 2.5F;
    static final float THOR_SPEAKS = 1.5F;
    static final float DIVE = 1.5F;

    private LouderSounds() {
    }

    /** After {@link StereoSounds}, which decides how a sound fades. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSound(PlaySoundSourceEvent event) {
        float times = times(event.getSound().getLocation());
        if (times != 1.0F) {
            raise(StereoSounds.source(event.getChannel()), times);
        }
    }

    static float times(ResourceLocation sound) {
        if (sound.equals(DRSounds.GUARDIAN_SHIELD_PARRY.getId())) {
            return PARRY;
        }
        if (sound.equals(new ResourceLocation(DivineRelics.MODID, RelicSound.MJOLNIR_DIVE_HIT.id()))) {
            return DIVE;
        }
        if (sound.equals(DRSounds.THOR_AMBIENT_DUMBASS.get().getLocation())) {
            return THOR_SPEAKS;
        }
        for (SoundEvent line : ThorEntity.AMBIENT_SOUNDS) {
            if (sound.equals(line.getLocation())) {
                return THOR_SPEAKS;
            }
        }
        return 1.0F;
    }

    /** @param source the number that OpenAL knows the sound by; Minecraft has just started it */
    static void raise(int source, float times) {
        AL10.alSourcef(source, AL10.AL_MAX_GAIN, times * AL10.alGetSourcef(source, AL10.AL_MAX_GAIN));
        AL10.alSourcef(source, AL10.AL_GAIN, times * AL10.alGetSourcef(source, AL10.AL_GAIN));
    }
}
