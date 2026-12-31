package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Which events have a recording made for them in the sounds folder, and which only something that stands in for one.
 * <p>
 * {@code sounds.json} already names the recordings of all events. Minecraft leaves out those that are missing, and chooses among the others by their weight. The mod's own ones weigh so much
 * that nothing else is ever chosen beside them: whoever puts a file into the folder has not to change anything else.
 */
@OnlyIn(Dist.CLIENT)
public final class Recordings {
    /** What every recording made for an event weighs in {@code sounds.json}. */
    public static final int WEIGHT = 1_000_000;

    private Recordings() {
    }

    /** Whether there is a recording made for this event. */
    public static boolean has(SoundEvent event) {
        return weight(event.getLocation()) >= WEIGHT;
    }

    /** Whether this is a recording made for its event, and nothing that stands in for one. */
    public static boolean isOne(Sound sound) {
        return sound.getWeight() >= WEIGHT;
    }

    /** Whether there is nothing to be heard at this event yet, not even something that stands in. */
    public static boolean isSilent(ResourceLocation event) {
        return weight(event) == 0;
    }

    private static int weight(ResourceLocation event) {
        WeighedSoundEvents sounds = Minecraft.getInstance().getSoundManager().getSoundEvent(event);
        return sounds == null ? 0 : sounds.getWeight();
    }

    /** Plays the recording made for this event at a place, if there is one. Returns whether there is. */
    public static boolean play(SoundEvent event, SoundSource source, Vec3 place, double volume) {
        if (!has(event)) {
            return false;
        }
        playAnyway(event, source, place, volume);
        return true;
    }

    /** The same, also if there is only something that stands in for a recording. */
    public static void playAnyway(SoundEvent event, SoundSource source, Vec3 place, double volume) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event, source, (float) volume, pitch(), SoundInstance.createUnseededRandom(), place.x, place.y, place.z));
    }

    /** Plays the loop made for this event at a place, for so many ticks at most. */
    public static void playFor(SoundEvent event, SoundSource source, Vec3 place, int ticks, BooleanSupplier lasts) {
        if (has(event)) {
            Level level = Minecraft.getInstance().level;
            long end = level.getGameTime() + ticks;
            Minecraft.getInstance().getSoundManager().play(HeldSound.loop(event, source, () -> level.getGameTime() < end && lasts.getAsBoolean()).at(() -> place));
        }
    }

    /** The same for something that moves: the recording goes along with it, to its end. */
    static void playAlong(SoundEvent event, SoundSource source, Supplier<Vec3> place) {
        if (has(event)) {
            Minecraft.getInstance().getSoundManager().play(HeldSound.once(event, source, () -> true).at(place));
        }
    }

    /** Plays what a player does, see {@link HeldSound#with}, also if there is only something that stands in for a recording. */
    public static void playWith(Player player, Supplier<SoundEvent> sound) {
        SoundEvent event = sound.get();
        if (!isSilent(event.getLocation())) {
            Minecraft mc = Minecraft.getInstance();
            float pitch = pitch();
            mc.getSoundManager().play(HeldSound.with(event, player == mc.player, () -> PlayerSounds.middle(player), () -> !player.isRemoved()).high(() -> pitch));
        }
    }

    /** Recordings are played as they were made. Only a little higher or lower, so that they do not sound the same each time. */
    static float pitch() {
        return 0.96F + 0.08F * Minecraft.getInstance().level.random.nextFloat();
    }
}
