package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the gauntlet is worn, and how its wearer moves (promise HG-13): as in the demo that the user has approved, and on top of the game's own pose. */
class GauntletPoseTest {
    private static final double CLOSE = 0.02D;
    /** In degrees a tick. Faster than that something would flip around. */
    private static final double FASTEST = 80.0D;

    private static PlayerModel<LivingEntity> standing() {
        PlayerModel<LivingEntity> model = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        model.rightArm.setPos(-5.0F, 2.0F, 0.0F);
        model.leftArm.setPos(5.0F, 2.0F, 0.0F);
        model.rightArm.setRotation(0.0F, 0.0F, 0.1F);
        model.leftArm.setRotation(0.0F, 0.0F, -0.1F);
        return model;
    }

    private static ModelPart[] parts(PlayerModel<?> model) {
        return new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    private static InputStreamReader read(String file) {
        return new InputStreamReader(Objects.requireNonNull(GauntletPoseTest.class.getResourceAsStream(file), file), StandardCharsets.UTF_8);
    }

    /** What the demo shows: "tick name" and its numbers. */
    private static Map<String, double[]> demo() {
        Map<String, double[]> moments = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(read("/gauntlet/moments.txt"))) {
            reader.lines().forEach(line -> {
                String[] words = line.split(" ");
                moments.put(words[0] + " " + words[1], Arrays.stream(words).skip(2).mapToDouble(Double::parseDouble).toArray());
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return moments;
    }

    private static void assertClose(double[] demo, Vec3 place, Turn turn, double close, String what) {
        double[] mod = {place.x, place.y, place.z, turn.a(), turn.b(), turn.c(), turn.d(), turn.e(), turn.f(), turn.g(), turn.h(), turn.i()};
        for (int i = 0; i < mod.length; i++) {
            assertEquals(demo[i], mod[i], close * (i < 3 ? 1.0D : 4.0D), what + ", number " + i);
        }
    }

    private static double degrees(Turn a, Turn b) {
        Turn way = b.times(a.reversed());
        return Math.toDegrees(Math.acos(Math.max(-1.0D, Math.min(1.0D, (way.a() + way.e() + way.i() - 1.0D) / 2.0D))));
    }

    // ---------------------------------------------------------------- the hand draws the light

    @Test
    void theHandDrawsTheLightAsInTheDemo() {
        Map<String, double[]> demo = demo();
        for (int tick = 0; tick <= 14; tick++) {
            PlayerModel<LivingEntity> model = standing();
            GauntletPose.switchOn(model, HumanoidArm.RIGHT, false, tick);
            assertEquals(demo.get(tick + " share")[0], GauntletMove.share(tick), 1.0E-4D);
            assertClose(demo.get(tick + " body"), PlayerPose.place(model.body), PlayerPose.turn(model.body), CLOSE, "chest at " + tick);
            assertClose(demo.get(tick + " head"), PlayerPose.place(model.head), PlayerPose.turn(model.head), CLOSE, "head at " + tick);
            if (GauntletMove.share(tick) > 0.99D || GauntletMove.share(tick) == 0.0D) { // in between both take another short way
                assertClose(demo.get(tick + " armR"), PlayerPose.place(model.rightArm), PlayerPose.turn(model.rightArm), 0.05D, "right arm at " + tick);
                assertClose(demo.get(tick + " armL"), PlayerPose.place(model.leftArm), PlayerPose.turn(model.leftArm), 0.05D, "left arm at " + tick);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(HumanoidArm.class)
    void nothingFlipsAroundAndItEndsWhereItBegan(HumanoidArm arm) {
        PlayerModel<LivingEntity> before = standing();
        for (double tick = 0.0D; tick <= GauntletMove.LENGTH; tick += 0.1D) {
            PlayerModel<LivingEntity> model = standing();
            GauntletPose.switchOn(model, arm, false, tick);
            for (int i = 0; i < parts(model).length; i++) {
                double turned = degrees(PlayerPose.turn(parts(before)[i]), PlayerPose.turn(parts(model)[i])) * 10.0D;
                assertTrue(turned < FASTEST, "part " + i + " turns by " + turned + " degrees a tick at " + tick);
            }
            before = model;
        }
        for (int i = 0; i < parts(before).length; i++) {
            assertTrue(degrees(PlayerPose.turn(parts(before)[i]), PlayerPose.turn(parts(standing())[i])) < 0.5D, "part " + i + " is not back");
        }
    }

    @Test
    void aLeftHanderDoesEverythingTheOtherWayRound() {
        for (double tick = 0.5D; tick < GauntletMove.LENGTH; tick += 1.5D) {
            PlayerModel<LivingEntity> right = standing();
            PlayerModel<LivingEntity> left = standing();
            GauntletPose.switchOn(right, HumanoidArm.RIGHT, false, tick);
            GauntletPose.switchOn(left, HumanoidArm.LEFT, false, tick);
            Vec3 there = PlayerPose.place(right.rightArm);
            assertTrue(new Vec3(-there.x, there.y, there.z).distanceTo(PlayerPose.place(left.leftArm)) < 1.0E-3D);
            assertTrue(degrees(PlayerPose.turn(right.rightArm).mirrored(), PlayerPose.turn(left.leftArm)) < 0.5D);
        }
    }

    @Test
    void throughTheOwnEyesItIsTheSameMovementAsInTheDemo() {
        Map<String, double[]> demo = demo();
        OwnGauntlet usual = OwnGauntlet.usual(0.0F, 0.0F, false, false);
        for (int tick = 2; tick <= 9; tick++) {
            OwnGauntlet arm = usual.switchedOn(tick);
            double[] there = demo.get(tick + " own");
            assertTrue(arm.fist().distanceTo(new Vec3(-there[0], there[1], -there[2])) < 0.03D, "fist at " + tick + ": " + arm.fist());
        }
        for (double tick = 0.0D; tick < GauntletMove.LENGTH; tick += 0.1D) {
            double turned = degrees(usual.switchedOn(tick).turn(), usual.switchedOn(tick + 0.1D).turn()) * 10.0D;
            assertTrue(turned < FASTEST, "the arm turns by " + turned + " degrees a tick at " + tick);
        }
        assertTrue(usual.switchedOn(0.0D).fist().distanceTo(usual.fist()) < 1.0E-6D);
        assertTrue(usual.switchedOn(GauntletMove.LENGTH).fist().distanceTo(usual.fist()) < 1.0E-6D);
    }

    // ---------------------------------------------------------------- a dodge

    @Test
    void aDodgeIsOffAtOnceAndNeverStopsOnTheWay() {
        Map<String, double[]> demo = demo();
        for (int tick = 0; tick <= 12; tick++) {
            assertEquals(demo.get(tick + " slide")[0], GauntletMove.slides(tick), 1.0E-4D);
        }
        double speed = GauntletMove.slides(0.1D);
        for (double tick = 0.1D; tick < GauntletMove.SLIDES; tick += 0.1D) {
            double step = GauntletMove.slides(tick + 0.1D) - GauntletMove.slides(tick);
            assertTrue(step > 0.0D && step <= speed + 1.0E-9D, "it should only become slower, but does not at " + tick);
            speed = step;
        }
        assertEquals(1.0D, GauntletMove.slides(50.0D));
    }

    @Test
    void theHeadLeadsAndTheBodyIsUprightAgainAfterwards() {
        Vec3 to = new Vec3(1.3D, 0.0D, 0.4D);
        Vec3 head = GauntletMove.leans(2.0D, to).apply(0.0D, 1.0D, 0.0D);
        assertTrue(head.dot(to) > 0.2D && head.y > 0.95D, "the head should lead a little: " + head);
        assertEquals(new Vec3(0.0D, 1.0D, 0.0D), GauntletMove.leans(GauntletMove.SLIPS, to).apply(0.0D, 1.0D, 0.0D));
        assertEquals(Turn.NONE, GauntletMove.leans(2.0D, Vec3.ZERO)); // no room to go anywhere
        PlayerModel<LivingEntity> model = standing();
        GauntletPose.slip(model, GauntletMove.SLIPS, to);
        for (int i = 0; i < parts(model).length; i++) {
            assertTrue(degrees(PlayerPose.turn(parts(model)[i]), PlayerPose.turn(parts(standing())[i])) < 0.5D, "part " + i + " is not back");
        }
    }

    // ---------------------------------------------------------------- how it is worn

    private static Vector3f vector(JsonArray json, float scale) {
        return new Vector3f(json.get(0).getAsFloat() * scale, json.get(1).getAsFloat() * scale, json.get(2).getAsFloat() * scale);
    }

    /** Where a corner of the model is on the arm, in pixels: from the middle of the arm to the player's left, and down from its joint. */
    private static Vec3 onArm(boolean left, ItemTransform worn, JsonArray corner) {
        PoseStack hand = new PoseStack(); // the same steps as in the game's ItemInHandLayer
        hand.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
        hand.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        hand.translate((left ? -1.0D : 1.0D) / 16.0D, 0.125D, -0.625D);
        worn.apply(left, hand);
        hand.translate(-0.5D, -0.5D, -0.5D);
        Vector4f place = new Vector4f(corner.get(0).getAsFloat() / 16.0F, corner.get(1).getAsFloat() / 16.0F, corner.get(2).getAsFloat() / 16.0F, 1.0F);
        place.transform(hand.last().pose());
        return new Vec3(place.x() * 16.0D + (left ? -1.0D : 1.0D), place.y() * 16.0D, place.z() * 16.0D);
    }

    @ParameterizedTest
    @EnumSource(HumanoidArm.class)
    void theArmIsInsideTheGauntletAndItsThumbPointsAhead(HumanoidArm arm) throws IOException {
        boolean left = arm == HumanoidArm.LEFT;
        try (InputStreamReader whole = read("/assets/divinerelics/models/item/heimdall_gauntlet.json"); InputStreamReader metal = read("/assets/divinerelics/models/item/heimdall_gauntlet/metal" + (left ? "_left" : "") + ".json")) {
            JsonObject display = JsonParser.parseReader(whole).getAsJsonObject().getAsJsonObject("display").getAsJsonObject(left ? "thirdperson_lefthand" : "thirdperson_righthand");
            ItemTransform worn = new ItemTransform(vector(display.getAsJsonArray("rotation"), 1.0F), vector(display.getAsJsonArray("translation"), 1.0F / 16.0F), vector(display.getAsJsonArray("scale"), 1.0F));
            for (JsonElement each : JsonParser.parseReader(metal).getAsJsonObject().getAsJsonArray("elements")) {
                JsonObject box = each.getAsJsonObject();
                Vec3 a = onArm(left, worn, box.getAsJsonArray("from"));
                Vec3 b = onArm(left, worn, box.getAsJsonArray("to"));
                switch (box.get("name").getAsString()) {
                    case "hand" -> {
                        assertEquals(0.0D, a.x + b.x, 1.0E-3D, "the hand is not in the middle of the arm");
                        assertEquals(0.0D, a.z + b.z, 1.0E-3D);
                        assertEquals(10.5D, Math.max(a.y, b.y), 1.0E-3D, "the fist should be half a pixel longer than the arm");
                    }
                    case "thumb" -> assertTrue(a.z + b.z < -4.0D, "the thumb should point ahead: " + a + b);
                    case "back" -> assertTrue((a.x + b.x) * (left ? 1.0D : -1.0D) > 4.0D, "the back of the hand should be on the outside: " + a + b);
                    default -> {
                    }
                }
            }
        }
    }
}
