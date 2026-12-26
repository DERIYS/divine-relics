package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.event.DREvents;
import com.deriys.divinerelics.init.DREntitiyTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.flight.FlightPath;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.items.Motosignir;
import com.deriys.divinerelics.init.DRSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;
import static com.deriys.divinerelics.items.HeimdallGauntlet.RAND;

public class ThrownMjolnir extends AbstractArrow implements ReturningWeapon {
    private static final EntityDataAccessor<Boolean> ID_FOIL;
    private static final EntityDataAccessor<Boolean> SHOULD_RETURN;
    /**
     * Whether the hammer is stuck in a block. Only the server decides that, see {@link #onHitBlock}: a client cannot know
     * whether the hammer smashes a block and flies on. Clients used to never let it land at all; there it kept falling and was
     * put back by the server several times a second.
     */
    private static final EntityDataAccessor<Boolean> STUCK;
    private static final EntityDataAccessor<CompoundTag> RETURN_PATH;
    /** The way back into the owner's hand. */
    private final ReturnFlight flight = new ReturnFlight(this, RETURN_PATH);
    private ItemStack mjolnirItem;
    private boolean dealtDamage;
    private boolean hit;
    /** Its owner, pulled along behind it, has got hold of it. */
    private boolean caught;
    /** The age of the hammer when it last hit a block, in ticks. */
    private int lastBlockBurst = -10;
    public static final double STRIKE_DAMAGE = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_DAMAGE.get();
    private static final int COOLDOWN = DivineRelicsCommonConfig.MJOLNIR_THROW_COOLDOWN.get();
    public static double STRIKE_RADIUS = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_RADIUS.get();
    public static double STRIKE_FORCE = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_FORCE.get();
    public static double RETURNING_SPEED = DivineRelicsCommonConfig.THROWN_MJOLNIR_RETURNING_SPEED.get();
    public int clientSideReturnTridentTickCount;
    public boolean shouldReturn = false;
    public boolean relaxed = false;
    /** Farther away from its owner than this, it comes back by itself, in blocks. Until then it can also pull them to itself. */
    public static final double FARTHEST = 100.0D;
    /** How far around the impact of a thrown hammer the random bolts come down, in blocks. */
    public static final double THROWN_BOLT_RADIUS = 12.5D;
    /** The same for every other strike, for example when somebody dives down with the hammer. */
    private static final double BOLT_RADIUS = 5.0D;
    /** How much higher or lower than the impact the ground may be for a random bolt to find it, in blocks. */
    private static final int SURFACE_SEARCH = 12;
    /** Marks the lightning of the relics, to tell it apart from the weather. */
    public static final String RELIC_LIGHTNING_TAG = "divinerelics.relic_lightning";
    /** Server: Thor has caught it, and it is gone after this many more ticks. */
    private int ticksUntilGone;
    /** Set for hammers thrown by Thor, so orphans (Thor unloaded or gone) can be cleaned up instead of lingering. */
    private boolean thrownByThor = false;
    /** Grace period before a Thor hammer without a resolvable owner is removed (the owner may load a bit later). */
    private static final int ORPHAN_GRACE_TICKS = 100;
    /** Entities already hit directly during the current return flight, so each one is hit at most once per return. */
    private final IntOpenHashSet returnHitEntityIds = new IntOpenHashSet();
    /**
     * Entities that already took the area strike (lightning, area damage, knockback) in the current flight direction;
     * each one takes it at most once per direction. Before, every hit struck all mobs in range again, so flying through
     * a crowd spawned thousands of lightning bolts. Each bolt checks every entity around it, other bolts included, for
     * vanilla advancements, which froze the server until it ran out of memory.
     */
    private final IntOpenHashSet areaStruckEntityIds = new IntOpenHashSet();

    public ThrownMjolnir(EntityType<? extends ThrownMjolnir> entityType, Level level) {
        super(entityType, level);
        this.mjolnirItem = new ItemStack(DRItems.MJOLNIR.get());
    }

    public ThrownMjolnir(Level p_37569_, LivingEntity p_37570_, ItemStack p_37571_) {
        super(DREntitiyTypes.THROWN_MJOLNIR.get(), p_37570_, p_37569_);
        this.mjolnirItem = new ItemStack(DRItems.MJOLNIR.get());
        this.mjolnirItem = p_37571_.copy();
        this.entityData.set(ID_FOIL, p_37571_.hasFoil());
        this.entityData.set(SHOULD_RETURN, this.shouldReturn);
        this.thrownByThor = p_37570_ instanceof ThorEntity;
    }

    /**
     * Built on demand instead of once in a field initializer: entities loaded from disk (chunk reload, restart) have no
     * owner yet while their fields are initialised, so the cached source attributed all later damage to the hammer
     * itself (no kill credit/XP, wrong death messages, teammate protection bypassed).
     */
    public DamageSource getDamageSource() {
        Entity owner = this.getOwner();
        return DamageSource.trident(this, owner == null ? this : owner);
    }

    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ID_FOIL, false);
        this.entityData.define(SHOULD_RETURN, false);
        this.entityData.define(STUCK, false);
        this.entityData.define(RETURN_PATH, new CompoundTag());
    }

    public void tick() {
        if (this.ticksUntilGone > 0) {
            if (--this.ticksUntilGone == 0) {
                this.discard();
                return;
            }
        } else if (!this.level.isClientSide && this.isAbandonedThorHammer()) {
            this.discard();
            return;
        }

        if (this.level.isClientSide) {
            this.inGround = this.entityData.get(STUCK);
        }
        // The clients hear of the call one tick before they know the path. Until then the weapon has to stay as it is: it used to be drawn
        // as if it were still spinning through the air, for a moment.
        boolean flyingBack = this.isReturning() && this.getOwner() instanceof LivingEntity && this.flight.isReady();
        if (!flyingBack) {
            this.flight.rest(this.getYRot(), this.restingAngle(1.0F));
        }

        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }

        if (!this.level.isClientSide) {
            if (this.isAcceptibleReturnOwner() && !this.isReturning() && !HammerFlight.isTowing(this)) {
                if (this.position().distanceToSqr(this.getOwner().position()) > FARTHEST * FARTHEST) {
                    this.setReturning(true);
                    this.relaxed = false;
                }
            }
        }

        if (this.getOwner() instanceof LivingEntity owner) {
            if (!this.isAcceptibleReturnOwner() && !this.level.isClientSide && !this.relaxed && this.pickup == Pickup.ALLOWED) {
                this.pickup = Pickup.DISALLOWED;
                this.relax();
            } else if (!this.level.isClientSide && owner.isAlive() && this.pickup == Pickup.DISALLOWED) {
                this.pickup = Pickup.ALLOWED;
            } else if (flyingBack) {
                this.relaxed = false;
                this.setNoPhysics(true);
                Vec3 pathStart = this.position();
                this.setDeltaMovement(this.flight.step(owner, RETURNING_SPEED));
                if (!this.level.isClientSide) {
                    // super.tick() moves the hammer by exactly this delta, so this is the path it covers this tick.
                    Vec3 pathEnd = this.position().add(this.getDeltaMovement());
                    ReturnFlight.smashBlocks(this, owner, pathStart, pathEnd);
                    ReturnFlight.hitEntities(this, owner, pathStart, pathEnd, this.returnHitEntityIds, this::canHitEntity, this::onHitEntity);
                }
                if (this.level.isClientSide) {
                    this.shedLightningOnTheWayBack();
                }
                if (this.clientSideReturnTridentTickCount == 0) {
                    this.playSound(DRSounds.MJOLNIR_RETURN.get(), 15.0F, 1.0F);
                }

                ++this.clientSideReturnTridentTickCount;
            }
        } else if (!this.level.isClientSide && this.isReturning()) {
            this.drop(); // the owner has left the game; without a hand to fly to it would go on straight ahead, through everything
        }
        if (!flyingBack && !this.entityData.get(STUCK) && HammerFlight.isTowing(this)) {
            this.setDeltaMovement(FlightPath.towing(this.getDeltaMovement())); // whoever it pulls along slows it down
        }
        Vec3 start = this.position();
        super.tick();

        if (!this.level.isClientSide && this.flight.hasArrived() && this.getOwner() instanceof Player player) {
            this.arrive(player);
            return;
        }

        if (!this.level.isClientSide) {
            this.stopAtBlocksInTheWay(start);
            this.entityData.set(STUCK, this.inGround && !this.isNoPhysics());
        } else if (!flyingBack && this.isCrackling()) {
            this.shedLightning();
        }
        if (this.entityData.get(STUCK)) {
            // It has come to rest in a block. AbstractArrow keeps the last flight movement around, and a recall would
            // otherwise carry that on in the throw direction (through the terrain) before turning back to the owner.
            this.setDeltaMovement(Vec3.ZERO);
        }
        if (!this.level.isClientSide && !this.isReturning() && this.getDeltaMovement().lengthSqr() < 1.0E-6D) {
            // It flies without gravity, but it must not hang in the air when the block it is stuck in goes away.
            this.setNoGravity(false);
        }
    }

    /**
     * AbstractArrow looks for one obstacle per tick and then moves on by the whole step. Arrows stop or bounce at whatever they hit, but
     * the hammer flies on after smashing a block or hitting a creature, up to four blocks per tick. It went right into hard
     * ground, blast-proof blocks and walls behind a creature, and since it had never landed there, it hung in the air when it was dug out.
     *
     * @param start where the hammer was at the beginning of this tick
     */
    private void stopAtBlocksInTheWay(Vec3 start) {
        // At most twice: it may smash the first block, but it lands at the next one.
        for (int i = 0; i < 2 && !this.inGround && !this.isNoPhysics() && !this.isRemoved(); i++) {
            BlockHitResult block = this.level.clip(new ClipContext(start, this.position(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (block.getType() == HitResult.Type.MISS || ForgeEventFactory.onProjectileImpact(this, block)) {
                return;
            }
            this.setPos(start);
            this.onHit(block);
            this.setPos(this.position().add(this.getDeltaMovement()));
            this.hasImpulse = true;
        }
    }

    /**
     * Thor has caught it. Clients hear at once that an entity is gone, but a moment later that he holds his hammer: without the delay there would be
     * no hammer at all in between.
     */
    void caughtByThor() {
        this.ticksUntilGone = 3;
    }

    /**
     * A hammer thrown by Thor is only valid while that Thor is alive and still waiting for exactly this hammer. Before,
     * only a loaded, dead Thor released his hammer; one whose Thor was unloaded (or no longer waiting for it) could
     * linger in the world indefinitely.
     */
    private boolean isAbandonedThorHammer() {
        Entity owner = this.getOwner();
        if (owner instanceof ThorEntity thor) {
            return !thor.isAlive() || !this.getUUID().equals(thor.thrownMjolnirUUID);
        }
        return this.thrownByThor && this.tickCount > ORPHAN_GRACE_TICKS;
    }

    public boolean isReturning() {
        return this.entityData.get(SHOULD_RETURN);
    }

    public void setReturning(boolean returning) {
        if (returning && !this.isReturning()) {
            // The return is a new flight direction: everything may be hit and struck once more.
            this.returnHitEntityIds.clear();
            this.areaStruckEntityIds.clear();
        }
        if (returning != this.isReturning()) {
            this.flight.stop();
        }
        this.entityData.set(SHOULD_RETURN, returning);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (RETURN_PATH.equals(data) && this.flight != null) { // null while the super constructor runs
            this.flight.onSyncedPathChanged();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // On its way back every client flies the weapon by itself; the server's positions, three ticks apart, would only make it jerk.
        if (this.flight.path() == null) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    @Override
    public ReturnFlight returnFlight() {
        return this.flight;
    }

    @Override
    public float restingAngle(float partialTick) {
        return Mth.lerp(partialTick, this.xRotO, this.getXRot()) + 90.0F;
    }

    /** Bolts that stay in the air behind the flying hammer: one along its way, and a small one to the side. */
    private void shedLightning() {
        Vec3 start = new Vec3(this.xo, this.yo, this.zo);
        Vec3 movement = this.position().subtract(start);
        if (movement.lengthSqr() < 0.25D) {
            return; // it only falls down
        }
        this.level.addParticle(DRParticles.LIGHTNING_ARC.get(), start.x, start.y, start.z, movement.x, movement.y, movement.z);
        this.shedBolt(start.add(movement.scale(this.random.nextDouble())), 0.4D + 0.6D * this.random.nextDouble());
    }

    /** On its way back only a small bolt now and then. Not while it breaks loose, and not right in front of its owner's eyes. */
    private void shedLightningOnTheWayBack() {
        ReturnPath path = this.flight.path();
        if (path != null && this.flight.age() % 2 == 0 && path.time(this.flight.age()) > 0.2D && path.time(this.flight.age()) < 0.85D) {
            this.shedBolt(this.position().add(this.getDeltaMovement().scale(this.random.nextDouble())), 0.3D + 0.4D * this.random.nextDouble());
        }
    }

    private void shedBolt(Vec3 place, double length) {
        Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize().scale(length);
        this.level.addParticle(DRParticles.LIGHTNING_ARC.get(), place.x, place.y, place.z, way.x, way.y, way.z);
    }

    /** Whether it is on its way out, on the client: then bolts play around its head. Not right in front of the thrower's eyes. */
    public boolean isCrackling() {
        return this.tickCount >= 2 && !this.isReturning() && !this.entityData.get(STUCK) && !this.relaxed && this.getDeltaMovement().lengthSqr() > 0.25D;
    }

    /** It is in the owner's hand. Without room in the inventory it drops to their feet and can be picked up there. */
    private void arrive(Player owner) {
        if (this.tryPickup(owner)) {
            if (owner instanceof ServerPlayer flyer) {
                HammerFlight.caughtOnTheWay(flyer);
            }
            this.level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 0.8F);
            this.discard();
        } else {
            this.drop();
        }
    }

    /**
     * The owner, pulled along behind the hammer, grabs it out of the air or out of the block it sticks in.
     *
     * @return whether they have it now; without room in the inventory it falls down
     */
    public boolean catchBy(Player owner) {
        this.caught = true;
        this.arrive(owner);
        this.caught = false;
        return this.isRemoved();
    }

    /** Whether it has come to rest in a block, on both sides. */
    public boolean isStuck() {
        return this.entityData.get(STUCK);
    }

    /** Ends the way back where it is now. */
    private void drop() {
        this.setReturning(false);
        this.setNoPhysics(false);
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.inGround = false;
        this.hit = true; // it only falls down, it does not strike
        this.clientSideReturnTridentTickCount = 0;
    }

    private boolean isAcceptibleReturnOwner() {
        Entity owner = this.getOwner();
        // A player who went through a portal is still known as the owner, but their coordinates now belong to another
        // dimension. The hammer used to fly off towards those and got lost; it drops and waits for its owner instead.
        return owner != null && owner.isAlive() && owner.level == this.level
                && !(owner instanceof ServerPlayer && owner.isSpectator());
    }

    private void relax() {
        this.setNoGravity(false);
        this.setNoPhysics(false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.001, 0.01, 0.001));
        this.setReturning(false);
        this.hit = true; // so that it won't spawn lightnings
        this.relaxed = true;
        this.clientSideReturnTridentTickCount = 0;
        this.pickup = Pickup.DISALLOWED;
    }

    protected ItemStack getPickupItem() {
        return this.mjolnirItem.copy();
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
        Vec3 movement = this.getDeltaMovement();
        ImpactBurst.send(this.level, DRParticles.THUNDER_BURST.get(), entity.getBoundingBox().clip(this.position(), this.position().add(movement)).orElse(this.position()), movement.reverse());
        double damage = DivineRelicsCommonConfig.THROWN_MJOLNIR_DAMAGE.get();
        if (entity instanceof LivingEntity hitEntity) {
            damage += EnchantmentHelper.getDamageBonus(this.mjolnirItem, hitEntity.getMobType());
        }

        Entity owner = this.getOwner();
        float volume = 1.0F;
        this.dealtDamage = true;
        SoundEvent soundEvent = DRSounds.MJOLNIR_IMPACT.get();
        float amount = (float) damage;
        // Whoever blocks the flying hammer with a shield is still thrown back by it, whoever threw it.
        boolean hurt;
        if (entity instanceof LivingEntity livingTarget && !this.level.isClientSide) {
            if (owner instanceof ThorEntity) {
                this.hit = true;
                hurt = ThorShieldKnockback.hurtWithKnockback(livingTarget, this, ThorAttackState.MJOLNIR_THROW, 0.0D,
                        () -> livingTarget.hurt(this.getDamageSource(), amount));
            } else {
                hurt = ThorShieldKnockback.knockBackAndHurt(livingTarget, this.position(), 0.0D, strength -> {
                }, () -> livingTarget.hurt(this.getDamageSource(), amount));
            }
        } else {
            hurt = entity.hurt(this.getDamageSource(), amount);
        }
        if (hurt) {
            if (!this.level.isClientSide && this.isReturning() && entity instanceof ServerPlayer player && owner instanceof ThorEntity thor) {
                thor.onReturningMjolnirHitPlayer(player);
            }
            this.hit = true;
            Level level = this.level;
            BlockPos blockPos = entity.blockPosition();
            if (!level.isClientSide && owner instanceof LivingEntity livingEntity) {
                // The point where the hammer touches the target on its way in this tick.
                Vec3 impact = entity.getBoundingBox().inflate(0.3D).clip(this.position(), this.position().add(this.getDeltaMovement())).orElse(this.position());
                mjolnirHit(livingEntity, level, blockPos, entity, impact);
            }
            soundEvent = DRSounds.MJOLNIR_THUNDER.get();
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

        this.playSound(soundEvent, volume, 1.0F);
    }

    @Override
    public int getKnockback() {
        return 3;
    }

    private static BlockPos getRandBlockPos(BlockPos blockPos, double radius) {
        return new BlockPos(blockPos.getX() + (RAND.nextFloat() * 2 - 1) * radius, blockPos.getY(), blockPos.getZ() + (RAND.nextFloat() * 2 - 1) * radius);
    }

    /**
     * The surface above this place if it lies in the ground, or below it if it lies in the air. Without it, bolts far from the impact
     * would strike inside of a hill or in the air beside a cliff.
     */
    private static BlockPos surfaceAt(Level level, BlockPos blockPos) {
        // Only in this one direction: downwards from inside of a hill there may be a cave.
        boolean inTheAir = level.getBlockState(blockPos).getCollisionShape(level, blockPos).isEmpty() && level.getFluidState(blockPos).isEmpty();
        Direction way = inTheAir ? Direction.DOWN : Direction.UP;
        for (int distance = 0; distance <= SURFACE_SEARCH; distance++) {
            BlockPos place = blockPos.relative(way, distance);
            if (isGround(level, place)) {
                return place;
            }
        }
        return blockPos;
    }

    /** Whether this is the uppermost block of the ground, or of water. */
    private static boolean isGround(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
            return false;
        }
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getFluidState(pos).isEmpty() && level.getFluidState(above).isEmpty();
    }

    public static BlockPos getRandBlockPos(BlockPos blockPos, int x, int z, int origin) {
        return new BlockPos(blockPos.getX() + genRandSign(origin, x), blockPos.getY(), blockPos.getZ() + genRandSign(origin, z));
    }

    public static int genRandSign(int origin, int bound) {
        if (RAND.nextBoolean()) {
            return RAND.nextInt(origin, bound);
        } else {
            return -RAND.nextInt(origin, bound);
        }
    }

    public static void spawnLightning(Level level, BlockPos blockPos, Entity owner) {
        spawnLightning(level, blockPos, owner, false);
    }

    private static void spawnLightning(Level level, BlockPos blockPos, Entity owner, boolean visualOnly) {
        spawnLightning(level, blockPos, owner, visualOnly, false);
    }

    private static void spawnLightning(Level level, BlockPos blockPos, Entity owner, boolean visualOnly, boolean groundLightning) {
        LightningBolt lightningBolt = DREntitiyTypes.RELIC_LIGHTNING.get().create(level);
        BlockPos strikePos = groundLightning ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, blockPos) : blockPos;
        lightningBolt.moveTo(Vec3.atBottomCenterOf(strikePos));
        lightningBolt.setCause(owner instanceof ServerPlayer ? (ServerPlayer)owner : null);
        lightningBolt.setVisualOnly(visualOnly);
        lightningBolt.addTag(RELIC_LIGHTNING_TAG);
        level.addFreshEntity(lightningBolt);
    }

    public static void onHitLighnting(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource, double damage, double force, double strikeRadius) {
        onHitLighnting(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, null);
    }

    /**
     * Damages, knocks back and strikes with lightning every target around the hammer.
     *
     * @param alreadyStruck ids of entities that must not be struck again; the ones struck now are added to it.
     *                      {@code null} strikes every target in range.
     */
    public static void onHitLighnting(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                                      double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck) {
        onHitLighnting(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, alreadyStruck, null);
    }

    public static void onHitLighnting(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                                    double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck,
                                    @Nullable ThorAttackState thorAttack) {
        onHitLighnting(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, alreadyStruck, thorAttack, false);
    }

    public static void onHitLighnting(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                                    double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck,
                                    @Nullable ThorAttackState thorAttack, boolean groundLightning) {
        onHitLighnting(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, alreadyStruck, thorAttack, groundLightning, 0);
    }

    /** @param boltsSoFar lightning bolts this hit has already summoned; they count towards the number from the settings */
    private static void onHitLighnting(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                                       double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck,
                                       @Nullable ThorAttackState thorAttack, boolean groundLightning, int boltsSoFar) {
        boolean calibratedThorAttack = owner instanceof ThorEntity && thorAttack != null;
        List<LivingEntity> entitiesInArea =
                calibratedThorAttack ? level.getEntitiesOfClass(LivingEntity.class, hammer.getBoundingBox().inflate(strikeRadius))
                        : Motosignir.getEntitiesInArea(level, hammer.getX(), hammer.getY(), hammer.getZ(), strikeRadius);

        int targetsInArea = 0;
        List<LivingEntity> struckNow = new ArrayList<>();
        for (LivingEntity entity : entitiesInArea) {
            if (calibratedThorAttack && ThorShieldKnockback.surfaceDistance(hammer, entity) > strikeRadius) {
                continue;
            }
            if (entity != owner && !hasTeammate(owner, entity)) {
                targetsInArea++;
                if (alreadyStruck == null || alreadyStruck.add(entity.getId())) {
                    struckNow.add(entity);
                }
            }
        }

        Motosignir.hurtAndKnockbackEntites(struckNow, owner, hammer, damageSource, damage, force, strikeRadius, thorAttack);
        for (LivingEntity entity : struckNow) {
            spawnLightning(level, entity.getOnPos(), owner, calibratedThorAttack, groundLightning);
        }

        // Tops up sparse strikes (e.g. into the ground) with random bolts around the impact. Targets that were struck
        // earlier count as well, so a crowd that already got its lightning gets no random bolts instead.
        int maxLightnings = DivineRelicsCommonConfig.THROWN_MJOLNIR_LIGHNTING_COUNT.get();
        for (int i = targetsInArea + boltsSoFar; i < maxLightnings; i++) {
            BlockPos place = hammer instanceof ThrownMjolnir ? surfaceAt(level, getRandBlockPos(blockPos, THROWN_BOLT_RADIUS))
                    : getRandBlockPos(blockPos, BOLT_RADIUS);
            spawnLightning(level, place, owner, calibratedThorAttack, groundLightning);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        BlockPos blockPos = blockHitResult.getBlockPos();
        Vec3 prevMovement = this.getDeltaMovement();
        if (this.tickCount > this.lastBlockBurst + 2) { // smashing one block and landing at the next is one blow
            this.lastBlockBurst = this.tickCount;
            ImpactBurst.send(this.level, DRParticles.THUNDER_BURST.get(), blockHitResult.getLocation(), Vec3.atLowerCornerOf(blockHitResult.getDirection().getNormal()));
        }
        // From the middle of the block, not from its corner: that shifted every crater towards the north-west and further down.
        Vec3 position = Vec3.atCenterOf(blockPos);
        Level level = this.level;

        this.level.playSound(null, this.getX(), this.getY(), this.getZ(), DRSounds.MJOLNIR_IMPACT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);

        if (!level.isClientSide) {
            boolean isBedrock = level.getBlockState(blockPos).getBlock() == Blocks.BEDROCK;
            boolean isObsidian = level.getBlockState(blockPos).getBlock() == Blocks.OBSIDIAN;
            Entity owner = this.getOwner();

            if (owner instanceof LivingEntity livingEntity && !this.hit && !isBedrock) {
                // Players always break blocks; mobs (Thor) follow the mobGriefing game rule like vanilla mobs do.
                boolean canGrief = livingEntity instanceof Player || ForgeEventFactory.getMobGriefingEvent(level, livingEntity);
                if (isObsidian && canGrief) {
                    level.destroyBlock(blockPos, false);
                }
                mjolnirHit(livingEntity, level, blockPos, null, blockHitResult.getLocation());
                level.explode(null, this.getDamageSource(), null, position.x, position.y, position.z, 2f, false,
                        canGrief ? Explosion.BlockInteraction.DESTROY : Explosion.BlockInteraction.NONE);
                this.setDeltaMovement(prevMovement.scale(0.8f));
            } else {
                // Also without an owner (the thrower logged out): the hammer used to ignore the block completely then,
                // and flew on through walls and terrain for hundreds of blocks.
                this.setNoGravity(false);
                super.onHitBlock(blockHitResult);
                if (owner instanceof LivingEntity livingEntity && !this.hit) {
                    mjolnirHit(livingEntity, level, blockPos, null, blockHitResult.getLocation());
                }
            }
            this.hit = true;
        }
        this.setSoundEvent(DRSounds.MJOLNIR_IMPACT.get());
    }

    /**
     * @param directTarget the entity that was hit, or {@code null} for a block impact
     * @param impact       where exactly the hammer hit; the strike spreads from there
     */
    private void mjolnirHit(LivingEntity owner, Level level, BlockPos blockPos, @Nullable Entity directTarget, Vec3 impact) {
        // A living target gets its bolt from the area strike below, like everything around it, not a second one here.
        boolean struckAlready = false;
        if (owner instanceof ThorEntity) {
            // A direct hit already received its calibrated damage/launch; the surrounding strike must not stack on it.
            if (directTarget == null || this.areaStruckEntityIds.add(directTarget.getId())) {
                spawnLightning(level, blockPos, owner, true);
                struckAlready = !(directTarget instanceof LivingEntity); // a living target is counted by the strike itself
            }
        } else if (!(directTarget instanceof LivingEntity) && (directTarget == null || this.areaStruckEntityIds.add(directTarget.getId()))) {
            ThrownMjolnir.spawnLightning(level, blockPos, owner);
            struckAlready = true;
        }
        // A flying hammer covers up to four blocks per tick, and its position is still the one from before this step. The strike has to
        // spread from the point of impact instead, or it does not reach whoever stands behind the target.
        Vec3 beforeThisStep = this.position();
        this.setPos(impact);
        onHitLighnting(level, this, blockPos, owner, this.getDamageSource(), STRIKE_DAMAGE, STRIKE_FORCE, STRIKE_RADIUS,
                this.areaStruckEntityIds, owner instanceof ThorEntity ? ThorAttackState.MJOLNIR_THROW : null, false, struckAlready ? 1 : 0);
        this.setPos(beforeThisStep);
        if (owner instanceof Player player) {
            player.getCooldowns().addCooldown(this.mjolnirItem.getItem(), COOLDOWN);
        }
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    public boolean isChanneling() {
        return EnchantmentHelper.hasChanneling(this.mjolnirItem);
    }

    protected boolean tryPickup(Player player) {
        if ((this.isReturning() || this.caught) && this.pickup != Pickup.CREATIVE_ONLY ? ReturnFlight.putIntoHand(player, this.getPickupItem())
                : super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem())) {
            player.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).ifPresent(binding -> {
                binding.removeMjolnir(this.getUUID().toString());
            });
            return true;
        }
        return false;
//        return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
    }

    public void shootMjolnirAtTarget(LivingEntity shooter, LivingEntity target) {
        this.shootMjolnirAt(shooter, target.position().add(0, target.getEyeHeight() / 1.5f, 0));
    }

    public void shootMjolnirAt(LivingEntity shooter, Vec3 targetPos) {
        Vec3 startPos = shooter.position().add(0, shooter.getEyeHeight() / 1.5f, 0);

        Vec3 direction = targetPos.subtract(startPos).normalize();

        this.setPos(startPos.x, startPos.y, startPos.z);
        this.shoot(direction.x, direction.y, direction.z, 3.8F, 0);
    }

    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return DRSounds.MJOLNIR_IMPACT.get();
    }

    public void playerTouch(Player p_37580_) {
        if (this.isReturning()) {
            return; // it flies all the way into the hand
        }
        // An owner who is offline or in another dimension cannot be found, so "no owner" does not mean that the hammer is free: the
        // item itself remembers whom it is loyal to. Thor's hammer is never up for grabs either, even while Thor is not loaded.
        if (this.ownedBy(p_37580_) || this.getOwner() == null && !this.thrownByThor && DREvents.ForgeEvents.getOwner(this.mjolnirItem).isEmpty()) {
            super.playerTouch(p_37580_);
        }
    }

    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Mjolnir", 10)) {
            this.mjolnirItem = ItemStack.of(tag.getCompound("Mjolnir"));
        }

        this.entityData.set(STUCK, this.inGround && !this.isNoPhysics());
        this.dealtDamage = tag.getBoolean("DealtDamage");
        this.hit = tag.getBoolean("thisHit");
        this.setReturning(tag.getBoolean("Returning"));
        this.thrownByThor = tag.getBoolean("ThrownByThor");
    }

    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Mjolnir", this.mjolnirItem.save(new CompoundTag()));
        tag.putBoolean("DealtDamage", this.dealtDamage);
        tag.putBoolean("thisHit", this.hit);
        tag.putBoolean("Returning", this.isReturning());
        tag.putBoolean("ThrownByThor", this.thrownByThor);
    }

    /**
     * Only hammers thrown in creative mode disappear after a while. DISALLOWED just means that the owner is dead right now
     * (see {@link #relax}); those used to count down as well, so a minute on the death screen deleted the hammer for good.
     */
    public void tickDespawn() {
        if (this.pickup == Pickup.CREATIVE_ONLY) {
            super.tickDespawn();
        }
    }

    protected float getWaterInertia() {
        return 0.99F;
    }

    public boolean shouldRender(double p_37588_, double p_37589_, double p_37590_) {
        return true;
    }

    static {
        ID_FOIL = SynchedEntityData.defineId(ThrownMjolnir.class, EntityDataSerializers.BOOLEAN);
        SHOULD_RETURN = SynchedEntityData.defineId(ThrownMjolnir.class, EntityDataSerializers.BOOLEAN);
        STUCK = SynchedEntityData.defineId(ThrownMjolnir.class, EntityDataSerializers.BOOLEAN);
        RETURN_PATH = SynchedEntityData.defineId(ThrownMjolnir.class, EntityDataSerializers.COMPOUND_TAG);
    }

    public static ThrownMjolnir create(EntityType<? extends ThrownMjolnir> type, Level level) {
        return new ThrownMjolnir(type, level);
    }

    public boolean hasHit() {
        return this.hit;
    }
}
