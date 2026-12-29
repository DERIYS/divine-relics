package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/**
 * How Mjölnir and the Leviathan Axe sound from afar. Minecraft lets a sound fade evenly until nothing is left of it. These two fly much farther than other sounds are heard, so
 * theirs fade as in nature: quickly at first, then slower and slower, and they get duller, because the air swallows high notes first.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class DistantSounds {
    /** Recordings of their own that {@code sounds.json} lets be heard at least so many blocks away are meant, but not what stands in for them. */
    private static final int FAR = 50;
    /** As loud as it was recorded up to here, in blocks. From there on, {@code 16 / (8 + distance)} of it is left: half after 24 blocks, a seventh after 100. */
    static final float CLOSE = 8.0F;
    private static final float NEVER_ENDS = 10000.0F;
    /** How much the air swallows; 10 is the most OpenAL can do. High notes lose 5 decibels more than deep ones after 40 blocks, and 14 after 100. */
    private static final float AIR = 6.0F;

    private DistantSounds() {
    }

    /** After {@link StereoSounds}, which gives recordings in stereo a direction. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSound(PlaySoundSourceEvent event) {
        if (isMeant(event.getSound())) {
            fade(StereoSounds.source(event.getChannel()));
        }
    }

    static boolean isMeant(SoundInstance sound) {
        String name = sound.getLocation().getPath();
        return !sound.isRelative() && StereoSounds.isInTheWorld(sound.getLocation(), sound.getSource()) && (name.startsWith("mjolnir_") || name.startsWith("leviathan_"))
                && Recordings.isOne(sound.getSound()) && sound.getSound().getAttenuationDistance() >= FAR;
    }

    /** @param source the number that OpenAL knows the sound by; Minecraft has just started it. It may move and get louder later, that does not change what is set here. */
    static void fade(int source) {
        float loudest = AL10.alGetSourcef(source, AL10.AL_MAX_GAIN);
        if (loudest > 1.0F) { // in stereo, which has to be raised close by, see StereoSounds: the same from afar, and a little quieter than in mono within 8 blocks
            AL10.alSourcei(source, AL10.AL_DISTANCE_MODEL, AL10.AL_INVERSE_DISTANCE);
            AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 1.0F - 1.0F / loudest);
            AL10.alSourcef(source, AL10.AL_REFERENCE_DISTANCE, 2.5F * CLOSE * (loudest - 1.0F));
        } else {
            AL10.alSourcei(source, AL10.AL_DISTANCE_MODEL, AL10.AL_INVERSE_DISTANCE_CLAMPED);
            AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0.5F);
            AL10.alSourcef(source, AL10.AL_REFERENCE_DISTANCE, CLOSE);
            AL10.alSourcef(source, AL10.AL_MAX_DISTANCE, NEVER_ENDS); // from there on it would not get any quieter
        }
        if (ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(ALC10.alcGetCurrentContext()), "ALC_EXT_EFX")) {
            AL10.alSourcef(source, EXTEfx.AL_AIR_ABSORPTION_FACTOR, AIR);
        }
    }
}
