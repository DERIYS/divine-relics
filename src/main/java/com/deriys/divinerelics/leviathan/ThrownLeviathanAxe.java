package com.deriys.divinerelics.leviathan;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.bounce.AxeBounce;
import com.deriys.divinerelics.bounce.Bounce;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.client.ice.AxeFrost;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.sound.Surface;
import com.deriys.divinerelics.util.ImpactBurst;
import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.LeviathanAxe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

public class ThrownLeviathanAxe extends ReturningWeapon {
    /** Whether it was charged when it was thrown: then it freezes whom it hits, see {@link IceGrip}. */
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.BOOLEAN);
    /** Whom it has frozen, and how that ends. */
    private static final EntityDataAccessor<CompoundTag> ICE = SynchedEntityData.defineId(ThrownLeviathanAxe.class, EntityDataSerializers.COMPOUND_TAG);
    private static final double RETURNING_SPEED = DivineRelicsCommonConfig.THROWN_LEVIATHAN_RETURNING_SPEED.get();
    /** How far ahead a client looks for somebody in the way of the axe, in ticks. */
    private static final int LOOK_AHEAD = 3;
    /** Degrees per tick on the way out, and when it falls down after a hit without anything to bounce to. */
    private static final float THROWN_SPIN = -75.0F;
    private static final float FALLING_SPIN = -30.0F;
    private final int cooldown = DivineRelicsCommonConfig.LEVIATHAN_AXE_THROW_COOLDOWN.get();
    private final IceGrip ice = new IceGrip(this, ICE);
    /** Client: the cold it has about it when it was charged. */
    @Nullable
    private Object frost;
    public boolean isOnGround;
    /** How far it has turned in the air, now and one tick ago, in degrees. */
    private float spin;
    private float spinO;
    private int ticksSinceHit;
    /** The block its head was stuck in when it was called back, if there was one. */
    @Nullable
    private BlockPos headIn;

    public ThrownLeviathanAxe(EntityType<? extends ThrownLeviathanAxe> entityType, Level level) {
        super(entityType, level, new ItemStack(DRItems.LEVIATHAN_AXE.get()));
    }

    public ThrownLeviathanAxe(Level level, LivingEntity owner, ItemStack stack) {
        super(DREntityTypes.THROWN_LEVIATHAN.get(), level, owner, stack);
    }

    @Override
    public void tick() {
        boolean inTheIce = this.ice.tick();
        boolean flyingBack = this.isFlyingBack();
        if (inTheIce && !flyingBack) {
            this.restInTheIce();
            return;
        }
        if (flyingBack) {
            this.bounce.stop();
        } else if (!this.bounce.isFlying()) {
            this.turnInTheAir();
            this.flight.rest(this.getYRot(), this.restingAngle(1.0F));
            this.bounce.rest(0.0F, 0.0F);
        }
        if (this.level.isClientSide && this.isStuck()) {
            this.inGround = true;
        }
        if (this.inGroundTime > 0) {
            this.isOnGround = true;
            this.dealtDamage = true;
        }

        this.tickWayBack(flyingBack);
        boolean bouncing = this.tickBounce(flyingBack);
        super.tick();
        if (bouncing) {
            boolean shown = this.bounce.isShown();
            WeaponPose pose = this.afterBouncing();
            if (shown) {
                this.spin = this.spinO = pose.angle();
            }
        }

        if (this.arriveWhenThere()) {
            return;
        }

        if (this.level.isClientSide) {
            this.tickSounds();
            this.tickFrost();
        }
        if (!this.level.isClientSide) {
            this.syncStuck();
        } else if (!flyingBack && !this.bounce.isShown() && !this.inGround) {
            this.shedFrost();
        }
        if (this.inGround && !this.isNoPhysics()) {
            // It has come to rest in a block. AbstractArrow keeps the last flight movement around, and a recall would
            // otherwise carry that on in the throw direction (through the terrain) before turning back to the owner.
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    // ---------------------------------------------------------------- charged: in somebody it has frozen

    public boolean isCharged() {
        return this.entityData.get(CHARGED);
    }

    public void setCharged(boolean charged) {
        this.entityData.set(CHARGED, charged);
    }

    public IceGrip ice() {
        return this.ice;
    }

    /** One tick in somebody else's ice: it moves with them, and nothing can happen to it. */
    private void restInTheIce() {
        this.baseTick();
        this.tickWayBack(false);
        if (this.level.isClientSide) {
            this.tickSounds();
            this.tickFrost();
        }
    }

    private void tickFrost() {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> this.frost = AxeFrost.tick(this, this.frost));
    }

    @Nullable
    public Object frost() {
        return this.frost;
    }

    void stickIn(WeaponPose pose) {
        this.dealtDamage = true;
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(pose.position());
        this.setYRot(pose.yaw());
        this.spinO = this.spin;
        this.spin = pose.angle();
        this.flight.rest(pose.yaw(), pose.angle());
        this.bounce.rest(0.0F, 0.0F);
    }

    /** The ice around it is gone, and nobody has called it: it drops to the ground. */
    void dropOut() {
        if (!this.isReturning()) {
            this.bounce.begin(AxeBounce.drop(this, new WeaponPose(this.position(), this.getYRot(), 0.0F, this.spin, 0.0F), this.random), Vec3.ZERO, 0.0D);
        }
    }

    @Override
    protected void setOff() {
        super.setOff();
        this.ice.onCalled();
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (this.level.isClientSide) {
            this.ice.forget();
        } else {
            this.ice.letGo();
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CHARGED, false);
        this.entityData.define(ICE, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (ICE.equals(data) && this.ice != null) { // null while the super constructor runs
            this.ice.onSyncedDataChanged();
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setCharged(tag.getBoolean("Charged"));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Charged", this.isCharged());
    }

    @Override
    protected String savedAs() {
        return "Leviathan";
    }

    @Override
    protected double returningSpeed() {
        return RETURNING_SPEED;
    }

    @Override
    protected SoundEvent returningSound() {
        return DRSounds.LEVIATHAN_AXE_RETURN.get();
    }

    @Override
    protected SoundEvent callSound() {
        return RelicSound.LEVIATHAN_CALL.get();
    }

    @Override
    protected SoundEvent looseSound() {
        return RelicSound.LEVIATHAN_LOOSE.get();
    }

    @Override
    protected SoundEvent breakSound() {
        return RelicSound.LEVIATHAN_BREAK.get();
    }

    /** 128 blocks, as far as one hears a trident. How loud it is: 8 times the 0.04375 in sounds.json, which is 0.35. */
    @Override
    protected float returningVolume() {
        return 8.0F;
    }

    @Override
    protected boolean fliesBackTo(@Nullable Entity owner) {
        return owner instanceof Player;
    }

    @Override
    protected void flyBack(LivingEntity owner) {
        this.isOnGround = false;
        if (this.flight.path() == null) {
            this.headIn = this.blockAround(this.position());
        }
        super.flyBack(owner);
    }

    @Override
    protected void shedOnTheWayBack() {
        this.flight.shed(ParticleTypes.SNOWFLAKE);
    }

    @Override
    protected void forgetThrow(Player owner) {
        owner.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).ifPresent(binding -> binding.remove(this.getUUID().toString()));
    }

    @Override
    protected void onCaught(Player owner) {
        // Nothing is heard until there are the right recordings for it: leviathan_catch.ogg is not one of them, so sounds.json does not name it.
        this.level.playSound(null, this.getX(), this.getY(), this.getZ(), DRSounds.LEVIATHAN_AXE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 0.95F + RAND.nextFloat() * 0.1F);
        ((ServerLevel) this.level).sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.3D, this.getZ(), 10, 0.15D, 0.25D, 0.15D, 0.06D);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (!this.isOnlyAheadOnTheServer(x, y, z)) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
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
        return turn + Mth.wrapDegrees(AxeBounce.EDGE_FIRST - this.spin - turn);
    }

    @Override
    public Bounce loadBounce(CompoundTag tag, @Nullable WeaponPose start) {
        return AxeBounce.load(tag, start);
    }

    /** If it has not hit yet, it turns its edge to the front in this tick. */
    @Override
    public float angleAtTheHit() {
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
    @Override
    protected void smashBlocksOnTheWayBack(LivingEntity owner, Vec3 from, Vec3 to) {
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
            super.smashBlocksOnTheWayBack(owner, from, to);
        }
    }

    @Override
    protected void stickInTheGround(BlockHitResult ground, WeaponPose pose) {
        super.stickInTheGround(ground, pose);
        this.isOnGround = true;
    }

    /**
     * When the axe hits somebody, a client first hears where it is now, and only then that it bounces off. Put there at once, it would skip the
     * last blocks before the hit, so on the way out it goes there by itself. (Its movement is no measure for that: it has already been stopped.)
     */
    private boolean isOnlyAheadOnTheServer(double x, double y, double z) {
        return !this.dealtDamage && !this.inGround && !this.isNoPhysics() && this.position().distanceTo(new Vec3(x, y, z)) < 1.5D * this.position().distanceTo(new Vec3(this.xo, this.yo, this.zo));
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

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        Entity entity = hitResult.getEntity();
        LivingEntity victim = BladesTargets.whole(entity) instanceof LivingEntity living ? living : null;
        this.dealtDamage = true;
        Vec3 movement = this.getDeltaMovement();
        ImpactBurst.send(this.level, DRParticles.FROST_BURST.get(), entity.getBoundingBox().clip(this.position(), this.position().add(movement)).orElse(this.position()), movement.reverse());
        // The returning axe flies on through everything it hits; an outbound one bounces off the target.
        boolean bounceOff = !this.isReturning();
        SoundEvent soundEvent = bounceOff ? RelicSound.LEVIATHAN_HIT_ENEMY.get() : RelicSound.LEVIATHAN_HIT_BACK.get();
        boolean freezes = bounceOff && this.isCharged();
        boolean frozenSolid = false; // what freezes has sounds of its own, see FrostSounds
        boolean frozenLegs = false;
        if (this.strike(entity, victim, 0.0D)) {
            if (victim != null && victim.isAlive() && !victim.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                if (freezes && IceGrip.canFreeze(victim)) {
                    this.ice.begin(victim, whereItHits(entity, this.position(), movement), movement);
                    bounceOff = false;
                    frozenSolid = true;
                } else {
                    victim.setTicksFrozen(DivineRelicsCommonConfig.THROWN_LEVIATHAN_FROZEN_TICKS_HIT.get() * LeviathanAxe.FROZEN_TICKS_PER_TICK);
                    frozenLegs = freezes && victim instanceof Player player && this.ice.freezeLegs(player);
                }
                if (!frozenSolid && !frozenLegs) {
                    this.playSound(RelicSound.LEVIATHAN_FREEZE.get(), 1.0F, 1.0F);
                }
            }
            if (entity.getType() == EntityType.ENDERMAN) {
                return;
            }
        }
        if (bounceOff) {
            this.bounceOff(entity, movement);
        }
        if (!frozenSolid) {
            this.playSound(soundEvent, 1.0F, RAND.nextFloat() * 0.15F + 0.925F);
        }
    }

    /**
     * One blow of it.
     *
     * @param victim the whole creature, or {@code null} if it is none
     * @param more   damage on top of the axe's own
     * @return whether it has hurt
     */
    boolean strike(Entity target, @Nullable LivingEntity victim, double more) {
        double damage = DivineRelicsCommonConfig.LEVIATHAN_AXE_DAMAGE.get() + more;
        if (victim != null) {
            damage += EnchantmentHelper.getDamageBonus(this.weapon, victim.getMobType());
        }
        if (!target.hurt(this.getDamageSource(), (float) damage)) {
            return false;
        }
        Entity owner = this.getOwner();
        if (owner instanceof Player player) {
            player.getCooldowns().addCooldown(this.weapon.getItem(), this.cooldown);
        }
        if (victim != null && target.getType() != EntityType.ENDERMAN) {
            if (owner instanceof LivingEntity thrower) {
                EnchantmentHelper.doPostHurtEffects(victim, owner);
                EnchantmentHelper.doPostDamageEffects(thrower, victim);
            }
            this.doPostHurtEffects(victim);
        }
        return true;
    }

    private void bounceOff(Entity target, Vec3 movement) {
        this.setPos(whereItHits(target, this.position(), movement));
        this.setDeltaMovement(movement.scale(0.001D)); // still enough to know in which direction it was thrown
        if (!this.level.isClientSide) {
            this.bounce.begin(AxeBounce.choose(this, new WeaponPose(this.position(), this.getYRot(), 0.0F, AxeBounce.EDGE_FIRST, 0.0F), this.random), movement, 0.0D);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        this.land(blockHitResult, switch (Surface.of(this.level, blockHitResult)) {
            case GROUND -> DRSounds.LEVIATHAN_AXE_IMPACT.get();
            case WALL -> RelicSound.LEVIATHAN_HIT_WALL.get();
            case CEILING -> RelicSound.LEVIATHAN_HIT_CEILING.get();
            case WOOD -> RelicSound.LEVIATHAN_HIT_WOOD.get();
        });
        ImpactBurst.send(this.level, DRParticles.FROST_BURST.get(), blockHitResult.getLocation(), Vec3.atLowerCornerOf(blockHitResult.getDirection().getNormal()));
        this.setSoundEvent(DRSounds.LEVIATHAN_AXE_IMPACT.get());
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return DRSounds.LEVIATHAN_AXE_IMPACT.get();
    }

    /** Once the axe has bounced off, its head sticks in the ground, where it is dark: the light comes from above that. */
    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        Vec3 place = super.getLightProbePosition(partialTick);
        BlockPos pos = new BlockPos(place);
        return this.level.getBlockState(pos).isSolidRender(this.level, pos) ? place.add(0.0D, 0.4D, 0.0D) : place;
    }

    public static ThrownLeviathanAxe create(EntityType<? extends ThrownLeviathanAxe> type, Level level) {
        return new ThrownLeviathanAxe(type, level);
    }
}
