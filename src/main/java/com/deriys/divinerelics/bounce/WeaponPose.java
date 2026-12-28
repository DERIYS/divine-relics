package com.deriys.divinerelics.bounce;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where a thrown weapon is and how it is turned while it bounces, with more freedom than on its straight ways out and back.
 *
 * @param position the point of the weapon that the entity stands for, close to its head
 * @param yaw      the direction, in degrees, of the plane in which it turns
 * @param lean     how far that plane leans over
 * @param angle    how far it is turned in that plane; with 0 its head points down
 * @param twist    how far it is turned around its handle
 */
public record WeaponPose(Vec3 position, float yaw, float lean, float angle, float twist) {
    /** The game tells the clients only this fraction of a full turn; everything finer would make a weapon twitch when it has landed. */
    private static final float SMALLEST_TURN = 360.0F / 256.0F;

    /** The nearest direction that the game can tell the clients. */
    static float whole(double degrees) {
        return Mth.wrapDegrees(Math.round(degrees / SMALLEST_TURN) * SMALLEST_TURN);
    }

    /** The place of a point of the weapon: {@code along} its plane and {@code up}, both before it is turned. */
    public Vec3 point(double along, double up) {
        return this.position.add(turn(this.yaw, this.lean, this.angle, this.twist, along, up));
    }

    /** The same pose with as little twist as possible: half a turn around the handle is the same as looking at the weapon from the other side. */
    public WeaponPose untwisted() {
        float twist = Mth.wrapDegrees(this.twist);
        return Math.abs(twist) <= 90.0F ? new WeaponPose(this.position, this.yaw, this.lean, this.angle, twist)
                : new WeaponPose(this.position, this.yaw + 180.0F, -this.lean, -this.angle, Mth.wrapDegrees(twist + 180.0F));
    }

    /** Turns a point in the same order as the renderer. */
    static Vec3 turn(double yaw, double lean, double angle, double twist, double along, double up) {
        double sinTwist = Math.sin(twist * Mth.DEG_TO_RAD);
        double cosTwist = Math.cos(twist * Mth.DEG_TO_RAD);
        double sinAngle = Math.sin(angle * Mth.DEG_TO_RAD);
        double cosAngle = Math.cos(angle * Mth.DEG_TO_RAD);
        double sinLean = Math.sin(lean * Mth.DEG_TO_RAD);
        double cosLean = Math.cos(lean * Mth.DEG_TO_RAD);
        double sinYaw = Math.sin(yaw * Mth.DEG_TO_RAD);
        double cosYaw = Math.cos(yaw * Mth.DEG_TO_RAD);
        double side = -along * sinTwist;
        double ahead = along * cosTwist * cosAngle - up * sinAngle;
        double high = along * cosTwist * sinAngle + up * cosAngle;
        double across = high * sinLean + side * cosLean;
        return new Vec3(ahead * sinYaw - across * cosYaw, high * cosLean - side * sinLean, ahead * cosYaw + across * sinYaw);
    }
}
