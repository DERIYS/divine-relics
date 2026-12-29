package com.deriys.divinerelics.entities.client.miniboss;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MB-18: the recordings of the fight music, and how it is played. Minecraft would only write a line into its log if a recording were missing. */
class BossMusicTest {
    private static JsonObject read(String file) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(open(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static InputStream open(String file) {
        return Objects.requireNonNull(BossMusicTest.class.getResourceAsStream("/assets/divinerelics/" + file), file);
    }

    @ParameterizedTest
    @ValueSource(strings = {"hateful", "traveller", "frost_ancient", "dreki", "sigrun", "hrolf"})
    void everyBossHasItsMusic(String boss) throws Exception {
        JsonObject music = sound(boss + "_fight_music").getAsJsonObject();
        assertTrue(music.has("stream") && music.get("stream").getAsBoolean(), "minutes of music must not be unpacked all at once");
        assertTrue(seconds(music.get("name").getAsString()) > 60.0D, "the music of " + boss + " is very short");
        double ending = seconds(sound(boss + "_fight_ending").getAsString());
        assertTrue(ending > 1.0D && ending * 20.0D < BossMusic.LONGEST_ENDING, "the ending of " + boss + " would be cut off after " + BossMusic.LONGEST_ENDING + " ticks: it has " + ending + " seconds");
        assertTrue(read("lang/en_us.json").has("sounds.divinerelics." + boss + "_fight_music"), "the music of " + boss + " has no name");
    }

    private static JsonElement sound(String name) throws Exception {
        JsonObject entry = read("sounds.json").getAsJsonObject(name);
        assertNotNull(entry, name + " is missing in sounds.json");
        return entry.getAsJsonArray("sounds").get(0);
    }

    /** How long a recording is: the last page of an Ogg file says how many samples it has, and the first one how many there are in a second. */
    private static double seconds(String name) throws Exception {
        try (InputStream file = open("sounds/" + name.replace("divinerelics:", "") + ".ogg")) {
            byte[] bytes = file.readAllBytes();
            ByteBuffer ogg = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            assertEquals("OggS", new String(bytes, 0, 4, StandardCharsets.US_ASCII), name + " is no Ogg file");
            int last = bytes.length - 4;
            while (ogg.getInt(last) != ogg.getInt(0)) {
                last--;
            }
            return (double) ogg.getLong(last + 6) / ogg.getInt(40);
        }
    }

    private static BossMusic.Tune tune(boolean music) {
        return new BossMusic.Tune(new SoundEvent(new ResourceLocation("divinerelics", "test")), null, music);
    }

    @Test
    void theMusicIsPlayedOverAndOverAndTheEndingOnce() {
        assertTrue(tune(true).isLooping());
        assertEquals(0, tune(true).getDelay(), "there would be a pause before it begins again");
        assertFalse(tune(false).isLooping());
    }

    @Test
    void itIsARecordThatIsEquallyLoudEverywhere() {
        for (BossMusic.Tune tune : List.of(tune(true), tune(false))) {
            assertEquals(SoundSource.RECORDS, tune.getSource());
            assertEquals(SoundInstance.Attenuation.NONE, tune.getAttenuation());
            assertTrue(tune.isRelative());
            assertEquals(4.0F, tune.getLoudness(), "as Minecraft plays music discs");
        }
    }

    /** What is heard is the loudness times what the player has set, but never more than 1. */
    @ParameterizedTest
    @ValueSource(floats = {1.0F, 0.6F, 0.25F, 0.1F})
    void itFadesOutEvenlyWhenThePlayerGetsAway(float slider) {
        BossMusic.Tune tune = tune(true);
        tune.fade(false, slider);
        float before = Math.min(1.0F, tune.getLoudness() * slider);
        assertEquals(Math.min(1.0F, 4.0F * slider), before, 1.0E-4F, "as loud as a music disc");
        float step = before / 40.0F;
        for (int tick = 1; tick < 40; tick++) {
            tune.fade(true, slider);
            float now = tune.getLoudness() * slider;
            assertEquals(step, before - now, 1.0E-4F, "in tick " + tick);
            assertFalse(tune.isStopped());
            before = now;
        }
        tune.fade(true, slider);
        tune.fade(true, slider);
        assertTrue(tune.isStopped());
    }

    @Test
    void itComesBackWhenThePlayerReturnsInTime() {
        BossMusic.Tune tune = tune(true);
        for (int tick = 0; tick < 60; tick++) {
            tune.fade(tick < 20, 1.0F);
        }
        assertEquals(1.0F, tune.getLoudness(), 1.0E-4F);
        assertFalse(tune.isStopped());
    }
}
