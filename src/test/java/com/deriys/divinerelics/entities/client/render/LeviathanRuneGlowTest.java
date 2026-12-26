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

class LeviathanRuneGlowTest {
    private static final double FRAME = 1.0D / 60.0D;
    /** The colour the runes are painted in; the game multiplies it by the tint. */
    private static final int PAINTED = 0x62C4FF;

    /** The tint numbers a layer of the real item model uses. */
    private static Set<Integer> pieces(String layer) {
        Set<Integer> pieces = new TreeSet<>();
        for (JsonElement element : model("leviathan_axe/" + layer).getAsJsonArray("elements")) {
            for (Map.Entry<String, JsonElement> face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                pieces.add(face.getValue().getAsJsonObject().get("tintindex").getAsInt());
            }
        }
        return pieces;
    }

    private static JsonObject model(String model) {
        String path = "/assets/divinerelics/models/item/" + model + ".json";
        try (Reader reader = new InputStreamReader(LeviathanRuneGlowTest.class.getResourceAsStream(path))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static int shown(int piece, float power, double seconds, int shift) {
        return Math.round((LeviathanRuneGlow.tint(piece, power, seconds) >> shift & 255) * (PAINTED >> shift & 255) / 255.0F);
    }

    @Test
    void everyPieceOfTheModelHasANumberTheGlowKnows() {
        Set<Integer> runes = pieces("runes");
        assertTrue(runes.size() > 30, "only " + runes.size() + " runes");
        assertTrue(runes.stream().allMatch(piece -> piece >= 0 && piece >> 3 <= LeviathanRuneGlow.REACH), runes.toString());
        assertEquals(LeviathanRuneGlow.REACH, runes.stream().mapToInt(piece -> piece >> 3).max().orElseThrow());
        assertEquals(Set.of(LeviathanRuneGlow.FIRST_STONE, LeviathanRuneGlow.FIRST_STONE + 1), pieces("stones"));
        assertEquals(LeviathanRuneGlow.FIRST_STONE + 2, LeviathanRuneGlow.TINT_INDICES);
    }

    @Test
    void runesAndStonesIgnoreTheLightAndRunesAreOnlyDrawnWhenLit() {
        assertEquals("divinerelics:unshaded", model("leviathan_axe/runes").get("render_type").getAsString());
        assertEquals("divinerelics:unshaded", model("leviathan_axe/stones").get("render_type").getAsString());
        assertFalse(model("leviathan_axe/axe").has("render_type"), "the axe itself is shaded like every item");
        assertEquals("[\"axe\",\"stones\"]", model("leviathan_axe").get("item_render_order").toString());
        assertEquals("[\"axe\",\"stones\",\"runes\"]", model("leviathan_axe_lit").get("item_render_order").toString());
        assertEquals("[\"axe\",\"stones\",\"runes\"]", model("leviathan_axe_throwing").get("item_render_order").toString());
        assertEquals(model("leviathan_axe").get("display"), model("leviathan_axe_lit").get("display"), "the axe moves when its runes light up");
    }

    @Test
    void runesAreDarkWithoutAHolderAndNeverGoOutInTheHand() {
        for (int piece : pieces("runes")) {
            for (double t = 0.0D; t < 600.0D; t += 0.05D) {
                assertEquals(0.0F, LeviathanRuneGlow.brightness(piece, 0.0F, t));
                float held = LeviathanRuneGlow.brightness(piece, 1.0F, t);
                assertTrue(held >= 0.36F && held <= 1.0F, piece + " burns at " + held);
            }
            assertTrue(shown(piece, 0.0F, 0.0D, 0) < 24, "a rune at rest must be as dark as its engraving, or it jumps at night");
        }
    }

    @Test
    void runesFadeSmoothlyFromTheHubOutwards() {
        int near = 0;
        int far = LeviathanRuneGlow.REACH << 3;
        float lastNear = 0.0F;
        float lastFar = 0.0F;
        for (float power = 0.0F; power <= 1.0F; power += 1.0F / 60.0F) {
            float nowNear = LeviathanRuneGlow.brightness(near, power, 3.0D);
            float nowFar = LeviathanRuneGlow.brightness(far, power, 3.0D);
            assertTrue(nowNear >= lastNear && nowFar >= lastFar, "the glow drops while it fades in");
            assertTrue(nowNear - lastNear < 0.06F && nowFar - lastFar < 0.06F, "the glow jumps");
            lastNear = nowNear;
            lastFar = nowFar;
        }
        assertTrue(LeviathanRuneGlow.brightness(near, 0.3F, 3.0D) > 2.0F * LeviathanRuneGlow.brightness(far, 0.3F, 3.0D));
    }

    @Test
    void runesFlowInBluesWithoutBurstsOrWhite() {
        Set<Integer> runes = pieces("runes");
        double spread = 0.0D;
        int moments = 0;
        for (double t = 0.0D; t < 300.0D; t += 0.05D) {
            int lightest = 0;
            int darkest = 255;
            for (int piece : runes) {
                int red = shown(piece, 1.0F, t, 16);
                int green = shown(piece, 1.0F, t, 8);
                int blue = shown(piece, 1.0F, t, 0);
                assertTrue(blue > green && green > red && red < 100, "not blue: " + red + " " + green + " " + blue);
                for (int shift = 0; shift <= 16; shift += 8) {
                    assertTrue(Math.abs(shown(piece, 1.0F, t + 0.05D, shift) - shown(piece, 1.0F, t, shift)) < 24, "a burst at " + t);
                }
                lightest = Math.max(lightest, green);
                darkest = Math.min(darkest, green);
            }
            spread += lightest - darkest;
            moments++;
        }
        assertTrue(spread / moments > 60.0D, "one flat blue: lightest and darkest rune differ by " + spread / moments);
    }

    @Test
    void theFlowDoesNotRepeat() {
        int seconds = 300;
        for (int piece : pieces("runes")) {
            float[] glow = new float[seconds * 20];
            float last = LeviathanRuneGlow.brightness(piece, 1.0F, 0.0D);
            for (int i = 0; i < seconds * 60; i++) {
                float now = LeviathanRuneGlow.brightness(piece, 1.0F, i * FRAME);
                assertTrue(Math.abs(now - last) < 0.03F, "flickers by " + (now - last));
                last = now;
                if (i % 3 == 0) {
                    glow[i / 3] = now;
                }
            }
            // No stretch of ten seconds comes back later. A repetition would differ by 0.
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
    void stonesKeepTheirColourAndOnlyShimmerInTheHand() {
        for (int stone : pieces("stones")) {
            for (double t = 0.0D; t < 300.0D; t += 0.05D) {
                assertEquals(0.62F, LeviathanRuneGlow.stoneBrightness(stone, 0.0F, t));
                float held = LeviathanRuneGlow.stoneBrightness(stone, 1.0F, t);
                assertTrue(held >= 0.89F && held <= 1.0F, "a stone burns at " + held);
                assertTrue(Math.abs(LeviathanRuneGlow.stoneBrightness(stone, 1.0F, t + 0.05D) - held) < 0.01F, "a stone flashes");
            }
        }
    }
}
