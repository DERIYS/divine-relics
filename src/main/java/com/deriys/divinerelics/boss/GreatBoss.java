package com.deriys.divinerelics.boss;

import com.deriys.divinerelics.init.DREntityData;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A boss on the level of Thor. It fights like a {@link MiniBoss}, and besides that it flies to where its enemy really is, turns towards them again before every single blow, marks the places it
 * will hit, and becomes another one when it is badly hurt.
 */
public abstract class GreatBoss extends MiniBoss {
    /** At most so many degrees it turns in a tick: 540 in a second. Whoever gets behind it faster than that has earned it. */
    private static final float FASTEST_TURN = 27.0F;
    /** How wide a player is, for ranges from body to body. */
    private static final double A_PLAYER = 0.6D;
    /** At most so many blocks it flies in a tick over the ground: 28 in a second. */
    private static final double FASTEST_FLIGHT = 1.4D;
    /** It counts on its enemy to walk on, but not farther than that. */
    private static final double EXPECTS = 2.0D;
    /** It flies to somebody who stands so much higher or lower. */
    protected static final double CLIMBS = 3.0D;
    protected static final double SINKS = 6.0D;
    /** So many ticks before a blow it does not turn any more: a late step aside gets one out of it. */
    private static final int STOPS_TURNING = 3;
    private static final int SHORTEST_TURN = 5;
    /** From this height on it is in the air. */
    private static final double ALOFT = 0.01D;

    /** Where its flight began, and then which way, how far and how high it goes. */
    private static final EntityDataAccessor<Vec3> TAKE_OFF = SynchedEntityData.defineId(GreatBoss.class, DREntityData.PLACE);
    private static final EntityDataAccessor<Vec3> COURSE = SynchedEntityData.defineId(GreatBoss.class, DREntityData.PLACE);
    /** To which flight of which move these two belong. */
    private static final EntityDataAccessor<Integer> FLIGHT = SynchedEntityData.defineId(GreatBoss.class, EntityDataSerializers.INT);
    /** The place on the ground that the next blow will hit. */
    private static final EntityDataAccessor<Vec3> MARK = SynchedEntityData.defineId(GreatBoss.class, DREntityData.PLACE);
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(GreatBoss.class, EntityDataSerializers.BYTE);

    /** Server: how everybody it fights has walked lately. */
    private final Map<LivingEntity, EnemyMotion> motions = new HashMap<>();
    /** Server: the flight that is on, or was the last one of this move. */
    @Nullable
    private BossFlight flight;
    /** Server: whom each blow of the current move has struck already. */
    private final Map<Integer, Set<UUID>> struck = new HashMap<>();
    private final BossVoice voice = new BossVoice(this, this.getShouts());

    protected GreatBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    // ---------------------------------------------------------------- phases

    /** 0 at first, and one more each time it has become another one. */
    public final int getPhase() {
        return this.entityData.get(PHASE);
    }

    protected final void setPhase(int phase) {
        this.entityData.set(PHASE, (byte) phase);
    }

    // ---------------------------------------------------------------- shouting

    /** When it shouts, and what. The same list for every one of its kind. */
    protected abstract List<BossVoice.Moment> getShouts();

    @Override
    protected void during(BossMove move, int tick) {
        this.voice.during(move, tick);
    }

    @Override
    protected void silence(BossMove move) {
        super.silence(move);
        this.voice.breakOff();
    }

    // ---------------------------------------------------------------- turning

    @Override
    protected void aim(BossMove move, int tick, @Nullable LivingEntity enemy) {
        LivingEntity target = move.isInTurn() && this.getMoveTarget(this.nextBlow(move, tick)) != null ? this.getMoveTarget(this.nextBlow(move, tick)) : enemy;
        this.mark(move, tick, target);
        if (target == null) {
            return;
        }
        for (int[] turn : move.getTurns()) {
            int until = this.lastTurn(move, turn[1]);
            this.turnSoftly(target.position(), Math.min(turn[0], until - SHORTEST_TURN), until, tick);
        }
        for (BossFlight flight : move.getFlights()) {
            Vec3 goal = this.isMarked(move, flight, tick) ? this.getMark() : target.position();
            this.turnSoftly(goal, flight.looks(), flight.turnedAt(), tick);
            this.turnSoftly(goal, flight.turnedAt(), flight.lock(), tick);
        }
        this.hasImpulse |= move.isCarried(); // see MiniBoss
    }

    /** For which blow it gathers strength at this tick, counted from 0. */
    protected int nextBlow(BossMove move, int tick) {
        int blow = 0;
        while (blow < move.getHits() - 1 && move.getHit(blow) < tick) {
            blow++;
        }
        return blow;
    }

    /** It turns so fast that it can go for anybody. */
    @Override
    protected boolean turnsTo(BossMove move, LivingEntity foe) {
        return true;
    }

    /** A turn that would go on until a blow ends right before it: from then on it does not follow anybody any more. */
    private int lastTurn(BossMove move, int until) {
        for (int hit = 0; hit < move.getHits(); hit++) {
            if (until > move.getHit(hit) - STOPS_TURNING && until <= move.getHit(hit)) {
                return move.getHit(hit) - STOPS_TURNING;
            }
        }
        return until;
    }

    /** It turns so that it faces the place at {@code to}: softly at both ends, whatever is still missing. */
    private void turnSoftly(Vec3 place, int from, int to, int tick) {
        if (tick < from || tick >= to) {
            return;
        }
        double before = Curves.smooth((double) (tick - from) / (to - from));
        double after = Curves.smooth((double) (tick + 1 - from) / (to - from));
        Vec3 way = place.subtract(this.position());
        double missing = Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-way.x, way.z)) - this.getYRot()));
        this.turnTo(place, (float) Math.min(FASTEST_TURN, missing * (after - before) / (1.0D - before)));
    }

    // ---------------------------------------------------------------- marked places

    /** The place that the next blow will hit, or that the last one has hit. */
    public final Vec3 getMark() {
        return this.entityData.get(MARK);
    }

    private void mark(BossMove move, int tick, @Nullable LivingEntity target) {
        for (BossMark mark : move.getMarks()) {
            if (tick == mark.shown() || tick > mark.shown() && tick <= mark.locked()) {
                Vec3 stays = tick == mark.shown() ? this.position() : this.getMark();
                this.entityData.set(MARK, this.groundAt(target == null ? stays : target.position(), 4));
            }
        }
    }

    /** The ground right there or at most so many blocks below, or the place itself if there is none. */
    protected final Vec3 groundAt(Vec3 place, int down) {
        double ground = GroundSurface.nearest(this.level, place.x, place.z, place.y, 1, down);
        return Double.isInfinite(ground) ? place : new Vec3(place.x, ground, place.z);
    }

    /** Whether a flight ends at a marked place instead of at the enemy, so that it does not follow them out of it. As long as nobody sees the mark, it goes for the enemy. */
    private boolean isMarked(BossMove move, BossFlight flight, int tick) {
        return move.getMarks().stream().anyMatch(mark -> mark.blow() == flight.to() && tick >= mark.shown());
    }

    // ---------------------------------------------------------------- flying

    /** Which flight this is, so that a client never goes on with an old one. */
    private int flightId(BossMove move, BossFlight flight) {
        return this.getMoveStart() * 8 + move.getFlights().indexOf(flight);
    }

    @Override
    protected Vec3 step(BossMove move, int from, int to) {
        BossFlight flight = move.flightAt(from);
        if (flight == null) {
            return this.forward().scale(move.ahead(to) - move.ahead(from)).add(0.0D, move.up(to) - move.up(from), 0.0D);
        }
        if (!this.level.isClientSide) {
            this.setCourse(move, flight, from);
        } else if (this.entityData.get(FLIGHT) != this.flightId(move, flight)) {
            return Vec3.ZERO; // it has not heard yet where this one goes
        }
        Vec3 course = this.entityData.get(COURSE);
        Vec3 way = new Approach(this.entityData.get(TAKE_OFF), course.x, course.y, course.z).at(move, flight, to).subtract(this.position());
        double far = way.horizontalDistance();
        double most = FASTEST_FLIGHT * 1.2D * (to - from); // behind a corner it was stopped at it does not catch up in one leap
        return far > most ? new Vec3(way.x * most / far, way.y, way.z * most / far) : way;
    }

    /** Server: where this flight goes, as long as it may still change its mind. */
    private void setCourse(BossMove move, BossFlight flight, int tick) {
        boolean begins = this.flight != flight;
        if (begins) {
            this.flight = flight;
            this.entityData.set(TAKE_OFF, this.position());
        }
        this.entityData.set(FLIGHT, this.flightId(move, flight));
        if (!begins && tick >= flight.lock()) {
            return;
        }
        double most = FASTEST_FLIGHT * (flight.to() - flight.from());
        LivingEntity target = this.getMoveTarget(this.nextBlow(move, tick));
        if (target != null && target.isRemoved()) {
            target = null;
        }
        if (target == null && !this.isMarked(move, flight, tick)) {
            if (begins) { // with nobody there it goes as far as its animation; if they have only just gone, it flies on to where they were
                this.entityData.set(COURSE, new Vec3(this.getYRot(), Math.min(most, move.ahead(flight.to()) - move.ahead(flight.from())), 0.0D));
            }
            return;
        }
        Vec3 goal = this.isMarked(move, flight, tick) ? this.getMark() : this.expect(target, flight.meets() - tick);
        Vec3 from = this.entityData.get(TAKE_OFF);
        Vec3 way = goal.subtract(from);
        double rise = Mth.clamp(this.groundAt(goal, 4).y - (from.y - move.up(flight.from())), -SINKS, CLIMBS);
        double farthest = move.getFarthest() < 0.0D ? most : Math.min(most, move.getFarthest() + (this.getBbWidth() + A_PLAYER) / 2.0D - flight.stop());
        this.entityData.set(COURSE, new Vec3(Math.toDegrees(Math.atan2(-way.x, way.z)), Math.min(farthest, way.horizontalDistance() - flight.stop()), rise));
    }

    /** Whether its animation has it in the air now. Nothing pulls it down then. */
    public final boolean isAloft() {
        BossMove move = this.getMove();
        if (move == null) {
            return false;
        }
        int tick = this.level.isClientSide ? (int) this.getMoveTick(0.0F) : Math.max(0, this.getMoveTick());
        return move.up(tick) > ALOFT || move.up(tick + 1) > ALOFT;
    }

    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || this.isAloft();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, @NotNull DamageSource source) {
        return false;
    }

    /** Whether so many blocks above it are free, for whatever it does up in the air. */
    protected final boolean hasRoomAbove(double blocks) {
        return this.level.noCollision(this, this.getBoundingBox().deflate(0.05D).expandTowards(0.0D, blocks, 0.0D));
    }

    /** Where its enemy will be in so many ticks if they walk on: for everything it throws. */
    protected final Vec3 expect(LivingEntity enemy, double ticks) {
        return this.motions.getOrDefault(enemy, new EnemyMotion()).placeIn(enemy, ticks, EXPECTS);
    }

    // ---------------------------------------------------------------- blows

    @Override
    protected void whenBegun(BossMove move) {
        this.struck.clear();
        this.flight = null;
        this.voice.begins();
    }

    /** For a blow that goes on for a while: everybody is struck by it once. */
    protected final Predicate<LivingEntity> once(int blow) {
        Set<UUID> struckByIt = this.struck.computeIfAbsent(blow, key -> new HashSet<>());
        return victim -> struckByIt.add(victim.getUUID());
    }

    // ---------------------------------------------------------------- being hurt

    /** Whether nothing gets at it now: it is gone in smoke, or out of sight. */
    protected boolean isOutOfReach() {
        return false;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        return (source.isBypassInvul() || !this.isOutOfReach()) && super.hurt(source, amount);
    }

    /** Not even the parry of something it has thrown before. */
    @Override
    protected boolean isUnstoppable(BossMove move) {
        return this.isOutOfReach() || super.isUnstoppable(move);
    }

    /** Motosignir, for example, pushes and stuns also whom it could not hurt. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (!this.isOutOfReach()) {
            super.knockback(strength, x, z);
        }
    }

    @Override
    public boolean canBeAffected(@NotNull MobEffectInstance effect) {
        return !this.isOutOfReach() && super.canBeAffected(effect);
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !this.isOutOfReach();
    }

    // ---------------------------------------------------------------- the rest

    @Override
    public void tick() {
        if (!this.level.isClientSide) {
            Set<LivingEntity> watched = new HashSet<>(this.getFoes().all());
            if (this.getMoveTarget() != null) {
                watched.add(this.getMoveTarget());
            }
            this.motions.keySet().retainAll(watched);
            watched.forEach(foe -> this.motions.computeIfAbsent(foe, key -> new EnemyMotion()).watch(foe));
        }
        super.tick();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TAKE_OFF, Vec3.ZERO);
        this.entityData.define(COURSE, Vec3.ZERO);
        this.entityData.define(FLIGHT, -1);
        this.entityData.define(MARK, Vec3.ZERO);
        this.entityData.define(PHASE, (byte) 0);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", this.getPhase());
        if (!super.isNoGravity()) { // the game has written down that nothing pulls it down right now, and would believe it for ever
            tag.remove("NoGravity");
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setPhase(tag.getInt("Phase"));
        BossMove move = this.getMove();
        if (move != null && (!move.getFlights().isEmpty() || !move.getMarks().isEmpty())) { // where to, and at whom, is forgotten: it comes down and begins something else
            this.breakOff();
        }
    }
}
