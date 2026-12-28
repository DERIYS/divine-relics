package com.deriys.divinerelics.entities.client.shield;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    private static boolean isOfTheFoldedShield(ShieldParts.Part part) {
        return part.model().getPath().contains("folded_");
    }

    @Test
    void theOpenedShieldLooksLikeTheOpenModel() {
        for (ShieldParts.Part part : ShieldParts.ALL) {
            if (!isOfTheFoldedShield(part)) {
                assertTrue(part.put(new PoseStack(), 0.9999D), part.model() + " can be seen");
                for (Vec3 place : PLACES) {
                    assertTrue(at(part, 0.9999D, place).distanceTo(place) < 0.002D, part.model() + " ends in its place");
                }
            }
        }
    }

    @Test
    void theFoldedShieldBeginsLikeTheFoldedModel() {
        for (ShieldParts.Part part : ShieldParts.ALL) {
            if (isOfTheFoldedShield(part)) {
                for (Vec3 place : PLACES) {
                    assertTrue(at(part, 1.0E-4D, place).distanceTo(place) < 0.002D, part.model() + " begins in its place");
                }
            }
        }
    }

    @Test
    void theDiscBeginsInsideTheFoldedShield() {
        for (int i = 0; i < 16; i++) {
            ShieldParts.Slice slice = ShieldParts.slice(1.0E-4D, i * 22.5D, false);
            assertEquals(i < 8 ? 0.0D : 180.0D, slice.direction(), 0.1D, "both stacks lie in the bar");
            assertTrue(slice.pushedIn() > 3.8D && slice.thickness() < 0.01D, "and do not stick out of it");
        }
    }

    @Test
    void noPartJumps() {
        double step = 0.004D; // a picture at 50 pictures a second is ten times as much
        for (ShieldParts.Part part : ShieldParts.ALL) {
            for (Vec3 place : PLACES) {
                Vec3 before = null; // as long as it cannot be seen
                for (double open = step; open < 1.0D; open += step) {
                    Vec3 now = part.put(new PoseStack(), open) ? at(part, open, place) : null;
                    assertTrue(before == null || now != null && now.distanceTo(before) < 0.02D, part.model() + " jumps from " + before + " to " + now + " when it is open by " + open);
                    before = now;
                }
            }
        }
    }

    /** The parts are cut out of the models of the shield. If this fails, one of the models has been changed since: export the parts again. */
    @Test
    void thePartsTogetherAreTheModels() throws IOException {
        double[] open = new double[4];
        double[] folded = new double[4];
        for (ShieldParts.Part part : ShieldParts.ALL) {
            measure(elements(part.model().getPath()), isOfTheFoldedShield(part) ? folded : open, 0);
        }
        double[] openModel = new double[4];
        double[] foldedModel = new double[4];
        measure(elements(ShieldParts.OPEN.getPath()), openModel, 0);
        measure(elements("item/guardian_shield"), foldedModel, 5); // the strap comes first; the one of the open shield takes its place
        for (int i = 0; i < 4; i++) {
            assertEquals(openModel[i], open[i], 0.02D, "the open shield, number " + i);
            assertEquals(foldedModel[i], folded[i], 0.02D, "the folded shield, number " + i);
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

    /** Adds how much space the boxes take up, and that times where their middles are. */
    private static void measure(List<JsonObject> elements, double[] sums, int from) {
        for (JsonObject element : elements.subList(from, elements.size())) {
            Vec3 low = vector(element.getAsJsonArray("from"));
            Vec3 high = vector(element.getAsJsonArray("to"));
            Vec3 middle = low.add(high).scale(0.5D);
            JsonObject rotation = element.getAsJsonObject("rotation");
            if (rotation != null && rotation.get("angle").getAsDouble() != 0.0D) {
                Vec3 origin = vector(rotation.getAsJsonArray("origin"));
                Vec3 axis = switch (rotation.get("axis").getAsString()) {
                    case "x" -> new Vec3(1.0D, 0.0D, 0.0D);
                    case "y" -> new Vec3(0.0D, 1.0D, 0.0D);
                    default -> new Vec3(0.0D, 0.0D, 1.0D);
                };
                Vector3f turned = new Vector3f(middle.subtract(origin));
                turned.transform(new Vector3f(axis).rotationDegrees(rotation.get("angle").getAsFloat()));
                middle = new Vec3(turned).add(origin);
            }
            double size = (high.x - low.x) * (high.y - low.y) * (high.z - low.z);
            sums[0] += size;
            sums[1] += size * middle.x;
            sums[2] += size * middle.y;
            sums[3] += size * middle.z;
        }
    }

    private static Vec3 vector(JsonArray numbers) {
        return new Vec3(numbers.get(0).getAsDouble(), numbers.get(1).getAsDouble(), numbers.get(2).getAsDouble());
    }
}
