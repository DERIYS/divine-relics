package com.deriys.divinerelics.entities.client;

import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.SOFTLoopback;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays a tone with the OpenAL of the game, but into memory instead of a loudspeaker, and measures what would come out of it (SO-1 to SO-3). */
class StereoSoundsTest {
    private static final int RATE = 48000;
    /** As far as Minecraft lets one hear a sound with the volume 1. */
    private static final float REACH = 16.0F;
    private static long device;
    private static long context;

    /** How loud it is at the left and at the right ear. */
    private record Heard(double left, double right) {
        double loudness() {
            return Math.sqrt(this.left * this.left + this.right * this.right);
        }
    }

    private interface Change {
        void apply(int source);
    }

    @BeforeAll
    static void openALoudspeakerInMemory() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap(); // the sounds of the mod need the registries
        device = SOFTLoopback.alcLoopbackOpenDeviceSOFT((ByteBuffer) null);
        context = ALC10.alcCreateContext(device, new int[]{SOFTLoopback.ALC_FORMAT_CHANNELS_SOFT, SOFTLoopback.ALC_STEREO_SOFT,
                SOFTLoopback.ALC_FORMAT_TYPE_SOFT, SOFTLoopback.ALC_FLOAT_SOFT, ALC10.ALC_FREQUENCY, RATE, 0});
        ALC10.alcMakeContextCurrent(context);
        AL.createCapabilities(ALC.createCapabilities(device));
        AL10.alEnable(512); // from here on as Minecraft does it (Library, Listener, Channel)
        AL10.alListenerfv(AL10.AL_ORIENTATION, new float[]{0, 0, -1, 0, 1, 0});
    }

    @AfterAll
    static void close() {
        ALC10.alcMakeContextCurrent(0L);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
    }

    private static Heard play(int channels, float x, float z, float volume, Change change) {
        return play(channels, x, z, volume, 440.0D, change);
    }

    private static Heard play(int channels, float x, float z, float volume, double hertz, Change change) {
        short[] tone = new short[RATE / 4 * channels];
        for (int i = 0; i < tone.length; i++) {
            tone[i] = (short) (10000 * Math.sin(2.0D * Math.PI * hertz * (i / channels) / RATE));
        }
        int buffer = AL10.alGenBuffers();
        AL10.alBufferData(buffer, channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, tone, RATE);
        int source = AL10.alGenSources();
        AL10.alSourcef(source, AL10.AL_GAIN, volume);
        AL10.alSourcei(source, AL10.AL_DISTANCE_MODEL, 53251);
        AL10.alSourcef(source, AL10.AL_MAX_DISTANCE, REACH);
        AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 1.0F);
        AL10.alSourcef(source, AL10.AL_REFERENCE_DISTANCE, 0.0F);
        AL10.alSourcefv(source, AL10.AL_POSITION, new float[]{x, 0, z});
        AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
        AL10.alSourcePlay(source);
        change.apply(source);
        float[] heard = new float[RATE / 5 * 2];
        SOFTLoopback.alcRenderSamplesSOFT(device, heard, heard.length / 2);
        AL10.alDeleteSources(source);
        AL10.alDeleteBuffers(buffer);
        double left = 0.0D;
        double right = 0.0D;
        for (int i = heard.length / 2; i < heard.length; i += 2) { // the second half, when nothing changes any more
            left += heard[i] * heard[i];
            right += heard[i + 1] * heard[i + 1];
        }
        return new Heard(Math.sqrt(left), Math.sqrt(right));
    }

    private static double stereo(float distance, Change change) {
        return play(2, 0, -distance, 1.0F, change).loudness() / play(2, 0, 0, 1.0F, source -> { }).loudness();
    }

    @Test
    void withoutHelpStereoDoesNotFade() {
        assertEquals(1.0D, stereo(12.0F, source -> { }), 0.01D);
    }

    /** SO-12 */
    @Test
    void theParryAndTheEndOfADiveAreRaised() {
        assertEquals(LouderSounds.PARRY, LouderSounds.times(new ResourceLocation("divinerelics", "guardian_shield_parry")));
        assertEquals(LouderSounds.DIVE, LouderSounds.times(new ResourceLocation("divinerelics", "mjolnir_dive_hit")));
    }

    /** SO-12, in mono and in stereo, at the player's own place and farther away. */
    @Test
    void whatNobodyMayMissIsLouderThanItWasRecorded() {
        for (int channels = 1; channels <= 2; channels++) {
            for (float distance : new float[]{1.0F, 8.0F}) {
                Change asUsual = source -> StereoSounds.place(source, SoundSource.HOSTILE);
                double before = play(channels, 0, -distance, 1.0F, asUsual).loudness();
                double after = play(channels, 0, -distance, 1.0F, source -> {
                    asUsual.apply(source);
                    LouderSounds.raise(source, LouderSounds.PARRY);
                }).loudness();
                assertEquals(LouderSounds.PARRY, after / before, 0.1D, channels + " channels, " + distance + " blocks away");
            }
        }
    }

    /** SO-12: also a shout that goes along with the boss, whose volume Minecraft sets anew in every tick, and an attack in stereo right beside the player, where that does not fade. */
    @Test
    void whatABossDoesIsLouderAtEveryDistance() {
        for (int channels = 1; channels <= 2; channels++) {
            for (float distance : new float[]{1.0F, 4.0F, 8.0F, 14.0F}) {
                for (boolean moves : new boolean[]{true, false}) {
                    Change asUsual = moves ? StereoSounds::follow : source -> StereoSounds.place(source, SoundSource.HOSTILE);
                    double before = play(channels, 0, -distance, 1.0F, asUsual).loudness();
                    double after = play(channels, 0, -distance, 1.0F, source -> {
                        asUsual.apply(source);
                        LouderSounds.raiseAllTheWay(source, LouderSounds.BOSS);
                        if (moves) {
                            AL10.alSourcef(source, AL10.AL_GAIN, 1.0F);
                        }
                    }).loudness();
                    assertEquals(LouderSounds.BOSS, after / before, 0.05D, channels + " channels, " + distance + " blocks away, " + (moves ? "a shout" : "an attack"));
                }
            }
            assertEquals(0.0D, play(channels, 0, -REACH - 1.0F, 1.0F, source -> {
                StereoSounds.place(source, SoundSource.HOSTILE);
                LouderSounds.raiseAllTheWay(source, LouderSounds.BOSS);
            }).loudness(), 1.0E-4D, channels + " channels: nobody hears it from farther away than before");
        }
    }

    /** SO-12 */
    @Test
    void onlyWhatBossesDoIsRaisedForThem() {
        for (String name : new String[]{"sigrun_plunge", "hrolf_shout", "frost_ancient_missile_hit", "thor_melee_attack", "thor_ambient_3", "mjolnir_call"}) {
            assertTrue(LouderSounds.isOfBoss(new ResourceLocation("divinerelics", name), SoundSource.HOSTILE), name);
        }
        assertFalse(LouderSounds.isOfBoss(new ResourceLocation("divinerelics", "thor_death_sound"), SoundSource.HOSTILE), "his last words are loud enough");
        assertFalse(LouderSounds.isOfBoss(new ResourceLocation("divinerelics", "sigrun_fight_music"), SoundSource.RECORDS), "the music");
        assertFalse(LouderSounds.isOfBoss(new ResourceLocation("divinerelics", "mjolnir_call"), SoundSource.PLAYERS), "the player's own snap");
    }

    /** SO-11, in mono and in stereo: as loud as recorded nearby, half as loud after 24 blocks, a seventh after 100, wherever the sound was when it began. In stereo a little quieter nearby. */
    @Test
    void theFlyingHammerFadesAsInNature() {
        for (int channels = 1; channels <= 2; channels++) {
            double before = 2.0D;
            for (float distance : new float[]{4.0F, 8.0F, 16.0F, 24.0F, 50.0F, 100.0F}) {
                double heard = flying(channels, distance, 1.0F, 440.0D) / play(channels, 0, 0, 1.0F, source -> { }).loudness();
                assertEquals(Math.min(1.0D, 16.0D / (8.0D + distance)), heard, channels == 1 ? 0.03D : distance < 20.0F ? 0.33D : 0.06D, channels + " channels, " + distance + " blocks away");
                assertTrue(heard < before || channels == 1 && distance <= 8.0F, "it should get quieter all the way");
                before = heard;
            }
        }
    }

    /** SO-11: also for a loop that fades out in the hand, and for a player who has turned the sounds of players down. */
    @Test
    void theFlyingHammerIsHalfAsLoudWithHalfTheVolume() {
        for (int channels = 1; channels <= 2; channels++) {
            for (float distance : new float[]{0.0F, 2.0F, 8.0F, 50.0F}) {
                assertEquals(0.5D, flying(channels, distance, 0.5F, 440.0D) / flying(channels, distance, 1.0F, 440.0D), 0.02D, channels + " channels, " + distance + " blocks away");
            }
        }
    }

    /** SO-11: the air swallows high notes. */
    @Test
    void theFlyingHammerGetsDullerFarAway() {
        double nearby = flying(1, 8.0F, 1.0F, 8000.0D) / flying(1, 8.0F, 1.0F, 440.0D);
        double farAway = flying(1, 100.0F, 1.0F, 8000.0D) / flying(1, 100.0F, 1.0F, 440.0D);
        assertTrue(farAway < 0.4D * nearby, "high notes should lose more than deep ones, but keep " + farAway / nearby);
    }

    private static double flying(int channels, float distance, float volume, double tone) {
        return play(channels, 0, 0, volume, tone, source -> {
            StereoSounds.follow(source);
            DistantSounds.fade(source);
            AL10.alSourcefv(source, AL10.AL_POSITION, new float[]{0, 0, -distance});
        }).loudness();
    }

    /** A loop fades in at the player's own hand, and then it flies away. */
    @Test
    void aLoopThatBeginsSilentlyFadesOnItsWay() {
        for (float distance : new float[]{8.0F, 12.0F, 17.0F}) {
            double heard = play(2, 0, 0, 0.0F, source -> {
                StereoSounds.follow(source);
                AL10.alSourcef(source, AL10.AL_GAIN, 1.0F);
                AL10.alSourcefv(source, AL10.AL_POSITION, new float[]{0, 0, -distance});
            }).loudness() / play(2, 0, 0, 1.0F, source -> { }).loudness();
            assertEquals(Math.max(0.0D, 1.0D - distance / REACH), heard, 0.03D, distance + " blocks away");
        }
    }

    @Test
    void theSoundsOfPlayersFade() {
        Change fades = source -> StereoSounds.place(source, SoundSource.PLAYERS);
        assertEquals(1.0D, stereo(0.0F, fades), 0.01D);
        assertEquals(0.5D, stereo(8.0F, fades), 0.01D);
        assertEquals(0.25D, stereo(12.0F, fades), 0.01D);
        assertEquals(0.0D, stereo(17.0F, fades), 0.01D);
    }

    /** Minecraft does that in every tick for a sound that moves, for example with a thrown spear. */
    @Test
    void staysFadedWhenMinecraftSetsTheVolumeAgain() {
        for (SoundSource kind : new SoundSource[]{SoundSource.PLAYERS, SoundSource.HOSTILE}) {
            assertEquals(0.5D, stereo(8.0F, source -> {
                StereoSounds.place(source, kind);
                AL10.alSourcef(source, AL10.AL_GAIN, 1.0F);
            }), 0.03D);
        }
    }

    @Test
    void enemiesFadeAndAreHeardFromTheirSide() {
        Change enemy = source -> StereoSounds.place(source, SoundSource.HOSTILE);
        assertEquals(0.875D, stereo(2.0F, enemy), 0.04D, "in front of the player it should be no quieter than the distance makes it");
        assertEquals(0.5D, stereo(8.0F, enemy), 0.03D);
        assertEquals(0.25D, stereo(12.0F, enemy), 0.03D);
        assertEquals(0.0D, stereo(17.0F, enemy), 0.01D);
        Heard onTheRight = play(2, 4, 0, 1.0F, enemy);
        Heard onTheLeft = play(2, -4, 0, 1.0F, enemy);
        assertTrue(onTheRight.right > 3.0D * onTheRight.left, onTheRight.toString());
        assertTrue(onTheLeft.left > 3.0D * onTheLeft.right, onTheLeft.toString());
    }

    @Test
    void onlyEnemiesAreHeardFromTheirSide() {
        for (SoundSource kind : new SoundSource[]{SoundSource.PLAYERS, SoundSource.NEUTRAL}) {
            Heard onTheRight = play(2, 4, 0, 1.0F, source -> StereoSounds.place(source, kind));
            assertEquals(onTheRight.left, onTheRight.right, 0.01D * onTheRight.left);
        }
    }

    /** Minecraft plays the sounds of a player's own shield and weapon in the block below them, about two blocks from their ears. */
    @Test
    void whatIsAtThePlayersOwnFeetStaysAsItIs() {
        for (SoundSource kind : new SoundSource[]{SoundSource.PLAYERS, SoundSource.HOSTILE}) {
            Heard own = play(2, 0, 0, 1.0F, source -> {
                AL10.alSource3f(source, AL10.AL_POSITION, 0.5F, -2.1F, 0.5F);
                StereoSounds.place(source, kind);
            });
            assertEquals(play(2, 0, 0, 1.0F, source -> { }), own);
        }
    }

    @Test
    void quietSoundsStayQuiet() {
        for (SoundSource kind : new SoundSource[]{SoundSource.PLAYERS, SoundSource.HOSTILE}) {
            Change placed = source -> StereoSounds.place(source, kind);
            assertEquals(0.3D, play(2, 0, -8, 0.3F, placed).loudness() / play(2, 0, -8, 1.0F, placed).loudness(), 0.01D);
        }
    }

    @Test
    void soundsInMonoStayAsTheyAre() {
        for (SoundSource kind : new SoundSource[]{SoundSource.PLAYERS, SoundSource.HOSTILE}) {
            assertEquals(play(1, 4, -4, 1.0F, source -> { }), play(1, 4, -4, 1.0F, source -> StereoSounds.place(source, kind)));
        }
    }

    @Test
    void musicAndTheSoundsOfOthersAreLeftAlone() {
        assertTrue(StereoSounds.isInTheWorld(new ResourceLocation("divinerelics", "draugr_attack"), SoundSource.HOSTILE));
        assertTrue(StereoSounds.isInTheWorld(new ResourceLocation("divinerelics", "leviathan_throw"), SoundSource.PLAYERS));
        assertFalse(StereoSounds.isInTheWorld(new ResourceLocation("divinerelics", "thor_fight_music_loop"), SoundSource.RECORDS));
        assertFalse(StereoSounds.isInTheWorld(new ResourceLocation("minecraft", "entity.zombie.ambient"), SoundSource.HOSTILE));
    }
}
