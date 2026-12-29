package com.deriys.divinerelics.miniboss;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The space that a weapon goes through in one tick, while the boss that holds it moves on as well. A fast one covers several blocks in a tick, so its place at one moment says little.
 */
public final class BossSweep {
    /** It is looked at so many times in a tick, and at so many places along the weapon. */
    private static final int MOMENTS = 5;
    private static final int ALONG = 4;
    /** Whoever stands up to so many blocks lower than the boss is struck as if they stood beside it: nobody holds a weapon over the head of somebody on a slope. */
    private static final double LOWER = 2.0D;

    /** For every moment some places along the weapon. */
    private final List<Vec3[]> lines = new ArrayList<>();
    private final double radius;
    /** The ground from which the boss strikes. */
    private final double floor;

    private BossSweep(double radius, double floor) {
        this.radius = radius;
        this.floor = floor;
    }

    /**
     * Of the tick that begins now, and that the clients show next. To be asked for in {@link MiniBoss#during}, where the boss has gone on already.
     *
     * @param tick   the tick that {@code during} was given
     * @param radius how thick the weapon is
     * @param from   where it begins, and {@code to} where it ends
     */
    public static <P extends BossBody.Place> BossSweep of(MiniBoss boss, BossBody<P> body, BossMove move, int tick, double radius, P from, P to) {
        BossSweep sweep = new BossSweep(radius, boss.getY() - move.up(tick + 1.0D));
        for (int i = 0; i < MOMENTS; i++) {
            double part = (double) i / (MOMENTS - 1);
            Vec3 place = new Vec3(Mth.lerp(part, boss.xo, boss.getX()), Mth.lerp(part, boss.yo, boss.getY()), Mth.lerp(part, boss.zo, boss.getZ()));
            float yaw = Mth.rotLerp((float) part, boss.yRotO, boss.getYRot());
            Vec3 a = inWorld(place, yaw, body.at(from, move.getName(), tick + part));
            Vec3 b = inWorld(place, yaw, body.at(to, move.getName(), tick + part));
            Vec3[] line = new Vec3[ALONG + 1];
            for (int k = 0; k <= ALONG; k++) {
                line[k] = a.lerp(b, (double) k / ALONG);
            }
            sweep.lines.add(line);
        }
        return sweep;
    }

    /** @param at x to its right, y up, z ahead */
    private static Vec3 inWorld(Vec3 feet, float yaw, Vec3 at) {
        double sin = Math.sin(yaw * Mth.DEG_TO_RAD);
        double cos = Math.cos(yaw * Mth.DEG_TO_RAD);
        return feet.add(-sin * at.z - cos * at.x, at.y, cos * at.z - sin * at.x);
    }

    /** Whether it has gone through this box. */
    public boolean touches(AABB box) {
        AABB wide = box.expandTowards(0.0D, Mth.clamp(this.floor - box.minY, 0.0D, LOWER), 0.0D).inflate(this.radius);
        for (int i = 0; i < this.lines.size(); i++) {
            Vec3[] line = this.lines.get(i);
            if (wide.contains(line[0]) || wide.clip(line[0], line[ALONG]).isPresent()) {
                return true;
            }
            for (int k = 0; i > 0 && k <= ALONG; k++) {
                if (wide.contains(line[k]) || wide.clip(this.lines.get(i - 1)[k], line[k]).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Which way the weapon goes, and how far in a fifth of the tick, where it comes closest to the middle of this box. */
    Vec3 wayThrough(AABB box) {
        Vec3 middle = box.getCenter();
        Vec3 way = Vec3.ZERO;
        double closest = Double.MAX_VALUE;
        for (int i = 1; i < this.lines.size(); i++) {
            for (int k = 0; k <= ALONG; k++) {
                Vec3 place = this.lines.get(i)[k];
                if (place.distanceToSqr(middle) < closest) {
                    closest = place.distanceToSqr(middle);
                    way = place.subtract(this.lines.get(i - 1)[k]);
                }
            }
        }
        return way;
    }

    /** Nobody outside of this can be touched. */
    AABB bounds() {
        AABB all = new AABB(this.lines.get(0)[0], this.lines.get(0)[0]);
        for (Vec3[] line : this.lines) {
            for (Vec3 place : line) {
                all = all.minmax(new AABB(place, place));
            }
        }
        return all.expandTowards(0.0D, -LOWER, 0.0D).inflate(this.radius);
    }
}
