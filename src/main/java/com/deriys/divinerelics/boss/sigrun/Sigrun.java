package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.BossVoice;
import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.boss.sigrun.SigrunBody.Place;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunBlindness;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DREntityData;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.runic.RunicDamage;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Sigrun, Queen of the Valkyries. She hits a little less hard than Thor, but far more often: with her wings as blades, out of the air, and with weapons of light. Whoever strikes her again and
 * again from the front meets her closed wings, and at half of her health her fury begins.
 */
public class Sigrun extends GreatBoss {
    /** So many blocks a second the feet walk in the animation. */
    private static final double WALK = 1.85D;
    /** And so many she flies to somebody far away. */
    private static final double FLIGHT = 7.5D;
    private static final AttributeModifier FLIES = new AttributeModifier(UUID.fromString("3f0a7d0e-52c5-4c8e-9d62-0f6f8e6b7a41"), "Sigrun flies", BossStats.speed(FLIGHT) - BossStats.speed(WALK), AttributeModifier.Operation.ADDITION);
    /** From so far away on, in blocks between the two bodies, until she is so near. On foot she comes even nearer, and stops there. */
    private static final double TAKES_OFF = 7.0D;
    private static final double LANDS = 3.5D;
    private static final double STANDS_OFF = 2.6D;

    /** Where what she throws right now will arrive, and where her pillars will come down. Two of them, because the next one is aimed before the last one is there. */
    private static final EntityDataAccessor<Vec3> AIM = SynchedEntityData.defineId(Sigrun.class, DREntityData.PLACE);
    private static final EntityDataAccessor<Vec3> OTHER_AIM = SynchedEntityData.defineId(Sigrun.class, DREntityData.PLACE);
    /** How much of the whole way she comes down in her introduction, where there is a roof. */
    private static final EntityDataAccessor<Float> ENTRANCE = SynchedEntityData.defineId(Sigrun.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(Sigrun.class, EntityDataSerializers.BOOLEAN);
    /** How many blows have met her closed wings: everybody sees the sparks. */
    private static final EntityDataAccessor<Byte> STOPPED = SynchedEntityData.defineId(Sigrun.class, EntityDataSerializers.BYTE);
    /** For how many ticks the ground burns under her pillars. The settings of a server are not those of its players. */
    private static final EntityDataAccessor<Integer> BURNS = SynchedEntityData.defineId(Sigrun.class, EntityDataSerializers.INT);
    /** Everybody who is blinded by her right now, see {@link Blinded}. */
    private static final EntityDataAccessor<CompoundTag> BLINDED = SynchedEntityData.defineId(Sigrun.class, EntityDataSerializers.COMPOUND_TAG);

    /** From then on she can be seen in her introduction. */
    public static final double APPEARS = 0.62D;
    /** Between these ticks her closed wings stop everything from the front. */
    private static final int CLOSED = 5;
    private static final int OPENED = SigrunMoves.GUARD.getHit(0) - 1;
    /** Whoever is so close to where she lands is struck by herself, all others by what bursts out around her. */
    private static final double LANDS_ON = 1.2D;
    /** She has not got to the marked place if she is so far away from it: something was in her way. */
    private static final double MISSED = 1.5D;
    /** As far as a sword reaches: the blows that made her close her wings have pushed her back, and she beats herself back once more while they burst open. */
    private static final double GUARD_BURST = 3.8D;
    private static final double FURY_RADIUS = 5.0D;
    private static final double FLASH_RADIUS = 16.0D;
    /** What she throws gets no farther, even if its goal is suddenly far away. */
    private static final double SHOOTS = 22.0D;
    /** Whoever turns farther away from her than about 70 degrees does not look into the light. */
    private static final double LOOKS = 0.34D;
    /** So high up or down she gets to somebody. */
    private static final double CLIMBS = 3.0D;
    private static final double SINKS = 6.0D;

    private final SigrunUnleashed unleashed = new SigrunUnleashed(this);
    /** So far apart two enemies may stand if she plunges at both. */
    private static final double NEXT_PLUNGE = 10.0D;
    private final SigrunPressed pressed = new SigrunPressed(this);
    /** Client: how far she has risen to fly after somebody, from 0 to 1, now and a tick ago. */
    private float lift;
    private float oldLift;

    public Sigrun(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.maxUpStep = 1.0F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return SigrunSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "sigrun";
    }

    @Override
    public List<BossMove> getMoves() {
        return SigrunMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return SigrunSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.WHITE;
    }

    // ---------------------------------------------------------------- which attack

    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        double up = target.getY() - this.getY();
        return (this.getPhase() > 0 || !SigrunMoves.OF_HER_FURY.contains(move))
                && (move.getFlights().isEmpty() || up <= CLIMBS && up >= -SINKS)
                && (!SigrunMoves.IN_THE_AIR.contains(move) || this.hasRoomAbove(SigrunMoves.height(move)));
    }

    private boolean hasRoomAbove(double blocks) {
        return this.level.noCollision(this, this.getBoundingBox().deflate(0.05D).expandTowards(0.0D, blocks, 0.0D));
    }

    @Override
    public List<BossStreak> getStreaks() {
        return SigrunMoves.STREAKS;
    }

    /** Some are only for her second phase. It begins with her fury, and not when her health says so. */
    @Override
    public boolean isFit(BossStreak streak) {
        return streak.below() >= 1.0D || this.getPhase() > 0;
    }

    /** Her fury does not wait. */
    @Override
    protected boolean keepsStreak() {
        return !this.isFuryDue();
    }

    @Override
    protected int breathe() {
        if (SigrunPressed.wearsOut(this.getMove())) {
            return SigrunPressed.REST;
        }
        int breath = 8 + this.random.nextInt(13);
        return this.getPhase() == 0 ? breath : (int) Math.round(breath * SigrunSettings.FURY_PAUSE.get());
    }

    // ---------------------------------------------------------------- flying after somebody

    /** Whether she is on her way to somebody far away, just above the ground. */
    public boolean isFlying() {
        return this.entityData.get(FLYING);
    }

    /** She goes after them until her wings reach them, but no nearer, or her blows would go over them. */
    @Override
    protected boolean hunt(LivingEntity target) {
        double distance = this.distanceBetweenBodies(target);
        this.setFlying(distance > (this.isFlying() ? LANDS : TAKES_OFF));
        if (distance < STANDS_OFF && this.canReach(target)) {
            this.getNavigation().stop();
            return true;
        }
        return false;
    }

    private void setFlying(boolean flying) {
        if (flying != this.isFlying()) {
            this.entityData.set(FLYING, flying);
            AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
            speed.removeModifier(FLIES);
            if (flying) {
                speed.addTransientModifier(FLIES);
            }
        }
    }

    /** Client: how far she has risen for that, from 0 to 1. */
    public float getLift(float partialTick) {
        return Mth.lerp(partialTick, this.oldLift, this.lift);
    }

    @Override
    protected String getMovingAnimation() {
        return this.isFlying() ? "fly" : "walk";
    }

    @Override
    protected String getStandingAnimation() {
        return this.isFlying() ? "hover" : "idle";
    }

    // ---------------------------------------------------------------- her introduction

    @Override
    protected void whenBegun(BossMove move) {
        super.whenBegun(move);
        this.setFlying(false);
        if (move == SigrunMoves.INTRO) {
            this.comeOutOfTheSky();
        }
    }

    /** Her way down ends where she was called, so it begins behind that place and high above it. */
    private void comeOutOfTheSky() {
        Vec3 lands = this.position();
        float part = 1.0F;
        while (part > 0.0F && !this.isOpen(lands, part)) {
            part = Math.max(0.0F, part - 0.125F);
        }
        Vec3 rift = this.place(SigrunMoves.INTRO.ahead(0) * part, 0.0D, SigrunMoves.INTRO.up(0) * part);
        this.entityData.set(ENTRANCE, part);
        this.entityData.set(AIM, rift);
        this.setPos(rift);
        this.setDeltaMovement(Vec3.ZERO); // nothing pulls her down there, but nothing stops her from falling on either
    }

    /** Whether nothing is in her way when she covers only this part of it. */
    private boolean isOpen(Vec3 lands, float part) {
        BossMove intro = SigrunMoves.INTRO;
        AABB body = this.getBoundingBox().deflate(0.001D).move(this.position().reverse());
        for (int tick = BossMove.ticks(APPEARS); intro.isCarriedAt(tick); tick++) {
            Vec3 place = lands.add(this.forward().scale(intro.ahead(tick) * part)).add(0.0D, intro.up(tick) * part, 0.0D);
            if (!this.level.noCollision(this, body.move(place))) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected Vec3 step(BossMove move, int from, int to) {
        Vec3 step = super.step(move, from, to);
        return move == SigrunMoves.INTRO ? step.scale(this.entityData.get(ENTRANCE)) : step;
    }

    /** Whether she is still behind the sky. */
    public boolean isHidden() {
        return !this.isIntroduced() && this.getMove() != SigrunMoves.DEATH && (this.getMove() != SigrunMoves.INTRO || this.moveTick() < APPEARS * 20.0D);
    }

    private double moveTick() {
        return this.level.isClientSide ? this.getMoveTick(0.0F) : this.getMoveTick();
    }

    // ---------------------------------------------------------------- her fury

    /** Her second phase is due, but its burst has not come yet. */
    private boolean isFuryDue() {
        return this.getPhase() == 0 && this.getHealth() <= this.getMaxHealth() * SigrunSettings.FURY_BELOW.get();
    }

    /** It breaks off whatever she does on the ground. Out of the air she has to come down first, and somebody who lies there gets up before. */
    private void beginFuryWhenDue() {
        BossMove move = this.getMove();
        if (this.isAlive() && this.isIntroduced() && this.isFuryDue() && move != SigrunMoves.FURY && move != SigrunMoves.STAGGER && (this.onGround || this.isInWater() || this.isInLava()) && !this.isAloft()) {
            this.begin(SigrunMoves.FURY, this.getTarget());
        }
    }

    /** Nothing gets at her while she is behind the sky, and while her wings close in her fury until they burst open. */
    @Override
    protected boolean isOutOfReach() {
        return this.isHidden() || this.getMove() == SigrunMoves.FURY && this.moveTick() < SigrunMoves.FURY.getHit(0);
    }

    // ---------------------------------------------------------------- her shield of wings

    /** Whether her closed wings stop this: everything from the front, but no heavy runic attack. */
    private boolean isStoppedByHerWings(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        return from != null && this.areWingsClosed() && this.isInFront(from.subtract(this.position())) && !source.isBypassInvul() && !(source instanceof RunicDamage runes && runes.isHeavy());
    }

    private boolean areWingsClosed() {
        return this.getMove() == SigrunMoves.GUARD && this.getMoveTick() >= CLOSED && this.getMoveTick() < OPENED;
    }

    private boolean isInFront(Vec3 way) {
        return way.multiply(1.0D, 0.0D, 1.0D).dot(this.forward()) > 0.0D;
    }

    /** A light runic attack from behind hurts her, but she keeps her wings closed. */
    @Override
    public boolean yieldsToRunes(boolean heavy) {
        return heavy || this.getMove() != SigrunMoves.GUARD || this.getMoveTick() >= OPENED;
    }

    /** Some weapons, such as the Motosignir, push and stun also whom they have not hurt. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (!this.areWingsClosed() || !this.isInFront(new Vec3(x, 0.0D, z))) {
            super.knockback(strength, x, z);
        }
    }

    @Override
    public boolean canBeAffected(@NotNull MobEffectInstance effect) {
        return super.canBeAffected(effect) && (!this.areWingsClosed() || effect.getEffect().isBeneficial());
    }

    /** How many blows have met her closed wings. It begins again at some time, but never stays the same after another one. */
    public int getStopped() {
        return this.entityData.get(STOPPED);
    }

    // ---------------------------------------------------------------- being hurt

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.level.isClientSide) {
            return false;
        }
        if (this.isStoppedByHerWings(source)) {
            this.entityData.set(STOPPED, (byte) (this.getStopped() + 1));
            this.playSound(BossSounds.of(this.getBossName(), "hurt_wings"), 1.0F, 1.0F);
            return false;
        }
        BossMove move = this.getMove();
        boolean canFall = this.isAloft() && !this.isUnstoppable(move);
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.isAlive() && canFall && isThrownWeapon(source.getDirectEntity())) {
            this.stagger();
        } else if (hurt) {
            this.pressed.countBlow(source);
        }
        return hurt;
    }

    /** One that is really in the air. A spear that sticks somewhere and goes off strikes in the name of another one that nobody has thrown. */
    private static boolean isThrownWeapon(@Nullable Entity weapon) {
        return (weapon instanceof ThrownLeviathanAxe || weapon instanceof ThrownMjolnir || weapon instanceof ThrownDraupnirSpear) && weapon.isAddedToWorld();
    }

    @Override
    protected List<BossVoice.Moment> getShouts() {
        return SigrunShouts.ALL;
    }

    // ---------------------------------------------------------------- her attacks

    @Override
    protected void during(BossMove move, int tick) {
        super.during(move, tick);
        SigrunBlades.strike(this, move, tick);
        this.throwThings(move, tick);
        if (move == SigrunMoves.PILLARS) {
            this.markPillars(tick);
        }
    }

    /** Everybody once with every blow, see {@link #once}. Two of them may follow each other so quickly that Minecraft would only count a part of the second. */
    Predicate<LivingEntity> anew(int blow) {
        Predicate<LivingEntity> once = this.once(blow);
        return victim -> once.test(victim) && countsInFull(victim);
    }

    /** The same for what has a list of its own of those it has struck. */
    static boolean isNew(LivingEntity victim, Set<UUID> struck) {
        return struck.add(victim.getUUID()) && countsInFull(victim);
    }

    private static boolean countsInFull(LivingEntity victim) {
        victim.invulnerableTime = 0;
        return true;
    }

    @Override
    protected void strike(BossMove move, int hit) {
        if (move == SigrunMoves.PLUNGE || move == SigrunMoves.PLUNGE_THRICE) {
            this.land(move, hit);
        } else if (move == SigrunMoves.PILLARS) {
            BossBlow blow = BossBlow.of(this, SigrunSettings.PILLAR_DAMAGE.get()).red().whom(this.anew(hit));
            (hit == 0 ? blow.throwing(0.9D, 0.0D, 0.4D) : blow.throwing(1.4D, 0.0D, 1.0D)).burst(this.getAim(hit), SigrunMoves.PILLAR_MARKS.get(hit).radius());
            this.unleashed.burn(this.getAim(hit));
        } else if (move == SigrunMoves.HAMMER) {
            Vec3 light = this.getHammerPlace();
            Set<UUID> struck = new HashSet<>();
            BossBlow.of(this, SigrunSettings.HAMMER_DAMAGE.get()).red().throwing(2.2D, 0.0D, 1.1D).whom(victim -> isNew(victim, struck)).burst(light, SigrunMoves.HAMMER_RADIUS);
            this.unleashed.ring(light, struck);
        } else if (move == SigrunMoves.SWOOP) {
            SigrunBlades.brush(this);
        } else if (move == SigrunMoves.FLASH) {
            this.dazzle();
        } else if (move == SigrunMoves.GUARD) {
            BossBlow.of(this, SigrunSettings.GUARD_DAMAGE.get()).round().onShield(OnShield.HOLDS, 0.5D).throwing(3.0D, 0.0D, 0.55D).swing(GUARD_BURST, -100.0D, 100.0D);
        } else if (move == SigrunMoves.FURY) {
            this.setPhase(1);
            BossBlow.of(this, SigrunSettings.FURY_DAMAGE.get()).red().throwing(5.0D, 0.0D, 1.5D).whom(this.anew(hit)).burst(this.onGround(this.position()), FURY_RADIUS);
        }
    }

    /** She comes down on the marked place. If something was in her way, the blow falls where she really is. */
    private void land(BossMove move, int hit) {
        Vec3 place = this.position().distanceTo(this.getMark()) > MISSED ? this.position() : this.getMark();
        BossBlow herself = BossBlow.of(this, SigrunSettings.PLUNGE_DAMAGE.get()).from(BossBlow.From.ABOVE).red().whom(this.anew(hit));
        BossBlow around = BossBlow.of(this, SigrunSettings.PLUNGE_AROUND_DAMAGE.get()).red().whom(this.anew(hit));
        for (BossBlow blow : List.of(herself, around)) {
            if (move == SigrunMoves.PLUNGE) {
                blow.throwing(3.0D, 0.0D, 1.1D);
            } else { // not far, or the next one would have to look for them
                blow.throwing(hit < 2 ? 1.2D : 0.6D, 0.0D, hit < 2 ? 0.15D : 0.1D);
            }
        }
        herself.burst(place, LANDS_ON);
        around.burst(place, SigrunMoves.PLUNGE_RADIUS);
    }

    /** Where the light of her hammer strikes the ground. */
    public Vec3 getHammerPlace() {
        return this.onGround(this.place(SigrunMoves.HAMMER_AHEAD, 0.0D, 0.0D));
    }

    /** Everybody who looks into her light, also from below or from above. */
    private void dazzle() {
        double damage = SigrunSettings.FLASH_DAMAGE.get();
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(FLASH_RADIUS), victim -> victim != this && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(victim) && this.dazzles(victim))) {
            countsInFull(victim);
            if (BossBlow.of(this, damage).red().round().throwing(0.6D, 0.0D, 0.0D).one(victim) || damage <= 0.0D) {
                this.blind(victim, SigrunSettings.FLASH_BLINDS.get());
            }
        }
    }

    /** Whether somebody is near enough, sees her and looks at her: whoever has turned away in time does not see her light. */
    private boolean dazzles(LivingEntity victim) {
        return this.distanceToSqr(victim) <= FLASH_RADIUS * FLASH_RADIUS && this.canReach(victim) && this.isSeenBy(victim);
    }

    private boolean isSeenBy(LivingEntity victim) {
        Vec3 way = this.position().add(0.0D, this.getBbHeight() * 0.7D, 0.0D).subtract(victim.getEyePosition()).normalize();
        return victim.getViewVector(1.0F).dot(way) > LOOKS;
    }

    // ---------------------------------------------------------------- places she aims at

    /** Where the blow with this number of what she throws, or this pillar, will arrive. */
    public Vec3 getAim(int number) {
        return this.entityData.get(number % 2 == 0 ? AIM : OTHER_AIM);
    }

    private void setAim(int number, Vec3 place) {
        this.entityData.set(number % 2 == 0 ? AIM : OTHER_AIM, place);
    }

    /** For how many ticks the ground burns under her pillars. */
    public int getBurning() {
        return this.entityData.get(BURNS);
    }

    /** She hangs above the ground, and her enemy may stand higher or lower. */
    private Vec3 onGround(Vec3 place) {
        double ground = GroundSurface.nearest(this.level, place.x, place.z, place.y, 1, 6);
        return Double.isInfinite(ground) ? place : new Vec3(place.x, ground, place.z);
    }

    /** Whom she has begun her move against, for {@link SigrunPressed}. */
    @Nullable
    LivingEntity aimsAt() {
        return this.getMoveTarget();
    }

    /** From one plunge to the next she does not get farther, and not much higher or lower. */
    @Override
    protected boolean strikesBoth(BossMove move, LivingEntity before, LivingEntity other) {
        Vec3 way = other.position().subtract(before.position());
        return super.strikesBoth(move, before, other) && (move != SigrunMoves.PLUNGE_THRICE || way.horizontalDistance() <= NEXT_PLUNGE && Math.abs(way.y) <= CLIMBS);
    }

    /** Her ice leaves her long before it arrives. */
    @Override
    protected int nextBlow(BossMove move, int tick) {
        int[] thrown = SigrunMoves.thrown(move);
        int shot = 0;
        while (shot < thrown.length - 1 && thrown[shot] < tick) {
            shot++;
        }
        return thrown.length == 0 ? super.nextBlow(move, tick) : shot;
    }

    /** Feathers and ice fly to where their enemy will be when they arrive. */
    private void throwThings(BossMove move, int tick) {
        int[] thrown = SigrunMoves.thrown(move);
        for (int number = 0; number < thrown.length; number++) {
            int lasts = move.getHit(number) - thrown[number];
            LivingEntity target = this.getMoveTarget(number);
            if (tick == thrown[number] - SigrunMoves.AIMS_BEFORE) {
                Vec3 aim = target == null ? this.place(10.0D, 0.0D, 1.2D) : this.expect(target, lasts + SigrunMoves.AIMS_BEFORE).add(0.0D, target.getBbHeight() * 0.65D, 0.0D);
                Vec3 way = aim.subtract(this.position());
                this.setAim(number, way.length() > SHOOTS ? this.position().add(way.normalize().scale(SHOOTS)) : aim);
            } else if (tick == thrown[number]) {
                boolean ice = move == SigrunMoves.ICE;
                Place hand = ice ? number % 2 == 0 ? Place.RIGHT_FINGERS : Place.LEFT_FINGERS : number % 2 == 0 ? Place.RIGHT_WRIST : Place.LEFT_WRIST;
                this.unleashed.shoot(SigrunBody.at(this, hand, move, tick), this.getAim(number), lasts, ice, number == thrown.length - 1);
            }
        }
    }

    /** Each of the two places follows her enemy at first and then stays. The second one lies a little to her left of them. */
    private void markPillars(int tick) {
        for (int number = 0; number < SigrunMoves.PILLAR_MARKS.size(); number++) {
            BossMark mark = SigrunMoves.PILLAR_MARKS.get(number);
            LivingEntity target = this.getMoveTarget(number);
            if (tick >= mark.shown() && tick <= mark.locked() && (target != null || tick == mark.shown())) {
                Vec3 place = target == null ? this.place(6.0D, 0.0D, 0.0D) : target.position();
                Vec3 left = this.forward().yRot(Mth.HALF_PI).scale(0.9D * number);
                this.setAim(number, this.onGround(place.add(left)));
            }
        }
    }

    // ---------------------------------------------------------------- blindness

    /** Whoever looks into her light sees nothing at once, for a while. */
    void blind(LivingEntity victim, double seconds) {
        this.blind(victim, seconds, Blinded.FULLY, 1.0D);
    }

    /** Her feathers take the sight step by step: with every lash that strikes somebody they see less, until they see nothing. */
    void dim(LivingEntity victim, double seconds) {
        int now = (int) this.level.getGameTime();
        Blinded before = this.getBlinded().stream().filter(one -> one.whom() == victim.getId() && one.strength(now) > 0.0D).findFirst().orElse(null);
        this.blind(victim, seconds, before == null ? 1 : Math.min(Blinded.FULLY, before.step() + 1), before == null ? 0.0D : before.strength(now));
    }

    private void blind(LivingEntity victim, double seconds, int step, double from) {
        int ticks = BossMove.ticks(seconds);
        MobEffectInstance blindness = new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, true);
        if (ticks > 0 && (step < Blinded.FULLY ? victim.canBeAffected(blindness) : victim.addEffect(blindness, this))) {
            int now = (int) this.level.getGameTime();
            List<Blinded> all = new ArrayList<>(this.getBlinded());
            all.removeIf(one -> one.whom() == victim.getId() || now >= one.since() + one.ticks());
            all.add(new Blinded(victim.getId(), now, ticks, step, (int) Math.round(from * 100.0D)));
            CompoundTag tag = new CompoundTag();
            tag.putIntArray("All", all.stream().flatMapToInt(one -> IntStream.of(one.whom(), one.since(), one.ticks(), one.step(), one.from())).toArray());
            this.entityData.set(BLINDED, tag);
            // At once, together with the blindness itself. By itself Minecraft sends it a tick later, and for so long everything would be black instead of white.
            ((ServerLevel) this.level).getChunkSource().broadcast(this, new ClientboundSetEntityDataPacket(this.getId(), this.entityData, false));
        }
    }

    /**
     * Somebody who sees less, or nothing.
     *
     * @param whom  the number of the entity
     * @param since the game time at which it began
     * @param ticks how long it lasts
     * @param step  1 is a veil, 2 a thick one, and with {@link #FULLY} they see nothing and have Minecraft's blindness as well
     * @param from  how blind they were already when it began, in percent
     */
    public record Blinded(int whom, int since, int ticks, int step, int from) {
        public static final int FULLY = 3;
        private static final double[] STRENGTHS = {0.0D, 0.30D, 0.60D, 1.0D};
        /** So many ticks it takes until this step is reached, and at the end until they see again. */
        private static final double COMES = 7.0D;
        private static final double CLEARS = 20.0D;

        /** How blind they are at this game time: from 0 to 1, without any leap. */
        public double strength(double time) {
            double age = time - this.since;
            return Mth.lerp(Curves.smooth(age / COMES), this.from / 100.0D, STRENGTHS[this.step]) * Curves.smooth((this.ticks - age) / CLEARS);
        }
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> changed) {
        super.onSyncedDataUpdated(changed);
        if (BLINDED.equals(changed) && this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> SigrunBlindness::askAnew);
        }
    }

    public List<Blinded> getBlinded() {
        int[] all = this.entityData.get(BLINDED).getIntArray("All");
        return IntStream.range(0, all.length / 5).mapToObj(i -> new Blinded(all[5 * i], all[5 * i + 1], all[5 * i + 2], all[5 * i + 3], all[5 * i + 4])).toList();
    }

    // ---------------------------------------------------------------- the rest

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            this.oldLift = this.lift;
            this.lift += ((this.isFlying() && this.getMove() == null ? 1.0F : 0.0F) - this.lift) * 0.3F;
        } else {
            this.unleashed.tick();
            if (this.getTarget() == null) {
                this.setFlying(false);
            }
            this.beginFuryWhenDue();
            this.pressed.tick();
        }
    }

    /** What is left of her glows, crumbles and is blown away. */
    @Override
    protected int getRemains() {
        return BossMove.ticks(7.2D) - SigrunMoves.DEATH.getDuration();
    }

    /** Her wings reach far out of the box that others can hit. */
    @Override
    public @NotNull AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(4.5D, 2.5D, 4.5D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(AIM, Vec3.ZERO);
        this.entityData.define(OTHER_AIM, Vec3.ZERO);
        this.entityData.define(ENTRANCE, 1.0F);
        this.entityData.define(FLYING, false);
        this.entityData.define(STOPPED, (byte) 0);
        this.entityData.define(BURNS, BossMove.ticks(SigrunSettings.PILLAR_BURNS.get()));
        this.entityData.define(BLINDED, new CompoundTag());
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Entrance", this.entityData.get(ENTRANCE));
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(ENTRANCE, tag.contains("Entrance") ? tag.getFloat("Entrance") : 1.0F);
        this.entityData.set(AIM, this.position()); // in the first moments of her introduction the rift is where she waits
        if (this.getMove() == SigrunMoves.PILLARS || this.getMove() != null && SigrunMoves.thrown(this.getMove()).length > 0) { // at whom is forgotten, see GreatBoss
            this.breakOff();
        }
    }
}
