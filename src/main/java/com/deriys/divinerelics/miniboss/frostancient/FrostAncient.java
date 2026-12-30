package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A mountain of ice and dark stone around a cold core: he hardly walks, but reaches far. Only his open core can really be hurt, see {@link FrostCore}. */
public class FrostAncient extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 1.12D;
    /** The middle of what bursts out of him when he has dropped onto his arms, in blocks ahead. */
    public static final double BURST_AHEAD = 1.5D;
    public static final double SMASH_BURST_AHEAD = 1.3D;
    /** Where his left arm comes down in the smash: it lies on the ground beside his middle, from his body to his fist. In blocks ahead and to his right, so less than 0 is his left. */
    private static final double ARM_ENDS = 3.0D;
    /** The cosine of 50 degrees: so far apart two enemies may stand if he throws at both. */
    private static final double BOTH_AHEAD = 0.64D;
    private static final double ARM_LEFT = -2.0D;
    private static final double ARM_RIGHT = 0.9D;
    private static final double FIST_AHEAD = 1.9D;
    private static final double FIST_RIGHT = -0.95D;
    /** So far the shock runs through the ground from there. */
    public static final double SHOCK_RADIUS = 4.5D;
    /** From this tick of his death to that one his pieces dissolve. A moment later they are gone. */
    public static final int DISSOLVES = 50;
    public static final int DISSOLVED = 96;
    private static final int GONE = DISSOLVED + 2;
    public static final double RISING_AHEAD = 0.6D;
    /** He is much larger than the box that can be hit, and in pieces he lies even farther around: how far he can be seen beyond it. */
    private static final double SEEN_BESIDE = 3.0D;
    private static final double SEEN_IN_PIECES = 7.0D;
    /** Somebody who stays so close for so many ticks makes him burst. */
    private static final double CLOSE = 2.4D;
    private static final int PATIENCE = 40;
    private static final int CHILLS = 40;
    /** What the clients are told about a blow against him: it met stone, or his core. */
    private static final byte STONE_STRUCK = 101;
    private static final byte CORE_STRUCK = 102;

    /** So many degrees higher than his chest points his beam goes. */
    private static final EntityDataAccessor<Float> BEAM_TILT = SynchedEntityData.defineId(FrostAncient.class, EntityDataSerializers.FLOAT);

    private final FrostCore core = new FrostCore(this);
    private final FrostBeam beam = new FrostBeam(this);
    private final IcyGround icyGround = new IcyGround(this);
    /** Whether the blow that is hurting him just now has met his core. */
    private boolean coreIsMet;
    /** For how many ticks his enemy has been close. */
    private int closeFor;
    /** Client: how often stone and core have been struck. */
    private int stoneStruck;
    private int coreStruck;

    public FrostAncient(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return FrostAncientSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "frost_ancient";
    }

    @Override
    public List<BossMove> getMoves() {
        return FrostAncientMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return FrostAncientSettings.STATS;
    }

    @Override
    protected int getRemains() {
        return GONE - this.findMove(BossMove.DEATH).getDuration();
    }

    IcyGround getIcyGround() {
        return this.icyGround;
    }

    // ---------------------------------------------------------------- his attacks

    /** Whoever is frozen solid cannot get out of the way: he waits until they can. */
    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        return !Frozen.isFrozen(target) && (move != FrostAncientMoves.CORE_BURST || this.closeFor >= PATIENCE);
    }

    @Override
    public List<BossStreak> getStreaks() {
        return FrostAncientMoves.STREAKS;
    }

    /** Whoever stays close gets his answer before anything else. */
    @Override
    protected boolean keepsStreak() {
        return this.closeFor < PATIENCE || !this.isReady(FrostAncientMoves.CORE_BURST);
    }

    @Override
    protected void during(BossMove move, int tick) {
        if (move == FrostAncientMoves.BEAM) {
            this.beam.tick(tick);
        } else if (move == FrostAncientMoves.INTRO && tick == FrostAncientMoves.CORE_OPENS) {
            this.icyGround.lay(this.place(RISING_AHEAD, 0.0D, 0.0D), IcyGround.OF_RISING);
        }
    }

    /** The beam ends at the first wall in its way, whatever he sees himself. */
    @Override
    public boolean canReach(LivingEntity victim) {
        return this.getMove() == FrostAncientMoves.BEAM || super.canReach(victim);
    }

    @Override
    public BossColor getColor() {
        return BossColor.BLUE;
    }

    @Override
    protected void strike(BossMove move, int hit) {
        if (move == FrostAncientMoves.CORE_BURST) {
            Vec3 middle = this.place(BURST_AHEAD, 0.0D, 0.0D);
            this.icyGround.lay(middle, IcyGround.OF_BURST);
            BossBlow.of(this, FrostAncientSettings.BURST_DAMAGE.get()).red().throwing(6.0D, 0.0D, 0.6D)
                    .also(victim -> Frozen.freeze(victim, FrostAncientSettings.BURST_FREEZES.get())).burst(middle, IcyGround.OF_BURST.radius());
        } else if (move == FrostAncientMoves.ICE_MISSILES) {
            IceMissile.launch(this, this.getMoveTarget(hit), hit);
        } else if (move == FrostAncientMoves.ARM_SMASH && hit == 0) {
            Set<LivingEntity> met = new HashSet<>(); // whom the arm meets does not feel the shock as well, not even behind a shield
            BossBlow.of(this, FrostAncientSettings.SMASH_DAMAGE.get()).from(BossBlow.From.ABOVE).onShield(OnShield.LOWERS, 1.0D).throwing(0.7D, 0.0D, 0.0D).whom(met::add).strip(0.0D, ARM_ENDS, ARM_LEFT, ARM_RIGHT);
            BossBlow.of(this, FrostAncientSettings.SMASH_SHOCK_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).throwing(1.4D, 0.0D, 0.35D)
                    .whom(victim -> BossBlow.isOnTheGround(victim, this.getY()) && met.add(victim)).burst(this.place(FIST_AHEAD, FIST_RIGHT, 0.0D), SHOCK_RADIUS);
        } else if (move == FrostAncientMoves.ARM_SMASH) {
            Vec3 middle = this.place(SMASH_BURST_AHEAD, 0.0D, 0.0D);
            this.icyGround.lay(middle, IcyGround.OF_SMASH);
            BossBlow.of(this, FrostAncientSettings.SMASH_BURST_DAMAGE.get()).red().throwing(5.0D, 0.0D, 0.5D)
                    .also(victim -> Frozen.slow(victim, CHILLS)).burst(middle, IcyGround.OF_SMASH.radius());
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEAM_TILT, 0.0F);
    }

    public float getBeamTilt() {
        return this.entityData.get(BEAM_TILT);
    }

    void setBeamTilt(float tilt) {
        this.entityData.set(BEAM_TILT, tilt);
    }

    /** Whom he has begun his move against, for {@link FrostBeam}. */
    @Nullable
    LivingEntity aimsAt() {
        return this.getMoveTarget();
    }

    /** Whoever stays close to him, also if he goes for somebody else. */
    @Override
    protected LivingEntity mustAnswer() {
        return this.keepsStreak() ? null : this.getFoes().all().stream().filter(foe -> !Frozen.isFrozen(foe)).min(Comparator.comparingDouble(this::distanceBetweenBodies)).orElse(null);
    }

    /** Both lumps of ice come out of his chest, and he does not turn in between. */
    @Override
    protected boolean strikesBoth(BossMove move, LivingEntity before, LivingEntity other) {
        Vec3 way = before.position().subtract(this.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        return super.strikesBoth(move, before, other) && !Frozen.isFrozen(other) && way.dot(other.position().subtract(this.position()).multiply(1.0D, 0.0D, 1.0D).normalize()) > BOTH_AHEAD;
    }

    /** Turns towards the enemy of his move, by at most so many degrees. */
    void follow(float degrees) {
        LivingEntity target = this.getMoveTarget();
        if (target != null) {
            this.turnTo(target.position(), degrees);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level.isClientSide) {
            this.icyGround.tick();
            boolean close = this.getFoes().all().stream().anyMatch(foe -> this.distanceBetweenBodies(foe) < CLOSE);
            this.closeFor = close && !this.isDoing(FrostAncientMoves.CORE_BURST.getName()) ? this.closeFor + 1 : 0;
        }
    }

    // ---------------------------------------------------------------- his weak spot

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.level.isClientSide || !this.isIntroduced() || source.isBypassInvul()) {
            return super.hurt(source, amount);
        }
        boolean met = this.core.isMetBy(source);
        if (!met && source.getDirectEntity() != null && source.getDirectEntity().getType().is(EntityTypeTags.ARROWS)) {
            this.playSound(SoundEvents.DEEPSLATE_HIT, 1.0F, 0.7F);
            this.level.broadcastEntityEvent(this, STONE_STRUCK);
            return false; // it bounces off
        }
        float before = this.getHealth();
        boolean blow = source.getEntity() != null || !source.isBypassArmor(); // and not a fall or being stuck in a wall
        double part = met ? FrostAncientSettings.ON_CORE.get() : blow ? FrostAncientSettings.ON_STONE.get() : 1.0D;
        this.coreIsMet = met;
        boolean hurt = super.hurt(source, (float) (amount * part));
        this.coreIsMet = false;
        if (hurt && blow) {
            this.level.broadcastEntityEvent(this, met ? CORE_STRUCK : STONE_STRUCK);
        }
        if (hurt && met && this.core.loses(before - this.getHealth()) && this.isAlive()) {
            this.stagger();
        }
        return hurt;
    }

    /** Nothing protects his core. */
    @Override
    public int getArmorValue() {
        return this.coreIsMet ? 0 : super.getArmorValue();
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        return this.coreIsMet ? super.getHurtSound(source) : BossSounds.of(this.getBossName(), "hurt_stone");
    }

    /** He is ice himself. */
    @Override
    public boolean canFreeze() {
        return false;
    }

    /** One hears his steps when his feet come down in the animation, see FrostAncientShow. */
    @Override
    protected void playStepSound(@NotNull BlockPos pos, @NotNull BlockState state) {
    }

    // ---------------------------------------------------------------- what the clients know

    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.isDoing(BossMove.DEATH) ? SEEN_IN_PIECES : SEEN_BESIDE);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == STONE_STRUCK) {
            this.stoneStruck++;
        } else if (event == CORE_STRUCK) {
            this.coreStruck++;
        } else {
            super.handleEntityEvent(event);
        }
    }

    public int getStoneStruck() {
        return this.stoneStruck;
    }

    public int getCoreStruck() {
        return this.coreStruck;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("CoreWounds", this.core.getWounds());
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.core.setWounds(tag.getDouble("CoreWounds"));
    }
}
