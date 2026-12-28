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

/** How loud the axe is (LA-14). How loud it is for each player, an arena test checks. */
class AxeSoundsTest {
    /** The recordings were measured as in ITU-R BS.1770, over their loudest 0.1 and 0.4 seconds: the trident's are quieter by 7 decibels (throw) and 9 (hits, return). */
    @Test
    void theRecordingsArePlayedAsLoudAsTheTridents() throws IOException {
        assertEquals(0.45D, recording("leviathan_throw").getAsJsonObject().get("volume").getAsDouble());
        assertEquals(0.35D, recording("leviathan_ground_impact").getAsJsonObject().get("volume").getAsDouble());
        assertEquals(0.35D, 8.0D * recording("leviathan_return").getAsJsonObject().get("volume").getAsDouble(), "the axe is sent on its way back with the volume 8");
        assertEquals(128, recording("leviathan_return").getAsJsonObject().get("attenuation_distance").getAsInt());
        for (String hammer : List.of("mjolnir_throw", "mjolnir_ground_impact", "mjolnir_thunder", "mjolnir_return")) {
            assertTrue(recording(hammer).isJsonPrimitive(), hammer + " should be played as it was recorded");
        }
    }

    private static JsonElement recording(String sound) throws IOException {
        try (InputStream file = AxeSoundsTest.class.getResourceAsStream("/assets/divinerelics/sounds.json")) {
            JsonObject sounds = JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
            return sounds.getAsJsonObject(sound).getAsJsonArray("sounds").get(0);
        }
    }
}
