package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.bounce.Bounce;
import com.deriys.divinerelics.bounce.HammerBounce;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.sound.Surface;
import com.deriys.divinerelics.util.ImpactBurst;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.deriys.divinerelics.recall.ReturnPath;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.flight.FlightPath;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.thor.ThorSounds;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

public class ThrownMjolnir extends ReturningWeapon {
    private boolean hit;
    /** Its owner, pulled along behind it, has got hold of it. */
    private boolean caught;
    /** The age of the hammer when it last hit a block, in ticks. */
    private int lastBlockBurst = -10;
    /** Client: so many blocks behind the server it may be on its way out, two ticks and a bit more. */
    private static final double BEHIND = 10.0D;
    /** Client: where it has hit a block that it will bounce off, as soon as the server has said how. */
    @Nullable
    private Vec3 atTheBlock;
    /** Client: where the server said it was while it still flew there by itself. */
    @Nullable
    private Vec3 placeOnTheServer;
    private static final double STRIKE_DAMAGE = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_DAMAGE.get();
    private static final int COOLDOWN = DivineRelicsCommonConfig.MJOLNIR_THROW_COOLDOWN.get();
    private static final double STRIKE_RADIUS = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_RADIUS.get();
    private static final double STRIKE_FORCE = DivineRelicsCommonConfig.THROWN_MJOLNIR_STRIKE_FORCE.get();
    private static final double RETURNING_SPEED = DivineRelicsCommonConfig.THROWN_MJOLNIR_RETURNING_SPEED.get();
    /** In which tick after the call it sets off: when the snap, with which its sound begins, is over. */
    public static final int AFTER_THE_SNAP = 5;
    /** Server: its owner has called it, and it sets off in so many ticks. */
    private int ticksUntilItSetsOff;
    /** Server: its sound began with the call. */
    private boolean heard;
    /** Server: Thor has caught it, and it is gone after this many more ticks. */
    private int ticksUntilGone;
    /** Set for hammers thrown by Thor, so orphans (Thor unloaded or gone) can be cleaned up instead of lingering. */
    private boolean thrownByThor = false;
    /** Grace period before a Thor hammer without a resolvable owner is removed (the owner may load a bit later). */
    private static final int ORPHAN_GRACE_TICKS = 100;
    /**
     * Entities that already took the area strike (lightning, area damage, knockback) in the current flight direction;
     * each one takes it at most once per direction. Otherwise every hit would strike all mobs in range again, and flying
     * through a crowd would spawn thousands of lightning bolts. Each bolt checks every entity around it, other bolts
     * included, for vanilla advancements, which freezes the server until it runs out of memory.
     */
    private final IntOpenHashSet areaStruckEntityIds = new IntOpenHashSet();

    public ThrownMjolnir(EntityType<? extends ThrownMjolnir> entityType, Level level) {
        super(entityType, level, new ItemStack(DRItems.MJOLNIR.get()));
    }

    public ThrownMjolnir(Level level, LivingEntity owner, ItemStack stack) {
        super(DREntityTypes.THROWN_MJOLNIR.get(), level, owner, stack);
        this.thrownByThor = owner instanceof ThorEntity;
    }

    @Override
    public void tick() {
        if (this.isOver()) {
            this.discard();
            return;
        }
        if (this.ticksUntilItSetsOff > 0 && --this.ticksUntilItSetsOff == 0) {
            this.setOff();
        }
        if (this.level.isClientSide) {
            this.listenToTheServer();
        } else if (this.bounce.hasLanded() && !this.inGround) {
            this.bounce.cancel(); // the ground it stood on is gone
        }
        boolean flyingBack = this.isFlyingBack();
        if (flyingBack) {
            this.bounce.stop();
        } else if (!this.bounce.isFlying()) {
            this.flight.rest(this.getYRot(), this.restingAngle(1.0F));
            this.bounce.rest(0.0F, 0.0F);
        }

        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }

        this.tickWayBack(flyingBack);
        if (!flyingBack && !this.isStuck() && HammerFlight.isTowing(this)) {
            this.setDeltaMovement(FlightPath.towing(this.getDeltaMovement())); // whoever it pulls along slows it down
        }
        Vec3 start = this.position();
        boolean bouncing = this.tickBounce(flyingBack);
        super.tick();
        if (bouncing) {
            WeaponPose pose = this.afterBouncing();
            this.setXRot(pose.angle() - 90.0F);
            this.xRotO = this.getXRot();
            this.yRotO = this.getYRot();
        } else if (this.atTheBlock != null) {
            this.setPos(this.atTheBlock);
        }

        if (this.arriveWhenThere()) {
            return;
        }

        if (this.level.isClientSide) {
            this.tickSounds();
        }
        if (!this.level.isClientSide) {
            this.stopAtBlocksInTheWay(start);
            this.syncStuck();
        } else if (!flyingBack && this.isCrackling()) {
            this.shedLightning();
        } else if (bouncing) {
            this.shedInTheFall();
        }
        this.comeToRest();
    }

    /** Whether there is no hammer here any more: Thor has caught it, or nobody waits for it. */
    private boolean isOver() {
        if (this.ticksUntilGone > 0) {
            return --this.ticksUntilGone == 0;
        }
        return !this.level.isClientSide && this.isAbandonedThorHammer();
    }

    /** Client: where it sticks is up to the server, and so is whether it does. */
    private void listenToTheServer() {
        if (this.isStuck() && this.placeOnTheServer != null) {
            this.setPos(this.placeOnTheServer);
        }
        this.placeOnTheServer = null;
        this.atTheBlock = null;
        this.inGround = this.isStuck() || this.bounce.hasLanded();
    }

    private void comeToRest() {
        if (this.isStuck()) {
            // AbstractArrow keeps the last flight movement around, and a recall would otherwise carry that on in the throw
            // direction (through the terrain) before turning back to the owner.
            this.setDeltaMovement(Vec3.ZERO);
        }
        if (!this.level.isClientSide && !this.isReturning() && this.getDeltaMovement().lengthSqr() < 1.0E-6D) {
            // It flies without gravity, but it must not hang in the air when the block it is stuck in goes away.
            this.setNoGravity(false);
        }
    }

    /**
     * AbstractArrow looks for one obstacle per tick and then moves on by the whole step. Arrows stop or bounce at whatever they hit, but
     * the hammer flies on after smashing a block or hitting a creature, up to four blocks per tick. Without this it would go right into hard
     * ground, blast-proof blocks and walls behind a creature, and since it had never landed there, hang in the air when it is dug out.
     *
     * @param start where the hammer was at the beginning of this tick
     */
    private void stopAtBlocksInTheWay(Vec3 start) {
        // At most twice: it may smash the first block, but it lands at the next one, or bounces off at once.
        for (int i = 0; i < 2 && !this.inGround && !this.isNoPhysics() && !this.isRemoved() && !this.bounce.isFlying(); i++) {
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
    public void caughtByThor() {
        this.ticksUntilGone = 3;
    }

    /**
     * A hammer thrown by Thor is only valid while that Thor is alive, or beaten but still there, and still waiting for exactly this hammer. Any
     * other, for example one whose Thor is not loaded, would linger in the world for ever.
     */
    private boolean isAbandonedThorHammer() {
        Entity owner = this.getOwner();
        if (owner instanceof ThorEntity thor) {
            return !thor.isAlive() && !thor.defeat().isWaitingForMjolnir() || !thor.hammer().isThrown(this);
        }
        return this.thrownByThor && this.tickCount > ORPHAN_GRACE_TICKS;
    }

    @Override
    public float restingAngle(float partialTick) {
        return Mth.lerp(partialTick, this.xRotO, this.getXRot()) + 90.0F;
    }

    @Override
    protected String savedAs() {
        return "Mjolnir";
    }

    /** It comes off exactly where the server says. Until then it flies there. */
    @Override
    public Bounce loadBounce(CompoundTag tag, @Nullable WeaponPose start) {
        return HammerBounce.load(tag);
    }

    /**
     * Whether it bounces off a block it hits now. Not once it only falls down, and not while it pulls its owner along: then it sticks, and they
     * climb up there. Thor's hammer never does.
     */
    private boolean bouncesOff() {
        return this.isNoGravity() && !this.isReturning() && !this.thrownByThor && !(this.getOwner() instanceof ThorEntity) && !HammerFlight.isTowing(this);
    }

    /** @param movement how it flew when it hit the block */
    private void bounceOff(BlockHitResult hit, Vec3 movement) {
        this.setNoGravity(false); // without a way for it, or without the ground at its end, it falls down, or sticks where it is
        double left = 1.0D - Math.min(1.0D, this.position().distanceTo(hit.getLocation()) / Math.max(1.0E-6D, movement.length()));
        this.setPos(hit.getLocation());
        this.setDeltaMovement(movement.scale(0.001D)); // still enough to know in which direction it was thrown
        boolean hole = this.level.getBlockState(hit.getBlockPos()).getCollisionShape(this.level, hit.getBlockPos()).isEmpty();
        WeaponPose start = new WeaponPose(this.position(), this.getYRot(), 0.0F, this.restingAngle(1.0F), 0.0F);
        this.bounce.begin(HammerBounce.choose(this, start, hit.getDirection(), hole, this.random), movement, left);
    }

    /** The hammer comes down after a bounce. What one sees of that is up to the clients, so that it happens when they see it land. */
    @Override
    protected void stickInTheGround(BlockHitResult ground, WeaponPose pose) {
        super.stickInTheGround(ground, pose);
        for (int i = 0; i < 4 && !this.level.noCollision(new AABB(this.position(), this.position()).inflate(0.01D)); i++) {
            this.setPos(this.getX(), Math.floor(this.getY()) + 1.0D + HammerBounce.STANDING, this.getZ()); // the place was taken on its way down
        }
        if (this.level.isClientSide) {
            Vec3 place = ground.getLocation();
            this.level.addParticle(DRParticles.HAMMER_THUD.get(), place.x, place.y, place.z, 0.0D, 0.0D, 0.0D);
        }
    }

    /**
     * When the hammer hits a block, a client first hears where it is now, and only then that it bounces off. Put there at once, it would skip the
     * last blocks before the hit, so on the way out it goes there by itself.
     */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (this.bounce.isKnown()) {
            return;
        }
        Vec3 place = new Vec3(x, y, z);
        boolean flownOn = this.atTheBlock != null && place.subtract(this.atTheBlock).dot(this.getDeltaMovement()) > 0.0D; // there was no block for it on the server
        this.placeOnTheServer = null;
        if (this.bouncesOff() && !this.isStuck() && !flownOn && this.position().distanceTo(place) < BEHIND) {
            this.placeOnTheServer = place;
        } else {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    /** Thor, who has thrown it, is beaten. Until he calls it for the last time it lies where it is, and it harms nobody any more. */
    private boolean isThorBeaten() {
        return this.getOwner() instanceof ThorEntity thor && thor.isDeadOrDying();
    }

    /** Wherever it is on its way, it falls down there. */
    public void fallDown() {
        Vec3 movement = this.getDeltaMovement();
        this.relax();
        this.setDeltaMovement(movement.multiply(0.25D, 0.0D, 0.25D));
        this.hasImpulse = true;
    }

    @Override
    protected boolean canHitEntity(@NotNull Entity target) {
        return !this.isThorBeaten() && super.canHitEntity(target);
    }

    @Override
    protected void smashBlocksOnTheWayBack(LivingEntity owner, Vec3 from, Vec3 to) {
        if (!this.isThorBeaten()) {
            super.smashBlocksOnTheWayBack(owner, from, to);
        }
    }

    /** It is in the hand of a beaten Thor exactly when he reaches for it, however far it has flown. */
    @Override
    protected double returningSpeed() {
        return this.isThorBeaten() && this.getOwner() instanceof ThorEntity thor ? ReturnPath.speed(this.position().distanceTo(ReturnFlight.hand(thor, 1.0F)), thor.defeat().ticksUntilCatch()) : RETURNING_SPEED;
    }

    @Override
    protected SoundEvent returningSound() {
        return DRSounds.MJOLNIR_RETURN.get();
    }

    @Override
    protected SoundEvent callSound() {
        return RelicSound.MJOLNIR_CALL.get();
    }

    /** Whoever fights Thor hears his snap from everywhere. */
    @Override
    protected float callVolume() {
        return this.getOwner() instanceof ThorEntity ? ThorSounds.VOICE : super.callVolume();
    }

    @Override
    protected SoundEvent looseSound() {
        return RelicSound.MJOLNIR_LOOSE.get();
    }

    @Override
    protected SoundEvent breakSound() {
        return RelicSound.MJOLNIR_BREAK.get();
    }

    @Override
    public void setReturning(boolean returning) {
        if (returning && !this.isReturning()) {
            this.areaStruckEntityIds.clear(); // the return is a new flight direction: everything may be struck once more
        }
        super.setReturning(returning);
    }

    /**
     * Its owner calls it with a snap. That is heard at once; the hammer goes on as before until the snap is over, and only then flies back. Only in the
     * fight against Thor it turns back at once: it would fly on through whoever it has hit, and hit those who stand farther behind.
     */
    @Override
    public void call() {
        if (this.getOwner() instanceof ThorEntity && !this.isThorBeaten()) {
            super.call();
        } else if (!this.isCalled()) {
            this.ticksUntilItSetsOff = AFTER_THE_SNAP;
            this.heard = true;
            super.playReturning();
            this.playCall();
        }
    }

    @Override
    protected void playReturning() {
        if (!this.heard) {
            super.playReturning(); // it has set off without waiting
        }
        this.heard = false;
    }

    @Override
    public boolean isCalled() {
        return super.isCalled() || this.ticksUntilItSetsOff > 0;
    }

    /** Nothing is left of a call: the next one is heard again. */
    private void forgetCall() {
        this.ticksUntilItSetsOff = 0;
        this.heard = false;
    }

    /** Whoever has called it, or is pulled along by it, gets it into the hand, and not into some pocket because they have run into it before. */
    @Override
    public void playerTouch(Player player) {
        if (!this.isCalled() && !HammerFlight.isTowing(this)) {
            super.playerTouch(player);
        }
    }

    /** Not while it pulls its owner along. */
    @Override
    protected boolean staysOut() {
        return HammerFlight.isTowing(this);
    }

    @Override
    protected boolean goesIntoTheHand() {
        return super.goesIntoTheHand() || this.caught;
    }

    /** Thor's hammer is never up for grabs, even while Thor is not loaded. */
    @Override
    protected boolean isFree() {
        return !this.thrownByThor && super.isFree();
    }

    @Override
    protected void forgetThrow(Player owner) {
        owner.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).ifPresent(binding -> binding.remove(this.getUUID().toString()));
    }

    @Override
    protected void onCaught(Player owner) {
        if (owner instanceof ServerPlayer flyer) {
            HammerFlight.caughtOnTheWay(flyer);
        }
        this.level.playSound(null, this.getX(), this.getY(), this.getZ(), RelicSound.MJOLNIR_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    protected void drop() {
        super.drop();
        this.forgetCall();
        this.hit = true; // it only falls down, it does not strike
    }

    @Override
    protected void relax() {
        super.relax();
        this.forgetCall();
        this.hit = true; // so that it won't spawn lightnings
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

    /** While it falls after a bounce, it leaves a bolt along its way behind, too. */
    private void shedInTheFall() {
        if (this.bounce.isShown() && this.bounce.path() instanceof HammerBounce way && way.isFalling(this.bounce.time(1.0F))) {
            Vec3 start = this.bounce.pose(0.0F).position();
            Vec3 movement = this.bounce.pose(1.0F).position().subtract(start);
            this.level.addParticle(DRParticles.LIGHTNING_ARC.get(), start.x, start.y, start.z, movement.x, movement.y, movement.z);
            this.shedBolt(start.add(movement.scale(this.random.nextDouble())), 0.4D + 0.4D * this.random.nextDouble());
        }
    }

    /** On its way back only a small bolt now and then. Not while it breaks loose, and not right in front of its owner's eyes. */
    @Override
    protected void shedOnTheWayBack() {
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
        return this.tickCount >= 2 && !this.isReturning() && !this.isStuck() && !this.relaxed && !this.bounce.isShown() && this.getDeltaMovement().lengthSqr() > 0.25D;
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

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        Entity entity = hitResult.getEntity();
        Vec3 movement = this.getDeltaMovement();
        ImpactBurst.send(this.level, DRParticles.THUNDER_BURST.get(), entity.getBoundingBox().clip(this.position(), this.position().add(movement)).orElse(this.position()), movement.reverse());
        double damage = DivineRelicsCommonConfig.THROWN_MJOLNIR_DAMAGE.get();
        if (BladesTargets.whole(entity) instanceof LivingEntity hitEntity) {
            damage += EnchantmentHelper.getDamageBonus(this.weapon, hitEntity.getMobType());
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
                hurt = ThorShieldKnockback.knockBackAndHurt(livingTarget, this.position(), () -> {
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
            if (BladesTargets.whole(entity) instanceof LivingEntity livingEntityHit) {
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

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        if (this.bounce.hasLanded() || this.isThorBeaten()) {
            this.land(blockHitResult, RelicSound.MJOLNIR_LAND.get()); // it only comes down, that is no second blow
            return;
        }
        Vec3 prevMovement = this.getDeltaMovement();
        boolean bounces = this.bouncesOff();
        if (this.tickCount > this.lastBlockBurst + 2) { // smashing one block and landing at the next is one blow
            this.lastBlockBurst = this.tickCount;
            ImpactBurst.send(this.level, DRParticles.THUNDER_BURST.get(), blockHitResult.getLocation(), Vec3.atLowerCornerOf(blockHitResult.getDirection().getNormal()));
        }
        this.level.playSound(null, this.getX(), this.getY(), this.getZ(), blowOn(Surface.of(blockHitResult.getDirection())), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (!this.level.isClientSide) {
            this.strikeBlock(blockHitResult, prevMovement, bounces);
        } else if (bounces) {
            this.atTheBlock = blockHitResult.getLocation();
        }
        this.setSoundEvent(DRSounds.MJOLNIR_IMPACT.get());
    }

    private static SoundEvent blowOn(Surface surface) {
        return switch (surface) {
            case CEILING -> RelicSound.MJOLNIR_HIT_CEILING.get();
            case WALL -> RelicSound.MJOLNIR_HIT_WALL.get();
            default -> DRSounds.MJOLNIR_IMPACT.get();
        };
    }

    /** Server: its first blow smashes what it hits. After that, and on bedrock, it only comes to rest there, or bounces off. */
    private void strikeBlock(BlockHitResult hit, Vec3 movement, boolean bounces) {
        BlockPos place = hit.getBlockPos();
        Block block = this.level.getBlockState(place).getBlock();
        LivingEntity owner = this.getOwner() instanceof LivingEntity thrower ? thrower : null;
        boolean strikes = owner != null && !this.hit;
        if (strikes && block != Blocks.BEDROCK) {
            this.smash(hit, owner, bounces);
            this.setDeltaMovement(movement.scale(0.8f));
        } else {
            if (!bounces) {
                // Also without an owner (the thrower logged out), or it would fly on through walls and terrain for hundreds of blocks.
                this.setNoGravity(false);
                super.onHitBlock(hit);
            }
            if (strikes) {
                mjolnirHit(owner, this.level, place, null, hit.getLocation());
            }
        }
        this.hit = true;
        if (bounces) {
            this.bounceOff(hit, movement);
        }
    }

    private void smash(BlockHitResult hit, LivingEntity owner, boolean bounces) {
        BlockPos place = hit.getBlockPos();
        // Players always break blocks; mobs (Thor) follow the mobGriefing game rule like vanilla mobs do.
        boolean canGrief = owner instanceof Player || ForgeEventFactory.getMobGriefingEvent(this.level, owner);
        if (canGrief && this.level.getBlockState(place).getBlock() == Blocks.OBSIDIAN) {
            this.level.destroyBlock(place, false);
        }
        if (!bounces) {
            this.playSound(this.breakSound(), 1.0F, 1.0F); // it flies on
        }
        mjolnirHit(owner, this.level, place, null, hit.getLocation());
        // From the middle of the block, not from its corner: there every crater would lie too far north-west and too deep.
        Vec3 middle = Vec3.atCenterOf(place);
        this.level.explode(null, this.getDamageSource(), null, middle.x, middle.y, middle.z, 2f, false,
                canGrief ? Explosion.BlockInteraction.DESTROY : Explosion.BlockInteraction.NONE);
    }

    /**
     * @param directTarget the entity that was hit, or {@code null} for a block impact
     * @param impact       where exactly the hammer hit; the strike spreads from there
     */
    private void mjolnirHit(LivingEntity owner, Level level, BlockPos blockPos, @Nullable Entity directTarget, Vec3 impact) {
        if (!(owner instanceof ThorEntity)) {
            level.playSound(null, impact.x, impact.y, impact.z, RelicSound.MJOLNIR_BOLTS.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        // A living target gets its bolt from the area strike below, like everything around it, not a second one here.
        boolean struckAlready = false;
        if (owner instanceof ThorEntity) {
            // A direct hit already received its calibrated damage/launch; the surrounding strike must not stack on it.
            if (directTarget == null || this.areaStruckEntityIds.add(directTarget.getId())) {
                LightningStrike.bolt(level, blockPos, owner, true);
                struckAlready = !(directTarget instanceof LivingEntity); // a living target is counted by the strike itself
            }
        } else if (!(directTarget instanceof LivingEntity) && (directTarget == null || this.areaStruckEntityIds.add(directTarget.getId()))) {
            LightningStrike.bolt(level, blockPos, owner);
            struckAlready = true;
        }
        // A flying hammer covers up to four blocks per tick, and its position is still the one from before this step. The strike has to
        // spread from the point of impact instead, or it does not reach whoever stands behind the target.
        Vec3 beforeThisStep = this.position();
        this.setPos(impact);
        LightningStrike.strike(level, this, blockPos, owner, this.getDamageSource(), STRIKE_DAMAGE, STRIKE_FORCE, STRIKE_RADIUS,
                this.areaStruckEntityIds, owner instanceof ThorEntity ? ThorAttackState.MJOLNIR_THROW : null, false, struckAlready ? 1 : 0);
        this.setPos(beforeThisStep);
        if (owner instanceof Player player) {
            player.getCooldowns().addCooldown(this.weapon.getItem(), COOLDOWN);
        }
    }

    public void shootMjolnirAt(LivingEntity shooter, Vec3 targetPos) {
        Vec3 startPos = shooter.position().add(0, shooter.getEyeHeight() / 1.5f, 0);

        Vec3 direction = targetPos.subtract(startPos).normalize();

        this.setPos(startPos.x, startPos.y, startPos.z);
        this.shoot(direction.x, direction.y, direction.z, 3.8F, 0);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return DRSounds.MJOLNIR_IMPACT.get();
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.syncStuck();
        this.hit = tag.getBoolean("thisHit");
        this.setReturning(tag.getBoolean("Returning"));
        this.thrownByThor = tag.getBoolean("ThrownByThor");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("thisHit", this.hit);
        tag.putBoolean("Returning", this.isCalled()); // a call is not forgotten, even if it has not set off yet
        tag.putBoolean("ThrownByThor", this.thrownByThor);
    }

    public static ThrownMjolnir create(EntityType<? extends ThrownMjolnir> type, Level level) {
        return new ThrownMjolnir(type, level);
    }

    public boolean hasHit() {
        return this.hit;
    }
}
