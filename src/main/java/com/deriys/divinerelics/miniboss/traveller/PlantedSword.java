package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossRing;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What runs out over the ground from his planted sword: three thin rings that creep, and then the burst.
 */
public final class PlantedSword {
    /** The sword stands so many blocks ahead of him. */
    public static final double AHEAD = 0.7D;
    /** The first one hurts, all three push. */
    public static final List<BossRing> CREEPING = List.of(new BossRing(22, 0.3D, 4.0D, 26, 1.0D), new BossRing(28, 0.3D, 3.6D, 22, 1.0D), new BossRing(36, 0.3D, 3.6D, 22, 1.0D));
    public static final BossRing BURST = new BossRing(50, 0.5D, 7.0D, 11, 1.8D);
    /** How far a creeping ring pushes and how high it lifts, in blocks. */
    private static final double PUSH = 0.7D;
    private static final double LIFT = 0.1D;

    private final Traveller traveller;
    /** Whom each ring has reached already. */
    private final List<Set<Integer>> creepingReached = List.of(new HashSet<>(), new HashSet<>(), new HashSet<>());
    private final Set<Integer> burstReached = new HashSet<>();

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
            BossRing ring = CREEPING.get(i);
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

    private void strike(BossRing ring, int tick, Vec3 sword, Set<Integer> reached, double damage, double far, double height) {
        BossBlow.of(this.traveller, damage).red().throwing(far, 0.0D, height).whom(victim -> ring.meets(tick, sword, victim) && reached.add(victim.getId())).burst(sword, ring.far());
    }

    /** Only out of the way, without hurting anybody. */
    private void push(BossRing ring, int tick, Vec3 sword, Set<Integer> reached) {
        AABB around = new AABB(sword, sword).inflate(ring.far(), 1.0D, ring.far());
        for (LivingEntity victim : this.traveller.level.getEntitiesOfClass(LivingEntity.class, around, EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(other -> other != this.traveller && other.isAlive()))) {
            if (ring.meets(tick, sword, victim) && this.traveller.canReach(victim) && reached.add(victim.getId())) {
                Vec3 way = victim.position().subtract(sword).multiply(1.0D, 0.0D, 1.0D).normalize().scale(PUSH);
                ThorShieldKnockback.hurtAndThrow(victim, way, LIFT, 1.0D, OnShield.HOLDS, () -> true);
            }
        }
    }
}
