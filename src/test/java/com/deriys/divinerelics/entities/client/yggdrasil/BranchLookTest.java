package com.deriys.divinerelics.entities.client.yggdrasil;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** YB-7: how the branch is held, the wind in its leaves and the light of its mushrooms. */
class BranchLookTest {
    private static final double FRAME = 1.0D / 60.0D;
    private static final String[] LEAVES = {"leaves_top", "leaves_low", "leaves_mid", "leaves_back", "leaves_front", "leaves_small"};

    private static JsonObject model(String model) {
        String path = "/assets/divinerelics/models/item/" + model + ".json";
        try (Reader reader = new InputStreamReader(BranchLookTest.class.getResourceAsStream(path))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Where a direction of the model points in the hand, turned as the game does it: about x, y and z, and y and z the other way round in the left hand. */
    private static Vector3f inTheHand(String place, boolean left, float x, float y, float z) {
        JsonArray turn = model("yggdrasil_branch").getAsJsonObject("display").getAsJsonObject(place).getAsJsonArray("rotation");
        int side = left ? -1 : 1;
        Vector3f direction = new Vector3f(x, y, z);
        direction.transform(new Quaternion(turn.get(0).getAsFloat(), side * turn.get(1).getAsFloat(), side * turn.get(2).getAsFloat(), true));
        return direction;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ownViewShowsItUprightAndBentAwayFromTheEyes(boolean left) {
        String place = left ? "firstperson_lefthand" : "firstperson_righthand";
        assertTrue(inTheHand(place, left, 0.0F, 1.0F, 0.0F).y() > 0.95F, "not upright");
        Vector3f bend = inTheHand(place, left, 1.0F, 0.0F, 0.0F);
        assertTrue(bend.z() < -0.8F, "it bends towards the eyes");
        assertTrue(left ? bend.x() > 0.3F : bend.x() < -0.3F, "it bends out of the picture");
    }

    /** With the arm hanging down, -z of the hand points to the ground and y to where the player looks. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void othersSeeItRaisedAndBentForward(boolean left) {
        String place = left ? "thirdperson_lefthand" : "thirdperson_righthand";
        Vector3f up = inTheHand(place, left, 0.0F, 1.0F, 0.0F);
        assertTrue(up.z() > 0.5F && up.y() > 0.5F, "it points to the ground");
        assertTrue(inTheHand(place, left, 1.0F, 0.0F, 0.0F).y() > 0.5F, "it bends over the shoulder of its owner");
    }

    @Test
    void onlyTheMushroomsShineByThemselves() {
        assertEquals("builtin/entity", model("yggdrasil_branch").get("parent").getAsString());
        assertEquals("divinerelics:unshaded", model("yggdrasil_branch/lights").get("render_type").getAsString());
        assertFalse(model("yggdrasil_branch/wood").has("render_type"));
        for (String cloud : LEAVES) {
            assertFalse(model("yggdrasil_branch/" + cloud).has("render_type"), cloud);
        }
        Set<Integer> mushrooms = new TreeSet<>();
        for (JsonElement element : model("yggdrasil_branch/lights").getAsJsonArray("elements")) {
            for (Map.Entry<String, JsonElement> face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                mushrooms.add(face.getValue().getAsJsonObject().get("tintindex").getAsInt());
            }
        }
        assertEquals(Set.of(0, 1, 2, 3), mushrooms);
    }

    /** Wherever the wind pushes a cloud, some wood is still inside it. */
    @Test
    void leavesStayOnTheirTwigs() {
        List<Vector3f> wood = insideOfTheWood();
        for (String cloud : LEAVES) {
            JsonArray boxes = model("yggdrasil_branch/" + cloud).getAsJsonArray("elements");
            for (int corner = 0; corner < 8; corner++) {
                float[] pushed = new float[3];
                for (int i = 0; i < 3; i++) {
                    pushed[i] = (corner >> i & 1) == 0 ? -LeafWind.REACH[i] : LeafWind.REACH[i];
                }
                assertTrue(wood.stream().anyMatch(point -> isInside(boxes, point, pushed)), cloud + " leaves its twig when pushed by " + Arrays.toString(pushed));
            }
        }
    }

    /** Points a quarter of a unit apart in all limbs, up to their very ends, turned like them. Their sizes are multiples of half a unit. */
    private static List<Vector3f> insideOfTheWood() {
        List<Vector3f> points = new ArrayList<>();
        for (JsonElement element : model("yggdrasil_branch/wood").getAsJsonArray("elements")) {
            JsonObject limb = element.getAsJsonObject();
            float[] from = numbers(limb.getAsJsonArray("from"));
            float[] to = numbers(limb.getAsJsonArray("to"));
            JsonObject rotation = limb.getAsJsonObject("rotation");
            Vector3f origin = rotation == null ? new Vector3f() : new Vector3f(numbers(rotation.getAsJsonArray("origin")));
            Quaternion turn = rotation == null ? Quaternion.ONE : axis(rotation.get("axis").getAsString()).rotationDegrees(rotation.get("angle").getAsFloat());
            for (int i = 0; i <= Math.round((to[0] - from[0]) * 4.0F); i++) {
                for (int j = 0; j <= Math.round((to[1] - from[1]) * 4.0F); j++) {
                    for (int k = 0; k <= Math.round((to[2] - from[2]) * 4.0F); k++) {
                        Vector3f point = new Vector3f(from[0] + i / 4.0F, from[1] + j / 4.0F, from[2] + k / 4.0F);
                        point.sub(origin);
                        point.transform(turn);
                        point.add(origin);
                        points.add(point);
                    }
                }
            }
        }
        return points;
    }

    private static Vector3f axis(String name) {
        return switch (name) {
            case "x" -> Vector3f.XP;
            case "y" -> Vector3f.YP;
            default -> Vector3f.ZP;
        };
    }

    private static boolean isInside(JsonArray boxes, Vector3f point, float[] pushed) {
        float[] at = {point.x(), point.y(), point.z()};
        for (JsonElement box : boxes) {
            float[] from = numbers(box.getAsJsonObject().getAsJsonArray("from"));
            float[] to = numbers(box.getAsJsonObject().getAsJsonArray("to"));
            boolean inside = true;
            for (int i = 0; i < 3; i++) {
                inside &= at[i] >= from[i] + pushed[i] && at[i] <= to[i] + pushed[i];
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }

    private static float[] numbers(JsonArray array) {
        return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    @Test
    void leavesNeverJumpNorLeaveTheirReach() {
        for (int cloud = 0; cloud < LEAVES.length; cloud++) {
            float[] before = LeafWind.offset(cloud, 0.0D);
            for (double t = FRAME; t < 600.0D; t += FRAME) {
                float[] offset = LeafWind.offset(cloud, t);
                for (int i = 0; i < offset.length; i++) {
                    assertTrue(Math.abs(offset[i]) <= LeafWind.REACH[i], "cloud " + cloud + " is pushed too far after " + t);
                    assertTrue(Math.abs(offset[i] - before[i]) < 0.03F, "cloud " + cloud + " jumps after " + t);
                }
                before = offset;
            }
        }
    }

    @Test
    void cloudsMoveApartFromEachOtherAndDoNotRepeat() {
        for (int cloud = 0; cloud < LEAVES.length; cloud++) {
            float lowest = 1.0F;
            float highest = -1.0F;
            for (double t = 0.0D; t < 60.0D; t += 0.05D) {
                float up = LeafWind.offset(cloud, t)[1];
                lowest = Math.min(lowest, up);
                highest = Math.max(highest, up);
            }
            assertTrue(highest - lowest > 0.3F, "cloud " + cloud + " hardly moves");
            for (int other = 0; other < cloud; other++) {
                assertTrue(difference(cloud, 0.0D, other) > 0.05F, "clouds " + cloud + " and " + other + " move together");
            }
            for (double period = 1.0D; period < 60.0D; period += 0.25D) {
                assertTrue(difference(cloud, period, cloud) > 0.03F, "cloud " + cloud + " repeats itself after " + period);
            }
        }
    }

    /** How far apart two clouds are on average, one of them some seconds later. */
    private static float difference(int cloud, double later, int other) {
        float sum = 0.0F;
        int moments = 0;
        for (double t = 0.0D; t < 30.0D; t += 0.1D) {
            sum += Math.abs(LeafWind.offset(cloud, t + later)[1] - LeafWind.offset(other, t)[1]);
            moments++;
        }
        return sum / moments;
    }

    @Test
    void mushroomsNeverGoOutNorFlicker() {
        for (int mushroom = 0; mushroom < MushroomGlow.MUSHROOMS; mushroom++) {
            float before = MushroomGlow.brightness(mushroom, 0.0D);
            for (double t = FRAME; t < 600.0D; t += FRAME) {
                float now = MushroomGlow.brightness(mushroom, t);
                assertTrue(now >= 0.5F && now <= 1.0F, mushroom + " shines at " + now);
                assertTrue(Math.abs(now - before) < 0.02F, mushroom + " flickers after " + t);
                before = now;
            }
            int tint = MushroomGlow.tint(mushroom, 5.0D);
            assertTrue((tint >> 8 & 255) > 150 && (tint & 255) > 200, "mushroom " + mushroom + " is not bright blue: " + Integer.toHexString(tint));
        }
        assertNotEquals(MushroomGlow.brightness(0, 5.0D), MushroomGlow.brightness(1, 5.0D));
    }

    @Test
    void mushroomsDoNotRepeat() {
        for (int mushroom = 0; mushroom < MushroomGlow.MUSHROOMS; mushroom++) {
            for (double period = 1.0D; period < 60.0D; period += 0.25D) {
                float difference = 0.0F;
                for (int i = 0; i < 300; i++) {
                    difference += Math.abs(MushroomGlow.brightness(mushroom, i * 0.1D + period) - MushroomGlow.brightness(mushroom, i * 0.1D)) / 300.0F;
                }
                assertTrue(difference > 0.03F, "mushroom " + mushroom + " repeats itself after " + period);
            }
        }
    }
}
