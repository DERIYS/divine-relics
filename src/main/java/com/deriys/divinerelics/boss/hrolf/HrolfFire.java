package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.boss.hrolf.HrolfFireView;
import com.deriys.divinerelics.entities.client.sound.ShotSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossShot;
import com.deriys.divinerelics.miniboss.BossSounds;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One of King Hrolf's two balls of fire. It always takes the same time to where his enemy will be by then, and flies on if they are not there. Whatever strikes it, such as an arrow, bursts it in
 * the air, and then it hurts nobody.
 */
public class HrolfFire extends BossShot {
    /** Everybody so close to where it bursts is hurt. */
    private static final double REACH = 1.2D;
    private static final int LONGEST = 40;
    /** On that part of its height it is aimed at somebody. */
    private static final double AIMED_AT = 0.55D;
    private static final double THROWS = 1.3D;

    /** Whether it is the last one of his attack. */
    private boolean isLast;

    public HrolfFire(EntityType<? extends HrolfFire> type, Level level) {
        super(type, level);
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

    // ---------------------------------------------------------------- flying

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                HrolfFireView.tick(this);
                ShotSounds.tick(this);
            });
        }
    }

    @Override
    protected void fly() {
        HitResult hit = this.nextHit(this::canHitEntity);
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

    @Override
    protected boolean canHitEntity(@NotNull Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof HrolfFire) && entity != this.getOwner();
    }

    // ---------------------------------------------------------------- struck in the air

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

    // ---------------------------------------------------------------- where it lands

    /** It bursts without hurting anybody. */
    private void goOut() {
        this.setBurst();
        BossSounds.play(this.level, this.middle(1.0F), "hrolf", "fire_hit", 2.5F);
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** @param met whom it flew into */
    private void burst(@Nullable Entity met) {
        Vec3 flew = this.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D);
        Vec3 middle = this.middle(1.0F);
        this.goOut();
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(REACH + 1.0D), victim -> victim == met || this.reaches(middle, victim, REACH))) {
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
