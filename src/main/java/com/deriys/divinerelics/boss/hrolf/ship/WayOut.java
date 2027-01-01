package com.deriys.divinerelics.boss.hrolf.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Whether somebody could still walk away from where they stand, and which blocks have to go if not. It only reckons. */
public final class WayOut {
    /** Whoever can get to so many places is not shut in. The largest hollow between the ribs has less than half of that. */
    private static final int ENOUGH = 120;
    /** Up to this height a block at the feet is only a step. */
    private static final double STEP = 0.6D;
    private static final int FALLS = 4;
    /** From the outermost plank to where nothing of the ship stands on the deck any more. */
    private static final double LONG = 9.0D;
    private static final double AT_THE_GRAVE = 3.0D;
    private static final double WIDER = 0.35D;
    private static final double HIGH = 2.0D;

    private WayOut() {
    }

    /** @param shapes the shape of the block at a place, that one bumps into */
    public static boolean isShutIn(AABB body, Function<BlockPos, VoxelShape> shapes) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        for (BlockPos place : BlockPos.betweenClosed(new BlockPos(body.minX, body.minY + 0.5D, body.minZ), new BlockPos(body.maxX, body.minY + 0.5D, body.maxZ))) {
            add(place.immutable(), shapes, seen, next);
        }
        if (next.isEmpty()) {
            return false; // it is smaller than somebody who walks, or stands inside a block of its own
        }
        while (!next.isEmpty()) {
            BlockPos here = next.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos there = here.relative(side);
                if (fits(there, shapes)) {
                    for (int deep = 0; deep < FALLS && fits(there.below(), shapes); deep++) {
                        there = there.below();
                    }
                    add(there, shapes, seen, next);
                } else if (isFree(here.above(2), shapes)) {
                    add(there.above(), shapes, seen, next);
                }
            }
            if (seen.size() >= ENOUGH) {
                return false;
            }
        }
        return true;
    }

    private static void add(BlockPos place, Function<BlockPos, VoxelShape> shapes, Set<BlockPos> seen, Deque<BlockPos> next) {
        if (fits(place, shapes) && seen.add(place)) {
            next.add(place);
        }
    }

    private static boolean fits(BlockPos place, Function<BlockPos, VoxelShape> shapes) {
        VoxelShape feet = shapes.apply(place);
        return (feet.isEmpty() || feet.max(Direction.Axis.Y) <= STEP) && isFree(place.above(), shapes);
    }

    private static boolean isFree(BlockPos place, Function<BlockPos, VoxelShape> shapes) {
        return shapes.apply(place).isEmpty();
    }

    /** Everything that somebody passes who goes from there straight to the deck. */
    public static List<AABB> toTheDeck(AABB body, Vec3 middle) {
        Vec3 way = middle.subtract(body.getCenter()).multiply(1.0D, 0.0D, 1.0D);
        double far = Math.min(LONG, way.length() - AT_THE_GRAVE);
        AABB wide = new AABB(body.minX - WIDER, body.minY + 0.01D, body.minZ - WIDER, body.maxX + WIDER, body.minY + Math.max(HIGH, body.getYsize()), body.maxZ + WIDER);
        List<AABB> boxes = new ArrayList<>();
        for (double gone = 0.0D; gone <= far; gone += 0.5D) {
            boxes.add(wide.move(way.normalize().scale(gone)));
        }
        return boxes;
    }
}
