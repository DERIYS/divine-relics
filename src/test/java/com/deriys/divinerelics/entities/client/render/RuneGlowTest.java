package com.deriys.divinerelics.entities.client.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuneGlowTest {
    private static final double FRAME = 1.0D / 60.0D;

    /** The tint numbers the real item model uses. */
    private static Set<Integer> pieces() {
        Set<Integer> pieces = new TreeSet<>();
        for (JsonElement element : model("mjolnir/runes").getAsJsonArray("elements")) {
            for (Map.Entry<String, JsonElement> face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                pieces.add(face.getValue().getAsJsonObject().get("tintindex").getAsInt());
            }
        }
        return pieces;
    }

    private static JsonObject model(String model) {
        String path = "/assets/divinerelics/models/item/" + model + ".json";
        try (Reader reader = new InputStreamReader(RuneGlowTest.class.getResourceAsStream(path))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void everyRuneOfTheModelHasADistanceTheGlowKnows() {
        Set<Integer> pieces = pieces();
        assertTrue(pieces.size() > 10, "only " + pieces.size() + " runes");
        assertTrue(pieces.stream().allMatch(piece -> piece >= 0 && piece < RuneGlow.TINT_INDICES), pieces.toString());
    }

    @Test
    void runesAndLightningIgnoreTheLightAndRunesAreOnlyDrawnWhenLit() {
        assertEquals("divinerelics:unshaded", model("mjolnir/runes").get("render_type").getAsString());
        assertEquals("divinerelics:unshaded", model("mjolnir/lightning").get("render_type").getAsString());
        assertEquals("[\"hammer\",\"lightning\"]", model("mjolnir").get("item_render_order").toString());
        assertEquals("[\"hammer\",\"runes\",\"lightning\"]", model("mjolnir_lit").get("item_render_order").toString());
        assertEquals("[\"hammer\",\"runes\",\"lightning\"]", model("mjolnir_throwing").get("item_render_order").toString());
        assertEquals(model("mjolnir").get("display"), model("mjolnir_lit").get("display"), "the hammer moves when its runes light up");
    }

    @Test
    void runesAreDarkWithoutAHolderAndNeverGoOutInTheHand() {
        for (int piece : pieces()) {
            for (double t = 0.0D; t < 600.0D; t += 0.05D) {
                assertEquals(0.0F, RuneGlow.brightness(piece, 0.0F, t));
                float held = RuneGlow.brightness(piece, 1.0F, t);
                assertTrue(held >= 0.65F && held <= 1.0F, piece + " burns at " + held);
            }
        }
    }

    @Test
    void runesFadeSmoothlyFromTheMedallionOutwards() {
        int near = 0;
        int far = 6 << 4;
        float lastNear = 0.0F;
        float lastFar = 0.0F;
        for (float power = 0.0F; power <= 1.0F; power += 1.0F / 60.0F) {
            float nowNear = RuneGlow.brightness(near, power, 3.0D);
            float nowFar = RuneGlow.brightness(far, power, 3.0D);
            assertTrue(nowNear >= lastNear && nowFar >= lastFar, "the glow drops while it fades in");
            assertTrue(nowNear - lastNear < 0.06F && nowFar - lastFar < 0.06F, "the glow jumps");
            lastNear = nowNear;
            lastFar = nowFar;
        }
        assertTrue(RuneGlow.brightness(near, 0.4F, 3.0D) > 0.4F && RuneGlow.brightness(far, 0.4F, 3.0D) < 0.1F);
        assertEquals(1.0F, RuneGlow.powerAfterRelease(0.0F));
        assertEquals(0.0F, RuneGlow.powerAfterRelease(RuneGlow.FADE_OUT_TICKS));
    }

    @Test
    void burningIsCalmAndDoesNotRepeat() {
        int seconds = 300;
        for (int piece : pieces()) {
            float[] glow = new float[seconds * 20];
            float last = RuneGlow.brightness(piece, 1.0F, 0.0D);
            for (int i = 0; i < seconds * 60; i++) {
                float now = RuneGlow.brightness(piece, 1.0F, i * FRAME);
                assertTrue(Math.abs(now - last) < 0.01F, "flickers by " + (now - last));
                last = now;
                if (i % 3 == 0) {
                    glow[i / 3] = now;
                }
            }
            // No stretch of ten seconds comes back later. A repetition would differ by 0, the curve swings by 0.34.
            for (int shift = 20; shift < glow.length - 200; shift++) {
                float difference = 0.0F;
                for (int i = 0; i < 200; i++) {
                    difference += Math.abs(glow[i] - glow[i + shift]);
                }
                assertFalse(difference / 200.0F < 0.01F, piece + " repeats after " + shift / 20.0F + " s");
            }
        }
    }

    @Test
    void tintsRunFromNoLightToBrightBlue() {
        int off = RuneGlow.tint(0, 0.0F, 0.0D);
        assertTrue((off & 255) < 16 && (off >> 8 & 255) < 16, "not dark: " + Integer.toHexString(off));
        double brightest = 0.0D;
        double darkest = 255.0D;
        for (double t = 0.0D; t < 300.0D; t += 0.1D) {
            int tint = RuneGlow.tint(0, 1.0F, t);
            double red = (tint >> 16 & 255) * 0x9C / 255.0D;
            double green = (tint >> 8 & 255) * 0xEB / 255.0D;
            double blue = tint & 255;
            assertTrue(blue > green && green > red, "not blue: " + Integer.toHexString(tint));
            brightest = Math.max(brightest, blue);
            darkest = Math.min(darkest, blue);
        }
        assertTrue(brightest > 245.0D && darkest > 190.0D, darkest + " to " + brightest);
    }
}
