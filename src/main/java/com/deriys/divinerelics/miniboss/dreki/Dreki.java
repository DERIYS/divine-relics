package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossLegs;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossPush;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.dreki.DrekiBody.Place;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A crocodile as long as a house with a crest of red quills and lightning in its belly: bites, whips its tail, and leaps. From half of its health on it is
 * charged with lightning.
 */
public class Dreki extends MiniBoss {
    /** So many blocks a second its feet go in the animations. */
    private static final double WALK = 1.99D;
    private static final double RUN = 5.645D;
    private static final AttributeModifier RUNS = new AttributeModifier(UUID.fromString("0c2f5d1e-6b7a-4c1e-9a55-7e1d3c5f9b42"), "Dreki runs",
            BossStats.speed(RUN) - BossStats.speed(WALK), AttributeModifier.Operation.ADDITION);
    /** So deep it lies in the water: only its back and its crest show. */
    private static final double SWIMS_DEEP = 1.15D;
    /** In water that is not deeper than this it walks. */
    private static final double WADES = 0.9D;
    private static final double RISES = 0.12D;
    private static final double DIVES = 0.18D;
    /** How fast it gets as fast as it wants in the water, as a part in each tick. */
    private static final double STROKE = 0.18D;
    /** It breaks out of the ground then. Before that nothing of it can be touched. */
    public static final int BREAKS_OUT = BossMove.ticks(1.42D);
    /** Where it gets up again after a leap in which it has caught nobody. */
    private static final int GETS_UP = BossMove.ticks(2.60D);
    /** So long it does not attack after that, so that its enemy has a moment. */
    private static final int AFTER_MISSING = 15;
    /** In front of it means up to so many degrees aside. */
    private static final double BITES_ASIDE = 55.0D;
    private static final double AIMS_ASIDE = 35.0D;
    /** It hardly takes a breath between two attacks, and charged even less: so many ticks at most. */
    private static final int LONGEST_BREATH = 7;
    private static final int LONGEST_CHARGED_BREATH = 4;
    /** From this tick of its death to that one it dissolves. A moment later it is gone. */
    public static final int DISSOLVES = 60;
    public static final int DISSOLVED = 102;
    private static final int GONE = DISSOLVED + 2;
    private static final double REACHES_UP = 2.3D;
    private static final double REACHES_DOWN = 0.7D;
    /** In the water it first gets down to so far above its enemy. */
    private static final double DIVES_ONTO = 1.2D;
    /** Nearer than this it does not spit at anybody it can bite. */
    private static final double SPITS_FROM = 4.5D;
    /** Its tail does not get to whoever is right behind it: there one is safe until it has turned round. */
    private static final double SWEEPS_ASIDE = 115.0D;
    private static final double SWEEPS_UP = 0.9D;
    /** So near behind it somebody is a nuisance. */
    private static final double BREATHES_DOWN_ITS_NECK = 4.0D;
    /** Whoever has run under its leap: from its body on, in blocks. Its jaws come down farther ahead. */
    private static final double LANDS_ON = 1.4D;
    /** Its head only looks so far aside, and its neck only bends so far for that. */
    private static final int HEAD_ASIDE = 45;
    private static final float NECK_ASIDE = 24.0F;
    /** A step slower than this is none, in blocks a tick. */
    private static final double STANDS = 0.012D;
    private static final float TURNS_ON_THE_SPOT = 1.0F;

    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(Dreki.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGED = SynchedEntityData.defineId(Dreki.class, EntityDataSerializers.BOOLEAN);

    private final DrekiPart[] parts = {
            new DrekiPart(this, Place.SNOUT, 0.8F, 0.7F), new DrekiPart(this, Place.HEAD, 1.0F, 0.9F), new DrekiPart(this, Place.THROAT, 1.0F, 0.9F),
            new DrekiPart(this, Place.NECK, 0.9F, 0.8F), new DrekiPart(this, Place.BELLY, 1.2F, 0.9F), new DrekiPart(this, Place.TAIL_ROOT, 0.9F, 0.9F),
            new DrekiPart(this, Place.TAIL_MIDDLE, 0.8F, 0.8F), new DrekiPart(this, Place.TAIL_END, 0.8F, 0.8F), new DrekiPart(this, Place.FAN, 0.9F, 0.9F)};
    private final DrekiGrip grip = new DrekiGrip(this);
    private final DrekiTail tail = new DrekiTail(this);
    private final DrekiLeap leap = new DrekiLeap(this);
    private final DrekiHunt hunt = new DrekiHunt(this);
    private final DrekiFooting footing = new DrekiFooting(this);
    private final DrekiMoveControl steering = new DrekiMoveControl(this);
    /** The part that is being hit right now. */
    @Nullable
    private DrekiPart struck;
    /** Whether its storm has broken loose already. */
    private boolean stormed;
    /** Whether the storm that is breaking loose just now is its first one. */
    private boolean isFirstStorm;
    /** It does not attack before it is this old. */
    private int restsUntil;
    /** Client: how fast it really goes, in blocks a tick, and whether it turns. */
    private double pace;
    private boolean turning;
    /** By how many degrees its neck looks to the right. */
    private float neck;
    private float oldNeck;

    public Dreki(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setId(ENTITY_COUNTER.getAndAdd(this.parts.length + 1) + 1); // its parts get the numbers after its own, on both sides
        this.moveControl = this.steering;
        this.maxUpStep = 1.0F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return DrekiSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "dreki";
    }

    @Override
    public List<BossMove> getMoves() {
        return DrekiMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return DrekiSettings.STATS;
    }

    // ---------------------------------------------------------------- its attacks

    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        if (this.tickCount < this.restsUntil || this.isCircling()) {
            return false;
        }
        double aside = this.degreesAside(target);
        // It bites whoever it can bite, and spits at the others.
        if (move == DrekiMoves.SPIT) {
            if (this.isLevelWith(target) && this.distanceBetweenBodies(target) < SPITS_FROM) {
                return false;
            }
        } else if (!this.isLevelWith(target) && !(move == DrekiMoves.DISCHARGE && this.isInWater())) {
            return false;
        }
        if (this.isUnderWater() && (move == DrekiMoves.SPIT || move == DrekiMoves.GRAB)) {
            return false; // the ball would burst in its mouth, and a leap goes up
        }
        if (move == DrekiMoves.SNAP || move == DrekiMoves.BITE) {
            return aside < BITES_ASIDE;
        }
        if (move == DrekiMoves.TAIL) {
            return aside < SWEEPS_ASIDE && target.getY() - this.getY() < SWEEPS_UP;
        }
        if (move == DrekiMoves.GRAB) {
            return aside < AIMS_ASIDE && !target.isUnderWater() && this.leap.reaches(target);
        }
        if (move == DrekiMoves.SPIT) {
            return aside < AIMS_ASIDE;
        }
        return move != DrekiMoves.DISCHARGE || this.isCharged();
    }

    @Override
    public List<BossStreak> getStreaks() {
        return DrekiMoves.STREAKS;
    }

    /** Its storm breaks loose before anything else. */
    @Override
    protected boolean keepsStreak() {
        return this.stormed || !this.isCharged();
    }

    /** Its first storm shows that it is charged now, and nothing stops that. */
    @Override
    protected boolean isUnstoppable(BossMove move) {
        return super.isUnstoppable(move) || move == DrekiMoves.DISCHARGE && (this.isFirstStorm || !this.stormed);
    }

    /** What it only does when it is hurt it does when it is charged. */
    @Override
    public boolean isFit(BossStreak streak) {
        return streak.below() >= 1.0D || this.isCharged();
    }

    /** After somebody whom it has just thrown away it spits from close by as well. */
    @Override
    protected boolean canFollow(BossMove move, LivingEntity target) {
        if (move == DrekiMoves.SPIT && this.getStreak().next() == move && this.getStreak().get().first() != move) {
            return !this.isUnderWater() && this.degreesAside(target) < BITES_ASIDE && !this.isCircling();
        }
        return super.canFollow(move, target);
    }

    @Override
    protected int breathe() {
        return this.random.nextInt((this.isCharged() ? LONGEST_CHARGED_BREATH : LONGEST_BREATH) + 1);
    }

    @Override
    public int getDeathTime() {
        return GONE;
    }

    @Override
    protected double stride(BossMove move) {
        return this.leap.stride(this.getMoveTick(), this.getMoveTarget());
    }

    @Override
    protected void during(BossMove move, int tick) {
        if (tick == 0) {
            this.isFirstStorm = move == DrekiMoves.DISCHARGE && !this.stormed;
            if (move.getWeight() > 0) {
                this.hunt.attacks();
            }
        }
        if (move == DrekiMoves.GRAB && tick > move.getHit(0) && tick < move.getHit(4) && this.grip.victim() == null) {
            this.skipTo(GETS_UP); // whoever hung in its jaws is dead or gone
        }
    }

    @Override
    protected List<String> getLegs() {
        return BossLegs.FOUR;
    }

    @Override
    public BossColor getColor() {
        return BossColor.YELLOW;
    }

    @Override
    protected void strike(BossMove move, int hit) {
        if (move == DrekiMoves.SNAP) { // its head goes from its left to its right
            BossBlow.of(this, DrekiSettings.SNAP_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).throwing(0.7D, 1.3D, 0.25D).swing(3.1D, -40.0D, 50.0D);
        } else if (move == DrekiMoves.BITE) {
            BossBlow.of(this, DrekiSettings.BITE_DAMAGE.get()).onShield(OnShield.LOWERS, 0.5D).throwing(2.2D, 0.0D, 0.3D).strip(0.5D, 4.9D, 1.0D);
        } else if (move == DrekiMoves.TAIL) {
            this.tail.sweep(move, hit);
        } else if (move == DrekiMoves.GRAB) {
            this.grab(hit);
        } else if (move == DrekiMoves.DISCHARGE) {
            this.stormed = true;
            this.discharge(hit);
        } else if (move == DrekiMoves.SPIT) {
            DrekiSpark.spit(this, this.getMoveTarget());
        }
    }

    private void grab(int hit) {
        LivingEntity victim = this.grip.victim();
        if (hit == 0) {
            if (!this.grip.seize() && this.isAlive()) { // somebody's thorns may have killed it
                BossBlow.of(this, DrekiSettings.GRAB_SLAM_DAMAGE.get()).red().throwing(1.6D, 0.0D, 0.3D).swing(LANDS_ON, -70.0D, 70.0D);
                this.restsUntil = this.tickCount + AFTER_MISSING;
                this.skipTo(GETS_UP);
            }
        } else if (hit == 4) {
            this.grip.fling();
        } else if (victim != null) {
            this.grip.bite(victim, hit == 1 ? DrekiSettings.GRAB_SLAM_DAMAGE.get() : DrekiSettings.GRAB_BITE_DAMAGE.get());
        }
    }

    /** Its whole weight falls onto its chest, and the lightning in it goes into the ground. Who only comes near when the smaller flashes follow gets less. */
    private void discharge(int hit) {
        Vec3 middle = this.position();
        double damage = hit == 0 ? DrekiSettings.DISCHARGE_DAMAGE.get() : DrekiSettings.DISCHARGE_FLASH_DAMAGE.get();
        BossBlow.of(this, damage).red().throwing(3.4D, 0.0D, 0.6D).burst(middle, DrekiSettings.DISCHARGE_RADIUS.get());
        double far = DrekiSettings.DISCHARGE_WATER_RADIUS.get();
        if (hit == 0 && this.isInWater()) {
            for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(far))) {
                if (target != this && target.isInWater() && target.position().subtract(middle).horizontalDistance() <= far) {
                    BossBlow.of(this, damage).red().one(target); // whom the burst has reached is not hurt a second time
                }
            }
        }
    }

    /** From half of its health on. */
    public boolean isCharged() {
        return this.entityData.get(CHARGED);
    }

    DrekiGrip getGrip() {
        return this.grip;
    }

    // ---------------------------------------------------------------- where it goes

    @Override
    protected boolean hunt(LivingEntity target) {
        this.hunt.tick(target);
        return true;
    }

    /** Whether it keeps away from its enemy for a moment and circles round them. */
    public boolean isCircling() {
        return this.hunt.isCircling();
    }

    public boolean isRunning() {
        return this.entityData.get(RUNNING);
    }

    void setRunning(boolean running) {
        if (running != this.isRunning()) {
            this.entityData.set(RUNNING, running);
            AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(RUNS);
            if (running) {
                speed.addTransientModifier(RUNS);
            }
        }
    }

    /** Whether somebody is neither so high nor so low that its jaws do not get there. Out of a hole in the ground it only needs to reach their head. */
    boolean isLevelWith(LivingEntity target) {
        double up = target.getY() - this.getY();
        return up <= REACHES_UP && (this.swims() ? up >= -DIVES_ONTO : up + target.getBbHeight() >= -REACHES_DOWN);
    }

    /** Whether somebody stays close behind it, where nothing of it gets to them. */
    boolean isBehind(LivingEntity target) {
        return this.degreesAside(target) > SWEEPS_ASIDE && this.distanceBetweenBodies(target) < BREATHES_DOWN_ITS_NECK;
    }

    /** Whoever hangs in its jaws is within reach, wherever their head is. */
    @Override
    public boolean canReach(LivingEntity victim) {
        return victim.getVehicle() == this || super.canReach(victim);
    }

    /** By how many degrees somebody is not straight ahead of it. */
    double degreesAside(Entity target) {
        double yaw = Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * Mth.RAD_TO_DEG - 90.0D;
        return Math.abs(Mth.wrapDegrees(yaw - this.getYRot()));
    }

    void turnTowards(Vec3 place) {
        this.turnTo(place, DrekiMoveControl.TURNS);
    }

    @Override
    protected @NotNull PathNavigation createNavigation(@NotNull Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    /** Swimming it is as fast as running, and it follows its enemy down. */
    @Override
    public void travel(@NotNull Vec3 input) {
        if (!this.isEffectiveAi() || !this.swims()) {
            super.travel(input);
            return;
        }
        double paddles = Mth.clamp(this.zza / BossStats.speed(WALK), 0.0D, 1.0D) * RUN / 20.0D;
        Vec3 wanted = this.forward().scale(this.getMove() == null ? paddles : 0.0D);
        double rise = Mth.clamp((this.getFluidHeight(FluidTags.WATER) - SWIMS_DEEP) * 0.2D, -RISES, RISES);
        LivingEntity target = this.getTarget();
        if (target != null && target.isUnderWater()) { // in an attack it keeps its depth
            rise = this.getMove() != null ? 0.0D : Mth.clamp((this.steering.divesTo(target) - this.getY()) * 0.2D, -DIVES, Math.max(rise, 0.0D));
        }
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(Mth.lerp(STROKE, motion.x, wanted.x), Mth.lerp(STROKE, motion.y, rise), Mth.lerp(STROKE, motion.z, wanted.z));
        this.move(MoverType.SELF, this.getDeltaMovement());
        motion = this.getDeltaMovement();
        if (this.horizontalCollision && this.isFree(wanted.x, 0.6D, wanted.z)) {
            this.setDeltaMovement(motion.x, 0.3D, motion.z); // up onto the bank
        }
        this.calculateEntityAnimation(this, false);
    }

    /** Where it can stand it goes through the water as on land. */
    boolean swims() {
        return this.isInWater() && !(this.isOnGround() && this.getFluidHeight(FluidTags.WATER) < WADES);
    }

    @Override
    protected boolean isAffectedByFluids() {
        return !this.isInWater() || this.swims();
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Its body always lies the way it goes, on every side: only its neck looks at somebody. */
    @Override
    protected @NotNull BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                Dreki.this.yBodyRot = Dreki.this.isHidden() ? Dreki.this.getYRot() : Mth.approachDegrees(Dreki.this.yBodyRot, Dreki.this.getYRot(), 15.0F);
                Dreki.this.yHeadRot = Dreki.this.getMove() != null ? Dreki.this.yBodyRot : Mth.rotateIfNecessary(Dreki.this.yHeadRot, Dreki.this.yBodyRot, HEAD_ASIDE);
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return HEAD_ASIDE;
    }

    // ---------------------------------------------------------------- its long body

    private String getMovement() {
        BossMove move = this.getMove();
        return move != null ? move.getName() : this.isRunning() ? "run" : "idle";
    }

    /**
     * Where a place of its body is in the world.
     *
     * @param partialTick for the players also between two ticks. 1 is now
     */
    public Vec3 whereIs(Place place, float partialTick) {
        double tick = this.getMove() == null ? 0.0D : this.level.isClientSide ? this.getMoveTick(partialTick) : this.getMoveTick();
        Vec3 at = this.footing.lean(DrekiBody.look(place, DrekiBody.at(place, this.getMovement(), tick), this.getNeck(partialTick)), partialTick);
        Vec3 forward = Vec3.directionFromRotation(0.0F, Mth.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot));
        return this.getPosition(partialTick).add(forward.x * at.z - forward.z * at.x, at.y, forward.z * at.z + forward.x * at.x);
    }

    /** By how many degrees its neck looks to the right, on top of its animation. */
    public float getNeck(float partialTick) {
        return Mth.lerp(partialTick, this.oldNeck, this.neck);
    }

    public DrekiFooting getFooting() {
        return this.footing;
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.parts;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(id + i + 1);
        }
    }

    /** Below the ground, before it breaks out: whoever could aim at it would know where it is. */
    public boolean isHidden() {
        return !this.isIntroduced() && (!this.isDoing(BossMove.INTRO) || this.tickOfMove() < BREAKS_OUT);
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !this.isHidden();
    }

    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(5.5D, 3.0D, 5.5D);
    }

    @Override
    public void tick() {
        if (!this.level.isClientSide && this.isInWater()) {
            this.goalSelector.setControlFlag(Goal.Flag.JUMP, false); // there it does what travel() says, and does not hop as other mobs do
        }
        super.tick();
        if (this.level.isClientSide) {
            this.pace += (Math.sqrt(Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo)) - this.pace) * 0.5D;
            this.turning = Mth.abs(Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO)) > TURNS_ON_THE_SPOT;
        } else {
            this.entityData.set(CHARGED, this.getHealth() <= this.getMaxHealth() * DrekiSettings.CHARGED_FROM.get());
            if (this.isVehicle() && (!this.isAlive() || this.getMove() != DrekiMoves.GRAB)) {
                this.grip.letGo(); // nobody ever stays in its jaws
            }
            this.grip.hold();
            this.isFirstStorm &= this.getMove() == DrekiMoves.DISCHARGE; // or the very beginning of the next storm could not be stopped
            if (this.isAlive() && this.getTarget() == null) {
                this.hunt.rest();
            } else if (this.isAlive() && this.isCharged() && !this.stormed && this.isIntroduced() && this.isFree()) {
                this.begin(DrekiMoves.DISCHARGE, this.getTarget());
            }
        }
        this.oldNeck = this.neck;
        float looks = this.getMove() != null || !this.isAlive() ? 0.0F : Mth.clamp(Mth.wrapDegrees(this.yHeadRot - this.yBodyRot), -NECK_ASIDE, NECK_ASIDE);
        this.neck += (looks - this.neck) * 0.25F;
        this.footing.tick(!this.swims() && !this.isDoing(BossMove.INTRO) && this.getMove() != DrekiMoves.TAIL); // these two turn its whole body round
        for (DrekiPart part : this.parts) {
            part.follow();
        }
    }

    // ---------------------------------------------------------------- animation

    @Override
    protected String getMovingAnimation() {
        return this.isRunning() && !this.swims() ? "run" : "walk";
    }

    @Override
    protected String getStandingAnimation() {
        return this.pace > STANDS || this.turning ? this.getMovingAnimation() : "idle";
    }

    /** Its feet go as fast as the ground passes below them. When it turns on the spot it shuffles. */
    @Override
    protected double getAnimationRate() {
        if (this.pace <= STANDS) {
            return this.turning ? 0.5D : 1.0D;
        }
        return Mth.clamp(this.pace * 20.0D / (this.getMovingAnimation().equals("run") ? RUN : WALK), 0.4D, 1.5D);
    }

    // ---------------------------------------------------------------- whoever hurts it

    /** Its throat and its belly are soft. Whoever hits its throat while it holds somebody frees them, and so does whoever hangs in its jaws, wherever they hit. */
    boolean hurt(DrekiPart part, DamageSource source, float amount) {
        this.struck = part;
        try {
            boolean throat = part.getPlace() == Place.THROAT && this.grip.victim() != null;
            boolean hurt = this.hurt(source, amount);
            if (hurt && throat && this.isAlive()) {
                this.breakGrip();
            }
            return hurt;
        } finally {
            this.struck = null;
        }
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        LivingEntity victim = this.grip.victim();
        boolean hurt = super.hurt(source, this.isSoft() ? amount * DrekiSettings.SOFT_DAMAGE.get().floatValue() : amount);
        if (hurt && this.level instanceof ServerLevel server && source.getEntity() != null) {
            this.showHit(server);
        }
        boolean fromInside = victim != null && source.getEntity() == victim && !(source instanceof EntityDamageSource thorns && thorns.isThorns());
        if (hurt && fromInside && this.isAlive()) {
            this.breakGrip();
        }
        return hurt;
    }

    private void breakGrip() {
        if (this.getMove() == DrekiMoves.GRAB) {
            this.grip.letGo();
            this.stagger(BossPush.BLOW); // if that has brought it down not long ago, it only gets up again with empty jaws
        }
    }

    private boolean isSoft() {
        return this.struck != null && this.struck.isSoft() || this.isDoing(BossMove.STAGGER);
    }

    /** One sees and hears whether a blow went into soft flesh or only onto its hide. */
    private void showHit(ServerLevel server) {
        if (this.isSoft()) {
            Vec3 place = (this.struck == null ? this : this.struck).getBoundingBox().getCenter();
            server.sendParticles(ParticleTypes.CRIT, place.x, place.y, place.z, 14, 0.3D, 0.3D, 0.3D, 0.35D);
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.8F);
        } else {
            this.playSound(SoundEvents.SHULKER_HURT_CLOSED, 0.6F, 0.7F);
        }
    }

    @Override
    public int getArmorValue() {
        return this.isSoft() ? Mth.floor(Math.min(super.getArmorValue(), DrekiSettings.SOFT_ARMOR.get())) : super.getArmorValue();
    }

    @Override
    public void die(@NotNull DamageSource source) {
        this.grip.letGo();
        super.die(source);
    }

    // ---------------------------------------------------------------- whoever hangs in its jaws

    @Override
    public void positionRider(@NotNull Entity victim) {
        if (this.hasPassenger(victim)) {
            Vec3 place = this.grip.feet(victim);
            victim.setPos(place.x, place.y, place.z);
            victim.resetFallDistance();
        }
    }

    @Override
    protected void addPassenger(@NotNull Entity victim) {
        super.addPassenger(victim);
        DrekiGrip.makeSmall(victim, true);
    }

    @Override
    protected void removePassenger(@NotNull Entity victim) {
        super.removePassenger(victim);
        DrekiGrip.makeSmall(victim, false);
    }

    @Override
    public @NotNull Vec3 getDismountLocationForPassenger(@NotNull LivingEntity victim) {
        return this.grip.placeToLand(victim);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    /** Nobody wants to see its hearts instead of their own hunger while they hang in its jaws. */
    @Override
    public boolean showVehicleHealth() {
        return false;
    }

    /** Otherwise the game would take it out of the world together with a player who leaves while hanging in its jaws. */
    @Override
    public boolean hasExactlyOnePlayerPassenger() {
        return false;
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(RUNNING, false);
        this.entityData.define(CHARGED, false);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Stormed", this.stormed);
        tag.putBoolean("FirstStorm", this.isFirstStorm);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.stormed = tag.getBoolean("Stormed");
        this.isFirstStorm = tag.getBoolean("FirstStorm");
    }
}
