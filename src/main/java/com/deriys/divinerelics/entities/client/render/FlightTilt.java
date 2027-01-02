package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How the body of a player lies in the air who flies with Mjölnir or falls behind the Guardian Shield: along the way, head first.
 *
 * @param axis    around which the upright body tilts, at the waist
 * @param degrees how far it tilts: 90 lies flat, 180 is upside down
 * @param waist   how high the waist is above the player's feet
 */
@OnlyIn(Dist.CLIENT)
public record FlightTilt(Vector3f axis, float degrees, double waist) {
    /** The waist of somebody who stands, and of somebody who is pulled along. */
    static final double STANDING = 0.95D;
    private static final double PULLED = 0.4D;
    /** From the waist to the head of the hammer in the outstretched hand. */
    static final double TO_HAMMER = 1.45D;
    /** How far the hand is from the middle of the body. */
    private static final double HAND_ASIDE = 0.33D;
    /** A dive ends with this much of what leads the way in the ground: the player is somewhere above it, and not in the ground themselves. */
    private static final double INTO_GROUND = 0.05D;

    /**
     * @param heading where the flight goes, one block long
     * @param bodyYaw where the body faces, in degrees; it only matters straight up or down, where the flight has no side to tilt to
     * @param share   how much of the way from standing the body has already tilted
     * @param diving  how much this is a dive, and not a pull
     * @param ahead   from the waist to what leads the way in the outstretched hand
     */
    static FlightTilt along(Vec3 heading, float bodyYaw, float share, float diving, double ahead) {
        double level = heading.horizontalDistance();
        float yaw = bodyYaw * Mth.DEG_TO_RAD;
        Vector3f axis = level > 0.1D ? new Vector3f((float) (heading.z / level), 0.0F, (float) (-heading.x / level)) : new Vector3f(Mth.cos(yaw), 0.0F, Mth.sin(yaw));
        float degrees = 90.0F - (float) Math.asin(Mth.clamp(heading.y, -1.0D, 1.0D)) * Mth.RAD_TO_DEG;
        return new FlightTilt(axis, degrees * share, Mth.lerp(share, STANDING, Mth.lerp(diving, PULLED, waistInDive(heading, ahead))));
    }

    /** The steeper the dive, the higher is the body above what leads the way. */
    static double waistInDive(Vec3 heading, double ahead) {
        return Math.max(PULLED, -heading.y * ahead - INTO_GROUND);
    }

    Quaternion turn() {
        return new Quaternion(this.axis, this.degrees, true);
    }

    /** Where a place on the upright body is now, both seen from the feet. */
    Vec3 place(Vec3 upright) {
        Vector3f fromWaist = new Vector3f(upright.subtract(0.0D, STANDING, 0.0D));
        fromWaist.transform(this.turn());
        return new Vec3(fromWaist).add(0.0D, this.waist, 0.0D);
    }

    /** Where the head of the hammer in the outstretched hand is. */
    Vec3 hammer(float bodyYaw, HumanoidArm hand) {
        return this.inHand(bodyYaw, hand, TO_HAMMER);
    }

    /**
     * Where the thing in the outstretched hand is, seen from the feet.
     *
     * @param ahead how far it is from the waist
     */
    public Vec3 inHand(float bodyYaw, HumanoidArm hand, double ahead) {
        double side = hand == HumanoidArm.RIGHT ? -HAND_ASIDE : HAND_ASIDE;
        float yaw = bodyYaw * Mth.DEG_TO_RAD;
        return this.place(new Vec3(Mth.cos(yaw) * side, STANDING + ahead, Mth.sin(yaw) * side));
    }

    void apply(PoseStack poseStack) {
        poseStack.translate(0.0D, this.waist, 0.0D);
        poseStack.mulPose(this.turn());
        poseStack.translate(0.0D, -STANDING, 0.0D);
    }
}
