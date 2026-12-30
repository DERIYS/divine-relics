package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.miniboss.frostancient.IceMissileView;
import com.deriys.divinerelics.entities.client.sound.ShotSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
 * A lump of ice out of the Frost Ancient's chest. It flies straight to where its victim was when it left him and bursts where it lands. Whoever strikes it,
 * with a weapon or an arrow, sends it back into his core.
 */
public class IceMissile extends Projectile {
    private static final EntityDataAccessor<Boolean> BURST = SynchedEntityData.defineId(IceMissile.class, EntityDataSerializers.BOOLEAN);
    /** Somebody has struck it back. */
    private static final EntityDataAccessor<Boolean> RETURNED = SynchedEntityData.defineId(IceMissile.class, EntityDataSerializers.BOOLEAN);
    /** Blocks per tick: 8 blocks in 0.3 s, as in the game. */
    private static final double SPEED = 1.4D;
    private static final double SPEED_BACK = 1.7D;
    /** Everybody whose body is so close to where it bursts is hurt. */
    private static final double REACH = 1.6D;
    private static final int LONGEST = 40;
    /** So long it is kept after it has burst, so that every client gets to know where. */
    private static final int KEPT = 5;
    private static final int CHILLS = 40;
    /** Where his core is when they leave it, read off the animation: blocks ahead, to his right, up. */
    private static final double[][] FROM = {{1.00D, 0.34D, 2.23D}, {0.95D, -0.37D, 2.23D}};
    /** So far aside he can throw them, in degrees. */
    private static final float ASIDE = 55.0F;
    /** On that part of its height it is aimed at somebody. */
    private static final double AIMED_AT = 0.45D;
    private static final double THROWS = 2.6D;

    /** Whom it came out of. */
    @Nullable
    private FrostAncient ancient;
    private int left = KEPT;
    /** Whether it is the last one of his attack. */
    private boolean isLast;

    public IceMissile(EntityType<? extends IceMissile> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    /** @param target where it is now, or nobody: then it goes straight ahead */
    static void launch(FrostAncient ancient, @Nullable LivingEntity target, int number) {
        IceMissile missile = new IceMissile(DREntityTypes.ICE_MISSILE.get(), ancient.level);
        double[] from = FROM[number];
        Vec3 place = ancient.place(from[0], from[1], from[2]);
        Vec3 aim = target == null ? ancient.place(10.0D, 0.0D, 0.0D) : target.position().add(0.0D, target.getBbHeight() * AIMED_AT, 0.0D);
        Vec3 way = aim.subtract(place).normalize();
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        float turned = Mth.wrapDegrees(yaw - ancient.getYRot());
        if (Math.abs(turned) > ASIDE) { // it comes out of his chest, not out of his back
            way = way.yRot((float) ((turned - Mth.clamp(turned, -ASIDE, ASIDE)) * Mth.DEG_TO_RAD));
        }
        missile.ancient = ancient;
        missile.isLast = ancient.isLastBlow();
        missile.setOwner(ancient);
        missile.moveTo(place.x, place.y - missile.getBbHeight() / 2.0D, place.z);
        missile.setDeltaMovement(way.scale(SPEED));
        ancient.level.addFreshEntity(missile);
        missile.play("missile_launch", place);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BURST, false);
        this.entityData.define(RETURNED, false);
    }

    public boolean hasBurst() {
        return this.entityData.get(BURST);
    }

    private boolean isReturned() {
        return this.entityData.get(RETURNED);
    }

    /** Server: whether it came out of this one and somebody has struck it back. */
    boolean isReturnedTo(FrostAncient ancient) {
        return this.isReturned() && this.ancient == ancient;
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
                IceMissileView.tick(this);
                ShotSounds.tick(this);
            });
        }
    }

    private void fly() {
        HitResult hit = this.nextHit();
        if (hit.getType() == HitResult.Type.MISS || ForgeEventFactory.onProjectileImpact(this, hit)) { // or somebody dodges it and it flies on
            this.setPos(this.position().add(this.getDeltaMovement()));
            if (!this.level.isClientSide && this.tickCount > LONGEST) {
                this.burst(null);
            }
            return;
        }
        Entity met = hit instanceof EntityHitResult meets ? meets.getEntity() : null;
        if (this.level.isClientSide) { // it waits there for the server to say that it has burst
            this.setPos(met == null ? hit.getLocation() : this.meets(met));
            return;
        }
        if (met instanceof LivingEntity living && !this.isReturned() && this.isStruckBy(living)) {
            this.flyBack(living);
            return;
        }
        this.setPos(met == null ? hit.getLocation() : this.meets(met));
        this.burst(met);
    }

    /** What it flies into in this tick. Minecraft does not notice somebody in whose body it already is, for example when it is struck back right at his chest. */
    private HitResult nextHit() {
        // A client does not know whose it is once it has been struck back, so it waits for the server to say whom it has met then.
        Predicate<Entity> met = this.level.isClientSide && this.isReturned() ? entity -> false : this::canHitEntity;
        List<Entity> here = this.level.getEntities(this, this.getBoundingBox(), met);
        return here.isEmpty() ? ProjectileUtil.getHitResult(this, met) : new EntityHitResult(here.get(0), this.position());
    }

    /** Where it touches somebody on its way. */
    private Vec3 meets(Entity met) {
        return met.getBoundingBox().inflate(0.3D).clip(this.position(), this.position().add(this.getDeltaMovement())).orElse(this.position());
    }

    @Override
    protected boolean canHitEntity(@NotNull Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof IceMissile) && entity != this.getOwner() && (this.isReturned() || entity != this.ancient);
    }

    // ---------------------------------------------------------------- struck back

    @Override
    public boolean isPickable() {
        return !this.hasBurst();
    }

    /** It is fast, so one does not have to aim at it exactly. */
    @Override
    public float getPickRadius() {
        return 1.0F;
    }

    /** Whether a player is swinging at it at the moment it arrives. Many mobs never stop swinging once they have begun. */
    private boolean isStruckBy(LivingEntity victim) {
        return victim instanceof Player && victim.swinging && victim.getLookAngle().dot(this.getDeltaMovement().normalize()) < -0.5D;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        Entity striker = source.getEntity();
        if (this.level.isClientSide || this.hasBurst() || this.isReturned() || striker == null || striker == this.ancient) {
            return false;
        }
        this.flyBack(striker);
        return true;
    }

    private void flyBack(Entity striker) {
        this.entityData.set(RETURNED, true);
        this.setOwner(striker);
        Vec3 way = this.ancient != null && this.ancient.isAlive() ? this.ancient.position().add(0.0D, this.ancient.getBbHeight() * 0.6D, 0.0D).subtract(this.position()).normalize()
                : this.getDeltaMovement().normalize().reverse();
        this.setDeltaMovement(way.scale(SPEED_BACK));
        this.hasImpulse = true; // the clients have to know at once
        this.play("missile_back", this.position());
    }

    /** Only a blow turns it round, nothing pushes it aside. */
    @Override
    public void push(double x, double y, double z) {
    }

    private void play(String event, Vec3 place) {
        BossSounds.play(this.level, place, "frost_ancient", event, 2.5F);
    }

    // ---------------------------------------------------------------- where it lands

    /** @param met whom it flew into */
    private void burst(@Nullable Entity met) {
        Vec3 middle = this.middle(1.0F);
        this.entityData.set(BURST, true);
        this.play(met != null && met == this.ancient ? "missile_core" : met instanceof LivingEntity ? "missile_hit" : "missile_wall", middle);
        if (this.ancient != null) {
            this.ancient.getIcyGround().lay(this.position(), IcyGround.OF_MISSILE);
        }
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(REACH + 1.0D), victim -> this.reaches(middle, victim) || victim == met)) {
            this.strike(victim, middle, victim == met);
        }
        this.setDeltaMovement(Vec3.ZERO);
    }

    private boolean reaches(Vec3 middle, LivingEntity victim) {
        return this.canHitEntity(victim) && victim.getBoundingBox().inflate(REACH).contains(middle) && this.level.clip(new ClipContext(middle, victim.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** As a blow of his, it does more or less damage to players on other difficulties. */
    private DamageSource damage() {
        return new IndirectEntityDamageSource("mob", this, this.getOwner()) {
            @Override
            public boolean scalesWithDifficulty() {
                return !IceMissile.this.isReturned();
            }
        };
    }

    /** Whoever it flew into is thrown the way it flew, everybody else away from where it burst. */
    private void strike(LivingEntity victim, Vec3 middle, boolean met) {
        DamageSource source = this.damage();
        if (victim == this.ancient) {
            victim.invulnerableTime = 0;
            victim.hurt(source, FrostAncientSettings.MISSILE_RETURNED.get().floatValue());
            return;
        }
        Vec3 way = (met ? this.getDeltaMovement() : victim.position().subtract(middle)).multiply(1.0D, 0.0D, 1.0D).normalize().scale(THROWS);
        victim.invulnerableTime = 0; // both of them count
        if (ThorShieldKnockback.hurtAndThrow(victim, way, 0.4D, 0.5D, OnShield.HOLDS, () -> this.strike(victim, source)).hurt()) {
            Frozen.slow(victim, CHILLS);
        }
    }

    private boolean strike(LivingEntity victim, DamageSource source) {
        float damage = FrostAncientSettings.MISSILE_DAMAGE.get().floatValue();
        return this.ancient == null ? victim.hurt(source, damage) : this.ancient.strikeFromAfar(this.isLast, () -> victim.hurt(source, damage));
    }
}
