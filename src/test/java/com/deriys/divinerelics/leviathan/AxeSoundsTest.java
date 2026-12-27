package com.deriys.divinerelics.leviathan;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How loud the axe is (LA-14). What the server sends to each player, an arena test checks. */
class AxeSoundsTest {
    @Test
    void fadesLikeAnySoundInMono() {
        assertEquals(1.0F, AxeSounds.heard(0.0D, 1.0F, 16.0F));
        assertEquals(0.5F, AxeSounds.heard(8.0D, 1.0F, 16.0F));
        assertEquals(0.0F, AxeSounds.heard(16.0D, 1.0F, 16.0F));
        assertEquals(0.0F, AxeSounds.heard(100.0D, 1.0F, 16.0F));
        assertEquals(0.75F, AxeSounds.heard(32.0D, 8.0F, 128.0F), "a volume above 1 only reaches farther");
        assertEquals(0.25F, AxeSounds.heard(8.0D, 0.5F, 16.0F));
    }

    /** The recordings were measured as in ITU-R BS.1770, over their loudest 0.1 and 0.4 seconds: the trident's are quieter by 7 decibels (throw) and 9 (hits, return). */
    @Test
    void theRecordingsArePlayedAsLoudAsTheTridents() throws IOException {
        assertEquals(0.45D, recording("leviathan_throw").getAsJsonObject().get("volume").getAsDouble());
        assertEquals(0.35D, recording("leviathan_ground_impact").getAsJsonObject().get("volume").getAsDouble());
        assertEquals(0.35D, recording("leviathan_return").getAsJsonObject().get("volume").getAsDouble());
        assertEquals(128, recording("leviathan_return").getAsJsonObject().get("attenuation_distance").getAsInt(), "16 blocks times the volume of the way back");
        for (String hammer : List.of("mjolnir_throw", "mjolnir_ground_impact", "mjolnir_thunder", "mjolnir_return")) {
            assertTrue(recording(hammer).isJsonPrimitive(), hammer + " should be played as it was recorded");
        }
    }

    /** A recording in mono would fade twice: Minecraft lets that one fade by itself. */
    @Test
    void onlyRecordingsInStereoNeedToFade() throws IOException {
        for (String name : List.of("leviathan_throw", "leviathan_ground_impact", "leviathan_return")) {
            try (InputStream file = AxeSoundsTest.class.getResourceAsStream("/assets/divinerelics/sounds/" + name + ".ogg")) {
                String start = new String(file.readNBytes(200), StandardCharsets.ISO_8859_1);
                assertEquals(2, start.charAt(start.indexOf("\u0001vorbis") + 11), "channels of " + name);
            }
        }
    }

    private static JsonElement recording(String sound) throws IOException {
        try (InputStream file = AxeSoundsTest.class.getResourceAsStream("/assets/divinerelics/sounds.json")) {
            JsonObject sounds = JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
            return sounds.getAsJsonObject(sound).getAsJsonArray("sounds").get(0);
        }
    }
}
