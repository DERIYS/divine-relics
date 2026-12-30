package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.boss.hrolf.HrolfFireView;
import com.deriys.divinerelics.entities.client.sound.ShotSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * One of King Hrolf's two balls of fire. It always takes the same time to where his enemy will be by then, and flies on if they are not there. Whatever strikes it, such as an arrow, bursts it in
 * the air, and then it hurts nobody.
 */
public class HrolfFire extends Projectile {
    private static final EntityDataAccessor<Boolean> BURST = SynchedEntityData.defineId(HrolfFire.class, EntityDataSerializers.BOOLEAN);
    /** Everybody so close to where it bursts is hurt. */
    private static final double REACH = 1.2D;
    private static final int LONGEST = 40;
    /** So long it is kept after it has burst, so that every client gets to know where. */
    private static final int KEPT = 5;
    /** On that part of its height it is aimed at somebody. */
    private static final double AIMED_AT = 0.55D;
    private static final double THROWS = 1.3D;

    private int left = KEPT;
    /** Whether it is the last one of his attack. */
    private boolean isLast;

    public HrolfFire(EntityType<? extends HrolfFire> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    /**
     * @param ticks how long it flies to its enemy, wherever they are
     * @param isLast whether it is the last one of his attack
     */
    static void launch(Hrolf hrolf, Vec3 from, @Nullable LivingEntity enemy, int ticks, boolean isLast) {
        HrolfFire fire = new HrolfFire(DREntityTypes.HROLF_FIRE.get(), hrolf.level);
        Vec3 aim = enemy == null ? from.add(hrolf.forward().scale(12.0D)) : hrolf.soonAt(enemy, ticks).add(0.0D, enemy.getBbHeight() * AIMED_AT, 0.0D);
        fire.setOwner(hrolf);
        fire.isLast = isLast;
        fire.moveTo(from.x, from.y - fire.getBbHeight() / 2.0D, from.z);
        fire.setDeltaMovement(aim.subtract(from).scale(1.0D / ticks));
        hrolf.level.addFreshEntity(fire);
        BossSounds.play(hrolf.level, from, "hrolf", "fire_launch", 2.5F);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BURST, false);
    }

    public boolean hasBurst() {
        return this.entityData.get(BURST);
    }

    public Vec3 middle(float partialTick) {
        return this.getPosition(partialTick).add(0.0D, this.getBbHeight() / 2.0D, 0.0D);
    }

    // ---------------------------------------------------------------- flying

    @Override
    public void tick() {
        super.tick();
        if (!this.hasBurst()) {
            this.fly();
        } else if (!this.level.isClientSide && --this.left <= 0) {
            this.discard();
        }
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                HrolfFireView.tick(this);
                ShotSounds.tick(this);
            });
        }
    }

    private void fly() {
        HitResult hit = this.nextHit();
        if (hit.getType() == HitResult.Type.MISS || ForgeEventFactory.onProjectileImpact(this, hit)) { // or somebody dodges it and it flies on
            this.setPos(this.position().add(this.getDeltaMovement()));
            if (!this.level.isClientSide && this.tickCount > LONGEST) {
                this.goOut();
            }
            return;
        }
        Entity met = hit instanceof EntityHitResult meets ? meets.getEntity() : null;
        this.setPos(met == null ? hit.getLocation() : this.meets(met));
        if (!this.level.isClientSide) { // a client waits there for the server to say that it has burst
            this.burst(met);
        }
    }

    /** What it flies into in this tick. Minecraft does not notice somebody in whose body it already is. */
    private HitResult nextHit() {
        Predicate<Entity> met = this::canHitEntity;
        List<Entity> here = this.level.getEntities(this, this.getBoundingBox(), met);
        return here.isEmpty() ? ProjectileUtil.getHitResult(this, met) : new EntityHitResult(here.get(0), this.position());
    }

    /** Where it touches somebody on its way. */
    private Vec3 meets(Entity met) {
        return met.getBoundingBox().inflate(0.3D).clip(this.position(), this.position().add(this.getDeltaMovement())).orElse(this.position());
    }

    @Override
    protected boolean canHitEntity(@NotNull Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof HrolfFire) && entity != this.getOwner();
    }

    // ---------------------------------------------------------------- struck in the air

    @Override
    public boolean isPickable() {
        return !this.hasBurst();
    }

    /** It is fast, so one does not have to aim at it exactly. */
    @Override
    public float getPickRadius() {
        return 0.8F;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.level.isClientSide || this.hasBurst() || source.getEntity() == null || source.getEntity() == this.getOwner()) {
            return false;
        }
        this.goOut();
        return true;
    }

    /** Only a blow stops it, nothing pushes it aside. */
    @Override
    public void push(double x, double y, double z) {
    }

    // ---------------------------------------------------------------- where it lands

    /** It bursts without hurting anybody. */
    private void goOut() {
        this.entityData.set(BURST, true);
        BossSounds.play(this.level, this.middle(1.0F), "hrolf", "fire_hit", 2.5F);
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** @param met whom it flew into */
    private void burst(@Nullable Entity met) {
        Vec3 flew = this.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D);
        Vec3 middle = this.middle(1.0F);
        this.goOut();
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(REACH + 1.0D), victim -> victim == met || this.reaches(middle, victim))) {
            Vec3 way = victim == met ? flew : victim.position().subtract(middle).multiply(1.0D, 0.0D, 1.0D);
            victim.invulnerableTime = 0; // both of them count
            if (ThorShieldKnockback.hurtAndThrow(victim, way.normalize().scale(THROWS), 0.25D, 0.5D, OnShield.HOLDS, () -> this.strike(victim)).hurt()) {
                victim.setSecondsOnFire((int) Math.round(HrolfSettings.FIRE_BURNS.get()));
            }
        }
    }

    private boolean strike(LivingEntity victim) {
        float damage = HrolfSettings.FIRE_DAMAGE.get().floatValue();
        return this.getOwner() instanceof Hrolf hrolf ? hrolf.strikeFromAfar(this.isLast, () -> victim.hurt(this.damage(), damage)) : victim.hurt(this.damage(), damage);
    }

    private boolean reaches(Vec3 middle, LivingEntity victim) {
        return this.canHitEntity(victim) && victim.getBoundingBox().inflate(REACH).contains(middle)
                && this.level.clip(new ClipContext(middle, victim.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** As a blow of his, it does more or less damage to players on other difficulties. */
    private DamageSource damage() {
        return new IndirectEntityDamageSource("mob", this, this.getOwner()) {
            @Override
            public boolean scalesWithDifficulty() {
                return true;
            }
        };
    }
}
