package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A rotation, row by row. Here a player looks along +z and has their right side at -x, as in the world with a yaw of 0. Angles are in degrees; to the left and up
 * are positive.
 */
public record Turn(double a, double b, double c, double d, double e, double f, double g, double h, double i) {
    public static final Turn NONE = new Turn(1, 0, 0, 0, 1, 0, 0, 0, 1);

    public static Turn x(double degrees) {
        double cos = Math.cos(degrees * Mth.DEG_TO_RAD);
        double sin = Math.sin(degrees * Mth.DEG_TO_RAD);
        return new Turn(1, 0, 0, 0, cos, -sin, 0, sin, cos);
    }

    public static Turn y(double degrees) {
        double cos = Math.cos(degrees * Mth.DEG_TO_RAD);
        double sin = Math.sin(degrees * Mth.DEG_TO_RAD);
        return new Turn(cos, 0, sin, 0, 1, 0, -sin, 0, cos);
    }

    public static Turn z(double degrees) {
        double cos = Math.cos(degrees * Mth.DEG_TO_RAD);
        double sin = Math.sin(degrees * Mth.DEG_TO_RAD);
        return new Turn(cos, -sin, 0, sin, cos, 0, 0, 0, 1);
    }

    /** What was the left side becomes {@code x}, up becomes {@code y} and ahead becomes {@code z}. The three have to be at right angles to one another. */
    public static Turn ofAxes(Vec3 x, Vec3 y, Vec3 z) {
        return new Turn(x.x, y.x, z.x, x.y, y.y, z.y, x.z, y.z, z.z);
    }

    /** The direction that goes so far to the left and up. */
    public static Vec3 direction(double yaw, double pitch) {
        double flat = Math.cos(pitch * Mth.DEG_TO_RAD);
        return new Vec3(Math.sin(yaw * Mth.DEG_TO_RAD) * flat, Math.sin(pitch * Mth.DEG_TO_RAD), Math.cos(yaw * Mth.DEG_TO_RAD) * flat);
    }

    /** Minecraft's own yaw of whoever looks so far along x and z. There more degrees are more to the right. */
    public static float minecraftYaw(double x, double z) {
        return (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** The shortest turn from one direction to another one. */
    public static Turn between(Vec3 from, Vec3 to) {
        Vec3 v = from.cross(to);
        double cos = from.dot(to);
        if (cos > 0.99999D) {
            return NONE;
        }
        if (cos < -0.9999D) {
            Vec3 o = from.cross(notAlong(from)).normalize();
            return new Turn(2 * o.x * o.x - 1, 2 * o.x * o.y, 2 * o.x * o.z, 2 * o.y * o.x, 2 * o.y * o.y - 1, 2 * o.y * o.z, 2 * o.z * o.x, 2 * o.z * o.y, 2 * o.z * o.z - 1);
        }
        double k = 1.0D / (1.0D + cos);
        return new Turn(v.x * v.x * k + cos, v.x * v.y * k - v.z, v.x * v.z * k + v.y,
                v.y * v.x * k + v.z, v.y * v.y * k + cos, v.y * v.z * k - v.x,
                v.z * v.x * k - v.y, v.z * v.y * k + v.x, v.z * v.z * k + cos);
    }

    /** Some direction that is not along this one: up, unless it goes up or down itself. */
    static Vec3 notAlong(Vec3 direction) {
        return Math.abs(direction.y) < 0.9D ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
    }

    /** The way back. */
    public Turn reversed() {
        return new Turn(this.a, this.d, this.g, this.b, this.e, this.h, this.c, this.f, this.i);
    }

    /** First the other turn, then this one. */
    public Turn times(Turn o) {
        return new Turn(this.a * o.a + this.b * o.d + this.c * o.g, this.a * o.b + this.b * o.e + this.c * o.h, this.a * o.c + this.b * o.f + this.c * o.i,
                this.d * o.a + this.e * o.d + this.f * o.g, this.d * o.b + this.e * o.e + this.f * o.h, this.d * o.c + this.e * o.f + this.f * o.i,
                this.g * o.a + this.h * o.d + this.i * o.g, this.g * o.b + this.h * o.e + this.i * o.h, this.g * o.c + this.h * o.f + this.i * o.i);
    }

    public Vec3 apply(Vec3 v) {
        return this.apply(v.x, v.y, v.z);
    }

    public Vec3 apply(double x, double y, double z) {
        return new Vec3(this.a * x + this.b * y + this.c * z, this.d * x + this.e * y + this.f * z, this.g * x + this.h * y + this.i * z);
    }

    /** Somewhere between this (0) and the other one (1). */
    public Turn towards(Turn o, double share) {
        if (share <= 0.0D) {
            return this;
        }
        if (share >= 1.0D) {
            return o;
        }
        Vec3 x = new Vec3(Mth.lerp(share, this.a, o.a), Mth.lerp(share, this.d, o.d), Mth.lerp(share, this.g, o.g));
        Vec3 y = new Vec3(Mth.lerp(share, this.b, o.b), Mth.lerp(share, this.e, o.e), Mth.lerp(share, this.h, o.h));
        if (x.lengthSqr() < 1.0E-4D || y.lengthSqr() < 1.0E-4D) {
            return share < 0.5D ? this : o;
        }
        x = x.normalize();
        y = y.subtract(x.scale(x.dot(y))).normalize();
        return ofAxes(x, y, x.cross(y));
    }

    /** The same at an even rate. {@link #towards} is simpler, but slow at the beginning and the end of a wide turn. Not for exactly half a turn, which could go either way. */
    public Turn evenly(Turn o, double share) {
        Turn way = o.times(this.reversed());
        double angle = Math.acos(Mth.clamp((way.a + way.e + way.i - 1.0D) / 2.0D, -1.0D, 1.0D));
        Vec3 axis = new Vec3(way.h - way.f, way.c - way.g, way.d - way.b);
        if (share <= 0.0D || share >= 1.0D || axis.lengthSqr() < 1.0E-10D) {
            return share < 0.5D ? this : o;
        }
        return around(axis.normalize(), angle * share * Mth.RAD_TO_DEG).times(this);
    }

    /** Around any axis, which is one block long. */
    public static Turn around(Vec3 axis, double degrees) {
        double cos = Math.cos(degrees * Mth.DEG_TO_RAD);
        double sin = Math.sin(degrees * Mth.DEG_TO_RAD);
        double k = 1.0D - cos;
        return new Turn(cos + axis.x * axis.x * k, axis.x * axis.y * k - axis.z * sin, axis.x * axis.z * k + axis.y * sin,
                axis.y * axis.x * k + axis.z * sin, cos + axis.y * axis.y * k, axis.y * axis.z * k - axis.x * sin,
                axis.z * axis.x * k - axis.y * sin, axis.z * axis.y * k + axis.x * sin, cos + axis.z * axis.z * k);
    }

    /** The same for somebody who does everything with the other hand. */
    public Turn mirrored() {
        return new Turn(this.a, -this.b, -this.c, -this.d, this.e, this.f, -this.g, this.h, this.i);
    }
}
