package com.deriys.divinerelics.boss;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** How the enemy of a boss has walked lately, so that it can fly to where they will be. The game itself does not know that of players: they are moved by their own game. */
final class EnemyMotion {
    /** Nobody walks more blocks in a tick. Whoever does has teleported. */
    private static final double FASTEST = 1.2D;
    /** So much counts what they did before the last tick. */
    private static final double MEMORY = 0.6D;

    @Nullable
    private LivingEntity enemy;
    private Vec3 last = Vec3.ZERO;
    private Vec3 motion = Vec3.ZERO;

    void watch(@Nullable LivingEntity enemy) {
        if (enemy == null || enemy != this.enemy) {
            this.motion = Vec3.ZERO;
        } else {
            Vec3 step = enemy.position().subtract(this.last).multiply(1.0D, 0.0D, 1.0D);
            this.motion = step.lengthSqr() > FASTEST * FASTEST ? Vec3.ZERO : this.motion.scale(MEMORY).add(step.scale(1.0D - MEMORY));
        }
        this.enemy = enemy;
        this.last = enemy == null ? Vec3.ZERO : enemy.position();
    }

    /** Where they will be in so many ticks if they go on like that, but no farther away than {@code most} blocks. */
    Vec3 placeIn(LivingEntity enemy, double ticks, double most) {
        Vec3 way = enemy == this.enemy ? this.motion.scale(ticks) : Vec3.ZERO;
        double far = way.length();
        return enemy.position().add(far > most ? way.scale(most / far) : way);
    }
}
