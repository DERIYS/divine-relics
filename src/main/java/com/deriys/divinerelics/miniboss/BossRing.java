package com.deriys.divinerelics.miniboss;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A ring that runs out over the ground. The server and the clients work out from the same numbers where it is, so whoever sees it arrive is struck at that moment, and whoever jumps over it is not.
 *
 * @param start the tick of the movement at which it begins
 * @param from  how many blocks from its middle it begins
 * @param far   and where it ends
 * @param lasts how many ticks it takes from one to the other
 * @param slows 1 if it always runs at the same speed; the more, the faster it is at first
 */
public record BossRing(int start, double from, double far, int lasts, double slows) {
    /** How far from its middle it is so many ticks after its beginning. */
    public double radius(double age) {
        return Mth.lerp(1.0D - Math.pow(1.0D - Mth.clamp(age / this.lasts, 0.0D, 1.0D), this.slows), this.from, this.far);
    }

    /** Whether it is on its way at this tick of the movement. */
    public boolean runs(int tick) {
        return tick >= this.start && tick < this.start + this.lasts;
    }

    /** Whether it passes in this tick under somebody whose body reaches from {@code near} to {@code far} blocks from its middle. Nobody is too close to it. */
    public boolean passes(int tick, double near, double far) {
        int age = tick - this.start;
        return this.runs(tick) && this.radius(age + 1.0D) >= near && (age == 0 || this.radius(age) <= far);
    }

    /** Whether it runs through somebody's feet in this tick. */
    public boolean meets(int tick, Vec3 middle, LivingEntity victim) {
        double distance = victim.position().subtract(middle).horizontalDistance();
        double half = victim.getBbWidth() / 2.0D;
        return this.passes(tick, distance - half, distance + half) && BossBlow.isOnTheGround(victim, middle.y);
    }
}
