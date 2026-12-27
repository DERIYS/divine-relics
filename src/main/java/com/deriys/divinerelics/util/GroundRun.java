package com.deriys.divinerelics.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;

/**
 * How a wave of lightning runs straight on over the ground: up and down over the terrain, one block up at a time. Small steps, so that it never skips a block. The server and
 * every client work it out by the same rules over the same blocks.
 */
public final class GroundRun {
    /** How deep it can drop at once. It goes out at the edge of a cliff that is higher. */
    public static final int DOWN = 4;
    /** Its front is looked at in this many places next to each other. */
    public static final int COLUMNS = 9;
    /** Holes and ditches up to this width do not stop it, in blocks. */
    private static final double WIDEST_GAP = 2.5D;
    /** Directions are not quite one block long, so five steps of half a block can be a hair more than that. */
    private static final double ROUNDING = 0.01D;

    private double gap;
    private boolean wall;

    /**
     * @param way where it goes with this step, seen from above
     * @return where it is then, or {@code null} if it can not go on
     */
    @Nullable
    public Vec3 step(Level level, Vec3 from, Vec3 way) {
        double x = from.x + way.x;
        double z = from.z + way.z;
        double y = GroundSurface.at(level, x, z, from.y, 1.0D, DOWN);
        this.wall = y == GroundSurface.WALL;
        // It is too fast to fall into a ditch: only if there is no other side it drops down, or goes out when that is too deep.
        this.gap = !this.wall && y < from.y - 1.01D ? this.gap + way.horizontalDistance() : 0.0D;
        boolean flies = this.gap > 0.0D && this.gap <= WIDEST_GAP + ROUNDING;
        return this.wall || !flies && y == GroundSurface.NONE ? null : new Vec3(x, flies ? from.y : y, z);
    }

    /** Whether it was a wall that stopped it. */
    public boolean isAtWall() {
        return this.wall;
    }

    /** How far from the middle of the front one of its columns is, to the left (negative) or right. */
    public static double aside(int column, double half) {
        return half * (2.0D * column / (COLUMNS - 1) - 1.0D);
    }

    /** How high the ground is below each column of a front that is {@code 2 * half} wide. */
    public static double[] heights(Level level, Vec3 middle, Vec3 direction, double half) {
        double[] heights = new double[COLUMNS];
        for (int i = 0; i < COLUMNS; i++) {
            double aside = aside(i, half);
            double height = GroundSurface.at(level, middle.x - direction.z * aside, middle.z + direction.x * aside, middle.y, 1.0D, DOWN);
            heights[i] = Double.isInfinite(height) ? middle.y : height;
        }
        return heights;
    }

    /**
     * Everybody the wave has just passed.
     *
     * @param direction where it runs, one block long
     * @param half      half its width
     * @param tall      how high it reaches
     */
    public static List<LivingEntity> passed(Level level, Vec3 before, Vec3 now, Vec3 direction, double half, double tall, Predicate<LivingEntity> whom) {
        AABB room = new AABB(before, now).inflate(half, 0.4D, half).expandTowards(0.0D, tall, 0.0D);
        return level.getEntitiesOfClass(LivingEntity.class, room, target -> {
            // The box that is searched is wider than the wave when it runs diagonally.
            double x = target.getX() - now.x;
            double z = target.getZ() - now.z;
            return whom.test(target) && Math.abs(x * direction.z - z * direction.x) <= half + target.getBbWidth() / 2.0D;
        });
    }
}
