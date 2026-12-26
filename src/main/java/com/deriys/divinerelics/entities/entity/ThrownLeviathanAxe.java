package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.event.DREvents;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntitiyTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.LeviathanAxe;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

public class ThrownLeviathanAxe extends AbstractArrow implements ReturningWeapon {
    private static final EntityDataAccessor<Boolean> ID_FOIL;
    private static final EntityDataAccessor<Boolean> SHOULD_RETURN;
    private static final EntityDataAccessor<CompoundTag> RETURN_PATH;
    private static final EntityDataAccessor<CompoundTag> BOUNCE_PATH;
    /** Whether the axe is stuck in a block. Clients that did not see it land (they came later) used to show it spinning on the spot. */
    private static final EntityDataAccessor<Boolean> STUCK;
    /** Was a fixed 3 in {@link #tick}, so changing "Thrown Leviathan Returning Speed" in the config had no effect. */
    private static final double RETURNING_SPEED = DivineRelicsCommonConfig.THROWN_LEVIATHAN_RETURNING_SPEED.get();
    /** The way back into the owner's hand. */
    private final ReturnFlight flight = new ReturnFlight(this, RETURN_PATH);
    /** The way off somebody it has hit, into the ground. */
    private final BounceFlight bounce = new BounceFlight(this, BOUNCE_PATH);
    /** How far ahead a client looks for somebody in the way of the axe, in ticks. */
    private static final int LOOK_AHEAD = 3;
    /** Degrees per tick on the way out, and when it falls down after a hit without anything to bounce to. */
    private static final float THROWN_SPIN = -75.0F;
    private static final float FALLING_SPIN = -30.0F;
    private ItemStack leviathanItem;
    public boolean dealtDamage;
    public boolean isOnGround = false;
    /** How far it has turned in the air, now and one tick ago, in degrees. */
    private float spin;
    private float spinO;
    private int ticksSinceHit;
    /** How it leaned and twisted when it was called back in the middle of a bounce. The way back begins like that. */
    private float restLean;
    private float restTwist;
    /** The block its head was stuck in when it was called back, if there was one. */
    @Nullable
    private BlockPos headIn;
    public int clientSideReturnTridentTickCount;
    public boolean shouldReturn = false;
    public boolean relaxed = false;
    public final int COOLDOWN = DivineRelicsCommonConfig.LEVIATHAN_AXE_THROW_COOLDOWN.get();
    /** Entities already hit during the current return flight, so each one is hit at most once per return. */
    private final IntOpenHashSet returnHitEntityIds = new IntOpenHashSet();

    public ThrownLeviathanAxe(EntityType<? extends ThrownLeviathanAxe> entityType, Level level) {
        super(entityType, level);
        this.leviathanItem = new ItemStack(DRItems.LEVIATHAN_AXE.get());
    }

    public ThrownLeviathanAxe(Level p_37569_, LivingEntity p_37570_, ItemStack p_37571_) {
        super(DREntitiyTypes.THROWN_LEVIATHAN.get(), p_37570_, p_37569_);
        this.leviathanItem = new ItemStack(DRItems.LEVIATHAN_AXE.get());
        this.leviathanItem = p_37571_.copy();
        this.entityData.set(ID_FOIL, p_37571_.hasFoil());
        this.entityData.set(SHOULD_RETURN, this.shouldReturn);
    }

    /**
     * Built on demand: a source cached in a field initializer has no owner for axes loaded from disk, so their hits
     * were attributed to the axe itself (no kill credit/XP, teammate protection bypassed).
     */
    public DamageSource getDamageSource() {
        Entity owner = this.getOwner();
        return DamageSource.trident(this, owner == null ? this : owner);
    }

    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ID_FOIL, false);
        this.entityData.define(SHOULD_RETURN, false);
        this.entityData.define(RETURN_PATH, new CompoundTag());
        this.entityData.define(BOUNCE_PATH, new CompoundTag());
        this.entityData.define(STUCK, false);
    }

    public void tick() {
        // The clients hear of the call one tick before they know the path. Until then the weapon has to stay as it is: it used to be drawn
        // as if it were still spinning through the air, for a moment.
        boolean flyingBack = this.isReturning() && this.getOwner() instanceof Player && this.flight.isReady();
        if (flyingBack) {
            this.bounce.stop();
        } else if (!this.bounce.isFlying()) {
            this.turnInTheAir();
            this.flight.rest(this.getYRot(), this.restingAngle(1.0F));
            this.restLean = 0.0F;
            this.restTwist = 0.0F;
        }
        if (this.level.isClientSide && this.entityData.get(STUCK)) {
            this.inGround = true;
        }
        if (this.inGroundTime > 0) {
            this.isOnGround = true;
            this.dealtDamage = true;
        }

        if (!this.level.isClientSide) {
            boolean properReturnOwner = this.isAcceptibleReturnOwner();
            if (properReturnOwner && !this.isReturning()) {
                if (this.position().distanceToSqr(this.getOwner().position()) > 10000) {
                    this.setReturning(true);
                    this.relaxed = false;
                    this.isOnGround = false;
                }
            }
        }

        if (this.getOwner() instanceof Player player) {
            if (!this.isAcceptibleReturnOwner() && !this.level.isClientSide && !this.relaxed && this.pickup == Pickup.ALLOWED) {
                this.pickup = Pickup.DISALLOWED;
                this.relax();
            } else if (!this.level.isClientSide && player.isAlive() && this.pickup == Pickup.DISALLOWED) {
                this.pickup = Pickup.ALLOWED;
            } else if (flyingBack) {
                this.relaxed = false;
                this.isOnGround = false;
                this.setNoPhysics(true);
                Vec3 pathStart = this.position();
                if (this.flight.path() == null) {
                    this.headIn = this.blockAround(pathStart);
                }
                this.setDeltaMovement(this.flight.step(player, RETURNING_SPEED));
                if (!this.level.isClientSide) {
                    // super.tick() moves the axe by exactly this delta, so this is the path it covers this tick.
                    Vec3 pathEnd = this.position().add(this.getDeltaMovement());
                    this.smashBlocks(player, pathStart, pathEnd);
                    ReturnFlight.hitEntities(this, player, pathStart, pathEnd, this.returnHitEntityIds, this::canHitEntity, this::onHitEntity);
                }
                if (this.level.isClientSide) {
                    this.flight.shed(ParticleTypes.SNOWFLAKE);
                }
                if (this.clientSideReturnTridentTickCount == 0) {
                    this.playSound(DRSounds.LEVIATHAN_AXE_RETURN.get(), 15.0F, 1.0F);
                }

                ++this.clientSideReturnTridentTickCount;
            }
        } else if (!this.level.isClientSide && this.isReturning()) {
            this.drop(); // the owner has left the game; without a hand to fly to it would go on straight ahead, through everything
        }
        boolean bouncing = !flyingBack && this.bounce.isFlying();
        if (bouncing) {
            this.setNoPhysics(true);
            this.setDeltaMovement(this.bounce.step());
        } else {
            this.bounce.quiver();
        }
        super.tick();
        if (bouncing) {
            AxePose pose = this.bounce.current().untwisted();
            this.flight.rest(pose.yaw(), pose.angle());
            this.restLean = pose.lean();
            this.restTwist = pose.twist();
            if (this.bounce.isShown()) {
                this.spin = this.spinO = pose.angle();
            }
            this.setYRot(pose.yaw());
            if (this.bounce.hasLanded()) {
                this.stickInTheGround(pose);
            }
        }

        if (!this.level.isClientSide && this.flight.hasArrived() && this.getOwner() instanceof Player player) {
            this.arrive(player);
            return;
        }

        if (!this.level.isClientSide) {
            this.entityData.set(STUCK, this.inGround && !this.isNoPhysics());
        } else if (!flyingBack && !this.bounce.isShown() && !this.inGround) {
            this.shedFrost();
        }
        if (this.inGround && !this.isNoPhysics()) {
            // It has come to rest in a block. AbstractArrow keeps the last flight movement around, and a recall would
            // otherwise carry that on in the throw direction (through the terrain) before turning back to the owner.
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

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

    @Override
    public float restingAngle(float partialTick) {
        if (this.isOnGround) {
            return Mth.lerp(partialTick, this.xRotO, this.getXRot()) + 90.0F;
        }
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    /** One tick of spinning on the way out. If somebody is in the way, a client turns the axe so that it hits them with its edge. */
    private void turnInTheAir() {
        this.spinO = this.spin;
        if (this.isOnGround || this.inGround) {
            return;
        }
        if (this.dealtDamage) {
            // At first it hangs where it hit: a client hears of the bounce one tick later.
            this.spin += FALLING_SPIN * Mth.clamp((this.ticksSinceHit++ - 3) / 5.0F, 0.0F, 1.0F);
            return;
        }
        double ticks = this.level.isClientSide ? this.ticksToHit() : -1.0D;
        this.spin += ticks <= 0.0D ? THROWN_SPIN : this.turnToTheEdge(ticks) / ticks * Math.min(1.0D, ticks);
    }

    /** How far it has to turn in so many ticks to hit with its edge, about as fast as it is spinning anyway. */
    private double turnToTheEdge(double ticks) {
        double turn = THROWN_SPIN * ticks;
        return turn + Mth.wrapDegrees(BouncePath.EDGE_FIRST - this.spin - turn);
    }

    /** How it is turned on this screen when it bounces off. If it has not hit yet, it turns its edge to the front in this tick. */
    float angleAtTheHit() {
        this.spinO = this.spin;
        if (!this.dealtDamage) {
            this.spin += this.turnToTheEdge(1.0D);
            this.dealtDamage = true;
        }
        return this.spin;
    }

    /** How soon it hits somebody, or -1 if it does not in the next few ticks. */
    private double ticksToHit() {
        Vec3 from = this.position();
        Vec3 movement = this.getDeltaMovement();
        for (int i = 0; i < LOOK_AHEAD; i++) {
            Vec3 to = from.add(movement);
            HitResult wall = this.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            AABB way = this.getBoundingBox().move(from.subtract(this.position())).expandTowards(movement).inflate(1.0D);
            EntityHitResult somebody = ProjectileUtil.getEntityHitResult(this.level, this, from, wall.getLocation(), way, this::canHitEntity);
            if (somebody != null) {
                return i + Math.max(0.05D, from.distanceTo(whereItHits(somebody.getEntity(), from, movement)) / Math.max(0.01D, movement.length()));
            }
            if (wall.getType() != HitResult.Type.MISS) {
                return -1.0D;
            }
            from = to;
            movement = movement.scale(0.99D).subtract(0.0D, 0.05D, 0.0D);
        }
        return -1.0D;
    }

    /** Where the axe is when its edge touches somebody on this way. */
    private static Vec3 whereItHits(Entity target, Vec3 from, Vec3 movement) {
        Vec3 to = from.add(movement);
        return target.getBoundingBox().clip(from, to).or(() -> target.getBoundingBox().inflate(0.3D).clip(from, to)).orElse(from);
    }

    /** The block this place is in, or {@code null} if it is in the air. An axe that has hit a wall by itself is right in front of it. */
    @Nullable
    private BlockPos blockAround(Vec3 place) {
        BlockPos pos = new BlockPos(place);
        Vec3 inside = place.subtract(pos.getX(), pos.getY(), pos.getZ());
        return this.level.getBlockState(pos).getCollisionShape(this.level, pos).toAabbs().stream().anyMatch(box -> box.contains(inside)) ? pos : null;
    }

    /**
     * On its way back it smashes what is in its way, but not the ground it is pulled out of: neither the block its head was stuck in nor
     * the ones beside it, which it may graze when its owner is far away.
     */
    private void smashBlocks(Player owner, Vec3 from, Vec3 to) {
        int steps = 16;
        for (int i = 0; this.headIn != null && i <= steps; i++) {
            Vec3 place = from.lerp(to, (double) i / steps);
            BlockPos ground = this.blockAround(place);
            if (ground == null || ground.getY() != this.headIn.getY()) {
                this.headIn = null; // it is out
                from = place;
            }
        }
        if (this.headIn == null) {
            ReturnFlight.smashBlocks(this, owner, from, to);
        }
    }

    /** The end of a bounce. */
    private void stickInTheGround(AxePose pose) {
        this.setNoPhysics(false);
        BlockHitResult ground = this.bounce.ground();
        if (ground == null) {
            // The ground is gone. It falls on, through the hole.
            this.setDeltaMovement(0.0D, -0.5D, 0.0D);
            this.bounce.cancel();
            return;
        }
        if (!this.level.isClientSide) {
            this.onHitBlock(ground);
        }
        this.setPos(pose.position());
        this.setDeltaMovement(Vec3.ZERO);
        this.inGround = true;
        this.isOnGround = true;
        this.setYRot(pose.yaw());
        this.setXRot(pose.angle() - 90.0F);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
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
        // On its way back every client flies the weapon by itself; the server's positions, three ticks apart, would only make it jerk.
        if (this.flight.path() == null && !this.bounce.isShown() && !this.isOnlyAheadOnTheServer(x, y, z)) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    /**
     * When the axe hits somebody, a client first hears where it is now, and only then that it bounces off. Put there at once, it would skip the
     * last blocks before the hit, so on the way out it goes there by itself. (Its movement is no measure for that: it has already been stopped.)
     */
    private boolean isOnlyAheadOnTheServer(double x, double y, double z) {
        return !this.dealtDamage && !this.inGround && !this.isNoPhysics() && this.position().distanceTo(new Vec3(x, y, z)) < 1.5D * this.position().distanceTo(new Vec3(this.xo, this.yo, this.zo));
    }

    @Override
    public ReturnFlight returnFlight() {
        return this.flight;
    }

    public BounceFlight bounce() {
        return this.bounce;
    }

    public float restLean() {
        return this.restLean;
    }

    public float restTwist() {
        return this.restTwist;
    }

    RandomSource random() {
        return this.random;
    }

    /** Snow shaken off the spinning blade, and a thin trail of cold air behind it. */
    private void shedFrost() {
        Vec3 start = new Vec3(this.xo, this.yo, this.zo);
        Vec3 movement = this.position().subtract(start);
        if (this.tickCount < 2 || movement.lengthSqr() < 0.1D) {
            return; // not right in front of the thrower's eyes, and not once it has bounced off something
        }
        for (int i = 0; i < 12; i++) {
            float part = (i + this.random.nextFloat()) / 12.0F;
            Vec3 blade = this.blade(part - 1.0F);
            Vec3 place = start.add(movement.scale(part)).add(blade);
            Vec3 flung = this.blade(part - 0.9F).subtract(blade).scale(0.7D).add(movement.scale(0.08D));
            this.level.addParticle(i % 3 == 0 ? ParticleTypes.SNOWFLAKE : DRParticles.FROST_MIST.get(), place.x, place.y, place.z, flung.x, flung.y, flung.z);
        }
    }

    /** Where the edge of the blade is, seen from the middle of the axe. */
    private Vec3 blade(float partialTick) {
        float turn = this.restingAngle(partialTick) * Mth.DEG_TO_RAD;
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double ahead = 0.72D * Mth.cos(turn) - 0.2D * Mth.sin(turn);
        return new Vec3(ahead * Mth.sin(yaw), 0.72D * Mth.sin(turn) + 0.2D * Mth.cos(turn), ahead * Mth.cos(yaw));
    }

    /** It is in the owner's hand. Without room in the inventory it drops to their feet and can be picked up there. */
    private void arrive(Player owner) {
        if (this.tryPickup(owner)) {
            // The sound of the catch is switched off until there is the right one for it (leviathan_catch.ogg).
            // this.level.playSound(null, this.getX(), this.getY(), this.getZ(), DRSounds.LEVIATHAN_AXE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 0.95F + RAND.nextFloat() * 0.1F);
            ((ServerLevel) this.level).sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.3D, this.getZ(), 10, 0.15D, 0.25D, 0.15D, 0.06D);
            this.discard();
        } else {
            this.drop();
        }
    }

    /** Ends the way back where it is now. */
    private void drop() {
        this.setReturning(false);
        this.setNoPhysics(false);
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.inGround = false;
        this.clientSideReturnTridentTickCount = 0;
    }

    private boolean isAcceptibleReturnOwner() {
        Entity owner = this.getOwner();
        // A player who went through a portal is still known as the owner, but their coordinates now belong to another
        // dimension. The axe used to fly off towards those and got lost; it drops and waits for its owner instead.
        return owner != null && owner.isAlive() && owner.level == this.level
                && !(owner instanceof ServerPlayer && owner.isSpectator());
    }

    private void relax() {
        this.bounce.cancel();
        this.setNoGravity(false);
        this.setNoPhysics(false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.001, 0.01, 0.001));
        this.setReturning(false);
        this.relaxed = true;
        this.clientSideReturnTridentTickCount = 0;
        this.pickup = AbstractArrow.Pickup.DISALLOWED;
    }

    protected ItemStack getPickupItem() {
        return this.leviathanItem.copy();
    }

    public boolean isFoil() {
        return false;
    }

    @Nullable
    protected EntityHitResult findHitEntity(Vec3 p_37575_, Vec3 p_37576_) {
        return super.findHitEntity(p_37575_, p_37576_);
    }

    protected void onHitEntity(EntityHitResult hitResult) {
        Entity entity = hitResult.getEntity();
        double damage = DivineRelicsCommonConfig.LEVIATHAN_AXE_DAMAGE.get();
        if (entity instanceof LivingEntity hitEntity) {
            damage += EnchantmentHelper.getDamageBonus(this.leviathanItem, hitEntity.getMobType());
        }

        Entity owner = this.getOwner();
        float volume = 1.0F;
        this.dealtDamage = true;
        Vec3 movement = this.getDeltaMovement();
        ImpactBurst.send(this.level, DRParticles.FROST_BURST.get(), entity.getBoundingBox().clip(this.position(), this.position().add(movement)).orElse(this.position()), movement.reverse());
        // The returning axe flies on through everything it hits; an outbound one bounces off the target.
        boolean bounceOff = !this.isReturning();
        SoundEvent soundEvent = DRSounds.LEVIATHAN_AXE_IMPACT.get();
        if (entity.hurt(this.getDamageSource(), (float) damage)) {
            if (owner instanceof Player player) {
                player.getCooldowns().addCooldown(this.leviathanItem.getItem(), this.COOLDOWN);
            }
            if (entity instanceof LivingEntity livingEntity && livingEntity.isAlive() && !livingEntity.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                livingEntity.setTicksFrozen(DivineRelicsCommonConfig.THROWN_LEVIATHAN_FROZEN_TICKS_HIT.get() * LeviathanAxe.FROZEN_TICKS_PER_TICK);
            }
            volume = 5.0F;
            if (entity.getType() == EntityType.ENDERMAN) {
                return;
            }
            if (entity instanceof LivingEntity livingEntityHit) {
                if (owner instanceof LivingEntity) {
                    EnchantmentHelper.doPostHurtEffects(livingEntityHit, owner);
                    EnchantmentHelper.doPostDamageEffects((LivingEntity)owner, livingEntityHit);
                }

                this.doPostHurtEffects(livingEntityHit);
            }
        }
        if (bounceOff) {
            this.setPos(whereItHits(entity, this.position(), movement));
            this.setDeltaMovement(movement.scale(0.001D)); // still enough to know in which direction it was thrown
            if (!this.level.isClientSide) {
                this.bounce.begin();
            }
        }
        this.playSound(soundEvent, volume, RAND.nextFloat() * 0.15F + 0.925F);
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        super.onHitBlock(blockHitResult);
        ImpactBurst.send(this.level, DRParticles.FROST_BURST.get(), blockHitResult.getLocation(), Vec3.atLowerCornerOf(blockHitResult.getDirection().getNormal()));
        this.setSoundEvent(DRSounds.LEVIATHAN_AXE_IMPACT.get());
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    protected boolean tryPickup(Player player) {
        if (this.isReturning() && this.pickup != Pickup.CREATIVE_ONLY ? ReturnFlight.putIntoHand(player, this.getPickupItem())
                : super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem())) {
            player.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).ifPresent(binding -> {
                binding.removeLeviathan(this.getUUID().toString());
            });
            return true;
        }
        return false;
//        return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
    }

    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return DRSounds.LEVIATHAN_AXE_IMPACT.get();
    }

    public void playerTouch(Player p_37580_) {
        if (this.isReturning() || this.bounce.isFlying()) {
            return; // it flies all the way into the hand, or into the ground
        }
        // An owner who is offline or in another dimension cannot be found, so "no owner" does not mean that the axe is free: the
        // item itself remembers whom it is loyal to.
        if (this.ownedBy(p_37580_) || this.getOwner() == null && DREvents.ForgeEvents.getOwner(this.leviathanItem).isEmpty()) {
            super.playerTouch(p_37580_);
        }
    }

    public void readAdditionalSaveData(CompoundTag p_37578_) {
        super.readAdditionalSaveData(p_37578_);
        if (p_37578_.contains("Leviathan", 10)) {
            this.leviathanItem = ItemStack.of(p_37578_.getCompound("Leviathan"));
        }

        this.dealtDamage = p_37578_.getBoolean("DealtDamage");
    }

    public void addAdditionalSaveData(CompoundTag p_37582_) {
        super.addAdditionalSaveData(p_37582_);
        p_37582_.put("Leviathan", this.leviathanItem.save(new CompoundTag()));
        p_37582_.putBoolean("DealtDamage", this.dealtDamage);
    }

    /**
     * Only axes thrown in creative mode disappear after a while. DISALLOWED just means that the owner is dead right now
     * (see {@link #relax}); those used to count down as well, so a minute on the death screen deleted the axe for good.
     */
    public void tickDespawn() {
        if (this.pickup == AbstractArrow.Pickup.CREATIVE_ONLY) {
            super.tickDespawn();
        }
    }

    /** Once the axe has bounced off, its head sticks in the ground, where it is dark: the light comes from above that. */
    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        Vec3 place = super.getLightProbePosition(partialTick);
        BlockPos pos = new BlockPos(place);
        return this.level.getBlockState(pos).isSolidRender(this.level, pos) ? place.add(0.0D, 0.4D, 0.0D) : place;
    }

    protected float getWaterInertia() {
        return 0.99F;
    }

    public boolean shouldRender(double p_37588_, double p_37589_, double p_37590_) {
        return true;
    }

    static {
        ID_FOIL = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.BOOLEAN);
        SHOULD_RETURN = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.BOOLEAN);
        RETURN_PATH = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.COMPOUND_TAG);
        BOUNCE_PATH = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.COMPOUND_TAG);
        STUCK = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.BOOLEAN);
    }

    public static ThrownLeviathanAxe create(EntityType<? extends ThrownLeviathanAxe> type, Level level) {
        return new ThrownLeviathanAxe(type, level);
    }
}
