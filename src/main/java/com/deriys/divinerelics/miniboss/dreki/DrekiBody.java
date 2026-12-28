package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Turn;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Where head, throat and tail of the Dreki are at every moment of its movements. It is more than eight blocks long, so the middle of it says little about what
 * it bites or where one can hit it. All of this is read from the files of its model and its animations, so it can never differ from what one sees. Servers have
 * these files as well.
 */
public final class DrekiBody {
    private static final String FOLDER = "/assets/divinerelics/";
    private static final String PREFIX = "animation.dreki.";
    /** So many places are kept for every tick. In its fastest blow the tail turns by a quarter of a circle in one. */
    private static final int FINE = 4;
    private static final double PIXEL = 1.0D / 16.0D;
    /** So far ahead its neck begins, and so much of its bend counts for everything before it. */
    private static final double NECK_ROOT = 1.1D;
    private static final double NECK_SHARE = 0.7D;

    private DrekiBody() {
    }

    /** A place on it: the bone it moves with, and where it is on the model as it stands at rest. More than 0 is its right, up, and behind. First those that its neck moves. */
    public enum Place {
        MOUTH("mouth", 0, 14, -52),
        LIPS("mouth", 0, 14, -58),
        SNOUT("head", 0, 16, -52),
        HEAD("head", 0, 18, -39),
        THROAT("throat", 0, 11, -28),
        NECK("neck", 0, 22, -20),
        /** Low in front, between the forelegs. */
        BELLY("chest", 0, 10, -15),
        TAIL_ROOT("tail_2", 0, 19, 27),
        TAIL_MIDDLE("tail_4", 0, 19, 42),
        TAIL_END("tail_6", 0, 19, 56),
        FAN("tail_7", 0, 19, 70),
        TIP("tail_7", 0, 19, 80);

        private final String bone;
        private final Vec3 rest;

        Place(String bone, double x, double y, double z) {
            this.bone = bone;
            this.rest = new Vec3(x, y, z).scale(PIXEL);
        }
    }

    /**
     * Where a place is, in blocks from between its feet.
     *
     * @param movement one of its animations, such as "tail_sweep"
     * @param tick     since that one began. Those that repeat begin again, the others stop at their end
     * @return x to its right, y up, z ahead
     */
    public static Vec3 at(Place place, String movement, double tick) {
        Path path = Objects.requireNonNull(Files.PATHS.get(movement), movement).get(place);
        int last = path.places.length - 1;
        double at = Math.max(0.0D, tick) * FINE;
        at = path.repeats ? at % last : Math.min(at, last);
        int before = (int) at;
        return path.places[before].lerp(path.places[Math.min(last, before + 1)], at - before);
    }

    /**
     * Where a place gets to when the neck looks aside, on top of the animation.
     *
     * @param degrees to the right
     */
    static Vec3 look(Place place, Vec3 at, float degrees) {
        if (place.ordinal() > Place.THROAT.ordinal() || degrees == 0.0F) {
            return at;
        }
        double angle = degrees * NECK_SHARE * Mth.DEG_TO_RAD; // its three pieces share it
        double ahead = at.z - NECK_ROOT;
        return new Vec3(at.x * Math.cos(angle) + ahead * Math.sin(angle), at.y, NECK_ROOT + ahead * Math.cos(angle) - at.x * Math.sin(angle));
    }

    private record Path(Vec3[] places, boolean repeats) {
    }

    /** Reads the files while the game starts, on another thread, and not when somebody meets the first Dreki. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class DrekiFilesLoading {
        private DrekiFilesLoading() {
        }

        @SubscribeEvent
        public static void onSetup(FMLCommonSetupEvent event) {
            at(Place.MOUTH, "idle", 0.0D);
        }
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

    private static final class Files {
        private static final Map<String, Bone> BONES = new HashMap<>();
        private static final Map<String, Map<Place, Path>> PATHS = new HashMap<>();

        static {
            try {
                readModel();
                readAnimations();
            } catch (IOException e) {
                throw new UncheckedIOException("The files of the Dreki cannot be read", e);
            }
        }

        private static Reader open(String name) {
            return new InputStreamReader(Objects.requireNonNull(DrekiBody.class.getResourceAsStream(FOLDER + name), name), StandardCharsets.UTF_8);
        }

        private static Vec3 vector(JsonElement numbers) {
            if (numbers == null) {
                return Vec3.ZERO;
            }
            JsonArray array = numbers.getAsJsonArray();
            return new Vec3(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
        }

        private static void readModel() throws IOException {
            try (Reader reader = open("geo/dreki.geo.json")) {
                JsonObject geometry = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
                for (JsonElement element : geometry.getAsJsonArray("bones")) {
                    JsonObject bone = element.getAsJsonObject();
                    Vec3 pivot = vector(bone.get("pivot"));
                    BONES.put(bone.get("name").getAsString(), new Bone(bone.has("parent") ? bone.get("parent").getAsString() : null,
                            new Vec3(-pivot.x, pivot.y, pivot.z).scale(PIXEL), vector(bone.get("rotation"))));
                }
            }
        }

        /** Almost four megabytes, most of it about legs: only what is needed is kept. */
        private static void readAnimations() throws IOException {
            Set<String> needed = new HashSet<>();
            for (Place place : Place.values()) {
                for (String bone = place.bone; bone != null; bone = BONES.get(bone).parent) {
                    needed.add(bone);
                }
            }
            try (JsonReader reader = new JsonReader(open("animations/dreki.animation.json"))) {
                reader.beginObject();
                while (reader.hasNext()) {
                    if (reader.nextName().equals("animations")) {
                        reader.beginObject();
                        while (reader.hasNext()) {
                            String name = reader.nextName().substring(PREFIX.length());
                            PATHS.put(name, readAnimation(reader, needed));
                        }
                        reader.endObject();
                    } else {
                        reader.skipValue();
                    }
                }
                reader.endObject();
            }
        }

        private static Map<Place, Path> readAnimation(JsonReader reader, Set<String> needed) throws IOException {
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

        private static Map<Place, Path> paths(Map<String, Keys> keys, int count, boolean repeats) {
            Map<Place, Path> paths = new EnumMap<>(Place.class);
            for (Place place : Place.values()) {
                paths.put(place, new Path(new Vec3[count + 1], repeats));
            }
            for (int i = 0; i <= count; i++) {
                Map<String, Pose> poses = new HashMap<>();
                for (Place place : Place.values()) {
                    Vec3 at = pose(place.bone, keys, (double) i / FINE, poses).apply(place.rest);
                    paths.get(place).places[i] = new Vec3(at.x, at.y, -at.z);
                }
            }
            return paths;
        }

        /** As GeckoLib does it: every bone turns round its pivot, first about x, then y, then z. In its files x points the other way. */
        private static Pose pose(String name, Map<String, Keys> keys, double tick, Map<String, Pose> known) {
            Pose pose = known.get(name);
            if (pose == null) {
                Bone bone = BONES.get(name);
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
}
