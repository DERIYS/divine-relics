package com.deriys.divinerelics.miniboss;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/** What a boss throws: it flies straight on until it bursts, and whoever is quick can strike it in the air. */
public abstract class BossShot extends Projectile {
    private static final EntityDataAccessor<Boolean> BURST = SynchedEntityData.defineId(BossShot.class, EntityDataSerializers.BOOLEAN);
    /** So long it is kept after it has burst, so that every client gets to know where. */
    private static final int KEPT = 5;

    private int left = KEPT;

    protected BossShot(EntityType<? extends BossShot> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BURST, false);
    }

    public final boolean hasBurst() {
        return this.entityData.get(BURST);
    }

    protected final void setBurst() {
        this.entityData.set(BURST, true);
    }

    public final Vec3 middle(float partialTick) {
        return this.getPosition(partialTick).add(0.0D, this.getBbHeight() / 2.0D, 0.0D);
    }

    /** One tick in the air. */
    protected abstract void fly();

    @Override
    public void tick() {
        super.tick();
        if (!this.hasBurst()) {
            this.fly();
        } else if (!this.level.isClientSide && --this.left <= 0) {
            this.discard();
        }
    }

    /**
     * What it flies into in this tick. Minecraft does not notice somebody in whose body it already is.
     *
     * @param met whom it can meet
     */
    protected final HitResult nextHit(Predicate<Entity> met) {
        List<Entity> here = this.level.getEntities(this, this.getBoundingBox(), met);
        return here.isEmpty() ? ProjectileUtil.getHitResult(this, met) : new EntityHitResult(here.get(0), this.position());
    }

    /** Where it touches somebody on its way. */
    protected final Vec3 meets(Entity met) {
        return met.getBoundingBox().inflate(0.3D).clip(this.position(), this.position().add(this.getDeltaMovement())).orElse(this.position());
    }

    /** Whether somebody's body is so close to where it bursts, with no wall in between. */
    protected final boolean reaches(Vec3 middle, LivingEntity victim, double reach) {
        return this.canHitEntity(victim) && victim.getBoundingBox().inflate(reach).contains(middle)
                && this.level.clip(new ClipContext(middle, victim.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    @Override
    public boolean isPickable() {
        return !this.hasBurst();
    }

    /** Only a blow does something to it, nothing pushes it aside. */
    @Override
    public void push(double x, double y, double z) {
    }
}
