package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Puts the {@link ForkMove} on top of the game's own pose, so whoever walks, sneaks, rides or swims goes on doing so.
 *
 * @param arm    the one with the fork
 * @param slim   whether the player has the narrow arms
 * @param inHand how the fork's model lies in that hand
 */
@OnlyIn(Dist.CLIENT)
record ForkPose(HumanoidArm arm, boolean slim, ItemTransform inHand) {
    /** The hand holds the fork in the middle of its grip. */
    static final Vec3 GRIP = new Vec3(8.0D, 3.25D, 8.0D);
    private static final double PIXEL = Motion.PIXEL;
    private static final double HIPS = 12.0D * PIXEL;

    /**
     * Poses the model, right after the game has done it in its own way.
     *
     * @param ticks since the click
     * @return where the fork is now, seen from the player's feet
     */
    WeaponGrip add(PlayerModel<?> model, double ticks) {
        double moment = ForkMove.moment(ticks);
        double share = ForkMove.share(moment);
        boolean leftHanded = this.arm == HumanoidArm.LEFT;
        double side = leftHanded ? 1.0D : -1.0D;
        Turn chest = PlayerPose.turn(model.body);
        Vec3 hips = PlayerPose.place(model.body).subtract(chest.apply(0.0D, HIPS, 0.0D));
        Turn turned = chest.times(Turn.y(-side * ForkMove.chestTurns(moment) * share)).times(Turn.x(ForkMove.chestLeans(moment) * share));
        Turn moved = turned.times(chest.reversed());
        PlayerPose.set(model.body, moved(model.body, hips, moved), turned);
        PlayerPose.set(model.head, moved(model.head, hips, moved), PlayerPose.turn(model.head)); // it goes along, but the eyes stay where they look
        this.point(leftHanded ? model.leftArm : model.rightArm, side, hips, moved, mirrored(ForkMove.arm(moment), leftHanded), share);
        this.point(leftHanded ? model.rightArm : model.leftArm, -side, hips, moved, mirrored(ForkMove.otherArm(moment), leftHanded), share * ForkMove.otherArmCounts(moment));
        PlayerPose.dress(model);
        WeaponGrip game = WeaponGrip.ofGame(WeaponGrip.handOf(model, this.arm), this.inHand, leftHanded, GRIP);
        Turn fork = ForkMove.fork(moment);
        return WeaponGrip.of(game.place(), game.turn().towards(leftHanded ? fork.mirrored() : fork, share), game.size());
    }

    private static Vec3 moved(ModelPart part, Vec3 hips, Turn moved) {
        return hips.add(moved.apply(PlayerPose.place(part).subtract(hips)));
    }

    /** An arm turns around the middle of its shoulder, which is a little beside the joint of the model. */
    private void point(ModelPart arm, double side, Vec3 hips, Turn moved, Vec3 there, double share) {
        Vec3 middle = new Vec3(side * (this.slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
        Turn carried = moved.times(PlayerPose.turn(arm));
        Turn turn = carried.towards(PlayerPose.arm(there, PlayerPose.AHEAD), share);
        PlayerPose.set(arm, moved(arm, hips, moved).add(carried.apply(middle)).subtract(turn.apply(middle)), turn);
    }

    /**
     * The same through the player's own eyes.
     *
     * @param rest where the game holds the fork when nothing happens
     */
    static WeaponGrip inOwnView(WeaponGrip rest, double ticks, boolean leftHanded) {
        double moment = ForkMove.moment(ticks);
        Turn fork = ForkMove.ownFork(moment);
        return rest.towards(WeaponGrip.of(mirrored(ForkMove.ownPlace(moment), leftHanded), leftHanded ? fork.mirrored() : fork, rest.size()), ForkMove.share(moment));
    }

    static Vec3 mirrored(Vec3 v, boolean leftHanded) {
        return leftHanded ? new Vec3(-v.x, v.y, v.z) : v;
    }
}
