package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ReturnFlight;
import com.deriys.divinerelics.entities.entity.ReturnPath;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Where a weapon is on its way back, and how it is turned: it leaves its resting place without a jump and arrives upright, with
 * its handle in the owner's hand.
 *
 * @param position the hand or the part of the weapon it turns around
 * @param yaw      the direction, in degrees, of the plane in which the weapon turns; it points away from the owner
 * @param angle    how far it is turned in that plane, in degrees: with 90 its head points away from the owner, with 180 up
 * @param grip     how far that point has moved from the head (0) to the handle (1)
 */
public record ReturnPose(Vec3 position, float yaw, float angle, float grip) {
    private static final float UPRIGHT = 180.0F;
    private static final float LEVEL = 90.0F;
    /** How far the axe turns on its way: one full spin, and from lying flat to upright. */
    private static final float SPIN = 445.0F;

    /** Turns the weapon at {@code age} ticks after its call. */
    @FunctionalInterface
    public interface Style {
        ReturnPose at(ReturnPath path, double age, Vec3 hand, float restYaw, float restAngle);
    }

    /** The axe spins once towards its owner, however far the way is, fastest in the middle of it. */
    public static ReturnPose axe(ReturnPath path, double age, Vec3 hand, float restYaw, float restAngle) {
        double time = path.time(age);
        float turn = Mth.positiveModulo(UPRIGHT - restAngle, 360.0F);
        // On very short ways there is no time for that much.
        float wanted = SPIN * (float) Math.min(1.0D, path.distance() / 6.0D);
        turn += 360.0F * Math.max(0, Math.round((wanted - turn) / 360.0F));
        float angle = restAngle + turn * smooth(Math.pow(time, 1.3D));
        return new ReturnPose(path.position(age, hand), yaw(path, age, hand, restYaw), angle, smooth((time - 0.55D) / 0.45D));
    }

    /** The hammer comes with its handle first and swings upright in front of the hand. */
    public static ReturnPose hammer(ReturnPath path, double age, Vec3 hand, float restYaw, float restAngle) {
        return hammer(path, age, hand, restYaw, restAngle, UPRIGHT);
    }

    /** Thor holds it level beside his hip, with the head in front: it stays as it flies. */
    static ReturnPose hammerOfThor(ReturnPath path, double age, Vec3 hand, float restYaw, float restAngle) {
        return hammer(path, age, hand, restYaw, restAngle, LEVEL);
    }

    private static ReturnPose hammer(ReturnPath path, double age, Vec3 hand, float restYaw, float restAngle, float heldAngle) {
        double time = path.time(age);
        Vec3 heading = path.heading(age, hand);
        float handleFirst = (float) (Mth.atan2(heading.horizontalDistance(), heading.y) * Mth.RAD_TO_DEG);
        float angle = restAngle + Mth.wrapDegrees(handleFirst - restAngle) * smooth(time / 0.4D);
        angle += Mth.wrapDegrees(heldAngle - angle) * smooth((time - 0.7D) / 0.3D);
        return new ReturnPose(path.position(age, hand), yaw(path, age, hand, restYaw), angle, smooth((time - 0.55D) / 0.45D));
    }

    /** What to draw {@code partialTick} after the last tick, or {@code null} if the weapon is not on its way back. */
    static ReturnPose now(Style style, ReturnFlight flight, LivingEntity owner, float partialTick) {
        return earlier(style, flight, ReturnFlight.hand(owner, partialTick), flight.age() - 1 + partialTick);
    }

    static ReturnPose earlier(Style style, ReturnFlight flight, Vec3 hand, double age) {
        return style.at(flight.path(), Math.max(0.0D, age), hand, flight.restYaw(), flight.restAngle());
    }

    private static float yaw(ReturnPath path, double age, Vec3 hand, float restYaw) {
        Vec3 heading = path.heading(age, hand);
        float backwards = (float) (Mth.atan2(-heading.x, -heading.z) * Mth.RAD_TO_DEG);
        return restYaw + Mth.wrapDegrees(backwards - restYaw) * smooth(path.time(age) / 0.4D);
    }

    /** The place of a point of the weapon: {@code along} its plane and {@code up}, both before it is turned. */
    public Vec3 point(double along, double up) {
        float turn = this.angle * Mth.DEG_TO_RAD;
        float yaw = this.yaw * Mth.DEG_TO_RAD;
        double ahead = along * Mth.cos(turn) - up * Mth.sin(turn);
        return this.position.add(ahead * Mth.sin(yaw), along * Mth.sin(turn) + up * Mth.cos(turn), ahead * Mth.cos(yaw));
    }

    static float smooth(double part) {
        double x = Mth.clamp(part, 0.0D, 1.0D);
        return (float) (x * x * (3.0D - 2.0D * x));
    }
}
