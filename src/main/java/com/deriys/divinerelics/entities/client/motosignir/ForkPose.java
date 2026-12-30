package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.TurnedChest;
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
        TurnedChest chest = TurnedChest.of(model, turn -> turn.times(Turn.y(-side * ForkMove.chestTurns(moment) * share)).times(Turn.x(ForkMove.chestLeans(moment) * share)));
        this.point(chest, leftHanded ? model.leftArm : model.rightArm, leftHanded, PlayerPose.mirrored(ForkMove.arm(moment), leftHanded), share);
        this.point(chest, leftHanded ? model.rightArm : model.leftArm, !leftHanded, PlayerPose.mirrored(ForkMove.otherArm(moment), leftHanded), share * ForkMove.otherArmCounts(moment));
        PlayerPose.dress(model);
        WeaponGrip game = WeaponGrip.ofGame(WeaponGrip.handOf(model, this.arm), this.inHand, leftHanded, GRIP);
        Turn fork = ForkMove.fork(moment);
        return WeaponGrip.of(game.place(), game.turn().towards(leftHanded ? fork.mirrored() : fork, share), game.size());
    }

    private void point(TurnedChest chest, ModelPart arm, boolean leftArm, Vec3 there, double share) {
        chest.hang(arm, leftArm, this.slim, chest.carried(arm).towards(PlayerPose.arm(there, PlayerPose.AHEAD), share));
    }
}
