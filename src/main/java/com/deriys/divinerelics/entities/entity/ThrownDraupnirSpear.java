package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpears;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.SpearExplosionParticleS2CPacket;
import com.deriys.divinerelics.core.networking.packets.StuckSpearsS2CPacket;
import com.deriys.divinerelics.entities.client.sound.WeaponSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.items.DraupnirSpear;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.sound.Surface;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

public class ThrownDraupnirSpear extends AbstractArrow {
    private static final EntityDataAccessor<Boolean> ID_FOIL;
    private static final double SPEAR_DAMAGE = DivineRelicsCommonConfig.THROWN_DRAUPNIR_SPEAR_DAMAGE.get();
    /** A stuck spear's tip always goes at least this deep. */
    private static final double MIN_STUCK_DEPTH = 0.15D;
    /** How far from the target's centre line a stuck spear may pass (at most). */
    private static final double MAX_CORE_OFFSET = 0.15D;
    /** Height range (share of the hitbox height) a stuck spear goes in at: the torso and head, not the legs. */
    private static final double CORE_MIN_HEIGHT = 0.4D;
    private static final double CORE_MAX_HEIGHT = 0.9D;
    /** How far the end of the flying spear is behind the position of the entity, and the same once it has become short, in blocks. */
    public static final double FULL_LENGTH_BEHIND = 2.47D;
    private static final double SHORT_LENGTH_BEHIND = 0.87D;
    /** How far the flying spear turns around its shaft, in degrees. */
    private static final float SPIN_PER_TICK = 50.0F;
    /** Ticks between two particles. They rise slowly, so above a spear that stays where it is they would soon pile up. */
    private static final int PARTICLE_INTERVAL = 4;
    public static final int STUCK_PARTICLE_INTERVAL = 16;
    /** Slower than this, in blocks per tick, the spear makes no wind. */
    private static final double WINDY_SPEED = 1.0D;
    private static final int NEVER = Integer.MAX_VALUE;
    private double throwerX;
    private double throwerY;
    private double throwerZ;
    private ItemStack spearItem;
    private boolean dealtDamage;
    /** Only known on the client: the {@link #tickCount} at which the spear sits in a block, and at which it stops turning. */
    private int landedAt = NEVER;
    private int spinEndsAt = NEVER;
    /** Client: what one hears of it on its way. */
    @Nullable
    private Object sounds;
    /** Server: it comes down in a runic attack, see {@link #planted}. */
    private boolean isPlanted;
    /** Server: it lands in a block right now. */
    private boolean landing;

    static {
        ID_FOIL = SynchedEntityData.defineId(ThrownDraupnirSpear.class, EntityDataSerializers.BOOLEAN);
    }

    public static ThrownDraupnirSpear create(EntityType<? extends ThrownDraupnirSpear> type, Level level) {
        return new ThrownDraupnirSpear(type, level);
    }
    public ThrownDraupnirSpear(EntityType<? extends ThrownDraupnirSpear> type, Level level) {
        super(type, level);
        this.spearItem = new ItemStack(DRItems.DRAUPNIR_SPEAR.get());
    }

    public ThrownDraupnirSpear(Level level, LivingEntity livingEntity, ItemStack itemStack) {
        super(DREntityTypes.THROWN_DRAUPNIR_SPEAR.get(), livingEntity, level);
        this.spearItem = itemStack;
        this.entityData.set(ID_FOIL, itemStack.hasFoil());
    }

    /**
     * A spear that comes down at a place on the ground and stays there. It hurts nobody on the way.
     *
     * @param direction where its tip points
     */
    public static ThrownDraupnirSpear planted(Level level, LivingEntity owner, ItemStack itemStack, Vec3 place, Vec3 direction) {
        ThrownDraupnirSpear spear = new ThrownDraupnirSpear(level, owner, itemStack);
        Vec3 from = place.subtract(direction.scale(0.6D));
        spear.setPos(from.x, from.y, from.z);
        spear.shoot(direction.x, direction.y, direction.z, 1.0F, 0.0F);
        spear.dealtDamage = true;
        spear.isPlanted = true;
        spear.pickup = Pickup.DISALLOWED;
        spear.setThrowerPos(owner.position());
        return spear;
    }

    public void setThrowerPos(Vec3 throwerPos) {
        this.throwerX = throwerPos.x;
        this.throwerY = throwerPos.y;
        this.throwerZ = throwerPos.z;
    }

    public static void spawnSpearParticles(Level level, double x, double y, double z, double throwerX, double throwerY, double throwerZ, float pitch, float height) {
        double pitchRadians = Math.toRadians(pitch);

        Vec3 throwVec = new Vec3(throwerX - x, throwerY - y, throwerZ - z).normalize().scale(height * Math.cos(pitchRadians));

        double offsetX = throwVec.x;
        double offsetY = -height * Math.sin(pitchRadians);
        double offsetZ = throwVec.z;

        spawnSpearParticle(level, x + offsetX, y + offsetY, z + offsetZ);
    }

    /** The puff a Draupnir spear gives off at its back end, both landed in a block and stuck in an entity. */
    public static void spawnSpearParticle(Level level, double x, double y, double z) {
        level.addParticle(DRParticles.SPEAR_SPARK.get(),
                x + (Math.random() * 0.2 - 0.1),
                y + (Math.random() * 0.2 - 0.1),
                z + (Math.random() * 0.2 - 0.1),
                0, 0, 0);
    }

    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ID_FOIL, false);
    }

    public void tick() {
        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }
        Vec3 before = this.position();
        super.tick();
        if (this.level.isClientSide) {
            this.tickLooks(before);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> this.sounds = WeaponSounds.tick(this, this.sounds));
        }
    }

    /** What only the client has to know: when the spear landed, its particles and its wind. */
    private void tickLooks(Vec3 before) {
        Vec3 way = this.position().subtract(before);
        if (this.inGround && this.landedAt == NEVER) {
            // A spear that hardly moves in its first tick was stuck there long before it came into sight.
            boolean longAgo = this.tickCount <= 1 && way.lengthSqr() < 0.04D;
            // It is drawn on its way to the block during this tick and reaches it with the next one.
            this.landedAt = longAgo ? this.tickCount - 100 : this.tickCount + 1;
            this.spinEndsAt = Math.min(this.spinEndsAt, this.landedAt);
        }
        if (this.landedAt == NEVER ? this.tickCount % PARTICLE_INTERVAL == 0 : (this.tickCount - this.landedAt) % STUCK_PARTICLE_INTERVAL == 4) {
            Vec3 end = this.position().subtract(this.flightDirection().scale(this.landedAt == NEVER ? FULL_LENGTH_BEHIND : SHORT_LENGTH_BEHIND));
            spawnSpearParticle(this.level, end.x, end.y, end.z);
        }
        if (way.lengthSqr() > WINDY_SPEED * WINDY_SPEED && !this.isInWater()) {
            this.level.addParticle(DRParticles.SPEAR_WIND.get(), before.x, before.y, before.z, way.x, way.y, way.z);
        }
    }

    /** How far the spear has turned around its shaft, in degrees. It stops as soon as it hits something. */
    public float spin(float partialTick) {
        return SPIN_PER_TICK * Math.min(this.tickCount + partialTick, this.spinEndsAt);
    }

    /** Whether the spear is stuck in a block. Only known on the client. */
    public boolean isLanded() {
        return this.landedAt != NEVER;
    }

    /** Less than 0 as long as the spear is not stuck in a block. Only known on the client. */
    public double secondsSinceLanding(float partialTick) {
        return ((double) this.tickCount + partialTick - this.landedAt) / 20.0D;
    }

    /** The way the tip points. Projectiles count yaw and pitch from the front of the world, other than living creatures. */
    public Vec3 flightDirection() {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        float pitch = this.getXRot() * Mth.DEG_TO_RAD;
        return new Vec3(Mth.sin(yaw) * Mth.cos(pitch), Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
    }

    /** The spear is much longer than its hitbox and must not vanish as long as a part of it is in sight. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(FULL_LENGTH_BEHIND);
    }

    protected ItemStack getPickupItem() {
        return this.spearItem.copy();
    }

    @Nullable
    protected EntityHitResult findHitEntity(Vec3 p_37575_, Vec3 p_37576_) {
        return this.dealtDamage ? null : super.findHitEntity(p_37575_, p_37576_);
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    protected void onHitEntity(EntityHitResult hitResult) {
        Entity hurtEntity = hitResult.getEntity();
        this.spinEndsAt = Math.min(this.spinEndsAt, this.tickCount);
        double damage = SPEAR_DAMAGE;
        if (hurtEntity instanceof LivingEntity livingEntity) {
            damage += EnchantmentHelper.getDamageBonus(this.spearItem, livingEntity.getMobType());
        }

        Entity owner = this.getOwner();
        DamageSource damageSource = DamageSource.trident(this, (Entity)(owner == null ? this : owner));
        this.dealtDamage = true;
        SoundEvent soundEvent = RelicSound.DRAUPNIR_SPEAR_HIT_ENEMY.get();
        if (hurtEntity.hurt(damageSource, (float) damage)) {
            if (hurtEntity.getType() == EntityType.ENDERMAN) {
                return;
            }

            if (hurtEntity instanceof LivingEntity livingEntityHurt && !(hurtEntity instanceof Player && ((Player) hurtEntity).isCreative())) {
                if (owner instanceof LivingEntity) {
                    EnchantmentHelper.doPostHurtEffects(livingEntityHurt, owner);
                    EnchantmentHelper.doPostDamageEffects((LivingEntity)owner, livingEntityHurt);
                }

                if (this.spearItem.getItem() instanceof DraupnirSpear draupnirSpear && !this.level.isClientSide) {
                    draupnirSpear.addThrownSpear(this.spearItem, hurtEntity.getUUID());
                    hurtEntity.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(cap -> {
                        Vec3 entry = this.stickInto(livingEntityHurt, cap);
                        DRMessages.sendToTrackingEntityAndSelf(new StuckSpearsS2CPacket(hurtEntity.getId(), cap.getSpears()), hurtEntity);
                        DraupnirSpear.showExplosion(this.level, SpearExplosionParticleS2CPacket.Kind.HIT, entry, this.flightDirection());
                    });
                }

                this.doPostHurtEffects(livingEntityHurt);
                this.discard();
            }
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(-0.001, -0.01, -0.001));
        this.playSound(soundEvent, 2.0F, 1.0F);
    }

    /**
     * Records where and at which angle this spear went into {@code target}, in the target's body frame, so that it is
     * drawn sticking out of that spot for as long as it stays there. Returns that spot in the world.
     */
    private Vec3 stickInto(LivingEntity target, StuckSpears spears) {
        Vec3 motion = this.getDeltaMovement();
        Vec3 direction = (motion.lengthSqr() > 1.0E-7D ? motion : target.getBoundingBox().getCenter().subtract(this.position())).normalize();
        return stick(target, spears, this.position(), direction, StuckSpear.rollInFlight(this.spin(0.0F), this.getYRot(), target.yBodyRot), StuckSpear.Form.FOLDS);
    }

    /**
     * The same for any spear that comes along a line.
     *
     * @param form whether it still has to become short
     */
    public static Vec3 stick(LivingEntity target, StuckSpears spears, Vec3 from, Vec3 direction, float roll, StuckSpear.Form form) {
        AABB box = target.getBoundingBox();
        Vec3 center = box.getCenter();
        // Hitboxes are often much wider than the model (an iron golem's is 1.4 blocks, its head half a block), so the
        // spear is aimed at the body's core: its flight line is shifted sideways close to the centre line, keeping its
        // angle, and kept at torso/head height instead of between the legs or above the head.
        Vec3 core = closestToAxis(from, direction, center);
        double coreRadius = Math.min(MAX_CORE_OFFSET, box.getXsize() * 0.25D);
        Vec3 offAxis = new Vec3(core.x - center.x, 0.0D, core.z - center.z);
        if (offAxis.length() > coreRadius) {
            core = core.subtract(offAxis.scale(1.0D - coreRadius / offAxis.length()));
        }
        double height = box.getYsize();
        core = new Vec3(core.x, Mth.clamp(core.y, box.minY + height * CORE_MIN_HEIGHT, box.minY + height * CORE_MAX_HEIGHT), core.z);
        Vec3 entry = box.clip(core.subtract(direction.scale(16.0D)), core).orElse(core);
        // The tip goes in as far as the core, unless that would bury too much of the spear to still see it.
        float depth = (float) Mth.clamp(entry.distanceTo(core), MIN_STUCK_DEPTH, StuckSpear.MAX_DEPTH);
        float bodyYaw = target.yBodyRot * Mth.DEG_TO_RAD;
        spears.addSpear(entry.subtract(target.position()).yRot(bodyYaw), direction.yRot(bodyYaw), depth, roll, form);
        return entry;
    }

    /** The point of the line through {@code from} along {@code direction} closest to the vertical axis through {@code center}. */
    private static Vec3 closestToAxis(Vec3 from, Vec3 direction, Vec3 center) {
        double horizontal = direction.x * direction.x + direction.z * direction.z;
        if (horizontal < 1.0E-6D) {
            return new Vec3(from.x, center.y, from.z); // flying straight up or down: the whole line is equally close
        }
        double t = ((center.x - from.x) * direction.x + (center.z - from.z) * direction.z) / horizontal;
        return from.add(direction.scale(t));
    }

    @Override
    protected void onHitBlock(BlockHitResult p_36755_) {
        this.setSoundEvent(this.isPlanted ? RelicSound.DRAUPNIR_SPEAR_PLANTED.get() : switch (Surface.of(this.level, p_36755_)) {
            case GROUND -> DRSounds.DRAUPNIR_SPEAR_LANDING.get();
            case WALL -> RelicSound.DRAUPNIR_SPEAR_HIT_WALL.get();
            case CEILING -> RelicSound.DRAUPNIR_SPEAR_HIT_CEILING.get();
            case WOOD -> RelicSound.DRAUPNIR_SPEAR_HIT_WOOD.get();
        });
        this.landing = true;
        super.onHitBlock(p_36755_);
        this.landing = false;
        this.setSoundEvent(DRSounds.DRAUPNIR_SPEAR_LANDING.get());
    }

    /** Minecraft plays the landing of an arrow higher than it was recorded. */
    @Override
    public void playSound(@NotNull SoundEvent sound, float volume, float pitch) {
        super.playSound(sound, volume, this.landing ? DraupnirSpear.getRandomPitch() : pitch);
    }

    public boolean isFoil() {
        return false;
    }

    protected boolean tryPickup(Player p_150196_) {
        return super.tryPickup(p_150196_) || this.isNoPhysics() && this.ownedBy(p_150196_) && p_150196_.getInventory().add(this.getPickupItem());
    }

    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return DRSounds.DRAUPNIR_SPEAR_LANDING.get();
    }

    public void playerTouch(Player p_37580_) {
        if (this.ownedBy(p_37580_) || this.getOwner() == null) {
            super.playerTouch(p_37580_);
        }

    }

    public void readAdditionalSaveData(CompoundTag p_37578_) {
        super.readAdditionalSaveData(p_37578_);
        if (p_37578_.contains("Spear", 10)) {
            this.spearItem = ItemStack.of(p_37578_.getCompound("Spear"));
        }

        this.dealtDamage = p_37578_.getBoolean("DealtDamage");
        // Not saved before: after a reload the particles of a landed spear shifted towards the world's centre (0, 0, 0).
        this.setThrowerPos(new Vec3(p_37578_.getDouble("ThrowerX"), p_37578_.getDouble("ThrowerY"), p_37578_.getDouble("ThrowerZ")));
    }

    public void addAdditionalSaveData(CompoundTag p_37582_) {
        super.addAdditionalSaveData(p_37582_);
        p_37582_.put("Spear", this.spearItem.save(new CompoundTag()));
        p_37582_.putBoolean("DealtDamage", this.dealtDamage);
        p_37582_.putDouble("ThrowerX", this.throwerX);
        p_37582_.putDouble("ThrowerY", this.throwerY);
        p_37582_.putDouble("ThrowerZ", this.throwerZ);
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    public void tickDespawn() {
        super.tickDespawn();
    }

    protected float getWaterInertia() {
        return 0.99F;
    }

    public boolean shouldRender(double p_37588_, double p_37589_, double p_37590_) {
        return true;
    }
}

