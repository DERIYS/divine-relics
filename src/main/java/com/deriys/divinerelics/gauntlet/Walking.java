package com.deriys.divinerelics.gauntlet;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** Where somebody walks. The server is not told which keys a player holds, only where they are, so it has to watch that. */
public final class Walking {
    /** Whoever moves on by less in a tick stands. Sneaking is 0.065 blocks. */
    private static final double STANDS = 0.045D;
    /** Nobody walks that far in a tick: they were put somewhere else. */
    private static final double JUMPS = 2.5D;
    /** How much one tick counts. The messages of a player do not arrive evenly, so there may be none in a tick and two in the next one. */
    private static final double SHARE = 0.4D;
    /** After a dodge the server does not listen to a player until their game has answered. So long it believes that they go on walking. */
    private static final int WAITS = 8;
    /** Only for the server. */
    private static final Map<LivingEntity, Walking> ALL = new WeakHashMap<>();

    private Vec3 place;
    private Vec3 speed = Vec3.ZERO;
    private int waits;
    /** Whether they have moved by themselves since the last dodge. */
    private boolean goesOn = true;

    Walking(Vec3 place) {
        this.place = place;
    }

    /** Once per tick, as long as somebody may want to know it. */
    public static void watch(LivingEntity entity) {
        ALL.computeIfAbsent(entity, key -> new Walking(key.position())).moved(entity.position());
    }

    /** The entity has been put there: that was no step, but whoever walked before still does. */
    static void putAt(LivingEntity entity, Vec3 place) {
        Walking walking = ALL.get(entity);
        if (walking != null) {
            walking.isPutAt(place);
        }
    }

    public static void forget(LivingEntity entity) {
        ALL.remove(entity);
    }

    /** The direction in which somebody walks, one block long, or {@code null} if they stand. */
    @Nullable
    static Vec3 of(LivingEntity entity) {
        Walking walking = ALL.get(entity);
        return walking == null ? null : walking.direction();
    }

    void isPutAt(Vec3 place) {
        this.place = place;
        if (this.goesOn) { // whoever does not is not waiting for an answer, they have stopped
            this.waits = WAITS;
        }
        this.goesOn = false;
    }

    void moved(Vec3 there) {
        Vec3 step = there.subtract(this.place).multiply(1.0D, 0.0D, 1.0D);
        if (this.waits > 0 && step.lengthSqr() < 1.0E-8D) {
            this.waits--;
            return;
        }
        this.waits = 0;
        this.goesOn |= step.length() >= STANDS && step.length() < JUMPS;
        this.place = there;
        if (step.length() < JUMPS) {
            this.speed = this.speed.lerp(step, SHARE);
        }
    }

    @Nullable
    Vec3 direction() {
        return this.speed.length() < STANDS ? null : this.speed.normalize();
    }
}
