package com.deriys.divinerelics.sound;

import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SO-5: {@code sounds.json} and the folder with the recordings. Whoever puts a recording there gets told here if its name is wrong; Minecraft would simply never play it.
 */
class SoundFilesTest {
    private static final String ASSETS = "/assets/divinerelics/";
    /** Recordings the user keeps although nothing plays them. */
    private static final Set<String> KEPT = Set.of("leviathan_throw_old", "leviathan_catch");

    private static JsonObject read(String file) throws Exception {
        try (InputStream stream = SoundFilesTest.class.getResourceAsStream(ASSETS + file)) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** Every recording and event a sound can be: its name, and what it weighs. */
    private record Choice(String name, boolean isEvent, int weight) {
        private static List<Choice> of(JsonObject sound) {
            List<Choice> choices = new ArrayList<>();
            for (JsonElement one : sound.getAsJsonArray("sounds")) {
                JsonObject object = one.isJsonObject() ? one.getAsJsonObject() : null;
                choices.add(new Choice(object == null ? one.getAsString() : object.get("name").getAsString(), object != null && object.has("type") && object.get("type").getAsString().equals("event"),
                        object != null && object.has("weight") ? object.get("weight").getAsInt() : 1));
            }
            return choices;
        }

        private boolean isOwn() {
            return this.weight >= Recordings.WEIGHT;
        }

        private String file() {
            assertTrue(this.name.startsWith("divinerelics:"), this.name);
            return this.name.substring("divinerelics:".length());
        }
    }

    private static Set<String> recordings() throws Exception {
        try (Stream<Path> files = Files.list(Path.of(SoundFilesTest.class.getResource(ASSETS + "sounds").toURI()))) {
            Set<String> names = new TreeSet<>();
            files.forEach(file -> names.add(file.getFileName().toString()));
            return names;
        }
    }

    @Test
    void everyEventHasItsEntryAndItsSubtitle() throws Exception {
        JsonObject sounds = read("sounds.json");
        JsonObject texts = read("lang/en_us.json");
        for (RelicSound sound : RelicSound.values()) {
            assertTrue(sounds.has(sound.id()), sound.id() + " is missing in sounds.json");
        }
        for (Map.Entry<String, JsonElement> sound : sounds.entrySet()) {
            JsonElement subtitle = sound.getValue().getAsJsonObject().get("subtitle");
            assertTrue(subtitle == null ? sound.getKey().endsWith("_fight_ending") : texts.has(subtitle.getAsString()), sound.getKey() + " has no subtitle"); // the end of the music announces nothing
        }
    }

    /** With the recordings of an event in the folder nothing else is heard, because everything else together weighs next to nothing. */
    @Test
    void recordingsAreCalledLikeTheirEventAndTakeThePlaceOfWhatStandsIn() throws Exception {
        for (Map.Entry<String, JsonElement> sound : read("sounds.json").entrySet()) {
            String event = sound.getKey();
            boolean isOneOnly = event.endsWith("_loop");
            int number = 0;
            for (Choice choice : Choice.of(sound.getValue().getAsJsonObject())) {
                if (!choice.isOwn()) {
                    assertEquals(0, number, event + ": what stands in has to come first");
                    assertEquals(1, choice.weight, event);
                    continue;
                }
                number++;
                assertFalse(choice.isEvent, event);
                assertTrue(choice.file().equals(event + "_" + number) && !isOneOnly || choice.file().equals(event) && number == 1, event + " names " + choice.file());
            }
        }
    }

    private static int reach(JsonObject sounds, String event) {
        int reach = Integer.MAX_VALUE;
        for (JsonElement sound : sounds.getAsJsonObject(event).getAsJsonArray("sounds")) {
            if (sound.isJsonObject() && sound.getAsJsonObject().has("weight")) {
                reach = Math.min(reach, sound.getAsJsonObject().has("attenuation_distance") ? sound.getAsJsonObject().get("attenuation_distance").getAsInt() : 16);
            }
        }
        return reach;
    }

    /** SO-7: whoever hears a weapon fly also hears what it hits. */
    @Test
    void theHitsOfAWeaponAreHeardAsFarAsItsFlight() throws Exception {
        JsonObject sounds = read("sounds.json");
        for (RelicSound sound : RelicSound.values()) {
            if (sound.reach() > 0) {
                assertEquals(sound.reach(), reach(sounds, sound.id()), sound.id() + ": as far as its recordings are heard, and no farther, the server has to tell players about it");
            }
        }
        for (String weapon : List.of("mjolnir", "leviathan", "draupnir_spear")) {
            int flight = reach(sounds, weapon + "_fly_loop");
            for (String event : sounds.keySet()) {
                boolean isGround = event.equals(weapon + "_ground_impact") || event.equals(weapon + "_landing");
                if (event.startsWith(weapon + "_hit_") && !event.equals("draupnir_spear_hit_enemy") || isGround) { // that one is sent with twice the volume
                    assertTrue(reach(sounds, event) >= flight, event + " is only heard " + reach(sounds, event) + " blocks away, the flight " + flight);
                }
            }
        }
    }

    /** SO-11: they turn round after 100 blocks, and Minecraft has to let them be heard from there. How loud they are then says DistantSounds. */
    @Test
    void hammerAndAxeAreHeardOverTheirWholeWay() throws Exception {
        JsonObject sounds = read("sounds.json");
        for (String event : List.of("mjolnir_fly_loop", "mjolnir_back_loop", "mjolnir_back_end", "mjolnir_hit_wall", "mjolnir_ground_impact", "leviathan_fly_loop", "leviathan_back_loop",
                "leviathan_back_end", "leviathan_hit_enemy", "leviathan_ground_impact", "leviathan_frost_hit", "leviathan_frost_grow", "leviathan_frost_break", "leviathan_frost_shatter", "leviathan_frost_melt")) {
            assertTrue(reach(sounds, event) >= 2.0D * ReturningWeapon.FARTHEST, event + " is only heard " + reach(sounds, event) + " blocks away");
        }
        assertTrue(5.0D * reach(sounds, "mjolnir_thunder") >= 2.0D * ReturningWeapon.FARTHEST, "it is sent with the volume 5");
    }

    /** LA-22: also before anybody has made a recording one hears what happens to the ice. Only what lasts is silent until then. */
    @Test
    void somethingStandsInForTheIceOfTheAxe() throws Exception {
        JsonObject sounds = read("sounds.json");
        for (RelicSound sound : RelicSound.values()) {
            if (sound.id().startsWith("leviathan_frost_") && !sound.id().endsWith("_loop")) {
                assertFalse(Choice.of(sounds.getAsJsonObject(sound.id())).get(0).isOwn(), sound.id() + " would not be heard without a recording");
            }
        }
    }

    /** SO-14: the explosions run on away from the player, and get much farther with charged blades. */
    @Test
    void theExplosionsOfTheFireWheelAreHeardFarAway() throws Exception {
        JsonObject sounds = read("sounds.json");
        for (String event : List.of("blades_wheel_explode", "blades_wheel_small", "blades_wheel_last")) {
            assertEquals(48.0D, reach(sounds, event), event);
        }
    }

    /** SO-23: also without recordings one hears the burning pieces land. */
    @Test
    void theBurningPiecesOfTheCrushAreHeardLikeThat() throws Exception {
        JsonObject sounds = read("sounds.json");
        assertEquals(48, reach(sounds, "runic_nemean_crush_piece_fall"));
        assertEquals(48, reach(sounds, "runic_nemean_crush_piece_land"));
        assertFalse(Choice.of(sounds.getAsJsonObject("runic_nemean_crush_piece_land")).get(0).isOwn(), "it would not be heard without a recording");
    }

    @Test
    void whatStandsInIsThere() throws Exception {
        Set<String> recordings = recordings();
        for (Map.Entry<String, JsonElement> sound : read("sounds.json").entrySet()) {
            for (Choice choice : Choice.of(sound.getValue().getAsJsonObject())) {
                if (choice.isEvent) {
                    assertTrue(choice.name.startsWith("minecraft:") || read("sounds.json").has(choice.file()), sound.getKey());
                } else if (!choice.isOwn()) {
                    assertTrue(recordings.contains(choice.file() + ".ogg"), sound.getKey() + " needs " + choice.file() + ".ogg");
                }
            }
        }
    }

    @Test
    void everyFileInTheFolderIsPlayed() throws Exception {
        Set<String> named = new HashSet<>(KEPT);
        for (Map.Entry<String, JsonElement> sound : read("sounds.json").entrySet()) {
            Choice.of(sound.getValue().getAsJsonObject()).stream().filter(choice -> !choice.isEvent).forEach(choice -> named.add(choice.file()));
        }
        List<String> wrong = recordings().stream().filter(file -> !file.endsWith(".ogg") || !named.contains(file.substring(0, file.length() - 4))).toList();
        assertEquals(List.of(), wrong, "No sound of the mod has these names, so Minecraft would never play them");
    }
}
