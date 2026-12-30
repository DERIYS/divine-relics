package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.mojang.blaze3d.audio.Channel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.SOFTSourceSpatialize;

import java.lang.reflect.Field;

/**
 * Most recordings of the mod are in stereo, and OpenAL, which plays all sounds of the game, plays those equally loud from everywhere and without a direction.
 * Here they fade with the distance like any other sound, and what enemies do is also heard from the side on which they are. Music, and what sounds at the
 * player's own place, stays as it was recorded.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class StereoSounds {
    /** With a direction, OpenAL plays a recording in stereo 4.8 decibels quieter in front of the listener than without one (measured). This makes up for it. */
    private static final float IN_FRONT = 1.7F;
    private static Field source;

    private StereoSounds() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundSourceEvent event) {
        SoundInstance sound = event.getSound();
        if (sound.isRelative() || !isInTheWorld(sound.getLocation(), sound.getSource())) {
            return; // in the player's ears it has no place
        }
        boolean shouts = sound instanceof TickableSoundInstance && sound.getSource() == SoundSource.HOSTILE; // it goes along with whoever shouts
        if (sound instanceof HeldSound || shouts || DistantSounds.isMeant(sound)) {
            follow(source(event.getChannel()));
        } else {
            place(source(event.getChannel()), sound.getSource());
        }
    }

    /** Whether it is one of the mod's sounds and comes from a place. The music, on discs and in fights, is a "record" for Minecraft. */
    static boolean isInTheWorld(ResourceLocation sound, SoundSource kind) {
        return DivineRelics.MODID.equals(sound.getNamespace()) && kind != SoundSource.RECORDS;
    }

    /** @param source the number that OpenAL knows the sound by; Minecraft has just started it */
    static void place(int source, SoundSource kind) {
        if (AL10.alGetBufferi(AL10.alGetSourcei(source, AL10.AL_BUFFER), AL10.AL_CHANNELS) != 2) {
            return; // in mono: it fades and has a direction anyway
        }
        float[] way = wayTo(source);
        double aside = way[0] * way[0] + way[2] * way[2];
        if (aside < 1.5D && way[1] > -2.5F && way[1] < 0.5F) {
            return; // at the player's own feet: their shield, their weapon
        }
        float reach = AL10.alGetSourcef(source, AL10.AL_MAX_DISTANCE);
        if (kind == SoundSource.HOSTILE && AL.getCapabilities().AL_SOFT_source_spatialize) {
            fromItsSide(source, reach);
        } else {
            float distance = (float) Math.sqrt(aside + way[1] * way[1]);
            AL10.alSourcef(source, AL10.AL_MAX_GAIN, AL10.alGetSourcef(source, AL10.AL_GAIN) * Math.max(0.0F, 1.0F - distance / reach));
        }
    }

    /** The same for a sound that goes along with something: it may begin silently, or right in the player's hand, and be far away later. */
    static void follow(int source) {
        if (AL10.alGetBufferi(AL10.alGetSourcei(source, AL10.AL_BUFFER), AL10.AL_CHANNELS) == 2 && AL.getCapabilities().AL_SOFT_source_spatialize) {
            fromItsSide(source, AL10.alGetSourcef(source, AL10.AL_MAX_DISTANCE));
        }
    }

    /** Minecraft sets the volume and the place of a moving sound again and again, but not what is set here. */
    private static void fromItsSide(int source, float reach) {
        AL10.alSourcef(source, AL10.AL_MAX_GAIN, IN_FRONT);
        // Fades from IN_FRONT, right beside the listener, to nothing at the end of its reach.
        AL10.alSourcef(source, AL10.AL_REFERENCE_DISTANCE, reach * (1.0F - 1.0F / IN_FRONT));
        AL10.alSourcei(source, SOFTSourceSpatialize.AL_SOURCE_SPATIALIZE_SOFT, AL10.AL_TRUE);
    }

    /** Whether OpenAL lets it fade with the distance: always in mono, in stereo only if it has been given a direction here. */
    static boolean fades(int source) {
        return AL10.alGetBufferi(AL10.alGetSourcei(source, AL10.AL_BUFFER), AL10.AL_CHANNELS) != 2
                || AL.getCapabilities().AL_SOFT_source_spatialize && AL10.alGetSourcei(source, SOFTSourceSpatialize.AL_SOURCE_SPATIALIZE_SOFT) == AL10.AL_TRUE;
    }

    /** From the player's ears to the sound. */
    private static float[] wayTo(int source) {
        float[] place = new float[3];
        float[] listener = new float[3];
        AL10.alGetSourcefv(source, AL10.AL_POSITION, place);
        AL10.alGetListenerfv(AL10.AL_POSITION, listener);
        return new float[]{place[0] - listener[0], place[1] - listener[1], place[2] - listener[2]};
    }

    /** The number that OpenAL knows a sound by. */
    static int source(Channel channel) {
        try {
            if (source == null) {
                source = ObfuscationReflectionHelper.findField(Channel.class, "f_83642_");
            }
            return source.getInt(channel);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
