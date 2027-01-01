package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.gateway.GatewayState;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MG-1, MG-11: what is written down about the stones of a gateway fits how long the server lets them move. */
class GatewayTimesTest {
    @Test
    void everyStoneHasComeToRestInTime() {
        double stands = GatewayState.ASSEMBLING.getTicks() / 20.0D;
        double lies = GatewayState.FALLING.getTicks() / 20.0D;
        for (Map.Entry<String, GatewayTimes.Piece> stone : GatewayTimes.TIMES.stones.entrySet()) {
            GatewayTimes.Piece piece = stone.getValue();
            assertTrue(piece.lift < piece.lock && piece.lock < stands, stone.getKey() + " is not in its place when the gate is whole");
            assertTrue(piece.breaks < piece.lands && piece.lands < 2.5D, stone.getKey() + " falls too long");
            assertEquals(1.0D, GatewayTimes.TIMES.stillClean(stone.getKey(), 0.0D), stone.getKey() + " begins to fall with moss on it");
            assertEquals(0.0D, GatewayTimes.TIMES.stillClean(stone.getKey(), lies), 0.01D, stone.getKey() + " gets its moss back with a jump");
        }
    }

    @Test
    void theLightIsOutBeforeTheStonesFall() {
        for (Map.Entry<String, GatewayTimes.Piece> stone : GatewayTimes.TIMES.stones.entrySet()) {
            assertEquals(0.0D, GatewayTimes.TIMES.fading(stone.getKey(), 0.5D), stone.getKey());
        }
    }

    /** The animations last as long as the server says, apart from the time in which only the moss grows. */
    @Test
    void theMovementsAreAsLongAsTheStates() {
        JsonObject animations = read("animations/mystic_gateway.animation.json").getAsJsonObject("animations");
        assertEquals(GatewayState.ASSEMBLING.getTicks() / 20.0D, animations.getAsJsonObject("animation.mystic_gateway.assemble").get("animation_length").getAsDouble());
        assertTrue(animations.getAsJsonObject("animation.mystic_gateway.fall_apart").get("animation_length").getAsDouble() <= GatewayState.FALLING.getTicks() / 20.0D);
    }

    /** After its fall the gate is shown as the heap. By then no stone may be anywhere else, or it would jump. */
    @Test
    void afterTheFallItLiesLikeTheHeap() {
        JsonObject animations = read("animations/mystic_gateway.animation.json").getAsJsonObject("animations");
        JsonObject heap = animations.getAsJsonObject("animation.mystic_gateway.broken").getAsJsonObject("bones");
        JsonObject fall = animations.getAsJsonObject("animation.mystic_gateway.fall_apart").getAsJsonObject("bones");
        for (JsonElement element : read("geo/mystic_gateway.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            String name = bone.get("name").getAsString();
            double[] rest = bone.has("rotation") ? vector(bone.getAsJsonArray("rotation")) : new double[3];
            assertArrayEquals(last(heap, name, "position"), last(fall, name, "position"), 0.1D, name);
            assertArrayEquals(directions(rest, last(heap, name, "rotation")), directions(rest, last(fall, name, "rotation")), 0.005D, name); // the same turn can be written in several ways
        }
    }

    /** Where the three edges of a stone point that is turned like this, as GeckoLib does it: both angles together, around x, then y, then z. */
    private static double[] directions(double[] rest, double[] turn) {
        double x = Math.toRadians(rest[0] + turn[0]);
        double y = Math.toRadians(rest[1] + turn[1]);
        double z = Math.toRadians(rest[2] + turn[2]);
        return new double[]{
                Math.cos(y) * Math.cos(z), Math.sin(x) * Math.sin(y) * Math.cos(z) - Math.cos(x) * Math.sin(z), Math.cos(x) * Math.sin(y) * Math.cos(z) + Math.sin(x) * Math.sin(z),
                Math.cos(y) * Math.sin(z), Math.sin(x) * Math.sin(y) * Math.sin(z) + Math.cos(x) * Math.cos(z), Math.cos(x) * Math.sin(y) * Math.sin(z) - Math.sin(x) * Math.cos(z),
                -Math.sin(y), Math.sin(x) * Math.cos(y), Math.cos(x) * Math.cos(y)};
    }

    private static JsonObject read(String file) {
        return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(GatewayTimesTest.class.getResourceAsStream("/assets/divinerelics/" + file)), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static double[] vector(JsonArray vector) {
        return new double[]{vector.get(0).getAsDouble(), vector.get(1).getAsDouble(), vector.get(2).getAsDouble()};
    }

    private static double[] last(JsonObject bones, String bone, String channel) {
        if (!bones.has(bone) || !bones.getAsJsonObject(bone).has(channel)) {
            return new double[3];
        }
        JsonObject keys = bones.getAsJsonObject(bone).getAsJsonObject(channel);
        String end = keys.keySet().stream().max(Comparator.comparingDouble(Double::parseDouble)).orElseThrow();
        return vector(keys.getAsJsonObject(end).getAsJsonArray("vector"));
    }
}
