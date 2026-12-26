package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How something is held in front of the player's eyes.
 *
 * @param place where its middle is, seen from the eyes: to the right, up, and towards the player
 */
@OnlyIn(Dist.CLIENT)
record Hold(Vec3 place, Quaternion turn, float scale) {
    /** Where Minecraft puts the hand, before the item's own settings. */
    private static final Vec3 HAND = new Vec3(0.56D, -0.52D, -0.72D);
    /** Where the hand is in a dive, how far in front of it the middle of the hammer is, and how far it points inwards. */
    private static final Vec3 DIVE_GRIP = new Vec3(0.50D, -0.50D, -0.70D);
    private static final float DIVE_AHEAD = 0.52F;
    private static final float DIVE_INWARDS = 13.0F;
    /** It only turns this part of the way towards where the dive goes, or it would leave the picture at the bottom. */
    private static final float DIVE_TILT = 0.45F;
    private static final double DIVE_LIFT = 0.003D;

    /** The usual way, as the model of the item says. */
    static Hold usual(ItemTransform settings, float side) {
        Vec3 place = new Vec3(side * (HAND.x + settings.translation.x()), HAND.y + settings.translation.y(), HAND.z + settings.translation.z());
        return new Hold(place, new Quaternion(settings.rotation.x(), side * settings.rotation.y(), side * settings.rotation.z(), true), settings.scale.x());
    }

    /**
     * In a dive the hammer pulls its owner along: its head is in front, and the wide sides of the head look to the left and to the right.
     *
     * @param lower how much lower the dive goes than the player looks, in degrees
     * @param aside how much farther to the right it goes
     * @param side  1 for the right hand, -1 for the left one
     */
    static Hold inDive(float lower, float aside, float side) {
        Quaternion turn = Vector3f.YP.rotationDegrees(side * DIVE_INWARDS - aside);
        turn.mul(Vector3f.XP.rotationDegrees(-90.0F - DIVE_TILT * lower));
        turn.mul(Vector3f.YP.rotationDegrees(90.0F)); // around the handle
        Vector3f ahead = new Vector3f(0.0F, DIVE_AHEAD, 0.0F);
        ahead.transform(turn);
        double lift = DIVE_LIFT * Math.max(0.0F, lower);
        return new Hold(new Vec3(side * DIVE_GRIP.x, DIVE_GRIP.y + lift, DIVE_GRIP.z).add(ahead.x(), ahead.y(), ahead.z()), turn, 1.0F);
    }

    /** Somewhere between this (0) and the other one (1), the shortest way around. */
    Hold towards(Hold other, float share) {
        Quaternion a = this.turn;
        Quaternion b = other.turn;
        float sign = a.i() * b.i() + a.j() * b.j() + a.k() * b.k() + a.r() * b.r() < 0.0F ? -1.0F : 1.0F;
        Quaternion between = new Quaternion(Mth.lerp(share, a.i(), sign * b.i()), Mth.lerp(share, a.j(), sign * b.j()), Mth.lerp(share, a.k(), sign * b.k()), Mth.lerp(share, a.r(), sign * b.r()));
        between.normalize();
        return new Hold(this.place.lerp(other.place, share), between, Mth.lerp(share, this.scale, other.scale));
    }

    /** Where the head of the hammer is. */
    Vec3 head() {
        Vector3f up = new Vector3f(0.0F, 0.3F * this.scale, 0.0F);
        up.transform(this.turn);
        return this.place.add(up.x(), up.y(), up.z());
    }

    void apply(PoseStack poseStack) {
        poseStack.translate(this.place.x, this.place.y, this.place.z);
        poseStack.mulPose(this.turn);
        poseStack.scale(this.scale, this.scale, this.scale);
    }
}
