package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Puts a {@link GauntletMove} on top of the game's own pose, so whoever walks, sneaks, rides or swims goes on doing so. */
@OnlyIn(Dist.CLIENT)
final class GauntletPose {
    private static final double PIXEL = Motion.PIXEL;
    private static final double HIPS = 12.0D * PIXEL;

    private GauntletPose() {
    }

    /**
     * The hand draws the light through the air.
     *
     * @param arm   the one with the gauntlet
     * @param slim  whether the player has the narrow arms
     * @param ticks since the click
     */
    static void switchOn(PlayerModel<?> model, HumanoidArm arm, boolean slim, double ticks) {
        boolean leftHanded = arm == HumanoidArm.LEFT;
        double share = GauntletMove.share(ticks);
        turnChest(model, side(GauntletMove.chest(ticks), leftHanded));
        PlayerPose.set(model.head, PlayerPose.place(model.head), PlayerPose.turn(model.head).times(GauntletMove.chin(ticks)));
        point(leftHanded ? model.leftArm : model.rightArm, leftHanded, slim, side(GauntletMove.arm(ticks), leftHanded), share);
        point(leftHanded ? model.rightArm : model.leftArm, !leftHanded, slim, side(GauntletMove.otherArm(ticks), leftHanded), share);
        PlayerPose.dress(model);
    }

    /**
     * What the limbs of somebody do who dodges a blow. That the whole body leans is not part of it.
     *
     * @param ticks since the blow
     * @param to    where they go, seen from their body: to the left, up, ahead
     */
    static void slip(PlayerModel<?> model, double ticks, Vec3 to) {
        turnChest(model, GauntletMove.twists(ticks, to));
        for (ModelPart arm : new ModelPart[]{model.rightArm, model.leftArm}) {
            PlayerPose.set(arm, PlayerPose.place(arm), GauntletMove.trails(ticks, to).times(PlayerPose.turn(arm)));
        }
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
            PlayerPose.set(leg, PlayerPose.place(leg), GauntletMove.leg(ticks, to, leg == model.leftLeg == to.x > 0.0D).times(PlayerPose.turn(leg)));
        }
        PlayerPose.dress(model);
    }

    private static Turn side(Turn turn, boolean leftHanded) {
        return leftHanded ? turn.mirrored() : turn;
    }

    /** Turns the chest around the hips. Head and arms go along, but the eyes stay where they look. */
    private static void turnChest(PlayerModel<?> model, Turn by) {
        Turn chest = PlayerPose.turn(model.body);
        Vec3 hips = PlayerPose.place(model.body).subtract(chest.apply(0.0D, HIPS, 0.0D));
        Turn turned = chest.times(by);
        Turn moved = turned.times(chest.reversed());
        for (ModelPart part : new ModelPart[]{model.body, model.head, model.rightArm, model.leftArm}) {
            Turn turn = PlayerPose.turn(part);
            PlayerPose.set(part, hips.add(moved.apply(PlayerPose.place(part).subtract(hips))), part == model.head ? turn : moved.times(turn));
        }
    }

    /** An arm turns around the middle of its shoulder, which is a little beside the joint of the model. */
    private static void point(ModelPart arm, boolean left, boolean slim, Turn there, double share) {
        Vec3 middle = new Vec3((left ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
        Turn before = PlayerPose.turn(arm);
        Turn turn = before.towards(there, share);
        PlayerPose.set(arm, PlayerPose.place(arm).add(before.apply(middle)).subtract(turn.apply(middle)), turn);
    }
}
