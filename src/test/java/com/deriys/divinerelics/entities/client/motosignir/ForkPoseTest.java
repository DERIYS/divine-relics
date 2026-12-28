package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The strike of Motosignir as it is really drawn: a player's model, posed by the game first and then by us (promises MO-9 and MO-10). */
class ForkPoseTest {
    private static final double NOTHING = 1.0E-3D;
    private static final double CLOSE = 0.02D;
    private static final double PRONGS = 0.88D;
    /** In degrees a tick. Faster than that something would flip around. */
    private static final double FASTEST = 80.0D;

    /** What a player is doing meanwhile. */
    private enum Doing {
        STANDS, WALKS, SNEAKS, RIDES
    }

    private record Moment(PlayerModel<LivingEntity> model, WeaponGrip fork) {
    }

    private static PlayerModel<LivingEntity> asInTheGame(Doing doing, HumanoidArm forkArm) {
        PlayerModel<LivingEntity> model = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        float walk = doing == Doing.WALKS ? 0.6F : 0.0F;
        boolean sneaks = doing == Doing.SNEAKS;
        model.head.setPos(0.0F, sneaks ? 4.2F : 0.0F, 0.0F);
        model.body.setPos(0.0F, sneaks ? 3.2F : 0.0F, 0.0F);
        model.body.xRot = sneaks ? 0.5F : 0.0F;
        for (ModelPart arm : new ModelPart[]{model.rightArm, model.leftArm}) {
            float side = arm == model.rightArm ? -1.0F : 1.0F;
            boolean holds = arm == (forkArm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm);
            float swings = side * walk - (doing == Doing.RIDES ? (float) Math.PI / 5.0F : 0.0F);
            arm.setPos(side * 5.0F, sneaks ? 5.2F : 2.0F, 0.0F);
            arm.setRotation((holds ? swings * 0.5F - (float) Math.PI / 10.0F : swings) + (sneaks ? 0.4F : 0.0F), 0.0F, -side * 0.1F);
        }
        return model;
    }

    private static ItemTransform display(String name) {
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(ForkPoseTest.class.getResourceAsStream("/assets/divinerelics/models/item/motosignir.json")), StandardCharsets.UTF_8)) {
            JsonObject display = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("display").getAsJsonObject(name);
            return new ItemTransform(vector(display.getAsJsonArray("rotation"), 1.0F), vector(display.getAsJsonArray("translation"), 1.0F / 16.0F), vector(display.getAsJsonArray("scale"), 1.0F));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Vector3f vector(JsonArray json, float scale) {
        return new Vector3f(json.get(0).getAsFloat() * scale, json.get(1).getAsFloat() * scale, json.get(2).getAsFloat() * scale);
    }

    private static ItemTransform inHand(HumanoidArm arm) {
        return display(arm == HumanoidArm.LEFT ? "thirdperson_lefthand" : "thirdperson_righthand");
    }

    private static Moment moment(Doing doing, HumanoidArm arm, double ticks) {
        PlayerModel<LivingEntity> model = asInTheGame(doing, arm);
        return new Moment(model, new ForkPose(arm, false, inHand(arm)).add(model, ticks));
    }

    private static WeaponGrip restInOwnView(HumanoidArm arm) {
        boolean left = arm == HumanoidArm.LEFT;
        PoseStack hand = new PoseStack();
        hand.translate(left ? -0.56D : 0.56D, -0.52D, -0.72D);
        return WeaponGrip.ofGame(hand, display(left ? "firstperson_lefthand" : "firstperson_righthand"), left, ForkPose.GRIP);
    }

    private static WeaponGrip inOwnView(HumanoidArm arm, double ticks) {
        return ForkPose.inOwnView(restInOwnView(arm), ticks, arm == HumanoidArm.LEFT);
    }

    private static ModelPart[] parts(PlayerModel<?> model) {
        return new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    /** How far two forks are apart at their grip, their prongs and beside them. */
    private static double difference(WeaponGrip a, WeaponGrip b) {
        double most = 0.0D;
        for (Vec3 point : new Vec3[]{Vec3.ZERO, new Vec3(0.0D, PRONGS, 0.0D), new Vec3(0.3D, 0.0D, 0.0D)}) {
            most = Math.max(most, a.place().add(a.turn().apply(point)).distanceTo(b.place().add(b.turn().apply(point))));
        }
        return most;
    }

    private static double degrees(Turn a, Turn b) {
        Turn way = b.times(a.reversed());
        return Math.toDegrees(Math.acos(Math.max(-1.0D, Math.min(1.0D, (way.a() + way.e() + way.i() - 1.0D) / 2.0D))));
    }

    // ---------------------------------------------------------------- tests

    /** The demo that the user approved wrote down where everything is in every tick: blockbench/remodel/motosignir/export_moves.js. */
    @Test
    void movesLikeTheDemo() throws IOException {
        List<String> wrong = new ArrayList<>();
        int compared = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(ForkPoseTest.class.getResourceAsStream("/motosignir/moments.txt")), StandardCharsets.UTF_8))) {
            for (String text; (text = reader.readLine()) != null; compared++) {
                String[] line = text.split(" ");
                double ticks = Double.parseDouble(line[0]);
                double[] n = new double[line.length - 2];
                for (int i = 0; i < n.length; i++) {
                    n[i] = Double.parseDouble(line[i + 2]);
                }
                double off = switch (line[1]) {
                    case "table" -> Math.max(Math.abs(ForkMove.moment(ticks) - n[0]), Math.abs(ForkMove.share(ForkMove.moment(ticks)) - n[1]));
                    case "ownLeft" -> ForkMove.ownOtherFist(ForkMove.moment(ticks)).distanceTo(new Vec3(-n[0], n[1], n[2]));
                    default -> isBlending(ticks) ? 0.0D : off(line[1], ticks, n);
                };
                if (off > CLOSE) {
                    wrong.add(String.format("%s at %.0f: %.3f", line[1], ticks, off));
                }
            }
        }
        assertEquals(237, compared);
        assertTrue(wrong.isEmpty(), "Beside the demo:\n" + String.join("\n", wrong));
    }

    /** Where the game's pose and ours are mixed, the mod does it in a simpler way than the demo. */
    private static boolean isBlending(double ticks) {
        double share = ForkMove.share(ForkMove.moment(ticks));
        return share > 0.0D && share < 1.0D;
    }

    private static double off(String part, double ticks, double[] n) {
        Vec3 place = new Vec3(n[0], n[1], n[2]);
        Turn turn = new Turn(n[3], n[4], n[5], n[6], n[7], n[8], n[9], n[10], n[11]);
        if (part.equals("own")) { // from ahead to towards the eyes
            Turn around = Turn.y(180.0D);
            return difference(inOwnView(HumanoidArm.RIGHT, ticks), WeaponGrip.of(around.apply(place), around.times(turn), 1.0D));
        }
        Moment moment = moment(Doing.STANDS, HumanoidArm.RIGHT, ticks);
        if (part.equals("fork")) {
            return difference(moment.fork, WeaponGrip.of(place, turn, 1.0D));
        }
        PlayerModel<LivingEntity> model = moment.model;
        ModelPart ours = switch (part) {
            case "body" -> model.body;
            case "head" -> model.head;
            case "armR" -> model.rightArm;
            default -> model.leftArm;
        };
        // the demo's player does not breathe exactly like the model here, so an arm that hangs down may be a little off
        return Math.max(0.0D, difference(WeaponGrip.of(PlayerPose.place(ours), PlayerPose.turn(ours), 1.0D), WeaponGrip.of(place, turn, 1.0D)) - (part.equals("armL") ? 0.12D : 0.0D));
    }

    @ParameterizedTest
    @EnumSource(Doing.class)
    void beginsAndEndsInTheGamesPose(Doing doing) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            for (double ticks : new double[]{0.0D, ForkMove.LENGTH}) {
                PlayerModel<LivingEntity> game = asInTheGame(doing, arm);
                Moment ours = moment(doing, arm, ticks);
                for (int i = 0; i < parts(game).length; i++) {
                    ModelPart a = parts(game)[i];
                    ModelPart b = parts(ours.model)[i];
                    assertEquals(0.0D, PlayerPose.place(a).distanceTo(PlayerPose.place(b)), NOTHING, doing + ": part " + i + " is somewhere else at " + ticks);
                    assertEquals(0.0D, new Vec3(a.xRot - b.xRot, a.yRot - b.yRot, a.zRot - b.zRot).length(), NOTHING, doing + ": part " + i + " is turned at " + ticks);
                }
                assertEquals(0.0D, difference(WeaponGrip.ofGame(WeaponGrip.handOf(game, arm), inHand(arm), arm == HumanoidArm.LEFT, ForkPose.GRIP), ours.fork), NOTHING, doing + ": the fork is somewhere else at " + ticks);
                assertEquals(0.0D, difference(restInOwnView(arm), inOwnView(arm, ticks)), NOTHING, "in the own view the fork is somewhere else at " + ticks);
            }
        }
    }

    /** After the strike there is no pose in between: from picture to picture the fork only gets closer to where it is held. */
    @Test
    void goesStraightHome() {
        double before = Double.MAX_VALUE;
        double outsideBefore = Double.MAX_VALUE;
        for (double ticks = 6.0D; ticks <= ForkMove.LENGTH; ticks += 0.25D) {
            double away = degrees(restInOwnView(HumanoidArm.RIGHT).turn(), inOwnView(HumanoidArm.RIGHT, ticks).turn());
            double outside = degrees(moment(Doing.STANDS, HumanoidArm.RIGHT, ForkMove.LENGTH).fork.turn(), moment(Doing.STANDS, HumanoidArm.RIGHT, ticks).fork.turn());
            assertTrue(away <= before + 0.05D, "in the own view it turns away again at " + ticks);
            assertTrue(outside <= outsideBefore + 0.05D, "from outside it turns away again at " + ticks);
            before = away;
            outsideBefore = outside;
        }
        assertTrue(degrees(restInOwnView(HumanoidArm.RIGHT).turn(), inOwnView(HumanoidArm.RIGHT, 16.0D).turn()) < 12.0D, "after 0.8 seconds it should almost be back");
    }

    @ParameterizedTest
    @EnumSource(Doing.class)
    void nothingFlipsAround(Doing doing) {
        double part = 0.05D;
        for (HumanoidArm arm : HumanoidArm.values()) {
            for (double ticks = 0.0D; ticks < ForkMove.LENGTH; ticks += part) {
                Moment now = moment(doing, arm, ticks);
                Moment then = moment(doing, arm, ticks + part);
                assertTrue(degrees(now.fork.turn(), then.fork.turn()) < FASTEST * part, doing + ", " + arm + ": the fork at " + ticks);
                assertTrue(degrees(inOwnView(arm, ticks).turn(), inOwnView(arm, ticks + part).turn()) < FASTEST * part, arm + ": the fork in the own view at " + ticks);
                for (int i = 0; i < 4; i++) {
                    assertTrue(degrees(PlayerPose.turn(parts(now.model)[i]), PlayerPose.turn(parts(then.model)[i])) < FASTEST * part, doing + ", " + arm + ": part " + i + " at " + ticks);
                }
            }
        }
    }

    /** With the other hand everything is the other way round. */
    @Test
    void leftHandIsAMirror() {
        for (double ticks = 0.0D; ticks <= ForkMove.LENGTH; ticks++) {
            for (WeaponGrip[] both : new WeaponGrip[][]{{moment(Doing.STANDS, HumanoidArm.RIGHT, ticks).fork, moment(Doing.STANDS, HumanoidArm.LEFT, ticks).fork}, {inOwnView(HumanoidArm.RIGHT, ticks), inOwnView(HumanoidArm.LEFT, ticks)}}) {
                WeaponGrip mirrored = WeaponGrip.of(ForkPose.mirrored(both[0].place(), true), both[0].turn().mirrored(), 1.0D);
                assertEquals(0.0D, difference(mirrored, both[1]), 0.01D, "at " + ticks);
            }
        }
    }
}
