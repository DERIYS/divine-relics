package com.deriys.divinerelics.miniboss.spot;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * Whether anybody is left for a boss. Who has died or gone too far away is no company. It counts game time, so nobody was there either while that part of the world was asleep.
 */
public final class BossCompany {
    /** So many ticks lie between two looks. */
    public static final int LOOKS = 20;
    /** Whom it can fight. */
    public static final Predicate<Entity> FIGHTS = EntitySelector.LIVING_ENTITY_STILL_ALIVE.and(EntitySelector.NO_CREATIVE_OR_SPECTATOR);

    private long last;

    /** @param last the game time at which somebody was there last */
    public BossCompany(long last) {
        this.last = last;
    }

    public long getLast() {
        return this.last;
    }

    /** Somebody is there. */
    void meets(long now) {
        this.last = now;
    }

    void looksRound(Level level, Vec3 middle, double range, Predicate<Entity> counts) {
        if (level.getNearestPlayer(middle.x, middle.y, middle.z, range, counts) != null) {
            this.meets(level.getGameTime());
        }
    }

    /** Looks round once. Whether nobody who counts has been so near for so many ticks. */
    public boolean isGone(Level level, Vec3 middle, double range, int patience, Predicate<Entity> counts) {
        long now = level.getGameTime();
        if (now - this.last > Math.max(LOOKS, patience)) {
            return true;
        }
        this.looksRound(level, middle, range, counts);
        return false;
    }
}
