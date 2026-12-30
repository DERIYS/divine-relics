package com.deriys.divinerelics.thor;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TH-20: the server only knows by these numbers when the music of a fight with Thor has come to its end. */
class ThorMusicTest {
    @Test
    void theRecordingsAreAsLongAsTheServerBelieves() throws Exception {
        assertEquals(ThorMusic.WHOLE, ticks("thor_fight_music"), 1.0D);
        assertEquals(ThorMusic.LOOP, ticks("thor_fight_music_loop"), 1.0D);
    }

    /** The last page of an .ogg file says how many samples there are in all, and the first one how many there are in a second. */
    private static double ticks(String recording) throws Exception {
        byte[] file;
        try (InputStream stream = ThorMusicTest.class.getResourceAsStream("/assets/divinerelics/sounds/" + recording + ".ogg")) {
            file = Objects.requireNonNull(stream, recording).readAllBytes();
        }
        String text = new String(file, StandardCharsets.ISO_8859_1);
        ByteBuffer numbers = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        int perSecond = numbers.getInt(text.indexOf("\1vorbis") + 12);
        return 20.0D * numbers.getLong(text.lastIndexOf("OggS") + 6) / perSecond;
    }
}
