package com.deriys.divinerelics.entities.client.shield;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The parts of the Guardian Shield while it opens (GS-11). */
class ShieldPartsTest {
    /** Three places that show every way in which a part can be moved, turned or stretched, in blocks from the middle. */
    private static final List<Vec3> PLACES = List.of(new Vec3(0.05D, 0.4D, 0.1D), new Vec3(0.1D, -0.3D, 0.3D), new Vec3(0.08D, 0.1D, -0.45D));

    private static Vec3 at(ShieldParts.Part part, double open, Vec3 place) {
        PoseStack poseStack = new PoseStack();
        part.put(poseStack, open);
        Vector4f moved = new Vector4f(new Vector3f(place));
        moved.transform(poseStack.last().pose());
        return new Vec3(moved.x(), moved.y(), moved.z());
    }

    @Test
    void theOpenedShieldLooksLikeTheOpenModel() {
        for (ShieldParts.Part part : ShieldParts.ALL) {
            for (Vec3 place : PLACES) {
                assertTrue(at(part, 0.9999D, place).distanceTo(place) < 0.002D, part.model() + " ends in its place");
            }
        }
    }

    /**
     * Nothing is exchanged when the shield begins to open. Every box of the folded model is one of the parts, and lies exactly where that part begins. The folded model leaves out the plates
     * that lie farther down in the stacks, so those have to hide in the first ones.
     */
    @Test
    void theFoldedModelIsMadeOfTheSameParts() throws IOException {
        Map<String, JsonObject> folded = byName(elements("item/guardian_shield"));
        Set<String> found = new HashSet<>();
        for (ShieldParts.Part part : ShieldParts.ALL) {
            int plate = part.model().getPath().contains("plate_") ? Integer.parseInt(part.model().getPath().replaceAll(".*_", "")) : 0;
            for (JsonObject box : elements(part.model().getPath())) {
                if (plate % 8 == 0) {
                    JsonObject there = folded.get(name(box));
                    assertNotNull(there, name(box) + " belongs to the folded shield");
                    found.add(name(box));
                    for (String corner : List.of("from", "to")) {
                        double off = at(part, 0.0D, turned(box, fromMiddle(box, corner))).distanceTo(turned(there, fromMiddle(there, corner)));
                        assertTrue(off < 1.0E-4D, name(box) + " begins " + off + " blocks off its place");
                    }
                } else {
                    JsonObject cover = folded.get((name(box).matches("(rim|crest)_.*") ? "crest_" : "plate_") + (plate < 8 ? 0 : 8));
                    AABB hidden = turnedUp(part, box);
                    AABB around = new AABB(fromMiddle(cover, "from"), fromMiddle(cover, "to")).inflate(1.0E-5D);
                    assertTrue(around.contains(hidden.minX, hidden.minY, hidden.minZ) && around.contains(hidden.maxX, hidden.maxY, hidden.maxZ), name(box) + " sticks out of the folded shield: " + hidden + " in " + around);
                }
            }
        }
        assertEquals(folded.keySet(), found, "nothing else belongs to the folded shield");
    }

    /** A box of a plate, which lies along the bar while the shield is folded. */
    private static AABB turnedUp(ShieldParts.Part part, JsonObject box) {
        List<Vec3> corners = new ArrayList<>();
        Vec3 from = fromMiddle(box, "from");
        Vec3 to = fromMiddle(box, "to");
        for (int i = 0; i < 8; i++) {
            corners.add(at(part, 0.0D, turned(box, new Vec3((i & 1) == 0 ? from.x : to.x, (i & 2) == 0 ? from.y : to.y, (i & 4) == 0 ? from.z : to.z))));
        }
        AABB all = new AABB(corners.get(0), corners.get(1));
        for (Vec3 corner : corners) {
            all = all.minmax(new AABB(corner, corner));
        }
        return all;
    }

    /** Edges of plates that lie on each other in one plane flicker. As long as the shield is hardly open, the two stacks overlap as well. */
    @Test
    void noPlateIsAsWideAsAnotherOneItLiesOn() {
        for (double open = 0.0D; open < 1.0D; open += 0.02D) {
            for (int i = 0; i < 16; i++) {
                for (int other = 0; other < i; other++) {
                    ShieldParts.Slice one = ShieldParts.slice(open, i * 22.5D);
                    ShieldParts.Slice two = ShieldParts.slice(open, other * 22.5D);
                    boolean together = Math.abs(one.direction() - two.direction()) < 0.01D || open < 0.17D;
                    if (together && one.place() > 0.0D) {
                        assertTrue(Math.abs(one.width() - two.width()) > 0.004D, "plates " + other + " and " + i + " when it is open by " + open);
                    }
                }
            }
        }
    }

    @Test
    void noPartJumps() {
        double step = 0.004D; // a picture at 50 pictures a second is ten times as much
        for (ShieldParts.Part part : ShieldParts.ALL) {
            for (Vec3 place : PLACES) {
                for (double open = step; open < 1.0D; open += step) {
                    double moved = at(part, open, place).distanceTo(at(part, open - step, place));
                    assertTrue(moved < 0.02D, part.model() + " jumps by " + moved + " when it is open by " + open);
                }
            }
        }
    }

    /** The parts are cut out of the open model. If this fails, one of them has been changed since: export the shield again. */
    @Test
    void thePartsTogetherAreTheOpenModel() throws IOException {
        List<JsonObject> parts = new ArrayList<>();
        for (ShieldParts.Part part : ShieldParts.ALL) {
            parts.addAll(elements(part.model().getPath()));
        }
        List<JsonObject> model = elements(ShieldParts.OPEN.getPath());
        assertEquals(model.size(), parts.size());
        assertEquals(new HashSet<>(model), new HashSet<>(parts));
    }

    /** Plates that overlap in one plane flicker, as the fields of the shield once did. */
    @Test
    void neighbouringPlatesLieAtDifferentDepths() throws IOException {
        Map<String, JsonObject> model = byName(elements(ShieldParts.OPEN.getPath()));
        for (int i = 0; i < 16; i++) {
            for (int next = i + 1; next <= i + 2; next++) {
                for (String side : List.of("from", "to")) {
                    double apart = Math.abs(vector(model.get("plate_" + i), side).x - vector(model.get("plate_" + next % 16), side).x);
                    assertTrue(apart > 0.03D, "plates " + i + " and " + next % 16 + " are only " + apart + " apart (" + side + ")");
                }
            }
        }
    }

    private static List<JsonObject> elements(String model) throws IOException {
        List<JsonObject> elements = new ArrayList<>();
        try (InputStream file = ShieldParts.class.getResourceAsStream("/assets/divinerelics/models/" + model + ".json")) {
            for (JsonElement element : JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements")) {
                elements.add(element.getAsJsonObject());
            }
        }
        return elements;
    }

    private static String name(JsonObject box) {
        return box.get("name").getAsString();
    }

    private static Map<String, JsonObject> byName(List<JsonObject> boxes) {
        return boxes.stream().collect(Collectors.toMap(ShieldPartsTest::name, box -> box));
    }

    /** Where a place in a box is after the turn that belongs to the box, in blocks from the middle of the model. */
    private static Vec3 turned(JsonObject box, Vec3 place) {
        JsonObject rotation = box.getAsJsonObject("rotation");
        if (rotation == null) {
            return place;
        }
        assertEquals("x", rotation.get("axis").getAsString(), name(box) + " is only turned round the axis on which the shield faces");
        Vec3 origin = fromMiddle(rotation, "origin");
        Vector3f turned = new Vector3f(place.subtract(origin));
        turned.transform(Vector3f.XP.rotationDegrees(rotation.get("angle").getAsFloat()));
        return new Vec3(turned).add(origin);
    }

    private static Vec3 fromMiddle(JsonObject json, String key) {
        return vector(json, key).subtract(8.0D, 8.0D, 8.0D).scale(1.0D / 16.0D);
    }

    private static Vec3 vector(JsonObject json, String key) {
        JsonArray numbers = json.getAsJsonArray(key);
        return new Vec3(numbers.get(0).getAsDouble(), numbers.get(1).getAsDouble(), numbers.get(2).getAsDouble());
    }
}
