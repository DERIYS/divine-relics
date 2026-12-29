package com.deriys.divinerelics.entities.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** SO-4: what plays for minutes is read bit by bit. Unpacked all at once, a piece of eight minutes takes 76 MB of memory and starts seconds late. */
class LongRecordingsTest {
    /** Longer than any sound of a fight, in bytes of its file. */
    private static final int LONG = 1_000_000;

    private static InputStream open(String file) {
        return Objects.requireNonNull(LongRecordingsTest.class.getResourceAsStream("/assets/divinerelics/" + file), file);
    }

    @Test
    void longRecordingsAreReadWhileTheyPlay() throws Exception {
        JsonObject sounds;
        try (InputStreamReader reader = new InputStreamReader(open("sounds.json"), StandardCharsets.UTF_8)) {
            sounds = JsonParser.parseReader(reader).getAsJsonObject();
        }
        int found = 0;
        for (Map.Entry<String, JsonElement> entry : sounds.entrySet()) {
            for (JsonElement sound : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
                if (name.startsWith("divinerelics:") && size(name) > LONG) {
                    found++;
                    assertTrue(sound.isJsonObject() && sound.getAsJsonObject().has("stream") && sound.getAsJsonObject().get("stream").getAsBoolean(), entry.getKey() + " would be unpacked all at once");
                }
            }
        }
        assertTrue(found >= 8, "only " + found + " long recordings, although Thor, the mini bosses and the discs have one each");
    }

    /** 0 for a recording that is not there yet: sounds.json names those as well (SO-5). */
    private static long size(String name) throws Exception {
        try (InputStream file = LongRecordingsTest.class.getResourceAsStream("/assets/divinerelics/sounds/" + name.replace("divinerelics:", "") + ".ogg")) {
            return file == null ? 0L : file.readAllBytes().length;
        }
    }
}
