package com.deriys.divinerelics.entities.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SO-18: all music is equally loud. It is read with the same library as in the game. */
class MusicLoudnessTest {
    /** How loud it has to be for the ear, in LUFS (ITU-R BS.1770). blockbench/remodel/tools/same_volume.py brings a new piece there. */
    private static final double TARGET = -18.0D;
    /** One second out of every four is listened to, so the result is only this exact. */
    private static final double EXACT = 1.0D;
    private static final int EVERY = 4;
    /** An ending is so short that all of it is listened to. It keeps its distance to its music, as it was recorded, but nobody may jump. */
    private static final double ENDING_EXACT = 4.0D;
    /** Whatever is this much quieter than the rest does not count, such as the last notes that fade away. */
    private static final double QUIET = 10.0D;

    private static InputStream open(String file) {
        return Objects.requireNonNull(MusicLoudnessTest.class.getResourceAsStream("/assets/divinerelics/" + file), file);
    }

    /** What lasts for minutes, and is therefore read bit by bit in the game (SO-4). */
    static List<String> music() throws Exception {
        try (InputStreamReader reader = new InputStreamReader(open("sounds.json"), StandardCharsets.UTF_8)) {
            List<String> names = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                for (JsonElement sound : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                    if (sound instanceof JsonObject written && written.has("stream") && written.get("stream").getAsBoolean()) {
                        names.add(written.get("name").getAsString().replace("divinerelics:", ""));
                    }
                }
            }
            assertTrue(names.size() >= 10, "music is missing: " + names);
            return names;
        }
    }

    static List<String> endings() throws Exception {
        return music().stream().filter(name -> name.endsWith("_fight_music") && !name.startsWith("thor")).map(name -> name.replace("_music", "_ending")).toList();
    }

    @ParameterizedTest
    @MethodSource("endings")
    void anEndingFitsItsMusic(String name) throws Exception {
        assertEquals(TARGET, loudness(name, 1), ENDING_EXACT, name + " is much louder or quieter than its music");
    }

    @ParameterizedTest
    @MethodSource("music")
    void allMusicIsEquallyLoud(String name) throws Exception {
        assertEquals(TARGET, loudness(name, EVERY), EXACT, name + " is not as loud as the rest of the music, see blockbench/remodel/tools/same_volume.py");
    }

    /** @param every one second out of so many is listened to */
    private static double loudness(String name, int every) throws Exception {
        ByteBuffer file;
        try (InputStream stream = open("sounds/" + name + ".ogg")) {
            byte[] bytes = stream.readAllBytes();
            file = BufferUtils.createByteBuffer(bytes.length).put(bytes).flip();
        }
        int[] error = new int[1];
        long music = STBVorbis.stb_vorbis_open_memory(file, error, null);
        assertTrue(music != 0L, name + " cannot be read, error " + error[0]);
        try (STBVorbisInfo info = STBVorbisInfo.malloc()) {
            STBVorbis.stb_vorbis_get_info(music, info);
            int rate = info.sample_rate();
            int channels = info.channels();
            FloatBuffer second = BufferUtils.createFloatBuffer(rate * channels);
            List<Double> powers = new ArrayList<>();
            int seconds = STBVorbis.stb_vorbis_stream_length_in_samples(music) / rate;
            for (int at = 0; at < seconds; at += every) {
                STBVorbis.stb_vorbis_seek(music, at * rate);
                int read = STBVorbis.stb_vorbis_get_samples_float_interleaved(music, channels, second);
                powers.add(power(second, read, channels, rate));
            }
            return loudness(powers);
        } finally {
            STBVorbis.stb_vorbis_close(music);
        }
    }

    private static double decibels(double power) {
        return -0.691D + 10.0D * Math.log10(Math.max(power, 1.0E-12D));
    }

    private static double loudness(List<Double> powers) {
        double all = powers.stream().filter(power -> decibels(power) > -70.0D).mapToDouble(power -> power).average().orElse(0.0D);
        return decibels(powers.stream().filter(power -> decibels(power) > decibels(all) - QUIET).mapToDouble(power -> power).average().orElse(0.0D));
    }

    /** Weighted as the ear does: what is high counts more, what is very low hardly at all. */
    private static double power(FloatBuffer sound, int length, int channels, int rate) {
        double[] high = shelf(rate);
        double[] low = highPass(rate);
        int settles = rate / 10;
        double sum = 0.0D;
        for (int channel = 0; channel < channels; channel++) {
            double[] first = new double[2];
            double[] second = new double[2];
            for (int i = 0; i < length; i++) {
                double heard = filter(low, second, filter(high, first, sound.get(i * channels + channel)));
                sum += i < settles ? 0.0D : heard * heard;
            }
        }
        return sum / Math.max(1, length - settles);
    }

    /** @param by b0, b1, b2, a1, a2 */
    private static double filter(double[] by, double[] state, double in) {
        double out = by[0] * in + state[0];
        state[0] = by[1] * in - by[3] * out + state[1];
        state[1] = by[2] * in - by[4] * out;
        return out;
    }

    private static double[] shelf(int rate) {
        double k = Math.tan(Math.PI * 1681.974450955533D / rate);
        double q = 0.7071752369554196D;
        double top = Math.pow(10.0D, 3.999843853973347D / 20.0D);
        double middle = Math.pow(top, 0.4996667741545416D);
        double whole = 1.0D + k / q + k * k;
        return new double[]{(top + middle * k / q + k * k) / whole, 2.0D * (k * k - top) / whole, (top - middle * k / q + k * k) / whole, 2.0D * (k * k - 1.0D) / whole, (1.0D - k / q + k * k) / whole};
    }

    private static double[] highPass(int rate) {
        double k = Math.tan(Math.PI * 38.13547087602444D / rate);
        double q = 0.5003270373238773D;
        double whole = 1.0D + k / q + k * k;
        return new double[]{1.0D, -2.0D, 1.0D, 2.0D * (k * k - 1.0D) / whole, (1.0D - k / q + k * k) / whole};
    }
}
