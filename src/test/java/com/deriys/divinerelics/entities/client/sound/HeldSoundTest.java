package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** SO-6 and SO-8: how a loop comes, goes along and goes, and that only one is heard at a time. Minecraft asks for volume and place once a tick. */
class HeldSoundTest {
    private static final SoundEvent FLY = event("fly");
    private static final SoundEvent TUMBLE = event("tumble");
    private boolean lasts = true;
    private Vec3 place = new Vec3(1.0D, 2.0D, 3.0D);

    private static SoundEvent event(String name) {
        return new SoundEvent(new ResourceLocation("divinerelics", name));
    }

    /** What the sound would be without what its recording says, which only the game knows. */
    private static float volume(HeldSound sound) throws ReflectiveOperationException {
        var field = net.minecraft.client.resources.sounds.AbstractSoundInstance.class.getDeclaredField("volume");
        field.setAccessible(true);
        return field.getFloat(sound);
    }

    private HeldSound loop(SoundEvent event) {
        return HeldSound.loop(event, SoundSource.PLAYERS, () -> this.lasts).at(() -> this.place).loud(() -> 0.8D);
    }

    @Test
    void aLoopFadesInAndRunsWithoutAPause() throws Exception {
        HeldSound loop = this.loop(FLY);
        assertTrue(loop.isLooping());
        assertEquals(0, loop.getDelay());
        assertTrue(loop.canStartSilent(), "Minecraft would not begin a sound that cannot be heard yet");
        assertEquals(0.0F, volume(loop), "it would begin with a click");
        loop.tick();
        assertEquals(0.4F, volume(loop), 1.0E-4F);
        loop.tick();
        loop.tick();
        assertEquals(0.8F, volume(loop), 1.0E-4F);
    }

    @Test
    void itFadesOutWhereItWasWhenItIsOver() throws Exception {
        HeldSound loop = this.loop(FLY);
        loop.tick();
        loop.tick();
        this.lasts = false;
        this.place = new Vec3(50.0D, 0.0D, 0.0D);
        float before = volume(loop);
        int ticks = 0;
        while (!loop.isStopped()) {
            loop.tick();
            assertTrue(loop.isStopped() || volume(loop) < before, "it does not get quieter");
            before = volume(loop);
            assertEquals(1.0D, loop.getX(), "it jumps to somewhere else");
            assertTrue(++ticks < 10, "it does not end");
        }
        assertTrue(ticks >= 2 && ticks <= 6, "it needs between 0.1 and 0.3 seconds, not " + ticks + " ticks");
    }

    @Test
    void itGoesAlong() {
        HeldSound loop = this.loop(FLY);
        this.place = new Vec3(5.0D, 6.0D, 7.0D);
        loop.tick();
        assertEquals(new Vec3(5.0D, 6.0D, 7.0D), new Vec3(loop.getX(), loop.getY(), loop.getZ()));
    }

    @Test
    void aWholeMovementBeginsAtOnceAndCanBeBrokenOff() throws Exception {
        HeldSound movement = HeldSound.once(FLY, SoundSource.PLAYERS, () -> this.lasts).at(() -> this.place);
        assertFalse(movement.isLooping());
        assertEquals(1.0F, volume(movement), "its first moment would be missing");
        for (int i = 0; i < 100; i++) {
            movement.tick();
        }
        assertFalse(movement.isStopped());
        this.lasts = false;
        for (int i = 0; i < 6; i++) {
            movement.tick();
        }
        assertTrue(movement.isStopped());
    }

    // ---------------------------------------------------------------- one at a time

    private static final class Speaker implements LoopTrack.Speaker {
        private final List<SoundInstance> played = new ArrayList<>();
        private final Set<SoundEvent> silent = new HashSet<>();
        private boolean isOn = true;
        private boolean isWanted = true;

        @Override
        public void play(SoundInstance sound) {
            this.played.add(sound);
        }

        @Override
        public boolean plays(SoundInstance sound) {
            return this.isOn;
        }

        @Override
        public boolean isOn(SoundSource source) {
            return this.isWanted;
        }

        @Override
        public boolean isSilent(SoundEvent event) {
            return this.silent.contains(event);
        }

        private HeldSound last() {
            return (HeldSound) this.played.get(this.played.size() - 1);
        }
    }

    private final Speaker speaker = new Speaker();
    private final LoopTrack track = new LoopTrack(this.speaker);

    @Test
    void oneLoopFollowsAnother() {
        for (int i = 0; i < 50; i++) {
            this.track.play(FLY, this::loop);
        }
        assertEquals(1, this.speaker.played.size(), "the same loop must not begin again in every tick");
        HeldSound flies = this.speaker.last();
        this.track.play(TUMBLE, this::loop);
        assertEquals(2, this.speaker.played.size());
        assertTrue(flies.isEnding(), "both would be heard on top of one another");
        assertFalse(this.speaker.last().isEnding());
        this.track.stop();
        assertTrue(this.speaker.last().isEnding());
        assertEquals(2, this.speaker.played.size());
    }

    @Test
    void anEventWithoutAnySoundOnlyEndsTheLastOne() {
        this.speaker.silent.add(TUMBLE);
        this.track.play(FLY, this::loop);
        this.track.play(TUMBLE, this::loop);
        assertEquals(1, this.speaker.played.size());
        assertTrue(this.speaker.last().isEnding());
    }

    @Test
    void aLoopThatMinecraftHasDroppedBeginsAgain() {
        this.track.play(FLY, this::loop);
        this.speaker.isOn = false; // for example when the resources were loaded again
        for (int i = 0; i < 15; i++) {
            this.track.play(FLY, this::loop);
        }
        assertEquals(1, this.speaker.played.size(), "it must not be tried in every tick");
        for (int i = 0; i < 15; i++) {
            this.track.play(FLY, this::loop);
        }
        assertEquals(2, this.speaker.played.size());
    }

    @Test
    void whoeverTurnsTheSoundsOffAndOnAgainHearsTheLoopAgain() {
        this.track.play(FLY, this::loop);
        this.speaker.isOn = this.speaker.isWanted = false;
        for (int i = 0; i < 100; i++) {
            this.track.play(FLY, this::loop);
        }
        assertEquals(1, this.speaker.played.size(), "nothing may begin that the player does not want to hear");
        this.speaker.isWanted = true;
        for (int i = 0; i < 25; i++) {
            this.track.play(FLY, this::loop);
        }
        assertEquals(2, this.speaker.played.size());
    }

    /** SO-16: from a place it would come from one side as soon as they move. */
    @Test
    void whatOneDoesOneselfIsInBothEars() throws Exception {
        HeldSound own = HeldSound.with(FLY, true, () -> this.place, () -> this.lasts);
        assertTrue(own.isRelative());
        assertEquals(1.0F, volume(own), "it has to be heard from its first moment on");
        for (int i = 0; i < 10; i++) {
            this.place = this.place.add(0.3D, 0.0D, 0.0D);
            own.tick();
            assertEquals(Vec3.ZERO, new Vec3(own.getX(), own.getY(), own.getZ()), "it is not in the middle any more");
            assertEquals(1.0F, volume(own));
        }
    }

    /** SO-16 */
    @Test
    void whatOthersDoGoesAlongWithThem() throws Exception {
        HeldSound theirs = HeldSound.with(FLY, false, () -> this.place, () -> this.lasts);
        assertFalse(theirs.isRelative());
        assertEquals(SoundInstance.Attenuation.LINEAR, theirs.getAttenuation());
        assertEquals(1.0F, volume(theirs));
        for (int i = 0; i < 10; i++) {
            this.place = this.place.add(0.3D, 0.0D, 0.0D);
            theirs.tick();
            assertEquals(this.place, new Vec3(theirs.getX(), theirs.getY(), theirs.getZ()), "it stays behind");
        }
        assertFalse(theirs.isLooping());
    }

    @Test
    void theWindInTheEarsHasNoPlace() {
        HeldSound wind = HeldSound.loop(FLY, SoundSource.PLAYERS, () -> true).inTheEars();
        assertTrue(wind.isRelative(), "StereoSounds would take it for something at the middle of the world and make it silent");
        assertEquals(SoundInstance.Attenuation.NONE, wind.getAttenuation());
    }
}
