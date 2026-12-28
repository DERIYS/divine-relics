package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What runs out over the ground from his planted sword: three thin rings that creep, and then the burst. The server and the clients work out from the same
 * numbers where they are, so whoever sees one arrive is struck at that moment, and whoever jumps over it is not.
 */
public final class PlantedSword {
    /** The sword stands so many blocks ahead of him. */
    public static final double AHEAD = 0.7D;
    /** The first one hurts, all three push. */
    public static final List<Ring> CREEPING = List.of(new Ring(22, 0.3D, 4.0D, 26, 1.0D), new Ring(28, 0.3D, 3.6D, 22, 1.0D), new Ring(36, 0.3D, 3.6D, 22, 1.0D));
    public static final Ring BURST = new Ring(50, 0.5D, 7.0D, 11, 1.8D);
    /** Whoever has their feet so far above the ground is jumping over a ring. */
    private static final double JUMPS = 0.4D;
    /** How far a creeping ring pushes and how high it lifts, in blocks. */
    private static final double PUSH = 0.7D;
    private static final double LIFT = 0.1D;

    private final Traveller traveller;
    /** Whom each ring has reached already. */
    private final List<Set<Integer>> creepingReached = Stream.generate(() -> (Set<Integer>) new HashSet<Integer>()).limit(CREEPING.size()).toList();
    private final Set<Integer> burstReached = new HashSet<>();

    /**
     * A ring that runs out from the sword.
     *
     * @param start the tick of the movement at which it begins
     * @param from  how many blocks from the sword it begins
     * @param far   and where it ends
     * @param lasts how many ticks it takes from one to the other
     * @param slows 1 if it always runs at the same speed; the more, the faster it is at first
     */
    public record Ring(int start, double from, double far, int lasts, double slows) {
        /** How far from the sword it is so many ticks after its beginning. */
        public double radius(double age) {
            return Mth.lerp(1.0D - Math.pow(1.0D - Mth.clamp(age / this.lasts, 0.0D, 1.0D), this.slows), this.from, this.far);
        }

        /** Whether it is on its way at this tick of the movement. */
        public boolean runs(int tick) {
            return tick >= this.start && tick < this.start + this.lasts;
        }

        /** Whether it passes in this tick under somebody whose body reaches from {@code near} to {@code far} blocks from the sword. Nobody is too close to it. */
        public boolean passes(int tick, double near, double far) {
            int age = tick - this.start;
            return this.runs(tick) && this.radius(age + 1.0D) >= near && (age == 0 || this.radius(age) <= far);
        }
    }

    PlantedSword(Traveller traveller) {
        this.traveller = traveller;
    }

    /** Every tick of the movement, on the server. */
    void tick(int tick) {
        if (tick == 0) {
            this.creepingReached.forEach(Set::clear);
            this.burstReached.clear();
        }
        Vec3 sword = this.traveller.place(AHEAD, 0.0D, 0.0D);
        for (int i = 0; i < CREEPING.size(); i++) {
            Ring ring = CREEPING.get(i);
            Set<Integer> reached = this.creepingReached.get(i);
            if (!ring.runs(tick)) {
                continue;
            }
            if (i == 0) {
                this.strike(ring, tick, sword, reached, TravellerSettings.RING_DAMAGE.get(), PUSH, LIFT);
            } else {
                this.push(ring, tick, sword, reached);
            }
        }
        if (BURST.runs(tick)) {
            this.strike(BURST, tick, sword, this.burstReached, TravellerSettings.BURST_DAMAGE.get(), 4.2D, 0.9D);
        }
    }

    private void strike(Ring ring, int tick, Vec3 sword, Set<Integer> reached, double damage, double far, double height) {
        BossBlow.of(this.traveller, damage).red().throwing(far, 0.0D, height).whom(victim -> reaches(ring, tick, sword, victim) && reached.add(victim.getId())).burst(sword, ring.far);
    }

    /** Only out of the way, without hurting anybody. */
    private void push(Ring ring, int tick, Vec3 sword, Set<Integer> reached) {
        AABB around = new AABB(sword, sword).inflate(ring.far, 1.0D, ring.far);
        for (LivingEntity victim : this.traveller.level.getEntitiesOfClass(LivingEntity.class, around, EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(other -> other != this.traveller && other.isAlive()))) {
            if (reaches(ring, tick, sword, victim) && this.traveller.canReach(victim) && reached.add(victim.getId())) {
                Vec3 way = victim.position().subtract(sword).multiply(1.0D, 0.0D, 1.0D).normalize().scale(PUSH);
                ThorShieldKnockback.hurtAndThrow(victim, way, LIFT, 1.0D, OnShield.HOLDS, () -> true);
            }
        }
    }

    /** Whether the ring runs through somebody's feet in this tick. */
    private static boolean reaches(Ring ring, int tick, Vec3 sword, LivingEntity victim) {
        double distance = victim.position().subtract(sword).horizontalDistance();
        double half = victim.getBbWidth() / 2.0D;
        if (!ring.passes(tick, distance - half, distance + half)) {
            return false;
        }
        // It climbs one block and falls two, as one sees it do. Into a higher wall it runs at its own height.
        double ground = GroundSurface.nearest(victim.level, victim.getX(), victim.getZ(), sword.y, 1, 2);
        return victim.getY() - (ground == GroundSurface.WALL ? sword.y : ground) < JUMPS;
    }
}
