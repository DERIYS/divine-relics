package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.blades.Turn;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Where some places of a boss are at every moment of its movements: the tip of a blade, a fist, a mouth. All of this is read from the files of its model and its animations, so it can never
 * differ from what one sees. Servers have these files as well.
 *
 * @param <P> the places it knows
 */
public final class BossBody<P extends BossBody.Place> {
    private static final String FOLDER = "/assets/divinerelics/";
    /** So many places are kept for every tick. In a fast blow a weapon turns by a quarter of a circle in one. */
    private static final int FINE = 4;
    private static final double PIXEL = 1.0D / 16.0D;

    private final String name;
    private final List<P> places;
    /** How large it is drawn, compared with the files. */
    private final double scale;
    private final Map<String, Bone> bones = new HashMap<>();
    private final Map<String, Map<P, Path>> paths = new HashMap<>();

    /** A place on it: the bone it moves with, and where it is on the model as it stands at rest, in blocks: more than 0 is its right, up, and behind. */
    public interface Place {
        String bone();

        Vec3 rest();

        /** From the units of the model, as they are in Blockbench. */
        static Vec3 onModel(double x, double y, double z) {
            return new Vec3(x, y, z).scale(PIXEL);
        }
    }

    /** @param name what the files of the boss are called */
    public BossBody(String name, List<P> places) {
        this(name, places, 1.0D);
    }

    /** @param scale the one its renderer draws it with */
    public BossBody(String name, List<P> places, double scale) {
        this.name = name;
        this.places = places;
        this.scale = scale;
        try {
            this.readModel();
            this.readAnimations();
        } catch (IOException e) {
            throw new UncheckedIOException("The files of " + name + " cannot be read", e);
        }
    }

    /**
     * Where a place is, in blocks from between its feet.
     *
     * @param movement one of its animations, such as "tail_sweep"
     * @param tick     since that one began. Those that repeat begin again, the others stop at their end
     * @return x to its right, y up, z ahead
     */
    public Vec3 at(P place, String movement, double tick) {
        Path path = Objects.requireNonNull(this.paths.get(movement), movement).get(place);
        int last = path.places.length - 1;
        double at = Math.max(0.0D, tick) * FINE;
        at = path.repeats ? at % last : Math.min(at, last);
        int before = (int) at;
        return path.places[before].lerp(path.places[Math.min(last, before + 1)], at - before);
    }

    private record Path(Vec3[] places, boolean repeats) {
    }

    // ---------------------------------------------------------------- reading the files

    private record Bone(String parent, Vec3 pivot, Vec3 turn) {
    }

    /** What an animation does with a bone at some moments: evenly in between. */
    private record Keys(double[] ticks, Vec3[] values) {
        private static final Keys NONE = new Keys(new double[]{0.0D}, new Vec3[]{Vec3.ZERO});

        private Vec3 at(double tick) {
            int next = 0;
            while (next < this.ticks.length && this.ticks[next] <= tick) {
                next++;
            }
            if (next == 0 || next == this.ticks.length) {
                return this.values[Math.min(next, this.ticks.length - 1)];
            }
            return this.values[next - 1].lerp(this.values[next], (tick - this.ticks[next - 1]) / (this.ticks[next] - this.ticks[next - 1]));
        }
    }

    /** A turn and then a shift, in blocks. */
    private record Pose(Turn turn, Vec3 shift) {
        private Vec3 apply(Vec3 place) {
            return this.turn.apply(place).add(this.shift);
        }

        private Pose times(Pose other) {
            return new Pose(this.turn.times(other.turn), this.apply(other.shift));
        }
    }

    private static Reader open(String name) {
        return new InputStreamReader(Objects.requireNonNull(BossBody.class.getResourceAsStream(FOLDER + name), name), StandardCharsets.UTF_8);
    }

    private static Vec3 vector(JsonElement numbers) {
        if (numbers == null) {
            return Vec3.ZERO;
        }
        JsonArray array = numbers.getAsJsonArray();
        return new Vec3(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
    }

    private void readModel() throws IOException {
        try (Reader reader = open("geo/" + this.name + ".geo.json")) {
            JsonObject geometry = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for (JsonElement element : geometry.getAsJsonArray("bones")) {
                JsonObject bone = element.getAsJsonObject();
                Vec3 pivot = vector(bone.get("pivot"));
                this.bones.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : null,
                        new Vec3(-pivot.x, pivot.y, pivot.z).scale(PIXEL), vector(bone.get("rotation"))));
            }
        }
    }

    /** They are large, and most of it is about legs and cloth: only what is needed is kept. */
    private void readAnimations() throws IOException {
        String prefix = "animation." + this.name + ".";
        Set<String> needed = new HashSet<>();
        for (P place : this.places) {
            for (String bone = place.bone(); bone != null; bone = this.bones.get(bone).parent) {
                needed.add(bone);
            }
        }
        try (JsonReader reader = new JsonReader(open("animations/" + this.name + ".animation.json"))) {
            reader.beginObject();
            while (reader.hasNext()) {
                if (reader.nextName().equals("animations")) {
                    reader.beginObject();
                    while (reader.hasNext()) {
                        String name = reader.nextName().substring(prefix.length());
                        this.paths.put(name, readAnimation(reader, needed));
                    }
                    reader.endObject();
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();
        }
    }

    private Map<P, Path> readAnimation(JsonReader reader, Set<String> needed) throws IOException {
        Map<String, Keys> keys = new HashMap<>();
        double ticks = 0.0D;
        boolean repeats = false;
        reader.beginObject();
        while (reader.hasNext()) {
            switch (reader.nextName()) {
                case "animation_length" -> ticks = reader.nextDouble() * 20.0D;
                case "loop" -> repeats = JsonParser.parseReader(reader).getAsString().equals("true");
                case "bones" -> {
                    reader.beginObject();
                    while (reader.hasNext()) {
                        String bone = reader.nextName();
                        if (!needed.contains(bone)) {
                            reader.skipValue();
                            continue;
                        }
                        reader.beginObject();
                        while (reader.hasNext()) {
                            keys.put(bone + "." + reader.nextName(), readKeys(reader));
                        }
                        reader.endObject();
                    }
                    reader.endObject();
                }
                default -> reader.skipValue();
            }
        }
        reader.endObject();
        return paths(keys, (int) Math.round(ticks * FINE), repeats);
    }

    private static Keys readKeys(JsonReader reader) throws IOException {
        List<Double> ticks = new ArrayList<>();
        List<Vec3> values = new ArrayList<>();
        reader.beginObject();
        while (reader.hasNext()) {
            ticks.add(Double.parseDouble(reader.nextName()) * 20.0D);
            values.add(vector(JsonParser.parseReader(reader).getAsJsonObject().get("vector")));
        }
        reader.endObject();
        return new Keys(ticks.stream().mapToDouble(Double::doubleValue).toArray(), values.toArray(Vec3[]::new));
    }

    private Map<P, Path> paths(Map<String, Keys> keys, int count, boolean repeats) {
        Map<P, Path> paths = new HashMap<>();
        for (P place : this.places) {
            paths.put(place, new Path(new Vec3[count + 1], repeats));
        }
        for (int i = 0; i <= count; i++) {
            Map<String, Pose> poses = new HashMap<>();
            for (P place : this.places) {
                Vec3 at = pose(place.bone(), keys, (double) i / FINE, poses).apply(place.rest());
                paths.get(place).places[i] = new Vec3(at.x, at.y, -at.z).scale(this.scale);
            }
        }
        return paths;
    }

    /** As GeckoLib does it: every bone turns round its pivot, first about x, then y, then z. In its files x points the other way. */
    private Pose pose(String name, Map<String, Keys> keys, double tick, Map<String, Pose> known) {
        Pose pose = known.get(name);
        if (pose == null) {
            Bone bone = this.bones.get(name);
            Vec3 turned = bone.turn.add(keys.getOrDefault(name + ".rotation", Keys.NONE).at(tick));
            Vec3 moved = keys.getOrDefault(name + ".position", Keys.NONE).at(tick).scale(PIXEL);
            Turn turn = Turn.z(turned.z).times(Turn.y(-turned.y)).times(Turn.x(-turned.x));
            pose = new Pose(turn, bone.pivot.subtract(turn.apply(bone.pivot)).add(-moved.x, moved.y, moved.z));
            if (bone.parent != null) {
                pose = pose(bone.parent, keys, tick, known).times(pose);
            }
            known.put(name, pose);
        }
        return pose;
    }
}
