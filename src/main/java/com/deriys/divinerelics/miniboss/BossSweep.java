package com.deriys.divinerelics.miniboss;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The space that a weapon has gone through in the last tick, while the boss that holds it moved on as well. A fast one covers several blocks in a tick, so its place at one moment says little.
 */
public final class BossSweep {
    /** It is looked at so many times in a tick, and at so many places along the weapon. */
    private static final int MOMENTS = 5;
    private static final int ALONG = 4;

    private final MiniBoss boss;
    /** For every moment some places along the weapon. */
    private final List<Vec3[]> lines = new ArrayList<>();
    private final double radius;

    private BossSweep(MiniBoss boss, double radius) {
        this.boss = boss;
        this.radius = radius;
    }

    /**
     * Of the tick that is just over. To be asked for in {@link MiniBoss#during}, where the boss has gone on already.
     *
     * @param tick   the tick that {@code during} was given
     * @param radius how thick the weapon is
     * @param from   where it begins, and {@code to} where it ends
     */
    public static <P extends BossBody.Place> BossSweep of(MiniBoss boss, BossBody<P> body, BossMove move, int tick, double radius, P from, P to) {
        BossSweep sweep = new BossSweep(boss, radius);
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
        AABB wide = box.inflate(this.radius);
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

    /** Nobody farther away than that from the middle of the boss can be touched. */
    double reach() {
        double farthest = 0.0D;
        for (Vec3[] line : this.lines) {
            for (Vec3 place : line) {
                farthest = Math.max(farthest, place.subtract(this.boss.position()).horizontalDistance());
            }
        }
        return farthest + this.radius;
    }
}
