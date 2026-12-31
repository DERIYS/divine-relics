package com.deriys.divinerelics.boss.hrolf.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Whoever is where the ship moves. No block comes to where somebody is, or into the way out of somebody who would be shut in without it, and nothing that hangs on a block falls off. */
class Bystanders {
    private final AABB everywhere;
    private final Vec3 middle;
    private List<Entity> bodies = List.of();
    private final Set<BlockPos> hung = new HashSet<>();
    /** The ways that are kept open, until those who need them have left them. */
    private final Map<UUID, List<AABB>> ways = new HashMap<>();

    Bystanders(BlockPos middle) {
        this.middle = Vec3.atBottomCenterOf(middle);
        this.everywhere = new AABB(middle).inflate(BurialShip.REACH, 0.0D, BurialShip.REACH).expandTowards(0.0D, BurialShip.HEIGHT, 0.0D).expandTowards(0.0D, -2.0D, 0.0D);
    }

    /** Who is there in this tick. */
    void look(ServerLevel level) {
        this.bodies = level.getEntities((Entity) null, this.everywhere, body -> body instanceof LivingEntity && !body.isSpectator() || body instanceof Boat || body instanceof AbstractMinecart);
        this.hung.clear();
        for (HangingEntity picture : level.getEntitiesOfClass(HangingEntity.class, this.everywhere)) {
            AABB box = picture.getBoundingBox().deflate(0.01D);
            for (BlockPos place : BlockPos.betweenClosed(new BlockPos(box.minX, box.minY, box.minZ), new BlockPos(box.maxX, box.maxY, box.maxZ))) {
                this.hung.add(place.immutable());
                this.hung.add(place.relative(picture.getDirection().getOpposite()));
            }
        }
        this.ways.entrySet().removeIf(way -> this.bodies.stream().noneMatch(body -> body.getUUID().equals(way.getKey()) && way.getValue().stream().anyMatch(box -> box.intersects(body.getBoundingBox()))));
    }

    /** Whether a picture or an item frame hangs on this block, or in its place. */
    boolean hangsOn(BlockPos place) {
        return this.hung.contains(place);
    }

    boolean areInTheWay(ServerLevel level, BlockPos place, BlockState now) {
        if (now.isAir() || this.bodies.isEmpty()) {
            return false;
        }
        AABB block = new AABB(place).expandTowards(0.0D, 0.5D, 0.0D); // a fence is higher than its block
        List<AABB> meets = new ArrayList<>();
        for (Entity body : this.bodies) {
            if (body.getBoundingBox().intersects(block)) {
                meets.add(body.getBoundingBox().deflate(1.0E-3D));
            }
        }
        this.ways.values().forEach(way -> way.stream().filter(block::intersects).forEach(meets::add));
        return !meets.isEmpty() && now.getCollisionShape(level, place).toAabbs().stream().map(box -> box.move(place)).anyMatch(box -> meets.stream().anyMatch(box::intersects));
    }

    /** @return the ways out of those who are shut in since the last blocks have come: they have to be opened */
    List<AABB> shutIn(ServerLevel level) {
        List<AABB> open = new ArrayList<>();
        for (Entity body : this.bodies) {
            if (!this.ways.containsKey(body.getUUID()) && WayOut.isShutIn(body.getBoundingBox(), place -> level.getBlockState(place).getCollisionShape(level, place))) {
                List<AABB> way = WayOut.toTheDeck(body.getBoundingBox(), this.middle);
                this.ways.put(body.getUUID(), way);
                open.addAll(way);
            }
        }
        return open;
    }

    /** Whoever has stood on something that is gone now comes down softly. */
    void fallSoftly() {
        this.bodies.forEach(Entity::resetFallDistance);
    }
}
