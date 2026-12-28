package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.render.Hold;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The shield and the arm in it through one's own eyes. Places are in blocks from the eyes: to the right, up, and towards the player. The forearm goes through the strap exactly
 * as everybody else sees it.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldInFront {
    /** In a fall the shield is stretched out ahead: farther away than usual, nearer to the middle, and it trembles in the wind. */
    private static final Vec3 IN_FALL = new Vec3(0.30D, -0.42D, -1.22D);
    private static final float FALL_TURN = 6.0F;
    private static final float FALL_TILT = -7.0F;
    /** Where the end of the hand is on the shield, and the fist that grips the strap from behind in a fall. */
    private static final Vec3 HAND = new Vec3(-1.4D / 16.0D, 3.4D / 16.0D, 0.0D);
    private static final Vec3 FIST = new Vec3(-1.9D / 16.0D, 0.0D, 0.0D);
    /** Where the arm comes from in a fall. */
    private static final Vec3 SHOULDER_IN_FALL = new Vec3(0.66D, -1.05D, 0.12D);
    /** The arm is as large as it is compared with the shield for others. */
    private static final float ARM = 0.8F * 0.8F;
    /** The upper arm would end in the picture, so its end is added so many times. */
    private static final int LONGER = 7;

    private ShieldInFront() {
    }

    /**
     * Where the shield is.
     *
     * @param usual where the game holds it up
     * @param side  1 for the right arm, -1 for the left one
     * @param fall  how much of the pose belongs to a fall head first
     */
    static Hold hold(Hold usual, ShieldPose pose, float side, float fall, double time) {
        Hold hold = new Hold(usual.place().add(side * pose.right(), pose.up(), pose.back()), turned(-side * pose.turn(), pose.tilt(), side * pose.roll(), usual.turn()), usual.scale());
        if (fall <= 0.0F) {
            return hold;
        }
        double wind = 0.35D + 0.65D * fall;
        Vec3 place = new Vec3(side * IN_FALL.x, IN_FALL.y + 0.004D * Math.sin(time * 1.9D) * wind, IN_FALL.z + 0.006D * Math.sin(time * 2.7D) * wind);
        return hold.towards(new Hold(place, turned(-side * FALL_TURN, FALL_TILT + 0.6D * Math.sin(time * 1.6D) * wind, 0.0D, usual.turn()), usual.scale()), fall);
    }

    private static Quaternion turned(double aside, double tilt, double roll, Quaternion usual) {
        Quaternion turn = Vector3f.YP.rotationDegrees((float) aside);
        turn.mul(Vector3f.XP.rotationDegrees((float) tilt));
        turn.mul(Vector3f.ZP.rotationDegrees((float) roll));
        turn.mul(usual);
        return turn;
    }

    /**
     * The arm in the strap.
     *
     * @param hand its lower end
     * @param turn turns an arm that hangs down as the one of the model does, which stands on its head
     */
    record Arm(Vec3 hand, Turn turn) {
        static Arm in(Hold shield, float side, float fall) {
            Vec3 hand = shield.place(HAND.x, HAND.y, HAND.z);
            Vec3 along = shield.direction(0.0D, 1.0D, 0.0D);
            Vec3 aside = shield.direction(-side, 0.0D, 0.0D);
            if (fall > 0.0F) {
                Vec3 fist = shield.place(FIST.x, FIST.y, FIST.z);
                hand = hand.lerp(fist, fall);
                along = along.lerp(fist.subtract(side * SHOULDER_IN_FALL.x, SHOULDER_IN_FALL.y, SHOULDER_IN_FALL.z).normalize(), fall).normalize();
                aside = aside.lerp(new Vec3(0.0D, 0.0D, side), fall);
            }
            Vec3 x = aside.subtract(along.scale(aside.dot(along))).normalize();
            Vec3 z = x.cross(along);
            return new Arm(hand, new Turn(x.x, along.x, z.x, x.y, along.y, z.y, x.z, along.z, z.z));
        }

        void draw(PoseStack poseStack, MultiBufferSource buffers, AbstractClientPlayer player, boolean right, int light) {
            boolean slim = "slim".equals(player.getModelName());
            poseStack.pushPose();
            poseStack.translate(this.hand.x, this.hand.y, this.hand.z);
            PlayerPose.turn(poseStack, this.turn);
            poseStack.scale(ARM, ARM, ARM);
            poseStack.translate((right ? 1.0D : -1.0D) * (slim ? 0.5D : 1.0D) / 16.0D, -10.0D / 16.0D, 0.0D); // from the end of the hand to the shoulder
            PlayerPose.drawArm(poseStack, buffers, player, right, slim, LONGER, light);
            poseStack.popPose();
        }
    }
}
