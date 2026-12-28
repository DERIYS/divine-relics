package com.deriys.divinerelics.miniboss.frostancient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Where the places of his model are in the middle of an animation, worked out of its files the way GeckoLib does. In blocks: x to his right, y up, z behind him. */
final class FrostPose {
    private final Map<String, JsonObject> bones = new HashMap<>();
    private final JsonObject animations;

    FrostPose() throws Exception {
        for (JsonElement bone : read("geo/frost_ancient.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            this.bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject());
        }
        this.animations = read("animations/frost_ancient.animation.json").getAsJsonObject("animations");
    }

    private static JsonObject read(String file) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(FrostPose.class.getResourceAsStream("/assets/divinerelics/" + file)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    /** How far a bone has been moved from its place, in units of the model: the largest of the three numbers. */
    double moved(String animation, String bone, double seconds) {
        double[] way = this.channel(animation, bone, "position", seconds);
        return Math.max(Math.abs(way[0]), Math.max(Math.abs(way[1]), Math.abs(way[2])));
    }

    /** Where a place of a bone is, given as in the files of the model. */
    double[] at(String animation, String bone, double x, double y, double z, double seconds) {
        double[] place = {x, y, z};
        for (String name = bone; name != null; name = this.bones.get(name).has("parent") ? this.bones.get(name).get("parent").getAsString() : null) {
            double[] pivot = numbers(this.bones.get(name).getAsJsonArray("pivot"));
            double[] turn = this.channel(animation, name, "rotation", seconds);
            double[] way = this.channel(animation, name, "position", seconds);
            double[] size = this.isMoved(animation, name, "scale") ? this.channel(animation, name, "scale", seconds) : new double[]{1.0D, 1.0D, 1.0D};
            double[] from = {(place[0] + pivot[0]) * size[0], (place[1] - pivot[1]) * size[1], (place[2] - pivot[2]) * size[2]};
            from = turned(from, 1, 2, -turn[0]);
            from = turned(from, 2, 0, -turn[1]);
            from = turned(from, 0, 1, turn[2]);
            place = new double[]{from[0] - pivot[0] - way[0], from[1] + pivot[1] + way[1], from[2] + pivot[2] + way[2]};
        }
        return new double[]{place[0] / 16.0D, place[1] / 16.0D, place[2] / 16.0D};
    }

    /** Turned by so many degrees from one axis towards another one. */
    private static double[] turned(double[] place, int one, int other, double degrees) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        double[] result = place.clone();
        result[one] = place[one] * cos - place[other] * sin;
        result[other] = place[one] * sin + place[other] * cos;
        return result;
    }

    private JsonObject bonesOf(String animation) {
        return this.animations.getAsJsonObject("animation.frost_ancient." + animation).getAsJsonObject("bones");
    }

    private boolean isMoved(String animation, String bone, String channel) {
        JsonObject all = this.bonesOf(animation).getAsJsonObject(bone);
        return all != null && all.has(channel);
    }

    private double[] channel(String animation, String bone, String channel, double seconds) {
        if (!this.isMoved(animation, bone, channel)) {
            return new double[3];
        }
        JsonObject keys = this.bonesOf(animation).getAsJsonObject(bone).getAsJsonObject(channel);
        if (keys.has("vector")) {
            return numbers(keys.getAsJsonArray("vector"));
        }
        double beforeTime = Double.NEGATIVE_INFINITY;
        double afterTime = Double.POSITIVE_INFINITY;
        double[] before = null;
        double[] after = null;
        for (Map.Entry<String, JsonElement> key : keys.entrySet()) {
            double time = Double.parseDouble(key.getKey());
            double[] value = numbers(key.getValue().getAsJsonObject().getAsJsonArray("vector"));
            if (time <= seconds && time > beforeTime) {
                beforeTime = time;
                before = value;
            }
            if (time >= seconds && time < afterTime) {
                afterTime = time;
                after = value;
            }
        }
        if (before == null || after == null || afterTime == beforeTime) {
            return before == null ? after : before;
        }
        double part = (seconds - beforeTime) / (afterTime - beforeTime);
        return new double[]{before[0] + (after[0] - before[0]) * part, before[1] + (after[1] - before[1]) * part, before[2] + (after[2] - before[2]) * part};
    }

    private static double[] numbers(JsonArray array) {
        return new double[]{array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }
}
