package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DRTags;
import com.deriys.divinerelics.runic.RunicServer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import javax.annotation.Nullable;
import java.util.List;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;

/** Whom the Blades of Chaos can hit, on the server and for the pictures on the clients. */
public final class BladesTargets {
    /** From this resistance against knockback on, or this size, the chain pulls the player instead. */
    private static final double HEAVY_RESISTANCE = 0.6D;
    private static final double HEAVY_SIZE = 4.5D;
    private static final double HEAVY_HEALTH = 200.0D;
    /** The blades cut a little higher, lower and wider than they look: nobody can aim with the height of a swing. */
    private static final double[] ALONG_THE_BLADE = {0.0D, 0.35D, 0.7D, 1.05D};
    private static final double WIDER = 0.2D;
    private static final double HIGHER = 0.9D;
    /** Whoever is in reach and in front of the player's eyes is always hit. */
    private static final double IN_FRONT_ANGLE = Math.cos(50.0D * Mth.DEG_TO_RAD);
    private static final double AIM_MARGIN = 0.25D;
    private static final double ARRIVED = 2.6D;
    /** At most so many blocks per tick the chain drags somebody. */
    private static final double FASTEST_DRAG = 3.0D;
    /** The second blade sends whoever was pulled flying again: so many blocks per tick away and up. */
    private static final double KICK = 0.6D;
    private static final double KICK_UP = 0.36D;
    private static final double ON_THE_GROUND = 0.546D;
    private static final double IN_THE_AIR = 0.91D;

    private BladesTargets() {
    }

    public static boolean canHit(Player player, Entity entity) {
        return entity instanceof LivingEntity target && target != player && target.isAlive() && target.isAttackable() && !target.isSpectator() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target)
                && !target.isPassengerOfSameVehicle(player) && !target.isAlliedTo(player) && !hasTeammate(player, target)
                && !(target instanceof Player other && !player.canHarmPlayer(other));
    }

    /** The whole creature: a large one, such as a dragon or the Dreki, is hit at one of its parts, which is no creature itself. */
    public static Entity whole(Entity hit) {
        return hit instanceof PartEntity<?> part ? part.getParent() : hit;
    }

    /** Thor, golems, and everything else that is large and heavy. */
    public static boolean isHeavy(LivingEntity target) {
        if (target.getType().is(DRTags.EntityTypes.TOO_HEAVY_TO_PULL)) {
            return true;
        }
        AttributeInstance resistance = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return !(target instanceof Player) && (resistance != null && resistance.getValue() >= HEAVY_RESISTANCE || target.getMaxHealth() >= HEAVY_HEALTH
                || target.getBbWidth() * target.getBbWidth() * target.getBbHeight() >= HEAVY_SIZE);
    }

    public static boolean isIcy(LivingEntity target) {
        return target.getType().is(DRTags.EntityTypes.CREATURES_OF_ICE);
    }

    /** From the middle of the player to the middle of the target, as if everybody was as wide as Thor. */
    public static double farAway(Player player, Entity target) {
        return target.position().subtract(player.position()).horizontalDistance() - Math.max(0.0D, target.getBbWidth() / 2.0D - 0.5D);
    }

    /** Where somebody ends who is pulled: right in front of the player, with room for how wide they are. */
    public static Vec3 pulledTo(Vec3 player, Vec3 now, Entity target) {
        Vec3 ahead = now.subtract(player).multiply(1.0D, 0.0D, 1.0D);
        return ahead.lengthSqr() < 0.01D ? now : player.add(ahead.normalize().scale(Motions.PULLED_TO - 0.3D + target.getBbWidth() / 2.0D));
    }

    /** Where the chain has somebody at this moment of a pull that began at {@code pulledFrom}. */
    public static Vec3 onTheChain(Player puller, Entity target, Vec3 pulledFrom, double far, double time) {
        int from = Timing.dragFrom(far);
        int until = Timing.dragUntil(far);
        return pulledFrom.lerp(pulledTo(puller.position(), target.position(), target), Motions.dragged(time, from, until)).add(0.0D, Motions.hop(time, from, until), 0.0D);
    }

    /** The way that the chain drags somebody in one tick, if so much is missing. */
    static Vec3 dragged(Vec3 missing) {
        return missing.lengthSqr() > FASTEST_DRAG * FASTEST_DRAG ? missing.normalize().scale(FASTEST_DRAG) : missing;
    }

    /** Whether hook and chain have done their work: player and target stand right in front of each other. Before that the second blade does not cut. */
    public static boolean hasArrived(Player player, Entity target) {
        Vec3 way = target.position().subtract(player.position());
        return way.horizontalDistance() - target.getBbWidth() / 2.0D < ARRIVED && Math.abs(way.y) < ARRIVED;
    }

    /** What the second blade does to whoever was pulled here: away from the player. */
    public static Vec3 kick(Player player, Entity target) {
        Vec3 away = target.position().subtract(player.position()).multiply(1.0D, 0.0D, 1.0D);
        return (away.lengthSqr() < 0.01D ? Vec3.directionFromRotation(0.0F, player.getYRot()) : away.normalize()).scale(KICK).add(0.0D, KICK_UP, 0.0D);
    }

    /** Every blow counts, also right after another one, and it pushes as far as it should and not as Minecraft would. */
    public static boolean hurt(LivingEntity target, DamageSource source, double damage, Vec3 push) {
        Vec3 movement = target.getDeltaMovement();
        target.invulnerableTime = 0;
        if (!target.hurt(source, (float) damage)) {
            return false;
        }
        double moves = gives(target);
        target.setDeltaMovement(movement.x * 0.5D + push.x * moves, push.y > 0.0D ? Math.max(movement.y, push.y * moves) : movement.y, movement.z * 0.5D + push.z * moves);
        target.hasImpulse = true;
        return true;
    }

    /** How much of a push somebody takes: 1 all of it, 0 nothing. */
    public static double gives(LivingEntity target) {
        AttributeInstance resistance = target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return RunicServer.pushed(target) * (1.0D - Mth.clamp(resistance == null ? 0.0D : resistance.getValue(), 0.0D, 1.0D));
    }

    /** How far somebody has got so many ticks after a push, on level ground, by the game's own friction and gravity. */
    public static Vec3 flown(Vec3 push, int ticks) {
        Vec3 speed = push;
        Vec3 way = Vec3.ZERO;
        boolean onGround = true;
        for (int i = 0; i < ticks; i++) {
            double friction = onGround ? ON_THE_GROUND : IN_THE_AIR;
            way = way.add(speed);
            onGround = way.y <= 0.0D;
            way = onGround ? new Vec3(way.x, 0.0D, way.z) : way;
            speed = new Vec3(speed.x * friction, ((onGround ? 0.0D : speed.y) - 0.08D) * 0.98D, speed.z * friction);
        }
        return way;
    }

    /** Whom the player looks at, up to a distance and only if nothing is in between. */
    @Nullable
    public static LivingEntity aim(Player player, double reach) {
        return aim(player, reach, AIM_MARGIN);
    }

    /** @param margin how far beside somebody the player may look, in blocks */
    @Nullable
    public static LivingEntity aim(Player player, double reach, double margin) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(reach + 0.5D));
        HitResult wall = player.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double nearest = wall.getType() == HitResult.Type.MISS ? reach + 0.5D : wall.getLocation().distanceTo(eye);
        LivingEntity best = null;
        for (Entity entity : player.level.getEntities(player, player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0D + margin), other -> true)) {
            Entity whole = whole(entity);
            AABB box = entity.getBoundingBox().inflate(margin);
            boolean behind = box.contains(eye) && !entity.getBoundingBox().contains(eye) && box.getCenter().subtract(eye).dot(look) <= 0.0D; // they only stand close by
            double distance = behind ? Double.POSITIVE_INFINITY : box.contains(eye) ? 0.0D : box.clip(eye, end).map(eye::distanceTo).orElse(Double.POSITIVE_INFINITY);
            if (distance < nearest && canHit(player, whole)) {
                nearest = distance;
                best = (LivingEntity) whole;
            }
        }
        return best;
    }

    /**
     * Everybody the five cuts pass through in this tick. The same one can come up several times for one cut.
     *
     * @param hit gets the number of the cut, from 1 on
     */
    public static void cuts(Player player, BladesFight.Act act, Hit hit) {
        List<Entity> around = null;
        double reach = DivineRelicsCommonConfig.BLADES_OF_CHAOS_CUT_REACH.get();
        for (int cut = 1; cut <= act.cut(); cut++) {
            double[] times = Moves.CUT_TIMES[cut - 1];
            if (act.time() < times[0] || act.before() > times[1]) {
                continue;
            }
            if (around == null) {
                around = player.level.getEntities(player, player.getBoundingBox().inflate(reach), entity -> canHit(player, entity));
            }
            if (around.isEmpty()) {
                return;
            }
            for (Entity entity : around) {
                if (isInReach(player, entity, reach) && isCut(player, act, cut, times, entity) && (player.hasLineOfSight(entity) || player.distanceTo(entity) < 1.5D)) {
                    hit.accept(cut, (LivingEntity) entity);
                }
            }
        }
    }

    @FunctionalInterface
    public interface Hit {
        void accept(int cut, LivingEntity target);
    }

    /** The way from the player's eyes to the nearest point of somebody. */
    private static Vec3 wayTo(Player player, Entity entity) {
        Vec3 eye = player.getEyePosition();
        AABB body = entity.getBoundingBox();
        return new Vec3(Mth.clamp(eye.x, body.minX, body.maxX), Mth.clamp(eye.y, body.minY, body.maxY), Mth.clamp(eye.z, body.minZ, body.maxZ)).subtract(eye);
    }

    private static boolean isInReach(Player player, Entity entity, double reach) {
        return wayTo(player, entity).lengthSqr() < reach * reach;
    }

    private static boolean isCut(Player player, BladesFight.Act act, int cut, double[] times, Entity entity) {
        AABB box = entity.getBoundingBox().inflate(WIDER, HIGHER, WIDER);
        if (act.passed(Timing.cutMiddle(cut))) {
            Vec3 way = wayTo(player, entity);
            if (way.lengthSqr() < 0.04D || way.normalize().dot(player.getLookAngle()) > IN_FRONT_ANGLE) {
                return true;
            }
        }
        Motion motion = Motions.cuts(Timing.CUTS);
        Turn turn = Turn.y(-player.getYRot());
        for (double time = Math.max(times[0], act.before()); time <= Math.min(times[1], act.time()); time += Curves.STEP) {
            Motion.Body body = motion.body(time);
            double ahead = motion.ahead(time);
            for (int side = 0; side < 2; side++) {
                boolean right = side == 0;
                if (!Moves.isCutBy(cut, right)) {
                    continue;
                }
                Motion.Hand hand = motion.hand(right, time, body.shoulder(right), null, 0.0D);
                for (double along : ALONG_THE_BLADE) {
                    Vec3 point = hand.grip.add(hand.blade.scale(along)).subtract(0.0D, 0.0D, ahead);
                    if (player.getMainArm() == HumanoidArm.LEFT) {
                        point = point.multiply(-1.0D, 1.0D, 1.0D);
                    }
                    if (box.contains(turn.apply(point).add(player.position()))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
