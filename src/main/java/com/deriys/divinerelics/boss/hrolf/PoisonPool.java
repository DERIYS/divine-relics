package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Server: the pool of poison round King Hrolf. It holds the feet of whoever stands in it and hurts them a little, from its first moment on, and stays for a while after the slam. */
public final class PoisonPool {
    /** The tick of the slam at which it is there. */
    public static final int SPREADS = BossMove.ticks(0.55D);
    /** So much smaller it gets until it is gone. */
    private static final double DRIES = 0.25D;
    private static final int HURTS_EVERY = 10;
    private static final int SLOWS_EVERY = 5;
    private static final int SLOW_FOR = 12;
    /** Whoever is so high above the ground does not stand in it. */
    private static final double DEEP = 0.4D;

    private final Hrolf hrolf;
    @Nullable
    private Vec3 middle;
    private int age;
    /** How long ago the slam was, or -1 before it. */
    private int sinceSlam;

    PoisonPool(Hrolf hrolf) {
        this.hrolf = hrolf;
    }

    /** How far it reaches when so much of its time after the slam is over, from 0 to 1. */
    public static double radius(double part) {
        return HrolfMoves.POOL_RADIUS * (1.0D - DRIES * part * part);
    }

    /** Server: for so many ticks it stays after the slam. Clients ask {@link Hrolf#getPoolStays}. */
    static int stays() {
        return BossMove.ticks(HrolfSettings.POOL_STAYS.get());
    }

    void spreads(Vec3 place) {
        this.middle = place;
        this.age = 0;
        this.sinceSlam = -1;
    }

    /** The slam falls into it. */
    void isStruck() {
        this.sinceSlam = 0;
    }

    void tick() {
        if (this.middle == null) {
            return;
        }
        boolean isBrokenOff = this.sinceSlam < 0 && this.hrolf.getMove() != HrolfMoves.POISON_SLAM;
        if (isBrokenOff || !this.hrolf.isAlive() || this.sinceSlam >= 0 && ++this.sinceSlam > stays()) {
            this.middle = null;
            return;
        }
        this.age++;
        if (this.age % SLOWS_EVERY != 0) {
            return;
        }
        double radius = this.sinceSlam < 0 ? HrolfMoves.POOL_RADIUS : radius((double) this.sinceSlam / stays());
        AABB room = new AABB(this.middle, this.middle).inflate(radius, 2.0D, radius);
        for (LivingEntity victim : this.hrolf.level.getEntitiesOfClass(LivingEntity.class, room, EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(other -> this.isIn((LivingEntity) other, radius)))) {
            if (HrolfSettings.POOL_SLOWNESS.get() > 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_FOR, HrolfSettings.POOL_SLOWNESS.get() - 1, false, false, true), this.hrolf);
            }
            if (this.age % HURTS_EVERY == 0) {
                this.hurt(victim);
            }
        }
    }

    private boolean isIn(LivingEntity victim, double radius) {
        if (victim == this.hrolf || !victim.isAlive() || victim.position().subtract(this.middle).horizontalDistance() > radius) {
            return false;
        }
        double ground = GroundSurface.nearest(victim.level, victim.getX(), victim.getZ(), victim.getY(), 1, 2);
        return victim.getY() - ground < DEEP;
    }

    /** It must not protect them from the slam, as every other wound does for half a second. */
    private void hurt(LivingEntity victim) {
        int before = victim.invulnerableTime;
        victim.invulnerableTime = 0;
        if (victim.hurt(DamageSource.MAGIC, HrolfSettings.POOL_DAMAGE.get().floatValue())) {
            victim.invulnerableTime = before;
        }
    }
}
