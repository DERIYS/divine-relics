package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.BossVoice;
import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.boss.hrolf.GraveShow;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossBody;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossSweep;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/**
 * King Hrolf Kraki, the king of the berserkers. Thor is a storm that never leaves anybody; he stands still, vanishes, and is there. Few blows, every one of them heavy, and a warning before each.
 * He goes up in smoke, and at half of his health he becomes another one.
 */
public class Hrolf extends GreatBoss {
    /** Whether he was smoke already when his falling blow began: he comes out of the air. */
    private static final EntityDataAccessor<Boolean> COMES_AS_SMOKE = SynchedEntityData.defineId(Hrolf.class, EntityDataSerializers.BOOLEAN);
    /** For so many ticks his pool of poison stays: a player's own settings may say something else than those of the server. */
    private static final EntityDataAccessor<Integer> POOL_STAYS = SynchedEntityData.defineId(Hrolf.class, EntityDataSerializers.INT);
    /** He is drawn so much smaller than his model. */
    public static final double SCALE = 0.7D;
    private static final BossBody<HrolfPlace> BODY = new BossBody<>("hrolf", List.of(HrolfPlace.values()), SCALE);
    /** He has his wrath behind him. */
    public static final int LATE = 1;
    /** Everybody around him hears it: he goes back into his grave. */
    private static final byte LEAVES = 71;
    /** So many blocks a second the feet walk in the animation. */
    private static final double WALK = 1.25D;
    /** Around a blow his weapon strikes for so many ticks. */
    private static final int BEFORE_BLOW = 2;
    private static final int AFTER_BLOW = 1;
    /** Whoever is so close to where the maces fall gets all of it. */
    private static final double FALLS_ON = 1.5D;
    /** Between these ticks a blow breaks his clap off, and whatever is thrown at him brings him down from the air. */
    private static final int CLAP_BEGINS = BossMove.ticks(0.48D);
    private static final int CLAP_COMES = BossMove.ticks(2.70D);
    private static final int IS_ALOFT = BossMove.ticks(0.70D);
    /** From one of these ticks of his storm he goes back to the other: he hangs there in the same way, and two more circles come. */
    private static final int STORM_AGAIN = BossMove.ticks(5.0D);
    private static final int STORM_FROM = BossMove.ticks(2.0D);
    /** At so many ticks of the fire a ball leaves his fist, first the right one. */
    private static final int[] THROWS_AT = {BossMove.ticks(1.32D), BossMove.ticks(1.74D)};
    private static final double ABOVE_FIST = 0.5D;
    /** Three blows in a row from so close by, none longer than so many ticks after the last, and he gives way. */
    private static final int CROWDED = 3;
    private static final double CLOSE = 3.0D;
    private static final int IN_A_ROW = 60;
    /** So far behind him the ground has to be free then. */
    private static final int GIVES_WAY = 6;
    /** The same attack never comes three times in a row, unless nothing else has fitted for so long. */
    private static final int TWICE = 2;
    private static final int AT_A_LOSS = 60;
    /** So much room above his head he needs for his storm. */
    private static final double HANGS = 3.8D;
    private static final int LOOKS_FOR_COMPANY = 20;

    private final SmokeWay smokeWay = new SmokeWay(this);
    private final PoisonPool pool = new PoisonPool(this);
    /** Whether he was smoke at the end of his last tick. */
    private boolean wasSmoke;
    /** Whether he lies there because somebody has broken off his attack. */
    private boolean isOpen;
    private boolean hasMoreCircles;
    /** Whom the last circle of his storm has struck: they were nailed to the spot when the next one appeared. */
    private final Set<UUID> struckByStorm = new HashSet<>();
    private int closeBlows;
    private int lastCloseBlow;
    @Nullable
    private BossMove lastAttack;
    private int attacksInARow;
    private int lastAttackEnded;
    /** The grave he has come out of, if he has, and when somebody he could fight was last near. */
    @Nullable
    private BlockPos grave;
    /** Which way its front looked, and whether somebody has given a hilt for it. */
    private Direction graveLooks = Direction.NORTH;
    private boolean tookHilt;
    private long lastCompany;

    public Hrolf(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.maxUpStep = 1.0F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HrolfSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "hrolf";
    }

    @Override
    public List<BossMove> getMoves() {
        return HrolfMoves.ALL;
    }

    @Override
    public List<BossStreak> getStreaks() {
        return HrolfMoves.STREAKS;
    }

    @Override
    protected BossStats getStats() {
        return HrolfSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.PURPLE;
    }

    /** The current tick of what he does, on the server and on a client. */
    private int tickOfMove() {
        return this.level.isClientSide ? (int) this.getMoveTick(0.0F) : this.getMoveTick();
    }

    /** Where somebody will be in so many ticks if they walk on. */
    Vec3 soonAt(LivingEntity enemy, double ticks) {
        return this.expect(enemy, ticks);
    }

    /** For so many ticks his pool of poison stays after the slam. */
    public int getPoolStays() {
        return this.entityData.get(POOL_STAYS);
    }

    // ---------------------------------------------------------------- which attack

    @Override
    protected int getPause(BossMove move) {
        if (move == HrolfMoves.STORM) {
            return BossMove.ticks(HrolfSettings.STORM_PAUSE.get());
        }
        if (move == HrolfMoves.POISON_SLAM) {
            return BossMove.ticks(HrolfSettings.POISON_SLAM_PAUSE.get());
        }
        return move == HrolfMoves.BIFROST ? BossMove.ticks(HrolfSettings.BIFROST_PAUSE.get()) : super.getPause(move);
    }

    @Override
    public boolean isFit(BossStreak streak) {
        return streak.below() > HrolfMoves.ONLY_LATE || this.getPhase() >= LATE;
    }

    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        if (this.isWrathDue() || this.isTiredOf(move)) {
            return false;
        }
        if (HrolfMoves.isSmokeFall(move)) {
            return this.isReady(HrolfMoves.SMOKE_FALL) && this.isReady(HrolfMoves.SMOKE_FROM_AFAR);
        }
        if (move == HrolfMoves.BIFROST) {
            return this.getPhase() >= LATE && this.hasRoomAbove();
        }
        if (move == HrolfMoves.MACE_CLAP) {
            return this.canClapAt(target);
        }
        return move != HrolfMoves.STORM || this.hasRoomAbove();
    }

    @Override
    protected boolean canFollow(BossMove move, LivingEntity target) {
        if (move == HrolfMoves.LEAP_BACK) {
            return this.isCrowded() && this.hasRoomAwayFrom(target);
        }
        if (this.getStreak().next() == null) {
            return this.canBegin(move, target);
        }
        return !this.isWrathDue() && (move != HrolfMoves.MACE_CLAP || this.canClapAt(target));
    }

    /** His wrath does not wait. */
    @Override
    protected boolean keepsStreak() {
        return !this.isWrathDue();
    }

    /** Before his wrath only at somebody who could break it off, or it would be a blow without an answer. */
    private boolean canClapAt(LivingEntity target) {
        AttributeInstance blow = target.getAttribute(Attributes.ATTACK_DAMAGE); // sheep have none
        return this.getPhase() >= LATE || hasShield(target) || blow != null && blow.getValue() >= HrolfSettings.BREAK_OFF.get();
    }

    private static boolean hasShield(LivingEntity fighter) {
        return isShield(fighter.getMainHandItem()) || isShield(fighter.getOffhandItem());
    }

    private static boolean isShield(ItemStack stack) {
        return stack.canPerformAction(ToolActions.SHIELD_BLOCK);
    }

    private boolean isTiredOf(BossMove move) {
        return isSame(move, this.lastAttack) && this.attacksInARow >= TWICE && this.tickCount - this.lastAttackEnded < AT_A_LOSS;
    }

    /** The falling blow is the same one, from wherever he begins it. */
    private static boolean isSame(BossMove move, @Nullable BossMove other) {
        return move == other || HrolfMoves.isSmokeFall(move) && other != null && HrolfMoves.isSmokeFall(other);
    }

    private boolean hasRoomAbove() {
        return this.level.noCollision(this, this.getBoundingBox().expandTowards(0.0D, HANGS, 0.0D).deflate(0.05D));
    }

    /** Pauses, and shorter ones after his wrath. */
    @Override
    protected int breathe() {
        double shortest = HrolfSettings.SHORTEST_PAUSE.get();
        double seconds = shortest + this.random.nextDouble() * Math.max(0.0D, HrolfSettings.LONGEST_PAUSE.get() - shortest);
        return BossMove.ticks(this.getPhase() >= LATE ? seconds * HrolfSettings.WRATH_PAUSE.get() : seconds);
    }

    // ---------------------------------------------------------------- he gives way

    private boolean isCrowded() {
        return this.closeBlows >= CROWDED && this.tickCount - this.lastCloseBlow <= IN_A_ROW && this.isReady(HrolfMoves.LEAP_BACK);
    }

    /** He turns to his enemy before he leaps, so what counts is not what lies behind him now. */
    private boolean hasRoomAwayFrom(LivingEntity enemy) {
        Vec3 back = this.position().subtract(enemy.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        AABB body = this.getBoundingBox().deflate(0.05D);
        for (int i = 1; i <= GIVES_WAY; i++) {
            Vec3 place = this.position().add(back.scale(i));
            double ground = GroundSurface.nearest(this.level, place.x, place.z, place.y, 1, 2);
            if (Double.isInfinite(ground) || !this.level.noCollision(this, body.move(back.scale(i)).move(0.0D, 1.0D, 0.0D))) {
                return false;
            }
        }
        return true;
    }

    /** Whoever strikes him again and again from close by is left standing there, and then Skofnung comes. */
    private void giveWay() {
        LivingEntity target = this.getTarget();
        if (this.getMove() == null && this.isIntroduced() && target != null && target.isAlive() && this.canFollow(HrolfMoves.LEAP_BACK, target)) {
            this.begin(HrolfMoves.AWAY_AND_BACK, target);
        }
    }

    // ---------------------------------------------------------------- his wrath

    /** He is hurt enough for it, and it has not come yet. */
    private boolean isWrathDue() {
        return this.getPhase() < LATE && this.getHealth() <= this.getMaxHealth() * HrolfSettings.WRATH_AT.get();
    }

    /** As soon as he stands, and does not lie there any more if somebody has brought him down. Where he only floats, he does so when his last attack is over. */
    private void rage() {
        if (this.isWrathDue() && this.isIntroduced() && (this.onGround || this.getMove() == null) && !this.isAloft() && !this.isOutOfReach() && !this.isDoing(BossMove.STAGGER) && this.getMove() != HrolfMoves.WRATH) {
            this.begin(HrolfMoves.WRATH, this.getTarget());
        }
    }

    /** He draws the smoke into his shoulder, and nothing hurts him meanwhile. */
    private boolean isGathering() {
        return this.getMove() == HrolfMoves.WRATH && this.tickOfMove() < HrolfMoves.WRATH.getHit(0);
    }

    // ---------------------------------------------------------------- smoke

    @Override
    public boolean isOutOfReach() {
        BossMove move = this.getMove();
        int tick = this.tickOfMove();
        return move != null && (HrolfMoves.isSmoke(move, tick) || HrolfMoves.isSmokeFall(move) && tick < HrolfMoves.GONE && this.comesAsSmoke());
    }

    /** Whether he was smoke already before his falling blow began. */
    public boolean comesAsSmoke() {
        return this.entityData.get(COMES_AS_SMOKE);
    }

    /** Smoke does not fall. */
    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || this.isOutOfReach();
    }

    /** And it pushes nobody aside. */
    @Override
    protected void pushEntities() {
        if (!this.isOutOfReach()) {
            super.pushEntities();
        }
    }

    @Override
    protected Vec3 step(BossMove move, int from, int to) {
        Vec3 step = super.step(move, from, to);
        return !this.level.isClientSide && HrolfMoves.isSmokeFall(move) && this.isOutOfReach() ? step.add(this.smokeWay.step(from)) : step;
    }

    // ---------------------------------------------------------------- what one hears of him

    @Override
    protected List<BossVoice.Moment> getShouts() {
        return HrolfShouts.ALL;
    }

    /** After his wrath there are more circles in his storm, so it lasts longer. */
    @Override
    public String getRecording(BossMove move) {
        return move == HrolfMoves.STORM && this.getPhase() >= LATE ? "storm_long" : super.getRecording(move);
    }

    // ---------------------------------------------------------------- his attacks

    @Override
    protected void whenBegun(BossMove move) {
        super.whenBegun(move);
        this.isOpen = false;
        this.hasMoreCircles = move == HrolfMoves.STORM && this.getPhase() >= LATE;
        this.entityData.set(COMES_AS_SMOKE, HrolfMoves.isSmokeFall(move) && this.wasSmoke);
        this.smokeWay.forget();
        this.struckByStorm.clear();
        if (this.comesAsSmoke()) {
            this.smokeWay.begin(this.getMoveTarget(), true);
        }
        if (move == HrolfMoves.POISON_SLAM) {
            this.entityData.set(POOL_STAYS, PoisonPool.stays());
        }
        if (move == HrolfMoves.LEAP_BACK) {
            this.closeBlows = 0;
        } else if (move.getHits() > 0) {
            this.attacksInARow = isSame(move, this.lastAttack) ? this.attacksInARow + 1 : 1;
            this.lastAttack = move;
        }
    }

    /** He throws his fire long before it arrives. */
    @Override
    protected int nextBlow(BossMove move, int tick) {
        return move == HrolfMoves.FIRE_ORBS ? tick <= THROWS_AT[0] ? 0 : 1 : super.nextBlow(move, tick);
    }

    /** In the middle of his storm he forgets whom it was meant for, see {@link #during}. */
    @Override
    protected void aim(BossMove move, int tick, @Nullable LivingEntity target) {
        super.aim(move, tick, target == null && move == HrolfMoves.STORM ? this.getTarget() : target);
    }

    @Override
    protected void during(BossMove move, int tick) {
        super.during(move, tick);
        if (HrolfMoves.isSmokeFall(move)) {
            if (tick == HrolfMoves.GONE && !this.comesAsSmoke()) {
                this.smokeWay.begin(this.getMoveTarget(), false);
            }
        } else if (move == HrolfMoves.LEAP_FIST) {
            this.cut(move, tick, 0, HrolfPlace.WRIST, HrolfPlace.KNUCKLES, 0.45D, this.breaksShields(HrolfSettings.FIST_DAMAGE.get()).throwing(this.getStreak().next() == HrolfMoves.MAUL_SPIN ? 2.8D : 4.4D, -1.2D, 0.35D));
        } else if (move == HrolfMoves.SWORD_LEAP) {
            this.cut(move, tick, 0, HrolfPlace.HILT, HrolfPlace.TIP, 0.25D, this.breaksShields(HrolfSettings.FIRST_CUT_DAMAGE.get()).throwing(1.3D, -0.4D, 0.12D));
            this.cut(move, tick, 1, HrolfPlace.HILT, HrolfPlace.TIP, 0.25D, this.breaksShields(HrolfSettings.SECOND_CUT_DAMAGE.get()).throwing(1.7D, 2.9D, 0.4D));
        } else if (move == HrolfMoves.MAUL_SPIN) {
            for (int hit = 0; hit < 2; hit++) {
                this.cut(move, tick, hit, HrolfPlace.MAUL_NECK, HrolfPlace.MAUL_HEAD, 0.4D, this.breaksShields(HrolfSettings.WHIRL_DAMAGE.get()).throwing(1.2D, 2.3D, 0.22D));
            }
            this.cut(move, tick, 2, HrolfPlace.MAUL_NECK, HrolfPlace.MAUL_HEAD, 0.4D, this.breaksShields(HrolfSettings.LAST_WHIRL_DAMAGE.get()).throwing(1.8D, 0.0D, 0.5D));
        } else if (move == HrolfMoves.POISON_SLAM && tick == PoisonPool.SPREADS) {
            this.pool.spreads(this.position());
        } else if (move == HrolfMoves.STORM && tick == STORM_AGAIN && this.hasMoreCircles) {
            this.hasMoreCircles = false;
            this.skipTo(STORM_FROM);
        } else if (move == HrolfMoves.FIRE_ORBS) {
            this.throwFire(move, tick);
        }
    }

    /** Every blow with a yellow ring: whoever does not parry it cannot use the shield for a while. */
    private BossBlow breaksShields(double damage) {
        return BossBlow.of(this, damage).onShield(OnShield.DISABLES, 0.5D);
    }

    /** One blow of a weapon: it strikes whoever it goes through, once. */
    private void cut(BossMove move, int tick, int hit, HrolfPlace from, HrolfPlace to, double thick, BossBlow blow) {
        int at = move.getHit(hit);
        if (tick >= at - BEFORE_BLOW && tick <= at + AFTER_BLOW) {
            blow.whom(this.once(hit)).through(BossSweep.of(this, BODY, move, tick, thick, from, to));
        }
    }

    private void throwFire(BossMove move, int tick) {
        for (int ball = 0; ball < THROWS_AT.length; ball++) {
            if (tick == THROWS_AT[ball]) {
                Vec3 fist = BODY.at(ball == 0 ? HrolfPlace.RIGHT_FIST : HrolfPlace.LEFT_FIST, move.getName(), tick);
                HrolfFire.launch(this, this.place(fist.z, fist.x, fist.y + ABOVE_FIST), this.getMoveTarget(ball), move.getHit(ball) - tick, ball == THROWS_AT.length - 1);
            }
        }
    }

    @Override
    protected void strike(BossMove move, int hit) {
        if (HrolfMoves.isSmokeFall(move)) {
            boolean goesOn = this.getStreak().next() != null; // or the next blow of his streak would not find them
            this.burst(this.whereMacesFall(move), HrolfMoves.FALL_RADIUS, HrolfSettings.SMOKE_FALL_DAMAGE.get(), far -> far * HrolfMoves.FALL_RADIUS <= FALLS_ON ? 1.0D : HrolfSettings.EDGE.get(),
                    blow -> blow.throwing(goesOn ? 1.6D : 2.4D, 0.0D, 0.55D));
        } else if (move == HrolfMoves.POISON_SLAM) {
            boolean goesOn = this.getStreak().next() != null;
            this.pool.isStruck();
            this.burst(this.position(), HrolfMoves.POOL_RADIUS, HrolfSettings.POISON_SLAM_DAMAGE.get(), Hrolf::fading, blow -> blow.throwing(goesOn ? 2.2D : 3.8D, 0.0D, 0.7D)
                    .also(victim -> victim.addEffect(new MobEffectInstance(MobEffects.POISON, BossMove.ticks(HrolfSettings.POISON.get())), this)));
        } else if (move == HrolfMoves.MACE_CLAP) {
            BossBlow.of(this, HrolfSettings.CLAP_DAMAGE.get()).red().throwing(3.4D, 0.0D, 0.35D).also(this::stun).upClose(1.2D, 60.0D).strip(0.0D, 4.2D, 1.3D);
        } else if (move == HrolfMoves.STORM) {
            this.lightning(this.getMark());
        } else if (move == HrolfMoves.BIFROST) {
            this.burst(this.below(), HrolfMoves.BIFROST_RADIUS, HrolfSettings.BIFROST_DAMAGE.get(), Hrolf::fading, blow -> blow.throwing(4.6D, 0.0D, 0.5D));
        } else if (move == HrolfMoves.WRATH) {
            this.setPhase(LATE);
            this.burst(this.position(), HrolfMoves.WRATH_RADIUS, HrolfSettings.WRATH_DAMAGE.get(), far -> 1.0D, blow -> blow.throwing(4.4D, 0.0D, 0.45D));
        }
    }

    /** All of it in the middle, and at the edge only what the settings say. */
    private static double fading(double far) {
        return Mth.lerp(far, 1.0D, HrolfSettings.EDGE.get());
    }

    /** In the middle of the red ring, unless he has not got so far. */
    private Vec3 whereMacesFall(BossMove move) {
        Vec3 before = this.place(move.getFlights().get(0).stop(), 0.0D, 0.0D);
        return before.subtract(this.getMark()).horizontalDistance() > 1.0D ? before : this.getMark();
    }

    /** The ground he hangs over. */
    private Vec3 below() {
        double ground = GroundSurface.nearest(this.level, this.getX(), this.getZ(), this.getY(), 1, 8);
        return new Vec3(this.getX(), Double.isInfinite(ground) ? this.getY() : ground, this.getZ());
    }

    /**
     * A red burst that hurts whoever is farther away less.
     *
     * @param part how much of the damage is left, by how far somebody is from its middle: 0 right there, 1 at its edge
     */
    private void burst(Vec3 middle, double radius, double damage, DoubleUnaryOperator part, UnaryOperator<BossBlow> how) {
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(radius + 1.0D), other -> other != this)) {
            double far = Mth.clamp(victim.position().subtract(middle).horizontalDistance() / radius, 0.0D, 1.0D);
            how.apply(BossBlow.of(this, damage * part.applyAsDouble(far)).red()).whom(other -> other == victim).burst(middle, radius);
        }
    }

    /** Whoever could not move because of the last one had no chance to get away from this one. */
    private void lightning(Vec3 middle) {
        Set<UUID> struckBefore = new HashSet<>(this.struckByStorm);
        this.struckByStorm.clear();
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(HrolfMoves.STORM_RADIUS + 1.0D), other -> other != this)) {
            double damage = HrolfSettings.STORM_DAMAGE.get() * (Zapped.holds(victim) || struckBefore.contains(victim.getUUID()) ? HrolfSettings.STORM_REPEAT.get() : 1.0D);
            BossBlow.of(this, damage).red().also(struck -> {
                this.stun(struck);
                this.struckByStorm.add(struck.getUUID());
            }).whom(other -> other == victim).burst(middle, HrolfMoves.STORM_RADIUS);
        }
    }

    private void stun(LivingEntity victim) {
        int ticks = BossMove.ticks(HrolfSettings.STUN.get());
        if (ticks > 0) {
            victim.addEffect(new MobEffectInstance(DREffects.ZAPPED.get(), ticks, 0, false, false, true), this);
        }
    }

    // ---------------------------------------------------------------- being hurt

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.isGathering() && !source.isBypassInvul()) {
            return false;
        }
        boolean breaksOff = this.breaksOff(source, amount);
        if (!super.hurt(source, amount)) {
            return false;
        }
        if (this.isAlive()) {
            this.countCloseBlows(source);
            if (breaksOff) {
                this.stagger();
                this.isOpen = true;
            }
        }
        return true;
    }

    /** Whether this blow would break off what he does: a hard one from close by his clap, a thrown weapon his storm, and anything the light of the Bifrost. */
    private boolean breaksOff(DamageSource source, float amount) {
        BossMove move = this.getMove();
        int tick = this.getMoveTick();
        if (this.level.isClientSide || move == null || !(source.getEntity() instanceof LivingEntity striker)) {
            return false;
        }
        Entity with = source.getDirectEntity();
        if (move == HrolfMoves.MACE_CLAP) {
            return tick >= CLAP_BEGINS && tick < CLAP_COMES && with == striker && (amount >= HrolfSettings.BREAK_OFF.get() || hasShield(striker));
        }
        if (move == HrolfMoves.STORM) {
            return tick >= IS_ALOFT && tick < HrolfMoves.GONE_ALOFT && with instanceof AbstractArrow && !(with instanceof Arrow) && !(with instanceof SpectralArrow);
        }
        return move == HrolfMoves.BIFROST && tick >= IS_ALOFT && tick < move.getHit(0);
    }

    private void countCloseBlows(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity striker && source.getDirectEntity() == striker && this.distanceBetweenBodies(striker) <= CLOSE) {
            this.closeBlows = this.tickCount - this.lastCloseBlow > IN_A_ROW ? 1 : this.closeBlows + 1;
            this.lastCloseBlow = this.tickCount;
        }
    }

    /**
     * Whoever has broken off his attack finds him open. That counts last: armour holds off less of a large blow, so a larger one would do more than that. And no blow kills him before his wrath has
     * come, if it ever does.
     */
    @Override
    protected float getDamageAfterArmorAbsorb(@NotNull DamageSource source, float amount) {
        float left = super.getDamageAfterArmorAbsorb(source, amount);
        if (this.isOpen && this.isDoing(BossMove.STAGGER)) {
            left *= HrolfSettings.OPEN.get().floatValue();
        }
        return this.getPhase() < LATE && HrolfSettings.WRATH_AT.get() > 0.0D && !source.isBypassInvul() ? Math.min(left, Math.max(0.0F, this.getHealth() - 1.0F)) : left;
    }

    /** It is his own poison. */
    @Override
    public boolean canBeAffected(@NotNull MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }

    // ---------------------------------------------------------------- his grave

    /** He has come out of this grave, which is gone soon. */
    public void comesFrom(BlockPos place, Direction looks, boolean tookHilt) {
        this.grave = place;
        this.graveLooks = looks;
        this.tookHilt = tookHilt;
        this.lastCompany = this.level.getGameTime();
    }

    /** Who has died or gone too far away is no company. If nobody was near for so long, he goes back, also when that part of the world was asleep meanwhile. */
    private void lookForCompany() {
        long now = this.level.getGameTime();
        if (now - this.lastCompany > Math.max(LOOKS_FOR_COMPANY, BossMove.ticks(HrolfSettings.LEAVES_AFTER.get()))) {
            this.level.broadcastEntityEvent(this, LEAVES);
            this.discard();
        } else if (this.level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), this.getAttributeValue(Attributes.FOLLOW_RANGE) + 10.0D, EntitySelector.LIVING_ENTITY_STILL_ALIVE.and(EntitySelector.NO_CREATIVE_OR_SPECTATOR)) != null) {
            this.lastCompany = now;
        }
    }

    /** If he falls, his grave is gone for good. If he is taken away in any other way, it stands there again. */
    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (this.grave != null && !this.level.isClientSide && reason == RemovalReason.DISCARDED && !this.isDeadOrDying()) {
            HrolfGraveEntity.rise(this.level, this.grave, this.graveLooks, this.tookHilt);
        }
        super.remove(reason);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == LEAVES) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GraveShow.leaves(this));
        } else {
            super.handleEntityEvent(event);
        }
    }

    /** A king stays in his world. */
    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    // ---------------------------------------------------------------- the rest

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            return;
        }
        this.pool.tick();
        if (this.isAlive()) {
            this.rage();
            this.giveWay();
            if (this.getMove() != null) {
                this.lastAttackEnded = this.tickCount;
            }
            this.wasSmoke = this.isOutOfReach();
            if (this.grave != null && this.tickCount % LOOKS_FOR_COMPANY == 0) {
                this.lookForCompany();
            }
        }
    }

    /** His antlers, his cape and his maul reach far beyond his body, and are still seen at the edge of the picture when that is not. */
    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(3.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COMES_AS_SMOKE, false);
        this.entityData.define(POOL_STAYS, 0);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.grave != null) {
            tag.put("Grave", NbtUtils.writeBlockPos(this.grave));
            tag.putInt("GraveLooks", this.graveLooks.get2DDataValue());
            tag.putBoolean("TookHilt", this.tookHilt);
            tag.putLong("LastCompany", this.lastCompany);
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.grave = tag.contains("Grave") ? NbtUtils.readBlockPos(tag.getCompound("Grave")) : null;
        this.graveLooks = Direction.from2DDataValue(tag.getInt("GraveLooks"));
        this.tookHilt = tag.getBoolean("TookHilt");
        this.lastCompany = tag.getLong("LastCompany");
        if (this.getMove() == HrolfMoves.POISON_SLAM) { // nobody would see the pool any more
            this.breakOff();
        }
    }
}
