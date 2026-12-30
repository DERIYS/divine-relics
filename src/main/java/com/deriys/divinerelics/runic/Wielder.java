package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.BladesServer;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.RunicEventS2CPacket;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Whoever uses a runic attack, and what they can do to others with it. Everything that hurts somebody goes through here. */
public final class Wielder {
    /** What a blow is made of. Creatures of ice do not mind frost much, and fire all the more. */
    public enum Element {FROST, WIND, FIRE, LIGHTNING}

    private static final double BELOW = 2.0D;
    private static final double TALL = 3.0D;
    /** For how many ticks somebody burns whom lightning out of the sky has struck. */
    private static final int BURNS = 30;

    private final ServerPlayer player;
    /** Where the attack began. */
    private final ServerLevel level;
    /** Whether it is a heavy attack. */
    private final boolean heavy;

    /** For what is no runic attack, but goes on in the same way. */
    public Wielder(ServerPlayer player) {
        this(player, false);
    }

    Wielder(ServerPlayer player, boolean heavy) {
        this.player = player;
        this.heavy = heavy;
        this.level = player.getLevel();
    }

    /** Whether the player has left, or is in another world: whatever still goes on from their attack ends. */
    public boolean isGone() {
        return this.player.isRemoved() || this.player.getLevel() != this.level;
    }

    public ServerPlayer player() {
        return this.player;
    }

    public ServerLevel level() {
        return this.level;
    }

    public RandomSource random() {
        return this.player.getRandom();
    }

    /** Between -1 and 1. */
    public double both() {
        return this.random().nextDouble() * 2.0D - 1.0D;
    }

    /** Shows something to everybody who can see the player, and to the player. */
    public void tell(RunicEvent event) {
        DRMessages.sendToTrackingEntityAndSelf(new RunicEventS2CPacket(this.player.getId(), event), this.player);
    }

    public void tell(RunicEvent.Kind kind, LivingEntity target, Vec3 way, int number) {
        this.tell(new RunicEvent(kind, target.getId(), target.position(), way, number));
    }

    public void tell(RunicEvent.Kind kind, Vec3 place, Vec3 way, int number) {
        this.tell(new RunicEvent(kind, RunicEvent.NOBODY, place, way, number));
    }

    // ---------------------------------------------------------------- whom

    public boolean canHit(LivingEntity target) {
        return target.level == this.level && BladesTargets.canHit(this.player, target);
    }

    /** Everybody whose body comes that close to a place on the ground, and to whom the way is free. */
    public List<LivingEntity> around(Vec3 place, double reach) {
        return this.around(place, reach, TALL);
    }

    public List<LivingEntity> around(Vec3 place, double reach, double tall) {
        AABB room = new AABB(place.x - reach, place.y - BELOW, place.z - reach, place.x + reach, place.y + tall, place.z + reach).inflate(1.0D, 0.0D, 1.0D);
        return this.level().getEntitiesOfClass(LivingEntity.class, room, target -> this.canHit(target) && far(place, target) < reach + target.getBbWidth() / 2.0D && this.reaches(place, target));
    }

    /** From a place to the middle of somebody, seen from above. */
    public static double far(Vec3 place, LivingEntity target) {
        return target.position().subtract(place).horizontalDistance();
    }

    /** The direction from a place to somebody, seen from above. */
    public static Vec3 away(Vec3 place, LivingEntity target, Vec3 otherwise) {
        Vec3 way = target.position().subtract(place).multiply(1.0D, 0.0D, 1.0D);
        return way.lengthSqr() < 0.0025D ? otherwise : way.normalize();
    }

    /** So many blocks above the ground one looks for walls: a step or a slab is none. */
    static final double LOOKS_FROM = 0.8D;

    /** Not through walls. */
    public boolean reaches(Vec3 place, LivingEntity target) {
        Vec3 from = place.add(0.0D, LOOKS_FROM, 0.0D);
        return this.isOpen(from, target.getBoundingBox().getCenter()) || this.isOpen(from, target.getEyePosition());
    }

    private boolean isOpen(Vec3 from, Vec3 to) {
        return this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.player)).getType() == HitResult.Type.MISS;
    }

    /** From one place on the ground to another one, but not farther than to a wall. */
    public Vec3 untilWall(Vec3 from, Vec3 to) {
        Vec3 above = new Vec3(0.0D, LOOKS_FROM, 0.0D);
        HitResult hit = this.level().clip(new ClipContext(from.add(above), to.add(above), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.player));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().subtract(above).lerp(from, 0.1D);
    }

    /** The same place on the ground. If there is none nearby, it stays where it is. */
    public Vec3 onGround(Vec3 place) {
        return onGround(this.level(), place);
    }

    public static Vec3 onGround(Level level, Vec3 place) {
        double ground = GroundSurface.nearest(level, place.x, place.z, place.y, 3, 5);
        return Double.isInfinite(ground) ? place : new Vec3(place.x, ground, place.z);
    }

    // ---------------------------------------------------------------- what happens to them

    /**
     * A blow. Every one counts, also right after another one.
     *
     * @param damage as in the settings, before {@link RunicSettings#STRENGTH} and the others that hold for all attacks
     * @param push where it throws the target, in blocks per tick; {@link Vec3#ZERO} leaves their movement alone
     * @return whether it really hurt
     */
    public boolean hit(LivingEntity target, double damage, Element element, Vec3 push) {
        return this.hit(target, damage, element, push, new RunicDamage("player", this.player, this.heavy));
    }

    /** The same for everything that comes from far away or explodes. */
    public boolean blast(LivingEntity target, double damage, Element element, Vec3 push) {
        return this.hit(target, damage, element, push, new RunicDamage("explosion.player", this.player, this.heavy).setExplosion());
    }

    private boolean hit(LivingEntity target, double damage, Element element, Vec3 push, DamageSource source) {
        double whole = damage * RunicSettings.STRENGTH.get();
        if (target instanceof Player) {
            whole *= RunicSettings.AGAINST_PLAYERS.get();
        }
        if (element == Element.FROST && BladesTargets.isIcy(target)) {
            whole *= RunicSettings.FROST_AGAINST_ICE.get();
        }
        boolean hurt = element == Element.FIRE ? BladesServer.hurt(this.player, target, source, whole, push) : BladesTargets.hurt(target, source, whole, push);
        if (hurt) {
            this.player.setLastHurtMob(target);
            if (target instanceof MiniBoss boss && boss.yieldsToRunes(this.heavy)) {
                boss.whenStruckByRunes(this);
            }
        }
        return hurt;
    }

    /** Frozen solid for at least so many ticks from now on. Whoever is too heavy for that is only slowed down. */
    public void freeze(LivingEntity target, int ticks) {
        Frozen.freeze(this, target, ticks);
    }

    /** Whoever is frozen and flung up comes down only after so many ticks. */
    public void hang(LivingEntity target, int ticks) {
        Frozen.hang(target, ticks);
    }

    /** The ice around somebody breaks at the latest in so many ticks, and they do not hang in the air any more. */
    public void breakIce(LivingEntity target, int ticks) {
        Frozen.breakSoon(this, target, ticks);
    }

    /**
     * Lightning holds somebody, who can not walk or jump meanwhile, and burns them. Whoever is too heavy for that is only slowed down.
     *
     * @param holds for how many ticks
     * @param burns the same for the fire
     */
    public void zap(LivingEntity target, int holds, int burns) {
        if (holds > 0) {
            target.addEffect(BladesTargets.isHeavy(target) ? new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, holds, 1, false, false, true)
                    : new MobEffectInstance(DREffects.ZAPPED.get(), holds, 0, false, false, true), this.player);
        }
        if (!target.fireImmune()) {
            target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), burns));
        }
    }

    /**
     * Lightning out of the sky strikes somebody, if they are still there.
     *
     * @param holds for how many ticks it holds them
     * @param hard  what it looks like, in percent
     */
    public void callDown(LivingEntity target, double damage, int holds, int hard) {
        if (!this.canHit(target)) {
            return;
        }
        this.tell(RunicEvent.Kind.BOLT_HITS, target, Vec3.ZERO, hard);
        if (this.blast(target, damage, Element.LIGHTNING, new Vec3(0.0D, 0.18D, 0.0D))) {
            this.zap(target, holds, BURNS);
        }
    }

    /** A push without a blow. */
    public static void push(LivingEntity target, Vec3 push) {
        target.setDeltaMovement(target.getDeltaMovement().add(push.scale(BladesTargets.gives(target))));
        target.hasImpulse = true;
        if (target instanceof Player) {
            target.hurtMarked = true; // their own client moves them
        }
    }

    public static Vec3 ahead(float yaw) {
        return Vec3.directionFromRotation(0.0F, yaw);
    }

    /** To the left of a direction, seen from above. */
    public static Vec3 left(Vec3 ahead) {
        return new Vec3(ahead.z, 0.0D, -ahead.x);
    }

    static double degrees(Vec3 one, Vec3 other) {
        return Math.acos(Mth.clamp(one.normalize().dot(other.normalize()), -1.0D, 1.0D)) * Mth.RAD_TO_DEG;
    }
}
