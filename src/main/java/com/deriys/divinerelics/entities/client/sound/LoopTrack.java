package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/** The loops of one thing, of which only one is heard at a time: when the hammer stops flying and begins to tumble, one fades out while the next one fades in. */
@OnlyIn(Dist.CLIENT)
public final class LoopTrack {
    /** Minecraft drops a sound when the player has turned it off, and all of them when the resources are loaded again. After so many ticks it is tried once more. */
    private static final int TRIES_AGAIN = 20;

    /** What plays the loops. */
    interface Speaker {
        void play(SoundInstance sound);

        boolean plays(SoundInstance sound);

        /** Whether the player wants to hear this kind of sound at all. */
        boolean isOn(SoundSource source);

        boolean isSilent(SoundEvent event);
    }

    private static final Speaker GAME = new Speaker() {
        @Override
        public void play(SoundInstance sound) {
            Minecraft.getInstance().getSoundManager().play(sound);
        }

        /** Minecraft goes on to say that a sound is active when the player has turned it off. */
        @Override
        public boolean plays(SoundInstance sound) {
            return this.isOn(sound.getSource()) && Minecraft.getInstance().getSoundManager().isActive(sound);
        }

        @Override
        public boolean isOn(SoundSource source) {
            Options options = Minecraft.getInstance().options;
            return options.getSoundSourceVolume(SoundSource.MASTER) > 0.0F && options.getSoundSourceVolume(source) > 0.0F;
        }

        @Override
        public boolean isSilent(SoundEvent event) {
            return Recordings.isSilent(event.getLocation());
        }
    };

    private final Speaker speaker;
    @Nullable
    private SoundEvent now;
    @Nullable
    private HeldSound sound;
    private int age;

    public LoopTrack() {
        this(GAME);
    }

    LoopTrack(Speaker speaker) {
        this.speaker = speaker;
    }

    /**
     * To be called in every tick.
     *
     * @param event what is to be heard now, or {@code null} for nothing
     * @param begin makes the loop when it begins
     */
    public void play(@Nullable SoundEvent event, Function<SoundEvent, HeldSound> begin) {
        this.age++;
        boolean lost = this.sound != null && this.age >= TRIES_AGAIN && !this.speaker.plays(this.sound);
        if (event == this.now && !lost) {
            return;
        }
        if (this.sound != null) {
            this.sound.end();
            this.sound = null;
        }
        this.now = event;
        this.age = 0;
        if (event != null && !this.speaker.isSilent(event)) {
            this.sound = begin.apply(event);
            if (this.speaker.isOn(this.sound.getSource())) {
                this.speaker.play(this.sound);
            }
        }
    }

    public void stop() {
        this.play(null, event -> null);
    }
}
