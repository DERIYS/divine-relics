package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the models of the Draupnir Spear lie in the hands of a player (promise DS-14). */
class SpearInHandTest {
    /** As the game reads it from the file of the model. */
    static ItemTransform inHand(String model, HumanoidArm arm) {
        JsonObject display;
        try (InputStreamReader reader = new InputStreamReader(Objects.requireNonNull(SpearInHandTest.class.getResourceAsStream("/assets/divinerelics/models/item/" + model + ".json")), StandardCharsets.UTF_8)) {
            display = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("display");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        JsonObject hand = arm == HumanoidArm.LEFT && display.has("thirdperson_lefthand") ? display.getAsJsonObject("thirdperson_lefthand") : display.getAsJsonObject("thirdperson_righthand");
        Vector3f translation = vector(hand, "translation", 0.0F);
        translation.mul(1.0F / 16.0F);
        return new ItemTransform(vector(hand, "rotation", 0.0F), translation, vector(hand, "scale", 1.0F));
    }

    private static Vector3f vector(JsonObject hand, String name, float otherwise) {
        JsonArray numbers = hand.has(name) ? hand.getAsJsonArray(name) : null;
        return numbers == null ? new Vector3f(otherwise, otherwise, otherwise) : new Vector3f(numbers.get(0).getAsFloat(), numbers.get(1).getAsFloat(), numbers.get(2).getAsFloat());
    }

    /** The spear in a left main hand once had no size at all, so nobody but the player themself could see it. */
    @ParameterizedTest
    @EnumSource(HumanoidArm.class)
    void everybodySeesTheSpearInBothHands(HumanoidArm arm) {
        for (String model : new String[]{"draupnir_spear", "draupnir_spear_throwing"}) {
            assertEquals(1.0F, inHand(model, arm).scale.y(), model + " in the " + arm + " hand");
        }
    }

    /** Ready to be thrown the spear lies above the shoulder and points ahead, in the left hand just as in the right one. */
    @Test
    void liesInTheLeftHandAsInTheRightOne() {
        for (String model : new String[]{"draupnir_spear", "draupnir_spear_throwing"}) {
            WeaponGrip right = held(model, HumanoidArm.RIGHT);
            WeaponGrip left = held(model, HumanoidArm.LEFT);
            assertEquals(0.0D, new Vec3(-right.place().x, right.place().y, right.place().z).distanceTo(left.place()), 1.0E-3D, model + " is somewhere else");
            assertEquals(0.0D, new Vec3(-right.way().x, right.way().y, right.way().z).distanceTo(left.way()), 1.0E-3D, model + " points somewhere else");
            assertTrue(left.way().z > 0.9D, model + " does not point ahead");
        }
    }

    private static WeaponGrip held(String name, HumanoidArm arm) {
        PlayerModel<LivingEntity> model = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
        ModelPart part = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
        part.setPos(arm == HumanoidArm.LEFT ? 5.0F : -5.0F, 2.0F, 0.0F);
        part.xRot = name.endsWith("throwing") ? (float) -Math.PI : (float) -Math.PI / 10.0F;
        return WeaponGrip.ofGame(WeaponGrip.handOf(model, arm), inHand(name, arm), arm == HumanoidArm.LEFT, new Vec3(8.0D, 8.0D, 8.0D));
    }
}
