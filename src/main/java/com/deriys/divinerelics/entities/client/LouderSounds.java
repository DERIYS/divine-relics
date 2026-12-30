package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.openal.AL10;

/**
 * What nobody may miss in the noise of a fight: a parry, which always sounds together with the blow it stops, the end of a dive with Mjölnir, and everything the bosses do, over which their music plays. Minecraft plays
 * nothing louder than it was recorded, but OpenAL can.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class LouderSounds {
    /** How many times as loud as recorded: 2.5 are 8 decibels, 1.8 are 5, 1.5 are 3.5. */
    static final float PARRY = 2.5F;
    static final float DIVE = 1.5F;
    static final float BOSS = 1.8F;
    /** His last words, with music in them, are the loudest recording of all as it is. */
    private static final String LAST_WORDS = "thor_death_sound";

    private LouderSounds() {
    }

    /** After {@link StereoSounds}, which decides how a sound fades. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSound(PlaySoundSourceEvent event) {
        SoundInstance sound = event.getSound();
        if (isOfBoss(sound.getLocation(), sound.getSource()) && !sound.isRelative()) {
            raiseAllTheWay(StereoSounds.source(event.getChannel()), BOSS);
            return;
        }
        float times = times(sound.getLocation());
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
        return 1.0F;
    }

    /** Whether a boss makes this sound, or something that it has thrown. Their music is a "record" for Minecraft. Thor calls his hammer with the same snap as a player, but it comes from an enemy then. */
    static boolean isOfBoss(ResourceLocation sound, SoundSource kind) {
        String name = sound.getPath();
        return kind == SoundSource.HOSTILE && DivineRelics.MODID.equals(sound.getNamespace()) && (name.startsWith("thor_") && !name.equals(LAST_WORDS) || name.equals(RelicSound.MJOLNIR_CALL.id()) || BossSounds.isOfBoss(name));
    }

    /**
     * For a sound that may move: Minecraft sets its volume again and again. So it is not that which changes, but how it fades. It is so many times as loud at every distance, and ends as far away as before.
     */
    static void raiseAllTheWay(int source, float times) {
        if (!StereoSounds.fades(source)) { // right beside the listener
            raise(source, times);
            return;
        }
        float reach = AL10.alGetSourcef(source, AL10.AL_MAX_DISTANCE);
        AL10.alSourcef(source, AL10.AL_MAX_GAIN, times * AL10.alGetSourcef(source, AL10.AL_MAX_GAIN));
        AL10.alSourcef(source, AL10.AL_REFERENCE_DISTANCE, reach - (reach - AL10.alGetSourcef(source, AL10.AL_REFERENCE_DISTANCE)) / times);
    }

    /** @param source the number that OpenAL knows the sound by; Minecraft has just started it */
    static void raise(int source, float times) {
        AL10.alSourcef(source, AL10.AL_MAX_GAIN, times * AL10.alGetSourcef(source, AL10.AL_MAX_GAIN));
        AL10.alSourcef(source, AL10.AL_GAIN, times * AL10.alGetSourcef(source, AL10.AL_GAIN));
    }
}
