package com.deriys.divinerelics.recall;

import com.deriys.divinerelics.bounce.Bounce;
import com.deriys.divinerelics.bounce.BounceFlight;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.client.sound.WeaponSounds;
import com.deriys.divinerelics.items.WeaponOwner;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** A thrown weapon that flies back into the hand of its owner when it is called: Mjölnir and the Leviathan Axe. */
public abstract class ReturningWeapon extends AbstractArrow {
    private static final EntityDataAccessor<Boolean> SHOULD_RETURN = SynchedEntityData.defineId(ReturningWeapon.class, EntityDataSerializers.BOOLEAN);
    /**
     * Whether the weapon is stuck in a block. Only the server decides that: a client cannot know whether the hammer smashes a block and
     * flies on, and one that came later did not see it land.
     */
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(ReturningWeapon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> RETURN_PATH = SynchedEntityData.defineId(ReturningWeapon.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> BOUNCE_PATH = SynchedEntityData.defineId(ReturningWeapon.class, EntityDataSerializers.COMPOUND_TAG);
    /** Farther away from its owner than this, it comes back by itself, in blocks. */
    public static final double FARTHEST = 100.0D;

    /** The way back into the owner's hand. */
    protected final ReturnFlight flight = new ReturnFlight(this, RETURN_PATH);
    /** The way off something it has hit, into the ground. */
    protected final BounceFlight bounce = new BounceFlight(this, BOUNCE_PATH);
    /** The weapon as it was thrown. */
    protected ItemStack weapon;
    public boolean dealtDamage;
    /** Whether it has given up on its owner and only falls down. */
    public boolean relaxed;
    private int ticksOnTheWayBack;
    /** Client: what one hears of it on its way. */
    @Nullable
    private Object sounds;
    /** Server: it lands in a block right now. */
    private boolean landing;
    /** Entities already hit during the current return flight, so each one is hit at most once per return. */
    private final IntOpenHashSet returnHitEntityIds = new IntOpenHashSet();

    protected ReturningWeapon(EntityType<? extends ReturningWeapon> type, Level level, ItemStack weapon) {
        super(type, level);
        this.weapon = weapon;
    }

    protected ReturningWeapon(EntityType<? extends ReturningWeapon> type, Level level, LivingEntity thrower, ItemStack weapon) {
        super(type, thrower, level);
        this.weapon = weapon.copy();
    }

    // ---------------------------------------------------------------- what is different about each weapon

    /** The name under which the weapon itself is saved. */
    protected abstract String savedAs();

    protected abstract double returningSpeed();

    protected abstract SoundEvent returningSound();

    /** What one hears at the hand of its owner when they call it. */
    protected abstract SoundEvent callSound();

    /** What one hears when it breaks loose from the place where it was stuck, on top of that. */
    protected abstract SoundEvent looseSound();

    /** What one hears of a block that it smashes on its way. */
    protected abstract SoundEvent breakSound();

    /** How far away one can hear it: 16 blocks times this. */
    protected float returningVolume() {
        return 15.0F;
    }

    /** How far it is turned in the plane of its flight, in degrees, while it is not on its way back. 180 is upright. */
    public abstract float restingAngle(float partialTick);

    /** The way off that the server has chosen. @param start how it is turned on this screen when it comes off, or {@code null} to begin as on the server */
    public abstract Bounce loadBounce(CompoundTag tag, @Nullable WeaponPose start);

    /** How it is turned on this screen when it bounces off. */
    public float angleAtTheHit() {
        return this.restingAngle(1.0F);
    }

    /** Its owner has it back and does not have to call it any more. */
    protected abstract void forgetThrow(Player owner);

    /** It is in the owner's hand: what one sees and hears of that. */
    protected abstract void onCaught(Player owner);

    protected void smashBlocksOnTheWayBack(LivingEntity owner, Vec3 from, Vec3 to) {
        if (ReturnFlight.smashBlocks(this, owner, from, to)) {
            this.playSound(this.breakSound(), 1.0F, 1.0F);
        }
    }

    /** What it leaves in the air behind it, on the client. */
    protected abstract void shedOnTheWayBack();

    /** Whether it stays out however far it is away. */
    protected boolean staysOut() {
        return false;
    }

    protected boolean fliesBackTo(@Nullable Entity owner) {
        return owner instanceof LivingEntity;
    }

    protected boolean goesIntoTheHand() {
        return this.isReturning();
    }

    /** Whether it may be picked up although nobody knows its owner. */
    protected boolean isFree() {
        // An owner who is offline or in another dimension cannot be found, so "no owner" does not mean that the weapon is free: the item
        // itself remembers whom it is loyal to.
        return this.getOwner() == null && WeaponOwner.of(this.weapon).isEmpty();
    }

    // ---------------------------------------------------------------- the way back

    public boolean isReturning() {
        return this.entityData.get(SHOULD_RETURN);
    }

    public void setReturning(boolean returning) {
        if (returning && !this.isReturning()) {
            this.returnHitEntityIds.clear(); // a new return flight may hit everything again
        }
        if (returning != this.isReturning()) {
            this.flight.stop();
        }
        this.entityData.set(SHOULD_RETURN, returning);
    }

    /** Its owner calls it back, with a key or because it has got too far away. */
    public void call() {
        if (!this.isCalled()) {
            this.playCall();
            this.setOff();
        }
    }

    /** Whether it is on its way back, or about to be. */
    public boolean isCalled() {
        return this.isReturning();
    }

    protected void playCall() {
        Entity owner = this.getOwner();
        if (owner != null) {
            this.level.playSound(null, owner, this.callSound(), owner.getSoundSource(), this.callVolume(), 1.0F);
        }
    }

    protected float callVolume() {
        return 1.0F;
    }

    public ReturnFlight returnFlight() {
        return this.flight;
    }

    /**
     * Whether it is on its way. The clients hear of the call one tick before they know the path. Until then the weapon has to stay as it is:
     * it used to be drawn as if it were still spinning through the air, for a moment.
     */
    protected boolean isFlyingBack() {
        return this.isReturning() && this.fliesBackTo(this.getOwner()) && this.flight.isReady();
    }

    /** The part of a tick in which the weapon comes back by itself, flies back, or gives up. */
    protected void tickWayBack(boolean flyingBack) {
        if (!this.level.isClientSide && this.canReachOwner() && !this.isReturning() && !this.staysOut()
                && this.position().distanceToSqr(this.getOwner().position()) > FARTHEST * FARTHEST) {
            this.call();
        }
        if (this.fliesBackTo(this.getOwner()) && this.getOwner() instanceof LivingEntity owner) {
            if (!this.canReachOwner() && !this.level.isClientSide && !this.relaxed && this.pickup == Pickup.ALLOWED) {
                this.relax();
            } else if (!this.level.isClientSide && owner.isAlive() && this.pickup == Pickup.DISALLOWED) {
                this.pickup = Pickup.ALLOWED;
            } else if (flyingBack) {
                this.flyBack(owner);
            }
        } else if (!this.level.isClientSide && this.isReturning()) {
            this.drop(); // the owner has left the game; without a hand to fly to it would go on straight ahead, through everything
        }
    }

    /** On the way back that has just begun it goes through this one without hitting them. */
    public void spareOnTheWayBack(Entity somebody) {
        this.returnHitEntityIds.add(somebody.getId());
    }

    /** From now on it flies back. */
    protected void setOff() {
        this.setReturning(true);
        this.relaxed = false;
    }

    protected void flyBack(LivingEntity owner) {
        this.relaxed = false;
        this.setNoPhysics(true);
        Vec3 from = this.position();
        this.setDeltaMovement(this.flight.step(owner, this.returningSpeed()));
        if (this.level.isClientSide) {
            this.shedOnTheWayBack();
        } else {
            // super.tick() moves the weapon by exactly this delta, so this is the path it covers this tick.
            Vec3 to = from.add(this.getDeltaMovement());
            this.smashBlocksOnTheWayBack(owner, from, to);
            ReturnFlight.hitEntities(this, owner, from, to, this.returnHitEntityIds, this::canHitEntity, this::onHitEntity);
        }
        if (this.ticksOnTheWayBack++ == 0) {
            this.onSetOff();
        }
    }

    /** It has just begun to fly back: what one hears of that. */
    protected void onSetOff() {
        if (this.isStuck()) {
            this.playSound(this.looseSound(), 1.0F, 1.0F);
        }
        this.playReturning();
    }

    /** The whole way back in one sound. Where there are recordings for its parts, the clients leave it out. */
    protected void playReturning() {
        this.playSound(this.returningSound(), this.returningVolume(), 1.0F);
    }

    /** After the movement of a tick: if it has reached its owner, it is in their hand now or falls to their feet. @return whether it has */
    protected boolean arriveWhenThere() {
        if (!this.level.isClientSide && this.flight.hasArrived() && this.getOwner() instanceof Player owner) {
            this.arrive(owner);
            return true;
        }
        return false;
    }

    /** It is in the owner's hand. Without room in the inventory it drops to their feet and can be picked up there. */
    protected void arrive(Player owner) {
        if (this.tryPickup(owner)) {
            this.onCaught(owner);
            this.discard();
        } else {
            this.drop();
        }
    }

    /** Its owner leaves this world and takes it along. Without room for it, it stays here and waits. One that was thrown in creative mode only vanishes: its owner still has it. */
    public void goAlong(Player owner) {
        if (this.pickup != Pickup.CREATIVE_ONLY) {
            this.pickup = Pickup.ALLOWED;
        }
        if (this.tryPickup(owner)) {
            this.forgetThrow(owner);
            this.discard();
        }
    }

    /** Ends the way back where it is now. */
    protected void drop() {
        this.bounce.cancel();
        this.setReturning(false);
        this.setNoPhysics(false);
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.inGround = false;
        this.ticksOnTheWayBack = 0;
    }

    public boolean canReachOwner() {
        Entity owner = this.getOwner();
        // A player who went through a portal is still known as the owner, but their coordinates now belong to another
        // dimension. The weapon used to fly off towards those and got lost; it drops and waits for its owner instead.
        return owner != null && owner.isAlive() && owner.level == this.level
                && !(owner instanceof ServerPlayer && owner.isSpectator());
    }

    /** Its owner is dead or away: it falls down and waits. */
    protected void relax() {
        this.bounce.cancel();
        this.setNoGravity(false);
        this.setNoPhysics(false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.001, 0.01, 0.001));
        this.setReturning(false);
        this.relaxed = true;
        this.ticksOnTheWayBack = 0;
        this.pickup = Pickup.DISALLOWED;
    }

    // ---------------------------------------------------------------- off whatever it has hit

    public BounceFlight bounce() {
        return this.bounce;
    }

    /** The part of a tick before the weapon moves. Returns whether it is bouncing off right now; then {@link #afterBouncing} follows. */
    protected boolean tickBounce(boolean flyingBack) {
        if (flyingBack || !this.bounce.isFlying()) {
            this.bounce.quiver();
            return false;
        }
        this.setNoPhysics(true);
        this.setDeltaMovement(this.bounce.step());
        return true;
    }

    /** The part of a tick after a bouncing weapon has moved. Returns how it is turned now. */
    protected WeaponPose afterBouncing() {
        WeaponPose pose = this.bounce.current().untwisted();
        this.flight.rest(pose.yaw(), pose.angle());
        this.bounce.rest(pose.lean(), pose.twist());
        this.setYRot(pose.yaw());
        if (this.bounce.hasLanded()) {
            this.endBounce(pose);
        }
        return pose;
    }

    private void endBounce(WeaponPose pose) {
        this.setNoPhysics(false);
        BlockHitResult ground = this.bounce.ground();
        if (ground == null) {
            // The ground is gone. It falls on, through the hole.
            this.setDeltaMovement(0.0D, -0.5D, 0.0D);
            this.bounce.cancel();
            return;
        }
        this.stickInTheGround(ground, pose);
    }

    /** The end of a bounce. */
    protected void stickInTheGround(BlockHitResult ground, WeaponPose pose) {
        if (!this.level.isClientSide) {
            this.onHitBlock(ground);
        }
        this.setPos(pose.position());
        this.setDeltaMovement(Vec3.ZERO);
        this.inGround = true;
        this.setYRot(pose.yaw());
        this.setXRot(pose.angle() - 90.0F);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    // ---------------------------------------------------------------- what one hears of it

    /** On the client, at the end of every tick. */
    protected final void tickSounds() {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> this.sounds = WeaponSounds.tick(this, this.sounds));
    }

    /** It lands in a block like an arrow, with this sound. */
    protected final void land(BlockHitResult hit, SoundEvent sound) {
        this.setSoundEvent(sound);
        this.landing = true;
        super.onHitBlock(hit);
        this.landing = false;
    }

    /** Minecraft plays the landing of an arrow higher than it was recorded. */
    @Override
    public void playSound(@NotNull SoundEvent sound, float volume, float pitch) {
        super.playSound(sound, volume, this.landing ? 0.95F + 0.1F * this.random.nextFloat() : pitch);
    }

    // ---------------------------------------------------------------- in the ground, and picked up

    /** Whether it has come to rest in a block, on both sides. */
    public boolean isStuck() {
        return this.entityData.get(STUCK);
    }

    /** Tells the clients whether it is in a block now. */
    protected void syncStuck() {
        this.entityData.set(STUCK, this.inGround && !this.isNoPhysics());
    }

    @Override
    protected boolean tryPickup(Player player) {
        if (this.goesIntoTheHand() && this.pickup != Pickup.CREATIVE_ONLY ? ReturnFlight.putIntoHand(player, this.getPickupItem())
                : super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem())) {
            this.forgetThrow(player);
            return true;
        }
        return false;
    }

    @Override
    public void playerTouch(Player player) {
        if (this.isReturning() || this.bounce.isFlying()) {
            return; // it flies all the way into the hand, or into the ground
        }
        if (this.ownedBy(player) || this.isFree()) {
            super.playerTouch(player);
        }
    }

    @Override
    protected ItemStack getPickupItem() {
        return this.weapon.copy();
    }

    /**
     * Only weapons thrown in creative mode disappear after a while. DISALLOWED just means that the owner is dead right now
     * (see {@link #relax}); those used to count down as well, so a minute on the death screen deleted the weapon for good.
     */
    @Override
    public void tickDespawn() {
        if (this.pickup == Pickup.CREATIVE_ONLY) {
            super.tickDespawn();
        }
    }

    // ---------------------------------------------------------------- the entity

    /**
     * Built on demand instead of once in a field initializer: entities loaded from disk (chunk reload, restart) have no
     * owner yet while their fields are initialised, so the cached source attributed all later damage to the weapon
     * itself (no kill credit/XP, wrong death messages, teammate protection bypassed).
     */
    public DamageSource getDamageSource() {
        Entity owner = this.getOwner();
        return DamageSource.trident(this, owner == null ? this : owner);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SHOULD_RETURN, false);
        this.entityData.define(STUCK, false);
        this.entityData.define(RETURN_PATH, new CompoundTag());
        this.entityData.define(BOUNCE_PATH, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (RETURN_PATH.equals(data) && this.flight != null) { // null while the super constructor runs
            this.flight.onSyncedPathChanged();
        }
        if (BOUNCE_PATH.equals(data) && this.bounce != null) {
            this.bounce.onSyncedPathChanged();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // On its way back and off every client flies the weapon by itself; the server's positions, three ticks apart, would only make it jerk.
        if (this.flight.path() == null && !this.bounce.isShown()) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(this.savedAs(), CompoundTag.TAG_COMPOUND)) {
            this.weapon = ItemStack.of(tag.getCompound(this.savedAs()));
        }
        this.dealtDamage = tag.getBoolean("DealtDamage");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(this.savedAs(), this.weapon.save(new CompoundTag()));
        tag.putBoolean("DealtDamage", this.dealtDamage);
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }
}
