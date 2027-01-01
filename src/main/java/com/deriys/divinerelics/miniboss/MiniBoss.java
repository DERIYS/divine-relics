package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.ai.TimedAttack;
import com.deriys.divinerelics.entities.ai.foes.Foes;
import com.deriys.divinerelics.entities.ai.foes.FoesGoal;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.miniboss.BossViews;
import com.deriys.divinerelics.miniboss.spot.BossCompany;
import com.deriys.divinerelics.miniboss.spot.BossHome;
import com.deriys.divinerelics.progression.Fighters;
import com.deriys.divinerelics.progression.Fought;
import com.deriys.divinerelics.progression.Victories;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * What the mini bosses and the great bosses have in common: they introduce themselves, fight with a list of {@link BossMove}s, stagger, and die with a movement of their
 * own. The server decides when a move begins and what it hits; the clients only know which one is on and since when, and show everything else themselves.
 */
public abstract class MiniBoss extends Monster implements IAnimatable, Fought {
    /** An attack also strikes somebody who stands so many degrees aside. */
    private static final double LITTLE_ASIDE = 20.0D;
    /** Its moves are heard 64 blocks away, so that they lose little of their loudness in the fight: the music never gets quieter. */
    public static final float FAR_SOUND = 4.0F;
    /** So many ticks after a leap the client still waits for the place where the server has it. */
    private static final int TRUSTS_ITSELF = 4;
    /** At most so many blocks per tick it is brought to where its move begins. */
    private static final double LONGEST_CATCH_UP = 0.8D;
    /** Legs do not hang down farther than so many blocks. */
    private static final int LOOKS_DOWN = 4;
    /** Between these the pose of the last movement fades out, in ticks. */
    private static final double SHORTEST_BLEND = 4.0D;
    private static final double LONGEST_BLEND = 9.0D;
    /** The place of the current move in {@link #getMoves}, counted from 1. 0 is none. */
    private static final EntityDataAccessor<Byte> MOVE = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.BYTE);
    /** Game time at which it began on the server. Clients tell one move from the next by this, and how far it is see {@link MoveClock}. */
    private static final EntityDataAccessor<Integer> MOVE_START = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.INT);
    /** At which of its ticks the move was when the server set that: 0, except if it goes on from another one. */
    private static final EntityDataAccessor<Integer> MOVE_FROM = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.INT);
    /** How much of the way of the current move it covers. */
    private static final EntityDataAccessor<Float> STRIDE = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> INTRODUCED = SynchedEntityData.defineId(MiniBoss.class, EntityDataSerializers.BOOLEAN);

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    /** So many ticks one that has slept takes to turn to whoever has woken it. */
    private static final int WAKES_TURNING = 12;

    private final ServerBossEvent bossEvent = new ServerBossEvent(this.getDisplayName(), this.getColor().ofBar(), BossEvent.BossBarOverlay.PROGRESS);
    /** Server: how far the current move is. */
    private final TimedAttack progress = new TimedAttack();
    /** Server: the age at which each move may be chosen again. */
    private final int[] ready = new int[this.getMoves().size()];
    private final StreakProgress streak = new StreakProgress();
    private final BossBalance balance = new BossBalance(MiniBossSettings::pauseTicks, MiniBossSettings::restTicks);
    /** Server: everybody who fights it. */
    private final Foes foes = new Foes(this, this::distanceBetweenBodies);
    /** Server: who has fought it lately, whatever it remembers of them. */
    private final Fighters fighters = new Fighters();
    /** Server: whom the blows of the current move are meant for, one after the other, if there are several. */
    private List<LivingEntity> inTurn = List.of();
    /** While something strikes that it has thrown before: whether that was the last blow of its attack. Otherwise null. */
    @Nullable
    private Boolean thrownLast;
    /** Somebody has parried its last attack, and it only goes on because another one is to follow in its streak. */
    private boolean fallsWithoutNext;
    /** How often it has staggered because it lost so much health. */
    private int staggers;
    private boolean killedByAnother;
    /** Server: where it belongs, if it has come out of a place of its own. */
    @Nullable
    private BossHome home;
    /** So long it has been dying. Minecraft's own counter would lay it on its side and paint it red. */
    private int dying;
    /** Client: up to which tick it has carried itself ahead, in the move that began at {@code carriedMove}, and how long it still trusts itself afterwards. */
    private int carriedTo;
    private int carriedMove = Integer.MIN_VALUE;
    private int trusts = -1;
    private final ServerLag lag = new ServerLag();
    /** Client: how far the current move is on this screen, and whether it has just heard of it. */
    private final MoveClock clock = new MoveClock();
    private boolean hearsOfMove;
    /** Client: where the current move has begun on the server. After a stutter the next message may already say where it has ended. */
    private Vec3 beginsAt = Vec3.ZERO;
    private boolean waitsThere;
    /** Server: its health right before the last blow. */
    private float healthBeforeBlow;
    /** Client: the move whose animation was begun last, and when. */
    @Nullable
    private BossMove played;
    private int playedSince;
    /** Client: what it shows besides the model. */
    @Nullable
    private Object show;

    protected MiniBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    // ---------------------------------------------------------------- what each of them says about itself

    /** The name of its files, and of its animations between {@code animation.} and the name of the move. */
    public abstract String getBossName();

    /** Everything it can do, with an introduction, a stagger and a death. The same list for every one of its kind; the clients know the moves by their place in it. */
    public abstract List<BossMove> getMoves();

    protected abstract BossStats getStats();

    public abstract BossColor getColor();

    /** One of its blows lands. */
    protected abstract void strike(BossMove move, int hit);

    /** A move has begun. */
    protected void whenBegun(BossMove move) {
    }

    /** It has lost so much health that something has to happen, see {@link #getStaggers}. */
    protected void whenWeakened() {
        this.stagger();
    }

    /** Every tick of a move, before its blows. */
    protected void during(BossMove move, int tick) {
    }

    /** When it has lost so much of its health it staggers, once each: parts of the whole, the largest first. */
    protected double[] getStaggers() {
        return new double[0];
    }

    /** Whether it may begin this now, apart from distance and pause. */
    protected boolean canBegin(BossMove move, LivingEntity target) {
        return true;
    }

    /** Which of its attacks may follow one another, see {@link BossStreak}. */
    public List<BossStreak> getStreaks() {
        return List.of();
    }

    /** Whether it may begin this as a part of a streak, apart from distance. Its pause does not count then. */
    protected boolean canFollow(BossMove move, LivingEntity target) {
        return this.canBegin(move, target);
    }

    /** Whether it is hurt enough for a streak that it only does then. */
    public boolean isFit(BossStreak streak) {
        return this.getHealth() <= this.getMaxHealth() * streak.below();
    }

    /** Whether nothing more important has come up than the rest of its streak. */
    protected boolean keepsStreak() {
        return true;
    }

    /**
     * Every tick between two moves: where it goes, if it does not simply walk up to its enemy.
     *
     * @return whether it has decided that itself
     */
    protected boolean hunt(LivingEntity target) {
        return false;
    }

    /** Whether neither a parry nor a runic attack brings it down in the middle of this. */
    protected boolean isUnstoppable(BossMove move) {
        return move.isUnstoppable();
    }

    /** For so many ticks from its beginning a move is not chosen again. */
    protected int getPause(BossMove move) {
        return move.getCooldown();
    }

    /** How many ticks it takes a breath between two moves. */
    protected int breathe() {
        return 6 + this.random.nextInt(15);
    }

    /** How much of the way of a move it covers: less than 1 stops it in front of its enemy. */
    protected double stride(BossMove move) {
        return 1.0D;
    }

    /** Whether it stands still in a move until that carries it ahead. Whoever swims drifts on for a moment, and only the server knows where it takes them. */
    protected boolean staysUntilItsWay(BossMove move) {
        return !this.isInWater();
    }

    /** The animation it moves with. */
    protected String getMovingAnimation() {
        return "walk";
    }

    protected String getStandingAnimation() {
        return "idle";
    }

    /** How fast the animation it moves or stands with plays, compared with how it was made: at another speed the feet would slide. */
    protected double getAnimationRate() {
        return 1.0D;
    }

    // ---------------------------------------------------------------- moves

    @Nullable
    public final BossMove getMove() {
        int place = this.entityData.get(MOVE);
        return place > 0 && place <= this.getMoves().size() ? this.getMoves().get(place - 1) : null;
    }

    /** Whether a move with this name is on. */
    public final boolean isDoing(String name) {
        BossMove move = this.getMove();
        return move != null && move.getName().equals(name);
    }

    public final int getMoveStart() {
        return this.entityData.get(MOVE_START);
    }

    /** Client: ticks since the current move began, as one sees it there. */
    public final double getMoveTick(float partialTick) {
        this.listen();
        return this.clock.getTick(partialTick);
    }

    /** Client: the server may have told of another move. */
    private void listen() {
        if (this.hearsOfMove) {
            this.hearsOfMove = false;
            this.clock.hear(this.entityData.get(MOVE_FROM), (int) this.level.getGameTime() - this.getMoveStart());
        }
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (MOVE_START.equals(data)) {
            this.hearsOfMove = true; // the rest of the message comes right after this
            this.beginsAt = this.toldPlace(); // the server has just told that, before the move
        }
    }

    /** Server: the current move is at this tick now. */
    private void tellMoveTick(int tick) {
        this.entityData.set(MOVE_FROM, tick);
        this.entityData.set(MOVE_START, (int) this.level.getGameTime() - tick);
    }

    /** Server: the tick of the current move, or -1. */
    public final int getMoveTick() {
        return this.progress.getTick();
    }

    /** The tick of the current move, on whichever side this is. */
    protected final double tickOfMove() {
        return this.level.isClientSide ? this.getMoveTick(0.0F) : this.getMoveTick();
    }

    /** Server: whom the current move was aimed at. */
    @Nullable
    protected final LivingEntity getMoveTarget() {
        return this.progress.getTarget();
    }

    /** Server: whom a blow of the current move is meant for, counted from 0. An attack that strikes at several places goes for everybody in turn. */
    @Nullable
    protected final LivingEntity getMoveTarget(int blow) {
        LivingEntity foe = Foes.nextOf(this.inTurn, blow, this);
        return foe == null ? this.getMoveTarget() : foe;
    }

    /** Whether the blows of an attack may go for these two, one right after the other. */
    protected boolean strikesBoth(BossMove move, LivingEntity before, LivingEntity other) {
        return this.distanceBetweenBodies(other) <= move.getFarthest() + 1.0D && this.canReach(other);
    }

    public final Foes getFoes() {
        return this.foes;
    }

    @Override
    public final Fighters getFighters() {
        return this.fighters;
    }

    /** So many times as likely it does this because of how many it would reach. */
    public final double crowd(BossMove move, LivingEntity aimed) {
        return move.isInTurn() ? this.foes.crowd(other -> this.strikesBoth(move, aimed, other), aimed) : this.foes.crowd(move.getArea(), aimed);
    }

    /** Somebody whom it has to answer before anything else, or null. */
    @Nullable
    protected LivingEntity mustAnswer() {
        return null;
    }

    /** Whether it has turned to somebody when this attack strikes. If only one fights it, it has been looking at them all the time. */
    protected boolean turnsTo(BossMove move, LivingEntity foe) {
        if (this.foes.all().size() < 2 || move.getArea() != null && move.getArea().isAround()) {
            return true;
        }
        Vec3 way = foe.position().subtract(this.position());
        double aside = Math.abs(Mth.wrapDegrees(Turn.minecraftYaw(way.x, way.z) - this.getYRot()));
        return aside <= move.getTurn() + LITTLE_ASIDE;
    }

    /** How many ticks pass from the beginning of its death until it is gone. Some still lie there after their last movement, while they dissolve. */
    public int getDeathTime() {
        return this.findMove(BossMove.DEATH).getDuration();
    }

    public final BossMove findMove(String name) {
        for (BossMove move : this.getMoves()) {
            if (move.getName().equals(name)) {
                return move;
            }
        }
        throw new IllegalArgumentException(this.getBossName() + " has no move " + name);
    }

    /** What the recording of a move is called, from its beginning to its end. */
    public String getRecording(BossMove move) {
        return move.getName();
    }

    /** A move is broken off: nothing of it may be heard any more. */
    protected void silence(BossMove move) {
        BossSounds.silence(this, this.getRecording(move));
    }

    /** Begins a move, whatever it was doing. It plays out by itself, also when its target is gone by then. */
    public final void begin(BossMove move, @Nullable LivingEntity target) {
        int place = this.getMoves().indexOf(move);
        BossMove before = this.getMove();
        // Whatever could be followed by the next one plays out, also under the next one.
        if (before != null && (move.getName().equals(BossMove.STAGGER) || move.getName().equals(BossMove.DEATH) || this.progress.getTick() < before.getFreeFrom())) {
            this.silence(before);
        }
        this.streak.begins(move);
        this.fallsWithoutNext = false;
        this.balance.forget();
        if (before != null && before.getName().equals(BossMove.STAGGER) && !move.getName().equals(BossMove.STAGGER)) {
            this.balance.rise(this.tickCount);
        }
        this.entityData.set(MOVE, (byte) (place + 1));
        this.tellMoveTick(0);
        this.ready[place] = this.tickCount + this.getPause(move);
        this.progress.start(target);
        this.inTurn = target != null && move.isInTurn() ? this.foes.inTurn(target, (last, other) -> this.strikesBoth(move, last, other)) : List.of();
        if (move.getWeight() > 0 || move.getHits() > 0) {
            this.foes.attacks(target, this.inTurn);
        }
        this.getNavigation().stop();
        if (this.onGround) { // its last step is over, or it would slide on for a moment
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
        }
        this.updateControlFlags();
        SoundEvent sound = BossSounds.of(this.getBossName(), this.getRecording(move));
        if (sound != null) {
            this.playSound(sound, FAR_SOUND, 1.0F);
        }
        this.whenBegun(move);
    }

    /** Begins the first attack of a streak. The others follow by themselves, as long as they reach their enemy. */
    public final void begin(BossStreak streak, LivingEntity target) {
        this.streak.start(streak, target);
        this.begin(streak.first(), target);
    }

    public final StreakProgress getStreak() {
        return this.streak;
    }

    /** Goes on with the current move from another of its ticks, for example where it gets up again after it has missed. Whom it was aimed at is forgotten. */
    protected final void skipTo(int tick) {
        this.tellMoveTick(tick);
        this.progress.resume(tick);
    }

    /** Whether it can begin an attack: nothing is on, or only the end of one after which the next may follow. */
    public final boolean isFree() {
        BossMove move = this.getMove();
        return move == null || this.progress.getTick() >= move.getFreeFrom();
    }

    public final boolean isReady(BossMove move) {
        return this.tickCount >= this.ready[this.getMoves().indexOf(move)];
    }

    /** Which way it is facing, on the ground. */
    public final Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, this.getYRot());
    }

    /** A place so many blocks ahead of it, to its right and above its feet. */
    public final Vec3 place(double ahead, double right, double up) {
        Vec3 forward = this.forward();
        return this.position().add(forward.x * ahead - forward.z * right, up, forward.z * ahead + forward.x * right);
    }

    /** Whether there is no wall between them. */
    public boolean canReach(LivingEntity victim) {
        return this.hasLineOfSight(victim);
    }

    private void advanceMove() {
        BossMove move = this.getMove();
        if (move == null) {
            return;
        }
        int tick = this.progress.getTick();
        int start = (int) this.level.getGameTime() - tick;
        if (Math.abs(start - this.getMoveStart()) > 2) { // it stood still for a while, too far away from every player to be simulated
            this.tellMoveTick(tick);
        }
        this.aim(move, tick, this.progress.getTarget());
        if (move.isCarried()) {
            this.entityData.set(STRIDE, (float) this.stride(move));
            Vec3 step = this.step(move, tick, tick + 1);
            if (step.lengthSqr() > 0.0D) {
                this.move(MoverType.SELF, step);
            }
        }
        if (move.getName().equals(BossMove.STAGGER)) {
            Integer other = this.balance.goesOnAt(move, tick, this.tickCount);
            if (other != null) {
                this.skipTo(other);
                if (other > tick) { // sooner than the recording of the whole stagger ends
                    this.silence(move);
                }
            }
        }
        this.during(move, tick);
        if (this.getMove() == move && this.progress.tick(this, move::hitsAt, move.getDuration(), () -> this.strike(move, move.hitNumber(this.progress.getTick())))) {
            this.end(move);
        }
    }

    /** Every tick of a move, before it goes anywhere: it turns towards its enemy. */
    protected void aim(BossMove move, int tick, @Nullable LivingEntity target) {
        if (target != null && move.aimsAt(tick)) {
            this.turnTo(target.position(), move.getTurnSpeed());
            this.hasImpulse |= move.isCarried(); // the clients carry it themselves, so they have to know at once which way it faces, and not only every third tick
        }
    }

    /** How the game carries it from one tick of a move to a later one. Server and clients both ask for it. */
    protected Vec3 step(BossMove move, int from, int to) {
        return this.forward().scale((move.ahead(to) - move.ahead(from)) * this.entityData.get(STRIDE));
    }

    private void end(BossMove move) {
        this.entityData.set(MOVE, (byte) 0);
        if (move.getName().equals(BossMove.INTRO)) {
            this.entityData.set(INTRODUCED, true);
        } else if (move.getName().equals(BossMove.STAGGER)) {
            this.balance.rise(this.tickCount);
        }
        this.updateControlFlags();
    }

    /** Whatever it was doing is over, without the rest of it. */
    protected final void breakOff() {
        this.progress.resume(-1);
        this.entityData.set(MOVE, (byte) 0);
        this.updateControlFlags();
    }

    protected final void turnTo(Vec3 place, float degrees) {
        double x = place.x - this.getX();
        double z = place.z - this.getZ();
        if (x * x + z * z > 0.01D) {
            float yaw = Mth.approachDegrees(this.getYRot(), Turn.minecraftYaw(x, z), degrees);
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;
        }
    }

    /** Falls out of whatever it was doing, but not out of its death. */
    public final void stagger() {
        if (this.isAlive()) {
            this.begin(this.findMove(BossMove.STAGGER), this.getTarget());
        }
    }

    /** The same because of what somebody has done, if that can bring it down again already. @return whether it did */
    protected final boolean stagger(BossPush push) {
        if (!this.isAlive() || !this.yieldsTo(push)) {
            return false;
        }
        this.stagger();
        this.balance.spend(push);
        return true;
    }

    /** Server: whether this would bring it down now. After each time it takes a while until it does again. */
    public final boolean yieldsTo(BossPush push) {
        return this.balance.yieldsTo(push, this.tickCount);
    }

    /** Whether it does the same attack again right after this one. */
    protected boolean repeats(BossMove move) {
        return false;
    }

    /** Server: whether what strikes now is the last blow of its attack. In a streak another attack may follow all the same. */
    public final boolean isLastBlow() {
        BossMove move = this.getMove();
        return this.thrownLast != null ? this.thrownLast : move == null || move.isLastBlow(this.progress.getTick()) && !this.repeats(move);
    }

    /**
     * Server: strikes with something that it has thrown before.
     *
     * @param last whether that was the last blow of its attack when it threw it, see {@link #isLastBlow}
     */
    public final <T> T strikeFromAfar(boolean last, Supplier<T> blow) {
        this.thrownLast = last;
        try {
            return blow.get();
        } finally {
            this.thrownLast = null;
        }
    }

    public final boolean isStrikingFromAfar() {
        return this.thrownLast != null;
    }

    /**
     * Server: somebody parries what strikes now. If something else follows on it, or a parry has brought it down not long ago, they are safe from this one blow only.
     *
     * @return whether it goes on for now. If the rest of its streak does not come after all, it falls then
     */
    public final boolean goesOnAfterParry() {
        if (!this.isLastBlow() || !this.yieldsTo(BossPush.PARRY)) {
            return true;
        }
        this.fallsWithoutNext = this.streak.next() != null;
        return this.fallsWithoutNext;
    }

    /** Server: its streak ends early, because the next attack would not get to its enemy. */
    final void breakOffStreak() {
        this.streak.end();
        if (this.fallsWithoutNext) {
            this.whenParried();
        }
    }

    /** Somebody has parried the last thing it did with the Guardian Shield: that ends its streak and brings it down, if no parry has done so for a while. */
    public final void whenParried() {
        this.streak.end();
        this.balance.parry(this.tickCount, BossMove.ticks(MiniBossSettings.PARRY_STAGGER.get()));
    }

    /**
     * A blow of a runic attack has hurt it. The first one brings it down, if no other runic attack has done so for a while, and the others keep it there.
     *
     * @param attack the same object for all blows of one attack
     */
    public final void whenStruckByRunes(Object attack) {
        this.balance.strike(attack, this.tickCount, BossMove.ticks(MiniBossSettings.RUNIC_STAGGER.get()));
    }

    /** Whether a runic attack that hurts it right now can bring it down, a light one or a heavy one. */
    public boolean yieldsToRunes(boolean heavy) {
        return true;
    }

    /** Before and after everything it does in a tick, but never while a blow of its own is under way. */
    private void fallIfPushed() {
        int ticks = this.balance.takePush();
        BossMove move = this.getMove();
        if (ticks <= 0 || !this.isAlive() || !this.isIntroduced() || move != null && this.isUnstoppable(move)) {
            this.balance.withstand();
            return;
        }
        BossMove stagger = this.findMove(BossMove.STAGGER);
        if (!this.isDoing(BossMove.STAGGER)) {
            this.begin(stagger, this.getTarget());
            this.balance.fall(stagger, this.tickCount, ticks);
        } else if (stagger.getLies() != null && this.getMoveTick() > stagger.getLies()[1]) {
            this.skipTo(stagger.getLies()[0]);
            this.balance.fallBack(this.tickCount, ticks);
        } else {
            this.balance.hold(this.tickCount, ticks);
        }
    }

    // ---------------------------------------------------------------- the way ahead, on a client

    /**
     * On its way ahead a client moves it by itself, in step with the animation. The server only tells every third tick where it is, and that is shown over
     * three more, so it would arrive blocks behind its own blow.
     */
    private void carryItself() {
        BossMove move = this.getMove();
        int tick = (int) this.getMoveTick(0.0F);
        if (move == null || !move.isCarriedAt(tick)) {
            boolean isAhead = this.trusts > 0 && this.lag.isComing(this.position(), this.toldPlace());
            if (this.trusts > 1 || !isAhead) {
                this.trusts = Math.max(-1, this.trusts - 1);
            }
            return;
        }
        this.lag.begin();
        if (this.carriedMove != this.getMoveStart()) { // also when one such move follows right on another
            this.carriedMove = this.getMoveStart();
            this.carriedTo = tick;
            this.waitsThere = false;
        }
        Vec3 step = tick + 1 > this.carriedTo ? this.step(move, this.carriedTo, tick + 1) : Vec3.ZERO;
        if (step.lengthSqr() > 0.0D) {
            // A little downwards too: only whoever stands on the ground climbs a step.
            this.move(MoverType.SELF, this.isNoGravity() ? step : step.add(0.0D, -0.1D, 0.0D));
        }
        this.carriedTo = Math.max(this.carriedTo, tick + 1);
        this.trusts = TRUSTS_ITSELF;
    }

    /** Client: where the server has it, as far as one has heard. */
    private Vec3 toldPlace() {
        return this.getPositionCodec().decode(0L, 0L, 0L);
    }

    /** Client: a move is on that carries it, but not yet. */
    private boolean waitsForItsWay() {
        BossMove move = this.getMove();
        return move != null && move.isCarried() && this.carriedMove != this.getMoveStart() && this.staysUntilItsWay(move);
    }

    /** As long as it has carried itself, and a moment longer, the place it is at counts and not the one that the server has told. */
    private void trustItself() {
        if (this.trusts > 0) { // only turned by the server, and let down where there is no ground
            this.lerpX = this.getX();
            this.lerpZ = this.getZ();
            this.lerpY = this.onGround || this.isNoGravity() ? this.getY() : this.lerpY;
        } else if (this.waitsForItsWay()) { // the server may be on the way already, which it still has to go here as well
            this.waitsThere = true;
            Vec3 missing = this.beginsAt.subtract(this.position());
            double part = LONGEST_CATCH_UP / Math.max(LONGEST_CATCH_UP, missing.horizontalDistance());
            boolean turns = this.lerpSteps > 0;
            this.lerpTo(this.getX() + missing.x * part, turns ? this.lerpY : this.getY(), this.getZ() + missing.z * part, turns ? (float) this.lerpYRot : this.getYRot(), turns ? (float) this.lerpXRot : this.getXRot(), 1, false);
        } else if (this.trusts == 0 || this.waitsThere) { // now to the last place that the server has told
            this.waitsThere = false;
            Vec3 told = this.toldPlace();
            boolean turns = this.lerpSteps > 0;
            this.lerpTo(told.x, told.y, told.z, turns ? (float) this.lerpYRot : this.getYRot(), turns ? (float) this.lerpXRot : this.getXRot(), 3, false);
        }
        if (this.getMove() != null && this.getMove().isCarried()) {
            this.lerpSteps = Math.min(this.lerpSteps, 1); // it turns at once as well, or it would go the way it faced before
        }
    }

    // ---------------------------------------------------------------- what a client keeps for it

    /** What a client shows besides the model, or nothing on a server. It is kept here so that it goes when the boss goes. */
    @Nullable
    public final Object getShow() {
        return this.show;
    }

    public final void setShow(Object show) {
        this.show = show;
    }

    // ---------------------------------------------------------------- its life

    public final boolean isIntroduced() {
        return this.entityData.get(INTRODUCED);
    }

    @Override
    public void tick() {
        if (this.level.isClientSide) {
            this.listen();
            this.clock.tick();
            this.trustItself();
        } else {
            this.fallIfPushed(); // whoever was struck since its last tick does not begin anything any more, not even a change
            if (this.isAsleep()) { // no hook and no blast drags it off
                this.setDeltaMovement(0.0D, Math.min(0.0D, this.getDeltaMovement().y), 0.0D);
            }
        }
        super.tick();
        if (this.level.isClientSide) {
            this.carryItself();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BossViews.tick(this));
        } else if (this.isAlive()) {
            this.act();
        }
    }

    /** It lies in this place, in the first picture of its introduction, until somebody comes or strikes it. Later it goes back there. */
    public final void sleepsAt(BossHome home) {
        this.home = home;
        this.entityData.set(ASLEEP, true);
        this.updateControlFlags(); // the game itself does that only every few ticks, and it could look round or walk off before
        this.bossEvent.setVisible(false);
    }

    public final boolean isAsleep() {
        return this.entityData.get(ASLEEP);
    }

    /** Somebody has done something to it, or to what it guards. If it sleeps and can fight them, it wakes. */
    public final void disturb(@Nullable Entity by) {
        if (this.isAsleep() && !this.level.isClientSide && this.level.getDifficulty() != Difficulty.PEACEFUL && by instanceof Player && BossCompany.FIGHTS.test(by)) {
            this.wakeUp();
        }
    }

    private void wakeUp() {
        this.entityData.set(ASLEEP, false);
        this.bossEvent.setVisible(true);
        this.home.wakes(this);
        if (!this.isSeenAsleep()) {
            this.faceNearestPlayer();
        }
        this.begin(this.findMove(BossMove.INTRO), null);
    }

    /** Whether one sees it lie there. Then it turns to its visitor little by little while it wakes, otherwise before that. */
    protected boolean isSeenAsleep() {
        return true;
    }

    private void turnToVisitor() {
        if (this.home != null && this.isSeenAsleep() && this.isDoing(BossMove.INTRO) && this.progress.getTick() < WAKES_TURNING) {
            this.faceNearestPlayer(360.0F / WAKES_TURNING);
        }
    }

    /** Nobody is left whom it could fight. */
    private boolean goesHome() {
        if (this.home == null || this.tickCount % BossCompany.LOOKS != 0 || !this.home.calls(this)) {
            return false;
        }
        this.level.broadcastEntityEvent(this, EntityEvent.POOF);
        this.discard();
        return true;
    }

    /** However it is taken away, its place has it again, unless it was beaten. */
    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (this.home != null && !this.level.isClientSide && reason == RemovalReason.DISCARDED && !this.isDeadOrDying()) {
            this.home.takesBack(this);
        }
        super.remove(reason);
    }

    /** Whoever belongs somewhere does not leave their world. */
    @Override
    public boolean canChangeDimensions() {
        return this.home == null && super.canChangeDimensions();
    }

    /** Server: one tick of what it does. */
    private void act() {
        if (this.goesHome() || this.isAsleep() && !this.home.isVisited(this)) {
            return;
        }
        if (this.isAsleep()) {
            this.wakeUp();
        }
        this.turnToVisitor();
        if (this.getMove() == null) {
            this.setYRot(this.yBodyRot); // whoever stands turns the body after the head, and its blows have to go that way too
        }
        if (!this.isIntroduced() && this.getMove() == null) {
            this.faceNearestPlayer();
            this.begin(this.findMove(BossMove.INTRO), null);
        }
        this.advanceMove();
        this.fallIfPushed();
        this.keepApart();
        this.bossEvent.setProgress(this.isIntroduced() ? this.getHealth() / this.getMaxHealth()
                : Mth.clamp((float) this.progress.getTick() / this.findMove(BossMove.INTRO).getDuration(), 0.0F, 1.0F));
    }

    /** Nobody who runs into it shoves it aside. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return !this.isAsleep() && super.isPushedByFluid();
    }

    /** Two of them do not stand in one another all the same. */
    private void keepApart() {
        if (this.getMove() != null) {
            return;
        }
        for (MiniBoss other : this.level.getEntitiesOfClass(MiniBoss.class, this.getBoundingBox(), one -> one != this && one.isAlive())) {
            Vec3 away = this.position().subtract(other.position()).multiply(1.0D, 0.0D, 1.0D);
            away = away.lengthSqr() < 1.0E-4D ? new Vec3(this.getId() < other.getId() ? 1.0D : -1.0D, 0.0D, 0.0D) : away.normalize();
            this.push(away.x * 0.05D, 0.0D, away.z * 0.05D);
        }
    }

    /** No cart or boat carries it off. */
    @Override
    protected boolean canRide(@NotNull Entity vehicle) {
        return false;
    }

    private void faceNearestPlayer() {
        this.faceNearestPlayer(360.0F);
    }

    /** One that was woken looks for whom it can fight, one from a spawn egg for anybody. */
    private void faceNearestPlayer(float degrees) {
        Player player = this.home == null ? this.level.getNearestPlayer(this, 64.0D) : this.level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 64.0D, BossCompany.FIGHTS);
        if (player != null) {
            this.turnTo(player.position(), degrees);
        }
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (!this.isIntroduced() && !source.isBypassInvul()) {
            this.disturb(source.getEntity());
            return false;
        }
        this.healthBeforeBlow = this.getHealth();
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level.isClientSide && source.getEntity() instanceof LivingEntity foe) {
            this.foes.hurtBy(foe, this.healthBeforeBlow - this.getHealth());
        }
        double[] staggersAt = this.getStaggers();
        if (hurt && this.isAlive() && this.staggers < staggersAt.length && this.getHealth() <= this.getMaxHealth() * staggersAt[this.staggers]) {
            this.staggers++;
            this.whenWeakened();
        }
        return hurt;
    }

    @Override
    public void die(@NotNull DamageSource source) {
        // Fire, for one, has no owner any more. Who struck before that has to be asked now: while it dies the game forgets it.
        this.killedByAnother = (source.getEntity() instanceof LivingEntity killer ? killer : this.getKillCredit()) instanceof MiniBoss;
        boolean isBeaten = !this.killedByAnother && this.lastHurtByPlayerTime > 0; // the same that its things depend on
        super.die(source);
        if (!this.level.isClientSide && this.dead && !this.isDoing(BossMove.DEATH)) {
            this.begin(this.findMove(BossMove.DEATH), null);
            this.bossEvent.setVisible(false);
            if (this.home != null) {
                this.home.lostIt(this, isBeaten);
            }
            if (isBeaten) {
                Victories.over(this);
            }
        }
    }

    @Override
    protected void tickDeath() {
        if (++this.dying >= this.getDeathTime() && !this.level.isClientSide && !this.isRemoved()) {
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public int getExperienceReward() {
        return this.getStats().experience().get();
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        SoundEvent heavy = BossSounds.isHeavy(this.healthBeforeBlow - this.getHealth()) ? BossSounds.of(this.getBossName(), "hurt_heavy") : null;
        return heavy == null ? BossSounds.of(this.getBossName(), "hurt") : heavy;
    }

    @Override
    protected float getSoundVolume() {
        return BossSounds.CRIES;
    }

    /** Its death is a move, with a sound that lasts as long. */
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    /** Until it has introduced itself nothing gets hold of it, no push and no effect. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (this.isIntroduced()) {
            super.knockback(strength, x, z);
        }
    }

    @Override
    public boolean canBeAffected(@NotNull MobEffectInstance effect) {
        return this.isIntroduced() && super.canBeAffected(effect);
    }

    /** Whoever was killed by another mini boss leaves nothing behind, neither things nor experience, even if a player had struck them before. */
    @Override
    protected void dropAllDeathLoot(@NotNull DamageSource source) {
        if (!this.killedByAnother) {
            super.dropAllDeathLoot(source);
        }
    }

    @Override
    public @NotNull Component getDisplayName() {
        return super.getDisplayName().copy().withStyle(style -> style.withColor(this.getColor().ofName()));
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    /** It never goes away by itself. The idle timer has to be reset all the same, or it would stop walking about after a while. */
    @Override
    public void checkDespawn() {
        this.noActionTime = 0;
    }

    @Override
    public void startSeenByPlayer(@NotNull ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(@NotNull ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    // ---------------------------------------------------------------- behaviour

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BossFightGoal(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return MiniBoss.this.getMove() == null && !MiniBoss.this.isAsleep() && super.canUse(); // a move plays out in its place, also when there is no enemy any more
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return MiniBoss.this.getTarget() == null && super.canUse(); // if it fights somebody already, the first blow of somebody else does not distract it at once
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new FoesGoal(this::getFoes));
    }

    /** While a move is on, its feet belong to the animation. */
    @Override
    protected void updateControlFlags() {
        super.updateControlFlags();
        if (this.getMove() != null || this.isAsleep()) {
            this.goalSelector.setControlFlag(Goal.Flag.JUMP, false);
            if (!this.isIntroduced()) {
                this.goalSelector.setControlFlag(Goal.Flag.MOVE, false);
                this.goalSelector.setControlFlag(Goal.Flag.LOOK, false);
            }
        }
    }

    /** In a move the whole body follows it. Otherwise a mob may look up to 75 degrees aside. */
    @Override
    protected @NotNull BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (MiniBoss.this.getMove() != null || MiniBoss.this.isAsleep()) {
                    MiniBoss.this.yBodyRot = Mth.approachDegrees(MiniBoss.this.yBodyRot, MiniBoss.this.getYRot(), 25.0F);
                    MiniBoss.this.yHeadRot = MiniBoss.this.yBodyRot;
                } else {
                    super.clientTick();
                }
            }
        };
    }

    /** How far it is from this one, from body to body. */
    public final double distanceBetweenBodies(LivingEntity other) {
        return ThorShieldKnockback.surfaceDistance(this, other);
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MOVE, (byte) 0);
        this.entityData.define(MOVE_START, 0);
        this.entityData.define(MOVE_FROM, 0);
        this.entityData.define(INTRODUCED, false);
        this.entityData.define(ASLEEP, false);
        this.entityData.define(STRIDE, 1.0F);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Introduced", this.isIntroduced());
        tag.putInt("Staggers", this.staggers);
        tag.put("Fighters", this.fighters.save());
        if (this.home != null) {
            tag.put("Home", this.home.save());
            tag.putBoolean("Asleep", this.isAsleep());
        }
        BossMove move = this.getMove();
        if (move != null) {
            tag.putString("Move", move.getName());
            tag.putInt("MoveTick", Math.max(0, this.progress.getTick()));
        }
        tag.putIntArray("Pauses", Arrays.stream(this.ready).map(age -> Math.max(0, age - this.tickCount)).toArray());
        tag.putIntArray("StaggerPauses", this.balance.getPauses(this.tickCount));
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(INTRODUCED, tag.getBoolean("Introduced"));
        this.staggers = tag.getInt("Staggers");
        this.fighters.load(tag.getCompound("Fighters"));
        this.home = tag.contains("Home") ? BossHome.load(tag.getCompound("Home")) : null;
        this.entityData.set(ASLEEP, this.home != null && tag.getBoolean("Asleep"));
        int[] pauses = tag.getIntArray("Pauses");
        for (int i = 0; i < Math.min(pauses.length, this.ready.length); i++) {
            this.ready[i] = this.tickCount + pauses[i];
        }
        this.balance.setPauses(tag.getIntArray("StaggerPauses"), this.tickCount);
        String saved = tag.getString("Move");
        for (BossMove move : this.getMoves()) { // an unknown one, from another version, is simply over
            if (move.getName().equals(saved)) {
                int tick = tag.getInt("MoveTick");
                this.entityData.set(MOVE, (byte) (this.getMoves().indexOf(move) + 1));
                this.tellMoveTick(tick);
                this.progress.resume(tick);
            }
        }
        this.bossEvent.setName(this.getDisplayName());
        this.bossEvent.setVisible(this.getHealth() > 0.0F && !this.isAsleep()); // or somebody who is dying would show a full bar again
    }

    // ---------------------------------------------------------------- animation

    private String animation(String name) {
        return "animation." + this.getBossName() + "." + name;
    }

    /**
     * How long the pose it was in fades out when a move begins. If that cuts off another one, its weapon may still be on its other side: then it has most of the time in which the new move only
     * gathers strength, or the weapon would fly round at once.
     */
    private double blendTicks(BossMove move) {
        boolean cutsOff = this.played != null && this.getMoveStart() - this.playedSince < this.played.getDuration();
        return cutsOff ? Mth.clamp(move.getWindUp() * 0.6D, SHORTEST_BLEND, LONGEST_BLEND) : SHORTEST_BLEND;
    }

    private <E extends IAnimatable> PlayState animate(AnimationEvent<E> event) {
        BossMove move = this.getMove();
        if (move != null) {
            double elapsed = this.getMoveTick(event.getPartialTick());
            // The dead lie in the last picture until they are gone.
            if (elapsed < move.getDuration() || move.getName().equals(BossMove.DEATH)) {
                if (event.getController() instanceof SyncedAnimationController<?> controller) {
                    if (this.played == null || this.playedSince != this.getMoveStart()) {
                        controller.setBlendTicks(this.blendTicks(move));
                        this.played = move;
                        this.playedSince = this.getMoveStart();
                    }
                    controller.playInStep(this.animation(move.getName()), this.getMoveStart(), partialTick -> Math.min(this.getMoveTick(partialTick), move.getDuration() - 0.1D));
                }
                return PlayState.CONTINUE;
            }
        }
        if (this.isAsleep() && event.getController() instanceof SyncedAnimationController<?> controller) {
            controller.playInStep(this.animation(BossMove.INTRO), this.getMoveStart(), partialTick -> 0.0D);
            return PlayState.CONTINUE;
        }
        String name = event.isMoving() ? this.getMovingAnimation() : this.getStandingAnimation();
        if (event.getController() instanceof SyncedAnimationController<?> controller) {
            controller.setRate(this.getAnimationRate());
            controller.setBlendTicks(SHORTEST_BLEND);
        }
        event.getController().setAnimation(new AnimationBuilder().addAnimation(this.animation(name), ILoopType.EDefaultLoopTypes.LOOP));
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new SyncedAnimationController<>(this, "controller", 0, this::animate).withBlending().standingOn(this.getLegs(), this::aboveGround));
    }

    /** Which bones it stands on, see {@link BossLegs}. */
    protected List<String> getLegs() {
        return BossLegs.TWO;
    }

    /** How many blocks it is above the ground in this picture. What swims has none below it. */
    private double aboveGround(float partialTick) {
        double height = this.getPosition(partialTick).y;
        if (this.onGround) { // the ground below its middle may be lower than the edge on which it stands. And that it has landed is known before one sees it arrive
            return Math.max(0.0D, height - this.getY());
        }
        double ground = this.isInWater() ? GroundSurface.NONE : GroundSurface.at(this.level, this.getX(), this.getZ(), height, 0.5D, LOOKS_DOWN);
        return ground == GroundSurface.NONE ? LOOKS_DOWN : Math.max(0.0D, height - ground);
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
