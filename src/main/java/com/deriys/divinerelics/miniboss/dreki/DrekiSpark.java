package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.miniboss.dreki.DrekiSparkView;
import com.deriys.divinerelics.entities.client.sound.ShotSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.util.GroundSurface;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A ball of lightning out of its throat. It flies to where its enemy stood and bursts there. From a charged Dreki it leaves a net of lightning on the ground.
 */
public class DrekiSpark extends Projectile {
    /** Blocks a tick: 8 blocks in 0.38 seconds, as in its animation. */
    private static final double SPEED = 1.05D;
    private static final double GRAVITY = 0.02D;
    /** When it has hit nothing for so long it goes out. */
    private static final int LONGEST_FLIGHT = 40;
    /** So long it is kept after it has burst, until every client has heard of it. */
    private static final int LEFTOVER = 5;
    private static final int NET_HURTS_EVERY = 10;
    /** How high above the ground the net still reaches somebody: one can jump over it. */
    private static final double NET_HEIGHT = 0.6D;
    private static final double THROWS = 1.2D;

    private static final EntityDataAccessor<Boolean> BURST = SynchedEntityData.defineId(DrekiSpark.class, EntityDataSerializers.BOOLEAN);
    /** How far its net reaches, 0 without one. */
    private static final EntityDataAccessor<Float> NET = SynchedEntityData.defineId(DrekiSpark.class, EntityDataSerializers.FLOAT);

    private boolean charged;
    /** Ticks since it has burst. */
    private int since;
    /** Client: what one sees of it. */
    @Nullable
    private Object view;

    public DrekiSpark(EntityType<? extends DrekiSpark> type, Level level) {
        super(type, level);
    }

    /** It leaves the mouth for the place where the target is now, or straight ahead if that is somewhere else entirely. */
    static void spit(Dreki dreki, @Nullable LivingEntity target) {
        DrekiSpark spark = new DrekiSpark(DREntityTypes.DREKI_SPARK.get(), dreki.level);
        Vec3 from = dreki.whereIs(DrekiBody.Place.LIPS, 1.0F);
        Vec3 to = dreki.place(12.0D, 0.0D, 0.5D);
        if (target != null && target.isAlive() && dreki.degreesAside(target) < 45.0D) {
            double height = target.getY() > from.y ? 0.8D : 0.4D; // over the edge of what they stand on
            to = target.position().add(0.0D, target.getBbHeight() * height, 0.0D);
        }
        Vec3 way = to.subtract(from);
        double ticks = Math.max(1.0D, way.horizontalDistance() / SPEED);
        spark.setOwner(dreki);
        spark.charged = dreki.isCharged();
        spark.setPos(from);
        spark.setDeltaMovement(way.x / ticks, way.y / ticks + GRAVITY * (ticks - 1.0D) / 2.0D, way.z / ticks);
        dreki.level.addFreshEntity(spark);
        spark.play("spark_launch");
    }

    public boolean hasBurst() {
        return this.entityData.get(BURST);
    }

    /** How far its net reaches, 0 without one. */
    public float getNet() {
        return this.entityData.get(NET);
    }

    @Nullable
    public Object getView() {
        return this.view;
    }

    public void setView(Object view) {
        this.view = view;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.hasBurst()) {
            this.setDeltaMovement(Vec3.ZERO);
            if (!this.level.isClientSide) {
                this.lie();
            }
        } else {
            this.fly();
        }
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                DrekiSparkView.tick(this);
                ShotSounds.tick(this);
            });
        }
    }

    private void fly() {
        HitResult hit = ProjectileUtil.getHitResult(this, this::canHitEntity);
        if (this.level.isClientSide) {
            if (hit.getType() == HitResult.Type.MISS) {
                this.moveOn();
            } else {
                this.setPos(hit.getLocation()); // it waits there until the server says that it has burst
                this.setDeltaMovement(Vec3.ZERO);
            }
        } else if (hit.getType() != HitResult.Type.MISS || this.isInWater() || this.tickCount > LONGEST_FLIGHT) {
            this.burst(hit.getType() == HitResult.Type.MISS ? this.position() : hit.getLocation());
            this.play(hit instanceof EntityHitResult met && met.getEntity() instanceof LivingEntity ? "spark_hit" : "spark_ground");
        } else {
            this.moveOn();
        }
    }

    private void moveOn() {
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.position().add(motion));
        this.setDeltaMovement(motion.add(0.0D, -GRAVITY, 0.0D));
    }

    @Override
    protected boolean canHitEntity(@NotNull Entity entity) {
        return super.canHitEntity(entity) && entity != this.getOwner() && !(entity instanceof DrekiPart);
    }

    private void burst(Vec3 place) {
        this.setPos(place);
        double radius = DrekiSettings.SPARK_RADIUS.get();
        Vec3 way = this.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize().scale(THROWS);
        for (LivingEntity target : this.around(radius, radius)) {
            ThorShieldKnockback.hurtAndThrow(target, way, 0.25D, 1.0D, OnShield.HOLDS, () -> this.hurts(target, DrekiSettings.SPARK_DAMAGE.get()));
        }
        if (this.charged) {
            double ground = GroundSurface.nearest(this.level, place.x, place.z, place.y, 1, 3);
            if (!Double.isInfinite(ground)) {
                this.setPos(place.x, ground, place.z);
                this.entityData.set(NET, DrekiSettings.NET_RADIUS.get().floatValue());
            }
        }
        this.entityData.set(BURST, true);
    }

    /** What is left of it lies on the ground. */
    private void lie() {
        this.since++;
        float net = this.getNet();
        if (net > 0.0F && this.since % NET_HURTS_EVERY == 0) {
            for (LivingEntity target : this.around(net, NET_HEIGHT)) {
                Vec3 motion = target.getDeltaMovement();
                if (this.hurts(target, DrekiSettings.NET_DAMAGE.get())) { // it stings and does not push anybody about
                    BossSounds.play(this.level, target.position(), "dreki", "net_sting", 1.0F);
                    target.setDeltaMovement(motion);
                    target.hurtMarked = false;
                }
            }
        }
        if (this.since >= (net > 0.0F ? Math.max(LEFTOVER, BossMove.ticks(DrekiSettings.NET_SECONDS.get())) : LEFTOVER)) {
            if (net > 0.0F) {
                this.play("net_end");
            }
            this.discard();
        }
    }

    private void play(String event) {
        BossSounds.play(this.level, this.position(), "dreki", event, 2.5F);
    }

    private boolean hurts(LivingEntity target, double damage) {
        return target.hurt(new RedAttackDamage(this, this.getOwner()), (float) damage);
    }

    /** Everybody so near who is not behind a wall. */
    private List<LivingEntity> around(double radius, double height) {
        Vec3 middle = this.position().add(0.0D, 0.3D, 0.0D);
        AABB box = new AABB(this.position(), this.position()).inflate(radius, height, radius);
        return this.level.getEntitiesOfClass(LivingEntity.class, box, target -> target != this.getOwner() && target.isAlive() && !target.isSpectator()
                && target.position().subtract(middle).horizontalDistance() - target.getBbWidth() / 2.0D <= radius
                && this.level.clip(new ClipContext(middle, target.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS);
    }

    /** The game would stop drawing something so small after 30 blocks. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0D * 96.0D;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BURST, false);
        this.entityData.define(NET, 0.0F);
    }
}
