package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.OptionalDouble;

/**
 * Puts a {@link SpearMove} on top of a pose. That may be the game's own one or one that another move has already changed, so they can follow each other without a jump.
 *
 * @param mainArm the arm with the spear
 * @param slim    whether the player has the narrow arms
 * @param inHand  how the spear's model lies in that hand
 * @param aim     from somebody who looks straight ahead to where this player wants to hit
 * @param ground  how high the ground is, seen from the feet, if the player stands upright on it
 */
@OnlyIn(Dist.CLIENT)
record SpearPose(HumanoidArm mainArm, boolean slim, ItemTransform inHand, Turn aim, OptionalDouble ground) {
    /** The hand holds the spear in the middle of its model. */
    static final Vec3 GRIP = new Vec3(8.0D, 8.0D, 8.0D);
    /** From there to its lower end, in blocks. */
    static final double LOWER_END = 1.377D;
    private static final double PIXEL = Motion.PIXEL;
    private static final double HIPS = 12.0D * PIXEL;
    /** The hand stays on the shaft and does not slide out onto the blade. */
    private static final double MOST_SLIDE = 0.75D;
    /** A shaft that lies flatter than the first does not stand on anything, and from the second on it does. */
    private static final double FLAT = 0.4D;
    private static final double UPRIGHT = 0.8D;

    /**
     * Poses the model.
     *
     * @param hold   how the spear lies in the hand up to now
     * @param weight how much of the move counts, from 0 to 1
     * @return how the spear lies in the hand now
     */
    SpearHold add(PlayerModel<?> model, SpearHold hold, SpearMove move, double time, double weight) {
        boolean leftHanded = this.mainArm == HumanoidArm.LEFT;
        double side = leftHanded ? 1.0D : -1.0D;
        double body = move.bodyShare(time) * weight;
        double share = move.share(time) * weight;
        Turn chest = PlayerPose.turn(model.body);
        Vec3 hips = PlayerPose.place(model.body).subtract(chest.apply(0.0D, HIPS, 0.0D));
        Turn turned = chest.times(Turn.y(-side * move.turn(time) * body)).times(Turn.x(move.lean(time) * body));
        Turn moved = turned.times(chest.reversed());
        PlayerPose.set(model.body, moved(model.body, hips, moved), turned);
        PlayerPose.set(model.head, moved(model.head, hips, moved), PlayerPose.turn(model.head)); // it goes along, but the eyes stay where they look

        ModelPart arm = leftHanded ? model.leftArm : model.rightArm;
        ModelPart otherArm = leftHanded ? model.rightArm : model.leftArm;
        Turn carried = moved.times(PlayerPose.turn(arm));
        Turn pointing = PlayerPose.arm(this.aim.apply(mirrored(move.arm(time), leftHanded)), PlayerPose.AHEAD);
        this.turnArm(arm, side, hips, moved, carried, carried.towards(pointing, share));
        Turn otherCarried = moved.times(PlayerPose.turn(otherArm));
        this.turnArm(otherArm, -side, hips, moved, otherCarried, moved.times(Turn.x(move.otherArm(time) * body)).times(PlayerPose.turn(otherArm)));

        WeaponGrip game = gameGrip(model, this.mainArm, this.inHand);
        Turn held = game.turn().times(hold.turn());
        Turn spear = held.towards(pointed(held, this.aim.apply(mirrored(move.spear(time), leftHanded)), PlayerPose.AHEAD), share);
        double slide = Mth.lerp(share, hold.slide(), move.slide(time));
        double upright = spear.apply(0.0D, 1.0D, 0.0D).y;
        if (this.ground.isPresent() && Math.abs(upright) > FLAT) {
            double onGround = (this.ground.getAsDouble() + move.lift(time) - game.place().y) / upright + LOWER_END;
            double stands = move.stands(time) * body * Curves.smooth((Math.abs(upright) - FLAT) / (UPRIGHT - FLAT));
            slide = Mth.lerp(stands, slide, Mth.clamp(onGround, -MOST_SLIDE, MOST_SLIDE));
        }
        return new SpearHold(game.turn().reversed().times(spear), slide);
    }

    /** Where the game itself would hold the spear in the arm of this model. */
    static WeaponGrip gameGrip(PlayerModel<?> model, HumanoidArm mainArm, ItemTransform inHand) {
        return WeaponGrip.ofGame(WeaponGrip.handOf(model, mainArm), inHand, mainArm == HumanoidArm.LEFT, GRIP);
    }

    private static Vec3 moved(ModelPart part, Vec3 hips, Turn moved) {
        return hips.add(moved.apply(PlayerPose.place(part).subtract(hips)));
    }

    /** An arm turns around the middle of its shoulder, which is a little beside the joint of the model. */
    private void turnArm(ModelPart arm, double side, Vec3 hips, Turn moved, Turn from, Turn to) {
        Vec3 middle = new Vec3(side * (this.slim ? 0.5D : 1.0D) * PIXEL, 0.0D, 0.0D);
        PlayerPose.set(arm, moved(arm, hips, moved).add(from.apply(middle)).subtract(to.apply(middle)), to);
    }

    /**
     * The same through the player's own eyes.
     *
     * @param rest    where the game holds the spear when nothing happens
     * @param now     where it is up to now
     * @param lowered how far down {@code rest} is, in blocks. On the way back the move goes there
     */
    static WeaponGrip inOwnView(WeaponGrip rest, WeaponGrip now, SpearMove move, double time, double weight, double lowered, boolean leftHanded) {
        Vec3 place = mirrored(move.ownPlace(time), leftHanded).subtract(0.0D, lowered * (1.0D - move.share(time)), 0.0D);
        Turn turn = pointed(rest.turn(), mirrored(move.ownWay(time), leftHanded), PlayerPose.AHEAD_IN_VIEW);
        return now.towards(WeaponGrip.of(place, turn, rest.size()), move.bodyShare(time) * weight);
    }

    /** The same thing with its tip somewhere else. It gets there by way of straight ahead, so it never twists around itself. */
    private static Turn pointed(Turn turn, Vec3 way, Vec3 ahead) {
        return Turn.between(ahead, way).times(Turn.between(turn.apply(0.0D, 1.0D, 0.0D), ahead)).times(turn);
    }

    private static Vec3 mirrored(Vec3 v, boolean leftHanded) {
        return leftHanded ? new Vec3(-v.x, v.y, v.z) : v;
    }
}
