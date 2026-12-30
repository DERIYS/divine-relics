package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.TimedAttack;
import com.deriys.divinerelics.entities.ai.foes.Foes;
import com.deriys.divinerelics.entities.ai.foes.FoesGoal;
import com.deriys.divinerelics.entities.ai.thor.FireIgnoringPathNavigation;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackGoal;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.thor.DefeatShow;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.Motosignir;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorBlows;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.deriys.divinerelics.thor.ThorFall;
import com.deriys.divinerelics.thor.ThorMusic;
import com.deriys.divinerelics.thor.ThorSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.deriys.divinerelics.entities.entity.DraugrEntity.setChasing;
import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

public class ThorEntity extends Monster implements IAnimatable {
    private AnimationFactory factory = GeckoLibUtil.createFactory(this);
    private static final AttributeModifier SLOW_SPEED_MODIFIER = new AttributeModifier("SlowSpeed", 0, AttributeModifier.Operation.MULTIPLY_BASE);
    private static final AttributeModifier FAST_SPEED_MODIFIER = new AttributeModifier("FastSpeed", DivineRelicsCommonConfig.THOR_SPEED_MODIFIER.get(), AttributeModifier.Operation.MULTIPLY_BASE);
    private static final EntityDataAccessor<Boolean> ATTACKING =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> ATTACK_STATE =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> HAS_MJOLNIR_IN_HANDS =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WAITS_FOR_MJOLNIR =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.BOOLEAN);
    /** Game time at which the current attack started on the server: clients play its animation from there. */
    private static final EntityDataAccessor<Integer> ATTACK_START_TIME =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SUMMONING_COMPLETE =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.BOOLEAN);
    /** How he was beaten and when, see {@link ThorDefeat}. Empty until then. */
    private static final EntityDataAccessor<CompoundTag> DEFEAT =
            SynchedEntityData.defineId(ThorEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.literal("Thor").withStyle(ChatFormatting.BOLD), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    public static final int INVULNERABLE_TICKS = 549;
    public static final int[] LIGHTNING_TICKS = {
            149,
            223,
            323,
            394,
            462,
            481,
            516
    };
    /** So long before he falls he is already brought to the ground and turned to the nearest player, while nobody can see him. */
    private static final int TICKS_BEFORE_FALL = 10;
    /** How far his landing strikes. */
    public static final int LANDING_REACH = 12;
    /** Client: how long one sees the tail of light behind him after his landing. */
    private static final double TAIL_TICKS = 13.0D;
    public DamageSource thorDamageSource = DamageSource.mobAttack(this);
    public UUID thrownMjolnirUUID = null;
    /** Thor gives up on a thrown hammer that did not come back in time (removed, stuck in a non-ticking chunk...). */
    private static final int MJOLNIR_RETURN_TIMEOUT = 400;
    private int ticksWaitingForMjolnir = 0;

    private List<ServerPlayer> trackingPlayers = new ArrayList<>();
    public short ambientSoundCount = -1;
    private boolean hasTauntedReturningMjolnirHit;

    public int ambientSoundInterval = this.getAmbientSoundInterval();
    /** Server: his health right before the last blow. */
    private float healthBeforeBlow;

    public static final SoundEvent[] AMBIENT_SOUNDS = {
            DRSounds.THOR_AMBIENT_1.get(),
            DRSounds.THOR_AMBIENT_2.get(),
            DRSounds.THOR_AMBIENT_3.get(),
            DRSounds.THOR_AMBIENT_7.get(),
            DRSounds.THOR_AMBIENT_4.get(),
            DRSounds.THOR_AMBIENT_5.get(),
            DRSounds.THOR_AMBIENT_6.get(),
            DRSounds.THOR_AMBIENT_8.get(),
            DRSounds.THOR_AMBIENT_9.get(),
    };

    /** Server: the current attack's progress (see {@link #startAttack}). */
    private final TimedAttack attack = new TimedAttack();
    /** Server: everybody who fights him. */
    private final Foes foes = new Foes(this, foe -> ThorShieldKnockback.surfaceDistance(this, foe));
    /** Server: whom the red circles of his lightning are for, one after the other, how many there have been, and whom the last one was for. */
    private List<LivingEntity> inTurn = List.of();
    private int traps;
    @Nullable
    private LivingEntity trapped;
    @Nullable
    private LivingEntity watched;
    private final ThorMusic music = new ThorMusic(this);
    /** Client: what is seen of his blows. */
    private final ThorBlows blows = new ThorBlows(this);
    private final ThorDefeat defeat = new ThorDefeat(this);
    /** Client: what one hears and sees of his defeat. */
    @Nullable
    private Object defeatShow;
    /** After so many ticks Minecraft forgets that a player has struck somebody, and there would be no experience. */
    private static final int PLAYER_REMEMBERED = 100;
    /** Until this tick of his arrival he is down on his left knee. */
    private static final int KNEELS_UNTIL = 55;
    /** How long he still holds Mjölnir after catching it, before it goes back to his belt. */
    private static final int HOLD_AFTER_CATCH_TICKS = 8;
    /** How long after catching Mjölnir he is eager to send a shockwave after it. */
    private static final int FOLLOW_UP_TICKS = 60;
    /** How fast he turns towards his target while he winds up for a blow, in degrees per tick. */
    private static final float AIMING_SPEED = 14.0F;
    /** How fast and how long he steps towards his target before he strikes with the hammer, in blocks per tick and ticks. */
    private static final double STEP_SPEED = 0.28D;
    private static final int STEP_TICKS = 8;
    /** A red circle is there this long before lightning strikes it: just enough to get out of it. The next one appears a moment before that. */
    private static final int TRAP_WARNING_TICKS = 15;
    /** Whoever moves farther than this in one tick was thrown or teleported. That says nothing about where they are walking. */
    private static final double FASTEST_WALK = 0.7D;
    /** Where his enemy was a tick ago, and how far they walk per tick, for the red circles. */
    @Nullable
    private Vec3 enemyBefore;
    private Vec3 enemyMotion = Vec3.ZERO;
    private int enemyStandsFor;
    /** The red circle that appeared last. */
    @Nullable
    private ThorLightningTrap latestTrap;
    private boolean wasWithoutMjolnir;
    private int holdsCaughtMjolnir;
    private int followUpTicks;

    public ThorEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
    }

    public void setAttacking(boolean attacking) {
        this.entityData.set(ATTACKING, attacking);
    }

    public boolean isAttacking() {
        return this.entityData.get(ATTACKING);
    }

    public void setAttackState(ThorAttackState state) {
        this.entityData.set(ATTACK_STATE, (byte) state.ordinal());
    }

    public ThorAttackState getAttackState() {
        return ThorAttackState.getState(this.entityData.get(ATTACK_STATE));
    }

    public void setHasMjolnirInHands(boolean hasMjolnir) {
        this.entityData.set(HAS_MJOLNIR_IN_HANDS, hasMjolnir);
    }

    public boolean hasMjolnirInHands() {
        return this.entityData.get(HAS_MJOLNIR_IN_HANDS);
    }

    public boolean waitsForMjolnir() {
        return this.entityData.get(WAITS_FOR_MJOLNIR);
    }

    public void setWaitsForMjolnir(boolean waitsForMjolnir) {
        this.entityData.set(WAITS_FOR_MJOLNIR, waitsForMjolnir);
    }

    public int getAttackStartTime() {
        return this.entityData.get(ATTACK_START_TIME);
    }

    /**
     * Starts an attack. It plays out to the end on its own (see {@link #tickAttack}), whether or not Thor still has a
     * target by then: its animation and its impact always stay together.
     */
    public void startAttack(ThorAttackState state, @Nullable LivingEntity target) {
        if (state.needsMjolnir() && !this.hasMjolnir()) {
            return; // it is still flying
        }
        this.setAttackState(state);
        this.setAttacking(true);
        this.entityData.set(ATTACK_START_TIME, (int) this.level.getGameTime());
        this.attack.start(target);
        this.traps = 0;
        this.trapped = null;
        this.inTurn = target != null && state == ThorAttackState.LIGHTNING_ATTACK ? this.foes.inTurn(target, (before, other) -> ThorAttackGoal.isFar(this, other) && this.canSeeTarget(other)) : List.of();
        this.foes.attacks(target, this.inTurn);
    }

    public Foes getFoes() {
        return this.foes;
    }

    /** Whom he aims at now. Each red circle of his lightning may be for somebody else. */
    @Nullable
    private LivingEntity aimsAt() {
        LivingEntity foe = Foes.nextOf(this.inTurn, this.traps, this);
        return foe == null ? this.attack.getTarget() : foe;
    }

    /** Whether Mjölnir is with him, in his hand or on his belt. */
    public boolean hasMjolnir() {
        return !this.waitsForMjolnir() && this.thrownMjolnirUUID == null;
    }

    /** Whether he has caught Mjölnir a moment ago and likes to go on with a shockwave. */
    public boolean wantsToFollowUp() {
        return this.followUpTicks > 0;
    }

    /** Advances the current attack by a tick (server): its blows land when they do in its animation, and it ends with it. */
    private void tickAttack() {
        boolean attacking = this.attack.isRunning();
        boolean holdsMjolnir = false;
        if (attacking) {
            ThorAttackState state = this.getAttackState();
            int tick = this.attack.getTick();
            holdsMjolnir = state.holdsMjolnir(tick);
            this.prepareBlow(state, tick);
            if (this.attack.tick(this, state::hitsAt, state.getDurationTicks(), () -> this.performAttackImpact(state, tick))) {
                this.setAttacking(false);
                this.setAttackState(ThorAttackState.NONE);
                this.updateControlFlags();
            }
        }
        this.keepTrackOfMjolnir(attacking, holdsMjolnir);
    }

    /** Mjölnir hangs on his belt and is only in his hand when an attack needs it, or for a moment after he caught it. */
    private void keepTrackOfMjolnir(boolean attacking, boolean attacksWithMjolnir) {
        boolean without = !this.hasMjolnir();
        if (this.wasWithoutMjolnir && !without) {
            this.holdsCaughtMjolnir = HOLD_AFTER_CATCH_TICKS;
            this.followUpTicks = FOLLOW_UP_TICKS;
        } else {
            this.followUpTicks = Math.max(0, this.followUpTicks - 1);
            this.holdsCaughtMjolnir = Math.max(0, this.holdsCaughtMjolnir - 1);
        }
        this.wasWithoutMjolnir = without;
        this.setHasMjolnirInHands(!without && (attacking ? attacksWithMjolnir : this.holdsCaughtMjolnir > 0));
    }

    /** What happens while he winds up: he turns to his target, steps towards it, shouts, and red circles appear on the ground. */
    private void prepareBlow(ThorAttackState state, int tick) {
        ThorSounds.play(this, state, tick);
        int untilHit = state.ticksUntilHit(tick);
        LivingEntity target = this.aimsAt();
        if (state == ThorAttackState.LIGHTNING_ATTACK) {
            this.watchEnemy(target, tick == 0 || target != this.watched);
            this.watched = target;
            if (this.trapped != null && this.trapped.hasEffect(DREffects.ZAPPED.get()) && this.latestTrap != null) {
                this.latestTrap = this.latestTrap.follow(this.trapped);
            }
            if (state.hitsAt(tick + TRAP_WARNING_TICKS)) {
                this.setTrap(target);
                this.trapped = target;
                this.traps++;
            }
        }
        if (target == null || untilHit < state.ticksWithoutAiming()) {
            return;
        }
        double x = target.getX() - this.getX();
        double z = target.getZ() - this.getZ();
        double distance = Math.sqrt(x * x + z * z);
        if (distance < 0.1D) {
            return;
        }
        float yaw = Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0F, AIMING_SPEED);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        if (state.isMelee() && untilHit <= STEP_TICKS && distance > (this.getBbWidth() + target.getBbWidth()) / 2.0D + 0.9D) {
            this.setDeltaMovement(x / distance * STEP_SPEED, this.getDeltaMovement().y, z / distance * STEP_SPEED);
        }
    }

    /** Finds out where his enemy is walking. The server does not know the speed of players, only where they are in every tick. */
    private void watchEnemy(@Nullable LivingEntity enemy, boolean anew) {
        Vec3 now = enemy == null ? null : enemy.position();
        if (anew || now == null || this.enemyBefore == null) {
            this.enemyMotion = Vec3.ZERO;
            this.enemyStandsFor = 0;
        } else {
            Vec3 step = now.subtract(this.enemyBefore).multiply(1.0D, 0.0D, 1.0D);
            // Smoothed over a few ticks, because the messages of a player do not come evenly.
            this.enemyMotion = step.lengthSqr() > FASTEST_WALK * FASTEST_WALK ? Vec3.ZERO : this.enemyMotion.scale(0.6D).add(step.scale(0.4D));
            // Whoever has stopped, or cannot move, is not going anywhere: no smoothing, or the circle would still lie a bit ahead of them.
            this.enemyStandsFor = step.lengthSqr() < 1.0E-4D ? this.enemyStandsFor + 1 : 0;
            if (this.enemyStandsFor >= 2 || enemy.hasEffect(DREffects.ZAPPED.get())) {
                this.enemyMotion = Vec3.ZERO;
            }
        }
        this.enemyBefore = now;
    }

    /**
     * Puts the next red circle where his enemy will be when it is struck, if they just walk on: they have to stop or turn away. If they do not
     * move, it lies right below them, also while they cannot move because the last one has struck them.
     */
    private void setTrap(@Nullable LivingEntity enemy) {
        if (enemy == null) {
            this.latestTrap = ThorLightningTrap.place(this, this.position(), this.inFrontOfHim(3.0D, 0.0D).subtract(this.position()), TRAP_WARNING_TICKS);
            return;
        }
        this.latestTrap = ThorLightningTrap.place(this, enemy.position(), this.enemyMotion.scale(TRAP_WARNING_TICKS), TRAP_WARNING_TICKS);
    }

    /** A place on the ground in front of him, and that far to his left. */
    private Vec3 inFrontOfHim(double ahead, double left) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot());
        return this.position().add(forward.x * ahead + forward.z * left, 0.0D, forward.z * ahead - forward.x * left);
    }

    /** The hammer tears through the ground on his left, and the wave leaves it in front of him, straight at the target. */
    private void launchShockwave() {
        Vec3 start = this.inFrontOfHim(1.5D, 0.5D);
        Vec3 aim = this.attack.getLastTargetPos();
        float yaw = this.getYRot();
        if (aim != null && aim.subtract(start).horizontalDistanceSqr() > 4.0D) {
            // It starts beside him, so it has to run at a slight angle. Not more than that: he has stopped aiming a while ago.
            float straight = (float) (Mth.atan2(aim.z - start.z, aim.x - start.x) * Mth.RAD_TO_DEG) - 90.0F;
            yaw += Mth.clamp(Mth.wrapDegrees(straight - yaw), -8.0F, 8.0F);
        }
        ThorShockwave.launch(this, start, yaw);
    }

    private void performAttackImpact(ThorAttackState state, int tick) {
        LivingEntity target = this.attack.getTarget();
        switch (state) {
            case CLAP_ATTACK -> this.strikeAllAround(state, DivineRelicsCommonConfig.THOR_CLAP_DAMAGE.get(), ThorAttackGoal.CLAP_ATTACK_FORCE,
                    DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get());
            case GROUND_ATTACK -> this.strikeAllAround(state, DivineRelicsCommonConfig.THOR_GROUND_DAMAGE.get(), ThorAttackGoal.GROUND_ATTACK_FORCE,
                    DivineRelicsCommonConfig.THOR_GROUND_RADIUS.get());
            case SHOCKWAVE -> this.launchShockwave();
            case MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT, LEG_ATTACK -> {
                this.swing(InteractionHand.MAIN_HAND);
                // The swing always happens; it only lands on a target that is still alive and within reach.
                if (target != null && this.attack.targetInReach(this, ThorAttackGoal.attackRangeSqr(this, target))) {
                    Vec3 weapon = ThorShieldKnockback.weaponWay(target, this.position(), state.sideways(tick));
                    ThorShieldKnockback.hurtWithKnockback(target, this, this.position(), weapon, state, 0.0D, () -> this.doHurtTarget(target));
                }
            }
            case MJOLNIR_THROW -> {
                Vec3 aim = target != null && target.isAlive() ? target.position().add(0, target.getEyeHeight() / 1.5F, 0)
                        : this.attack.getLastTargetPos();
                if (aim != null && this.hasMjolnir()) {
                    this.throwMjolnirAt(aim);
                }
            }
            default -> {
            }
        }
    }

    /** Clap and quake reach everybody around him. They need no lightning from the sky: their own effects show how far they reach. */
    private void strikeAllAround(ThorAttackState state, double damage, double force, double radius) {
        List<LivingEntity> victims = this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(radius),
                victim -> victim != this && ThorShieldKnockback.surfaceDistance(this, victim) <= radius);
        Motosignir.hurtAndKnockbackEntities(victims, this, this, this.thorDamageSource, damage, force, radius, state);
    }

    public void onReturningMjolnirHitPlayer(ServerPlayer player) {
        if (!this.level.isClientSide() && !this.hasTauntedReturningMjolnirHit) {
            this.hasTauntedReturningMjolnirHit = true;
            if (!this.isSilent()) {
                SoundEvent sound = DRSounds.THOR_AMBIENT_DUMBASS.get();
                float volume = ThorSounds.VOICE;
                float pitch = this.getVoicePitch();
                this.level.playSound(player, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
                // A return hit can happen outside Thor's sound radius; notify its victim locally, exactly once.
                player.playNotifySound(sound, SoundSource.HOSTILE, volume, pitch);
            }
        }
    }

    private void throwMjolnirAt(Vec3 aim) {
        this.setHasMjolnirInHands(false);
        this.setWaitsForMjolnir(true);
        ThrownMjolnir thrownMjolnir = new ThrownMjolnir(this.level, this, new ItemStack(DRItems.MJOLNIR.get()));
        thrownMjolnir.shootMjolnirAt(this, aim);
        thrownMjolnir.pickup = AbstractArrow.Pickup.DISALLOWED;
        thrownMjolnir.setNoGravity(true);
        this.level.addFreshEntity(thrownMjolnir);
        this.thrownMjolnirUUID = thrownMjolnir.getUUID();
    }

    public void setSummoningComplete(boolean summoningComplete) {
        this.entityData.set(SUMMONING_COMPLETE, summoningComplete);
    }

    public boolean isSummoningComplete() {
        return this.entityData.get(SUMMONING_COMPLETE);
    }

    @Override
    protected void registerGoals () {
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.addBehaviourGoals();
    }

    protected void addBehaviourGoals () {
        this.goalSelector.addGoal(1, new ThorAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.targetSelector.addGoal(1, (new HurtByTargetGoal(this)));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, true));
        this.targetSelector.addGoal(4, new FoesGoal(this::getFoes));
        this.goalSelector.addGoal(4, new FloatGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes () {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, DivineRelicsCommonConfig.THOR_HP.get())
                .add(Attributes.FOLLOW_RANGE, DivineRelicsCommonConfig.THOR_FOLLOW_RANGE.get())
                .add(Attributes.KNOCKBACK_RESISTANCE, DivineRelicsCommonConfig.THOR_KB_RESISTANCE.get())
                .add(Attributes.MOVEMENT_SPEED, 0.23F)
                .add(Attributes.ATTACK_DAMAGE, DivineRelicsCommonConfig.THOR_DAMAGE.get())
                .add(Attributes.ARMOR, DivineRelicsCommonConfig.THOR_ARMOR.get())
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ATTACKING, false);
        this.entityData.define(ATTACK_STATE, (byte) 0);
        this.entityData.define(HAS_MJOLNIR_IN_HANDS, true);
        this.entityData.define(WAITS_FOR_MJOLNIR, false);
        this.entityData.define(ATTACK_START_TIME, 0);
        this.entityData.define(SUMMONING_COMPLETE, false);
        this.entityData.define(DEFEAT, new CompoundTag());
    }

    /**
     * This method is responsible for the periodic updates of the ThorEntity. It performs various checks and updates based
     * on the current state of the entity.
     *
     * It updates the boss bar's progress according to the health state of the entity.
     *
     * If the summoning is complete and the level is not client-side, it handles player tracking and ambient sound logic for
     * aggressive behavior.
     *
     * The method also manages the introduction and looping of fight music for players in the vicinity.
     *
     * In case the entity is waiting for its thrown Mjölnir to return, the method updates its state based on Mjölnir's
     * position and status.
     *
     * During the summoning phase, it spawns lightning strikes at specified ticks and sets the entity to a non-invulnerable
     * state once summoning is complete.
     *
     * It also sets the entity to be in a chasing state if there is a target.
     *
     * The method reduces the attacking ticks if there are any left and calls the superclass tick method at the end.
     */
    @Override
    public void tick() {
        boolean summoningComplete = this.isSummoningComplete();
        if (!this.level.isClientSide) {
            // While Thor is being summoned, his bar fills up as he arrives; afterwards it shows his health.
            float bossBarProgress = summoningComplete ? this.getHealth() / this.getMaxHealth()
                    : Mth.clamp((float) this.tickCount / INVULNERABLE_TICKS, 0.0F, 1.0F);
            if (this.bossEvent.getProgress() != bossBarProgress) {
                this.bossEvent.setProgress(bossBarProgress);
            }
            // Players who can see Thor get his bar once they are within 50 blocks.
            this.trackingPlayers.removeIf(trackingPlayer -> {
                if (trackingPlayer.position().distanceToSqr(this.position()) < 2500) {
                    this.bossEvent.addPlayer(trackingPlayer);
                    return true;
                }
                return false;
            });
        }

        if (!this.level.isClientSide && summoningComplete) {

            LivingEntity target = this.getTarget();
            if (this.isAggressive() && !(target instanceof Mob)) {
                if (this.isAlive() && this.random.nextInt(1000) < this.ambientSoundInterval++) {
                    this.resetAmbientInterval();
                    // floorMod on the array length: the persisted short used to overflow into a negative index.
                    this.ambientSoundCount = (short) Math.floorMod(this.ambientSoundCount + 1, AMBIENT_SOUNDS.length);
                    this.playSound(AMBIENT_SOUNDS[this.ambientSoundCount], ThorSounds.VOICE, this.getVoicePitch());
                }
            }

            if (!this.defeat.isOn()) { // nobody comes into his fight any more
                this.music.tick();
            }
        }

        if (!this.level.isClientSide && this.waitsForMjolnir() && !this.defeat.isOn()) {
            Entity thrownEntity = this.findThrownMjolnir();
            if (thrownEntity instanceof ThrownMjolnir thrownMjolnir) {
                if (thrownMjolnir.isOnGround() || thrownMjolnir.hasHit()) {
                    thrownMjolnir.call();
                }
                if (thrownMjolnir.isReturning() && thrownMjolnir.returnFlight().hasArrived()) {
                    this.catchMjolnir(thrownMjolnir);
                }
            }
            // Without a timeout a lost hammer left Thor waiting forever: he never threw again (boss soft-lock).
            if (this.waitsForMjolnir() && ++this.ticksWaitingForMjolnir > MJOLNIR_RETURN_TIMEOUT) {
                this.catchMjolnir(thrownEntity);
            }
        } else {
            this.ticksWaitingForMjolnir = 0;
        }

        this.tickSummoning();
        LivingEntity target = this.getTarget();
        setChasing(this, FAST_SPEED_MODIFIER, SLOW_SPEED_MODIFIER, target != null && target.isAlive());

        super.tick();

        // After the goals ran, so an attack started this tick counts this tick as its first (tick 0).
        if (this.level.isClientSide) {
            this.blows.tick();
            if (this.defeat.isOn()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> this.defeatShow = DefeatShow.tick(this, this.defeatShow));
            }
        } else if (this.isAlive()) {
            this.tickAttack();
        }
    }

    /** He is called into this world: a storm comes up, and he does nothing until he has landed. */
    public void beginSummoning() {
        this.setNoAi(true);
        ((ServerLevel) this.level).setWeatherParameters(0, 60000, true, true);
        this.music.begin();
    }

    void tickSummoning() {
        if (this.isSummoningComplete() || this.level.isClientSide) {
            return;
        }
        int untilLanding = INVULNERABLE_TICKS - this.tickCount;
        if (contains(LIGHTNING_TICKS, this.tickCount)) {
            BlockPos strikePos = LightningStrike.placeAround(this.blockPosition(), 100, 100, 50);
            LightningStrike.bolt(this.level, this.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, strikePos), this);
        }
        if (untilLanding == ThorFall.TICKS + TICKS_BEFORE_FALL) {
            this.teleportTo(this.getX(), this.getY() - 10d, this.getZ());
            this.faceNearestPlayer();
        } else if (untilLanding == ThorFall.TICKS) {
            this.startAttack(ThorAttackState.ARRIVAL, null);
            ThorSounds.arrives(this, RelicSound.THOR_INTRODUCTION, ThorSounds.FAR_SOUND);
            ThorSounds.arrives(this, RelicSound.THOR_ARRIVAL_THUNDER, 6.0F);
            ThorSounds.arrives(this, RelicSound.THOR_ARRIVAL_FALL, ThorSounds.FAR_SOUND);
        } else if (untilLanding == 0) {
            BlockPos impactPos = this.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, this.blockPosition());
            LightningStrike.bolt(this.level, impactPos, this);
            LightningStrike.strike(this.level, this, impactPos, this, this.thorDamageSource, 10f, 2f, LANDING_REACH,
                    null, null, true);
            ThorSounds.arrives(this, RelicSound.THOR_ARRIVAL_LANDING, ThorSounds.FAR_SOUND);
            ThorSounds.arrives(this, RelicSound.THOR_ARRIVAL_BLAST, ThorSounds.FAR_SOUND);
            this.setSummoningComplete(true);
            this.setNoAi(false);
            this.updateControlFlags();
        }
    }

    private void faceNearestPlayer() {
        Player player = this.level.getNearestPlayer(this, 64.0D);
        if (player != null) {
            float yaw = (float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;
        }
    }

    private boolean isArriving() {
        return this.isAttacking() && this.getAttackState() == ThorAttackState.ARRIVAL;
    }

    /** While he falls and gets up from his knee: how long until he strikes the ground, negative after that. Otherwise he has landed long ago. */
    public double ticksUntilLanding(float partialTick) {
        return this.isArriving() ? ThorAttackState.ARRIVAL.getImpactTick() - SyncedAnimationController.ticksSince(this.level, this.getAttackStartTime(), partialTick)
                : Double.NEGATIVE_INFINITY;
    }

    /** Where he is drawn, seen from where he is for the game: while he falls out of the sky, and when he has been beaten and leaves. */
    public Vec3 drawnAway(float partialTick) {
        return this.defeat.isOn() ? this.defeat.place(partialTick) : ThorFall.offset(this.ticksUntilLanding(partialTick), this.getYRot());
    }

    /** The entity waits where he lands, but he is drawn high above it. */
    @Override
    public AABB getBoundingBoxForCulling() {
        double ticksLeft = this.level.isClientSide ? this.ticksUntilLanding(0.0F) : 0.0D;
        AABB box = super.getBoundingBoxForCulling();
        if (this.defeat.isOn()) {
            return box.expandTowards(this.defeat.place(1.0F)).inflate(this.defeat.ticksSinceLeaving(1.0F) > 0.0D ? 6.0D : 2.0D);
        }
        // With the tail behind him and the glow around him.
        return ticksLeft > -TAIL_TICKS ? box.expandTowards(ThorFall.offset(ticksLeft + TAIL_TICKS, this.getYRot())).inflate(6.0D) : box;
    }

    /** He does not walk, look around or fight before he has got up. */
    @Override
    protected void updateControlFlags() {
        super.updateControlFlags();
        if (this.isArriving()) {
            this.goalSelector.setControlFlag(Goal.Flag.MOVE, false);
            this.goalSelector.setControlFlag(Goal.Flag.JUMP, false);
            this.goalSelector.setControlFlag(Goal.Flag.LOOK, false);
        }
    }

    public boolean canSeeTarget(LivingEntity target) {
        Vec3 startPos = this.position().add(0, this.getEyeHeight(), 0);
        Vec3 endPos = target.position().add(0, target.getEyeHeight(), 0);
        Level level = this.level;

        ClipContext context = new ClipContext(startPos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
        HitResult result = level.clip(context);

        return result.getType() == HitResult.Type.MISS;
    }

    /** Minecraft makes a few mobs left-handed by chance. Thor always is, like his model: Mjölnir comes back from that side. */
    @Override
    public boolean isLeftHanded() {
        return true;
    }

    /** Where his left hand is while he stands or walks: beside his hip. That is where he catches Mjölnir. */
    public Vec3 catchingHand(float partialTick) {
        if (this.defeat.isOn()) {
            return this.defeat.catchingHand();
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, Mth.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot));
        return this.getPosition(partialTick).add(forward.x * 0.3D + forward.z * 0.9D, 1.25D, forward.z * 0.3D - forward.x * 0.9D);
    }

    /** The hammer he has thrown, or {@code null} if it is not loaded or not there any more. */
    @Nullable
    public Entity findThrownMjolnir() {
        return this.thrownMjolnirUUID != null && this.level instanceof ServerLevel serverLevel ? serverLevel.getEntity(this.thrownMjolnirUUID) : null;
    }

    public void catchMjolnir(@Nullable Entity thrownMjolnir) {
        ThorAttackState attackState = this.getAttackState();
        if (attackState != ThorAttackState.CLAP_ATTACK && attackState != ThorAttackState.GROUND_ATTACK) {
            this.setHasMjolnirInHands(true);
        }
        if (thrownMjolnir instanceof ThrownMjolnir hammer && hammer.isReturning()) {
            hammer.caughtByThor();
        } else if (thrownMjolnir != null) {
            thrownMjolnir.discard();
        }
        this.setWaitsForMjolnir(false);
        this.thrownMjolnirUUID = null;
        this.ticksWaitingForMjolnir = 0;
    }

    public static boolean contains(int[] arr, int value) {
        // Plain loop: called every tick during the summoning, a stream + lambda allocated each time.
        for (int element : arr) {
            if (element == value) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.tickCount = compoundTag.getInt("TickCount");
        this.ambientSoundCount = compoundTag.getShort("AmbientSoundCount");
        this.hasTauntedReturningMjolnirHit = compoundTag.getBoolean("HasTauntedReturningMjolnirHit");
        this.setSummoningComplete(compoundTag.getBoolean("SummoningComplete"));
        this.setAttacking(compoundTag.getBoolean("Attacking"));
        this.setAttackState(ThorAttackState.getState(compoundTag.getByte("AttackState")));
        // Missing when Thor is created with /summon (nothing was saved yet): he starts with his hammer then.
        this.setHasMjolnirInHands(!compoundTag.contains("HasMjolnirInHands") || compoundTag.getBoolean("HasMjolnirInHands"));
        // Resumes an attack that was under way when Thor was saved, at the same point of it.
        if (this.isAttacking() && compoundTag.contains("AttackTick") && compoundTag.getInt("AttackTick") >= 0) {
            this.attack.resume(compoundTag.getInt("AttackTick"));
            this.entityData.set(ATTACK_START_TIME, (int) this.level.getGameTime() - this.attack.getTick());
        } else {
            this.setAttacking(false);
        }
        if (compoundTag.hasUUID("ThrownMjolnirUUID")) {
            this.thrownMjolnirUUID = compoundTag.getUUID("ThrownMjolnirUUID");
        }
        this.setWaitsForMjolnir(compoundTag.getBoolean("WaitsForMjolnir"));
        this.defeat.load(compoundTag);
        if (this.defeat.owesLoot() && compoundTag.getBoolean("HurtByPlayer")) {
            this.lastHurtByPlayerTime = PLAYER_REMEMBERED;
        }

        this.music.load(compoundTag);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putBoolean("SummoningComplete", this.isSummoningComplete());
        compoundTag.putBoolean("Attacking", this.isAttacking());
        compoundTag.putBoolean("HasMjolnirInHands", this.entityData.get(HAS_MJOLNIR_IN_HANDS));
        compoundTag.putBoolean("WaitsForMjolnir", this.waitsForMjolnir());
        compoundTag.putInt("AttackTick", this.attack.getTick());
        compoundTag.putInt("TickCount", this.tickCount);
        compoundTag.putShort("AmbientSoundCount", this.ambientSoundCount);
        compoundTag.putBoolean("HasTauntedReturningMjolnirHit", this.hasTauntedReturningMjolnirHit);
        compoundTag.putByte("AttackState", this.entityData.get(ATTACK_STATE));
        if (this.thrownMjolnirUUID != null) {
            compoundTag.putUUID("ThrownMjolnirUUID", this.thrownMjolnirUUID);
        }
        this.music.save(compoundTag);
        this.defeat.save(compoundTag);
        compoundTag.putBoolean("HurtByPlayer", this.lastHurtByPlayerTime > 0);
    }

    /**
     * Thor never despawns. The idle timer still has to be reset here, as vanilla does for such mobs: without it Thor
     * counted as "inactive" after five seconds, which switched off his wandering for good and left him standing still.
     */
    @Override
    public void checkDespawn() {
        this.noActionTime = 0;
    }

    @Override
    public void startSeenByPlayer(@NotNull ServerPlayer serverPlayer) {
        super.startSeenByPlayer(serverPlayer);
        if (!this.isSummoningComplete()) {
            this.trackingPlayers.add(serverPlayer); // gets the (filling) bar once within 50 blocks, see tick()
        } else {
            this.bossEvent.addPlayer(serverPlayer);
        }
        if (!this.defeat.isOn()) {
            this.music.seenBy(serverPlayer);
        }
    }

    @Override
    public void stopSeenByPlayer(@NotNull ServerPlayer serverPlayer) {
        super.stopSeenByPlayer(serverPlayer);
        this.bossEvent.removePlayer(serverPlayer);
        // Otherwise a player who left during the summoning stays referenced and is added to the boss bar afterwards.
        this.trackingPlayers.remove(serverPlayer);
    }

    /** He is beaten. For the game he is dead from now on, but he takes his time to leave, see {@link ThorDefeat}. */
    @Override
    public void die(@NotNull DamageSource damageSource) {
        ThorSounds.silence(this);
        super.die(damageSource);
        if (!this.level.isClientSide && this.dead && !this.defeat.isOn()) {
            boolean kneels = this.isArriving() && this.attack.getTick() > ThorAttackState.ARRIVAL.getImpactTick() && this.attack.getTick() <= KNEELS_UNTIL;
            this.setAttacking(false);
            this.setAttackState(ThorAttackState.NONE);
            this.bossEvent.setVisible(false);
            this.music.end();
            this.stopRiding();
            this.defeat.begin(damageSource, kneels);
        }
    }

    public ThorDefeat defeat() {
        return this.defeat;
    }

    /** Client: what one hears and sees of it, or {@code null} until it begins. */
    @Nullable
    public Object getDefeatShow() {
        return this.defeatShow;
    }

    /** Tells the clients how he was beaten. */
    public void syncDefeat(CompoundTag tag) {
        this.entityData.set(DEFEAT, tag);
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DEFEAT.equals(data) && this.level.isClientSide) {
            this.defeat.follow(this.entityData.get(DEFEAT));
        }
    }

    /** Minecraft's own counter would lay him on his side and paint him red. */
    @Override
    protected void tickDeath() {
        if (this.defeat.owesLoot() && this.lastHurtByPlayerTime > 0) {
            this.lastHurtByPlayerTime = PLAYER_REMEMBERED;
        }
        this.defeat.tick();
    }

    /** What he leaves behind is only there when he goes. */
    @Override
    protected void dropAllDeathLoot(@NotNull DamageSource blow) {
        this.defeat.owesLoot(blow);
    }

    /** Leaves everything behind at this place. @param beatenByPlayer whether a player has dealt the last blow */
    public void dropLootAt(Vec3 place, DamageSource blow, boolean beatenByPlayer) {
        Vec3 feet = this.position();
        this.setPos(place);
        if (beatenByPlayer) {
            this.spawnAtLocation(new ItemStack(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), 4));
            if (RAND.nextFloat() < 0.1) {
                this.spawnAtLocation(new ItemStack(DRItems.ASGARDIAN_STEEL_NUGGET.get(), RAND.nextInt(3, 7)));
            }
            if (RAND.nextFloat() < 0.02) {
                this.spawnAtLocation(new ItemStack(DRItems.THOR_FIGHT_MUSIC_DISC.get()));
            }
        }
        super.dropAllDeathLoot(blow);
        this.setPos(feet);
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        this.defeat.onRemoved(reason);
        super.remove(reason);
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        this.defeat.onUnloaded();
    }

    /** His voice, and nothing of Minecraft's on top. */
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    // Once he is beaten, nobody can strike him, push him or walk into him any more.
    @Override
    public boolean isPickable() {
        return !this.defeat.isOn() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !this.defeat.isOn() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!this.defeat.isOn()) {
            super.pushEntities();
        }
    }

    @Override
    public boolean ignoreExplosion() {
        return this.defeat.isOn() || super.ignoreExplosion();
    }

    @Override
    public int getExperienceReward() {
        return DivineRelicsCommonConfig.THOR_XP_AMOUNT.get();
    }

    private <E extends IAnimatable> PlayState predicate(AnimationEvent<E> event) {
        if (this.defeat.isOn() && event.getController() instanceof SyncedAnimationController<?> controller) {
            this.defeat.animate(controller, event.getPartialTick());
            return PlayState.CONTINUE;
        }
        ThorAttackState state = this.getAttackState();
        if (this.isAttacking() && state.getAnimationName() != null) {
            // Where the server is in this attack. GeckoLib only runs this while Thor is drawn, so an attack that
            // started while nobody looked at him is picked up part-way, at the same point as its server-side hit.
            int startTime = this.getAttackStartTime();
            double elapsed = SyncedAnimationController.ticksSince(this.level, startTime, event.getPartialTick());
            if (elapsed < state.getDurationTicks()) {
                if (event.getController() instanceof SyncedAnimationController<?> controller) {
                    controller.playSynced(state.getAnimationName(), startTime, elapsed);
                }
                return PlayState.CONTINUE;
            }
        }

        if (event.isMoving()) {
            event.getController().setAnimation(new AnimationBuilder().addAnimation("animation.thor.walk", ILoopType.EDefaultLoopTypes.LOOP));
        } else {
            event.getController().setAnimation(new AnimationBuilder().addAnimation("animation.thor.idle", ILoopType.EDefaultLoopTypes.LOOP));
        }
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers (AnimationData animationData){
        animationData.addAnimationController(new SyncedAnimationController<>(this, "controller",
                0, this::predicate).withBlending());
    }

    @Override
    public AnimationFactory getFactory () {
        return this.factory;
    }

    /** In an attack his whole body follows the blow: legs, head and hammer face the same way. Otherwise a mob may look up to 75 degrees aside. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (ThorEntity.this.defeat.isOn()) {
                    ThorEntity.this.yBodyRot = ThorEntity.this.yHeadRot = ThorEntity.this.defeat.stance().yaw();
                } else if (ThorEntity.this.isAttacking() || !ThorEntity.this.isSummoningComplete()) {
                    ThorEntity.this.yBodyRot = Mth.approachDegrees(ThorEntity.this.yBodyRot, ThorEntity.this.getYRot(), 25.0F);
                    ThorEntity.this.yHeadRot = ThorEntity.this.yBodyRot;
                } else {
                    super.clientTick();
                }
            }
        };
    }

    @Override
    protected PathNavigation createNavigation(Level p_21480_) {
        return new FireIgnoringPathNavigation(this, level);
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean isInvisible() {
        if (!this.isSummoningComplete() && !this.isArriving()) {
            return true;
        }
        return super.isInvisible();
    }

    @Override
    public boolean isInvulnerable() {
        if (!this.isSummoningComplete()) {
            return true;
        }
        return super.isInvulnerable();
    }

    @Override
    public boolean hurt(DamageSource p_21016_, float p_21017_) {
        if (!this.isSummoningComplete()) {
            return false;
        }
        this.healthBeforeBlow = this.getHealth();
        boolean hurt = super.hurt(p_21016_, p_21017_);
        if (hurt && !this.level.isClientSide && p_21016_.getEntity() instanceof LivingEntity foe) {
            this.foes.hurtBy(foe, this.healthBeforeBlow - this.getHealth());
        }
        return hurt;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return (BossSounds.isHeavy(this.healthBeforeBlow - this.getHealth()) ? RelicSound.THOR_HURT_HEAVY : RelicSound.THOR_HURT).get();
    }

    @Override
    protected float getSoundVolume() {
        return BossSounds.CRIES;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    private void resetAmbientInterval() {
        this.ambientSoundInterval = -this.getAmbientSoundInterval();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    /** Thor does not lose interest in a player he is fighting, unless that player cannot be fought any more. */
    @Override
    public void setTarget(@Nullable LivingEntity newTarget) {
        if (newTarget != null || !(this.getTarget() instanceof Player player) || !this.canKeepFighting(player)) {
            super.setTarget(newTarget);
        }
    }

    /** Spectators and players who left through a portal count as gone: Thor used to keep chasing them forever. */
    private boolean canKeepFighting(Player player) {
        return player.isAlive() && !player.getAbilities().instabuild && !player.isSpectator() && player.level == this.level;
    }

    @Override
    public float getVoicePitch() {
        return 1f;
    }
}
