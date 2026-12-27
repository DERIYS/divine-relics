package com.deriys.divinerelics.leviathan;

import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Lets the sounds of the axe fade with the distance, like those of a trident. Its recordings are in stereo, and Minecraft plays those equally loud from
 * everywhere, so each player is told how loud it is where they are. How loud the axe is close by, sounds.json says.
 */
public final class AxeSounds {
    private AxeSounds() {
    }

    /** @param volume as everywhere in Minecraft: above 1 it is not louder, but can be heard from farther away, 16 blocks times the volume */
    public static void play(ServerLevel level, Vec3 place, SoundEvent sound, SoundSource source, float volume, float pitch) {
        long seed = level.random.nextLong();
        for (ServerPlayer player : level.players()) {
            float heard = heard(player.getEyePosition().distanceTo(place), volume, sound.getRange(volume));
            if (heard > 0.0F) {
                player.connection.send(new ClientboundSoundPacket(sound, source, place.x, place.y, place.z, heard, pitch, seed));
            }
        }
    }

    /** How loud Minecraft would play a recording in mono at this distance. */
    static float heard(double distance, float volume, float range) {
        return (float) (Math.min(1.0D, volume) * Math.max(0.0D, 1.0D - distance / range));
    }
}
