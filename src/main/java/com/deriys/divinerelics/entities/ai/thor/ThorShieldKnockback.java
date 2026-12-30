package com.deriys.divinerelics.entities.ai.thor;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.ThorKnockbackS2CPacket;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.items.ShieldReactions;
import com.deriys.divinerelics.runic.RunicServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.BooleanSupplier;

/**
 * Blows of Thor, of the bosses and of a flying Mjölnir also reach whoever blocks them with a shield: no damage, but they are thrown
 * back several blocks. Guardian Shield parries reduce the launch speeds using the configured multiplier.
 * <p>
 * A fully blocked hit takes no damage, so vanilla never sends a player the new motion, and the knockback the attack
 * applied was lost.
 */
public final class ThorShieldKnockback {
    /** Highest speed per axis a motion packet can carry to a client (ClientboundSetEntityMotionPacket clamps it). */
    private static final double MAX_SYNCED_SPEED = 3.9D;
    private static final Vec3 FROM_THE_SKY = new Vec3(0.0D, -1.0D, 0.0D);
    /** The entity whose shield blocked the last hit (set from the ShieldBlockEvent, server thread only). */
    @Nullable
    private static LivingEntity lastShieldBlocker;
    private static boolean lastShieldWasParried;

    private ThorShieldKnockback() {
    }

    /** Called for every shield block that actually happens. */
    public static boolean onShieldBlock(LivingEntity blocker) {
        lastShieldBlocker = blocker;
        lastShieldWasParried = blocker instanceof Player player && GuardianShield.isParrying(player);
        return lastShieldWasParried;
    }

    /** The world is left: whoever blocked last would keep all of it in the memory. */
    public static void forget() {
        lastShieldBlocker = null;
    }

    public static double surfaceDistance(Entity source, LivingEntity target) {
        AABB a = source.getBoundingBox();
        AABB b = target.getBoundingBox();
        return ThorKnockbackPhysics.surfaceDistance(a.minX, a.minY, a.minZ, a.maxX, a.maxY, a.maxZ,
                b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }

    public static double damageFactor(Entity source, LivingEntity target, double radius) {
        return ThorKnockbackPhysics.falloff(surfaceDistance(source, target), radius,
                DivineRelicsCommonConfig.THOR_AREA_MIN_DAMAGE_FACTOR.get());
    }

    private record Launch(double distance, double shieldDistance, double height) {
    }

    private static Launch launchFor(ThorAttackState attack) {
        return switch (attack) {
            case MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT -> new Launch(DivineRelicsCommonConfig.THOR_MELEE_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_MELEE_SHIELD_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_MELEE_KNOCKBACK_HEIGHT.get());
            case LEG_ATTACK -> new Launch(DivineRelicsCommonConfig.THOR_LEG_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_LEG_SHIELD_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_LEG_KNOCKBACK_HEIGHT.get());
            case CLAP_ATTACK -> new Launch(DivineRelicsCommonConfig.THOR_CLAP_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_CLAP_SHIELD_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_CLAP_KNOCKBACK_HEIGHT.get());
            case GROUND_ATTACK -> new Launch(DivineRelicsCommonConfig.THOR_GROUND_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_GROUND_SHIELD_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_GROUND_KNOCKBACK_HEIGHT.get());
            case MJOLNIR_THROW -> new Launch(DivineRelicsCommonConfig.THOR_MJOLNIR_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_MJOLNIR_SHIELD_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_MJOLNIR_KNOCKBACK_HEIGHT.get());
            // No shield stops these two, so there is only one distance.
            case SHOCKWAVE -> new Launch(DivineRelicsCommonConfig.THOR_SHOCKWAVE_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_SHOCKWAVE_KNOCKBACK_DISTANCE.get(),
                    DivineRelicsCommonConfig.THOR_SHOCKWAVE_KNOCKBACK_HEIGHT.get());
            case LIGHTNING_ATTACK -> new Launch(0.0D, 0.0D, 0.0D); // it nails its victims to the spot
            default -> throw new IllegalArgumentException("No knockback profile for " + attack);
        };
    }

    /** Applies a calibrated launch after hurt, replacing rather than stacking with vanilla damage knockback. */
    public static boolean hurtWithKnockback(LivingEntity target, Entity source, ThorAttackState attack, double radius,
                                            BooleanSupplier hurt) {
        return hurtWithKnockback(target, source, source.position(), attack, radius, hurt);
    }

    /** @param from the target flies away from here, and that is also where the blow comes from */
    public static boolean hurtWithKnockback(LivingEntity target, Entity source, Vec3 from, ThorAttackState attack, double radius,
                                            BooleanSupplier hurt) {
        return hurtWithKnockback(target, source, from, attack == ThorAttackState.LIGHTNING_ATTACK ? FROM_THE_SKY : weaponWay(target, from, 0), attack, radius, hurt);
    }

    /** @param weapon the way the weapon goes, which is where a shield is pushed */
    public static boolean hurtWithKnockback(LivingEntity target, Entity source, Vec3 from, Vec3 weapon, ThorAttackState attack, double radius,
                                            BooleanSupplier hurt) {
        Launch launch = launchFor(attack);
        Item shield = target.getUseItem().getItem();
        Outcome outcome = strike(target, hurt);
        boolean blocked = outcome.blocked;
        boolean parried = outcome.parried;
        if (outcome.hurt || blocked) {
            double distance = blocked ? launch.shieldDistance : launch.distance;
            if (attack == ThorAttackState.CLAP_ATTACK || attack == ThorAttackState.GROUND_ATTACK) {
                double gap = surfaceDistance(source, target);
                distance *= ThorKnockbackPhysics.falloff(gap, radius,
                        DivineRelicsCommonConfig.THOR_AREA_MIN_KNOCKBACK_FACTOR.get());
                distance *= ThorKnockbackPhysics.proximityMultiplier(gap,
                        DivineRelicsCommonConfig.THOR_CLOSE_KNOCKBACK_RANGE.get(),
                        DivineRelicsCommonConfig.THOR_CLOSE_KNOCKBACK_MULTIPLIER.get());
            }
            double multiplier = parried ? DivineRelicsCommonConfig.THOR_PARRY_KNOCKBACK_MULTIPLIER.get() : 1.0D;
            launch(target, from, distance, launch.height, multiplier);
            if (!blocked && (attack == ThorAttackState.SHOCKWAVE || attack == ThorAttackState.LIGHTNING_ATTACK) && target instanceof Player player && player.isBlocking()) {
                // It strikes right through the shield. Lightning does so wherever the player looks.
                ShieldReactions.strikeThrough(player, weapon == FROM_THE_SKY ? player.getEyePosition().add(player.getLookAngle()) : from, weapon);
            }
            if (blocked && target instanceof Player player) {
                if (parried) {
                    ShieldReactions.releaseParry(player, shield);
                } else if (attack == ThorAttackState.GROUND_ATTACK) {
                    ShieldReactions.disableBlocking(player, shield, weapon);
                } else if (attack.isMelee() || attack == ThorAttackState.LEG_ATTACK
                        || attack == ThorAttackState.CLAP_ATTACK) {
                    ShieldReactions.breakGuard(player, weapon);
                }
            }
        }
        return outcome.hurt;
    }

    /** What a blow does to the shield that stops it. */
    public enum OnShield {
        /** It can be held up. */
        HOLDS,
        /** It is pushed down and has to be raised again. */
        LOWERS,
        /** It cannot be used for a while. */
        DISABLES
    }

    /**
     * A blow that throws its victim into a direction of its own, such as along the swing of a sword, and not simply away from whoever strikes. Creatures that
     * hardly anything pushes back are hardly thrown either.
     *
     * @param way         where to, on the ground: as long as the throw is far, in blocks on level ground
     * @param height      how high it lifts them, in blocks
     * @param blockedPart how much of the way is left when a shield stops the blow
     * @param hurt        does the damage. A source that ignores shields throws all the way
     * @return what became of it
     */
    public static Outcome hurtAndThrow(LivingEntity target, Vec3 way, double height, double blockedPart, OnShield onShield, BooleanSupplier hurt) {
        return hurtAndThrow(target, way, new Vec3(target.getX() - way.x, target.getY(), target.getZ() - way.z), way, height, blockedPart, onShield, hurt);
    }

    /**
     * @param from   where whoever strikes stands
     * @param weapon the way the weapon goes, which is where a shield is pushed
     */
    public static Outcome hurtAndThrow(LivingEntity target, Vec3 way, Vec3 from, Vec3 weapon, double height, double blockedPart, OnShield onShield, BooleanSupplier hurt) {
        Item shield = target.getUseItem().getItem();
        Outcome outcome = strike(target, hurt);
        if (!outcome.hurt && !outcome.blocked) {
            return outcome;
        }
        double resists = target instanceof Player ? 0.0D : Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
        double distance = way.horizontalDistance() * (outcome.blocked ? blockedPart : 1.0D) * (1.0D - resists);
        double multiplier = outcome.parried ? DivineRelicsCommonConfig.THOR_PARRY_KNOCKBACK_MULTIPLIER.get() : 1.0D;
        if (resists < 1.0D && (distance > 0.0D || height > 0.0D)) {
            launchTowards(target, new Vec3(way.x, 0.0D, way.z).normalize(), distance, height * (1.0D - resists), multiplier);
        }
        if (target instanceof Player player) {
            if (outcome.parried) {
                ShieldReactions.releaseParry(player, shield);
            } else if (outcome.blocked && onShield == OnShield.DISABLES) {
                ShieldReactions.disableBlocking(player, shield, weapon);
            } else if (outcome.blocked && onShield == OnShield.LOWERS) {
                ShieldReactions.breakGuard(player, weapon);
            } else if (!outcome.blocked && player.isBlocking()) {
                ShieldReactions.strikeThrough(player, from, weapon);
            }
        }
        return outcome;
    }

    /** What became of a blow. */
    public record Outcome(boolean hurt, boolean blocked, boolean parried) {
    }

    /** Runs {@code hurt} and finds out whether a shield has stopped it. */
    private static Outcome strike(LivingEntity target, BooleanSupplier hurt) {
        LivingEntity previousBlocker = lastShieldBlocker;
        boolean previousParry = lastShieldWasParried;
        lastShieldBlocker = null;
        lastShieldWasParried = false;
        try {
            boolean hurtTarget = hurt.getAsBoolean();
            boolean blocked = lastShieldBlocker == target;
            return new Outcome(hurtTarget, blocked, blocked && lastShieldWasParried);
        } finally {
            lastShieldBlocker = previousBlocker;
            lastShieldWasParried = previousParry;
        }
    }

    private static void launch(LivingEntity target, Vec3 from, double distance, double height, double multiplier) {
        launchTowards(target, horizontalDirection(target, from), distance, height, multiplier);
    }

    private static void launchTowards(LivingEntity target, Vec3 away, double distance, double height, double multiplier) {
        double pushed = RunicServer.pushed(target);
        float friction = frictionBelow(target);
        double lift = ThorKnockbackPhysics.launchSpeed(height * pushed);
        double speed = ThorKnockbackPhysics.horizontalSpeed(distance * pushed, friction, lift);
        target.setDeltaMovement(away.x * speed * multiplier, lift * multiplier, away.z * speed * multiplier);
        target.hasImpulse = true;
        if (target instanceof ServerPlayer player) {
            // Vanilla's motion packet clamps each axis to 3.9, losing the close-range slam's 170% launch.
            // Send the full motion directly, and suppress the later clamped packet to this player.
            target.hurtMarked = false;
            DRMessages.sendToPlayer(new ThorKnockbackS2CPacket(target.getDeltaMovement()), player);
        } else {
            target.hurtMarked = true;
        }
    }

    /** How slippery the block it stands on is, as Minecraft looks for it when something walks. */
    private static float frictionBelow(LivingEntity target) {
        BlockPos below = new BlockPos(target.getX(), target.getBoundingBox().minY - 0.5000001D, target.getZ());
        return target.level.getBlockState(below).getFriction(target.level, below, target);
    }

    /**
     * Knocks {@code target} back and then runs the attack's {@code hurt}. If the target blocks the
     * hit with a shield, it is thrown back away from {@code from} instead, with reduced speeds after a parry.
     *
     * @param from      where the blow comes from
     * @param knockBack pushes the target away (the attack's normal knockback, if any)
     * @return whether the target was hurt
     */
    public static boolean knockBackAndHurt(LivingEntity target, Vec3 from, Runnable knockBack, BooleanSupplier hurt) {
        Vec3 motionBefore = target.getDeltaMovement();
        Item shield = target.getUseItem().getItem();
        knockBack.run();
        Outcome outcome = strike(target, hurt);
        if (!outcome.hurt && outcome.blocked) {
            target.setDeltaMovement(motionBefore); // the attack's own knockback never reached a blocking player
            throwBack(target, from);
            if (outcome.parried) {
                target.setDeltaMovement(target.getDeltaMovement().scale(DivineRelicsCommonConfig.THOR_PARRY_KNOCKBACK_MULTIPLIER.get()));
                if (target instanceof Player player) {
                    ShieldReactions.releaseParry(player, shield);
                }
            }
            target.hurtMarked = true; // sends the new motion to a player's client
        }
        return outcome.hurt;
    }

    /**
     * Throws {@code target} away from {@code from}: lifted {@code Thor Shield Knockback Height} blocks, fast enough to
     * land and slide to a stop {@code Thor Shield Knockback Distance} blocks away on level ground.
     * <p>
     * On the ground an entity keeps only (friction × 0.91) of its speed per tick and stops at the first bump, so a slide
     * along it dies out after a few blocks. In the air it keeps 0.91 per tick, which is what makes the blow carry.
     */
    public static void throwBack(LivingEntity target, Vec3 from) {
        Vec3 away = horizontalDirection(target, from);
        float friction = frictionBelow(target);
        double lift = launchSpeed(DivineRelicsCommonConfig.THOR_SHIELD_KNOCKBACK_HEIGHT.get());
        double speed = DivineRelicsCommonConfig.THOR_SHIELD_KNOCKBACK_DISTANCE.get() / distancePerSpeed(friction, lift);
        // Clients cap each axis: scale the whole push down instead, so it keeps its direction.
        speed = Math.min(speed, MAX_SYNCED_SPEED / Math.max(Math.abs(away.x), Math.abs(away.z)));
        target.setDeltaMovement(away.x * speed, Math.max(target.getDeltaMovement().y, lift), away.z * speed);
        target.hasImpulse = true;
    }

    /** Upward speed that lifts an entity {@code height} blocks at the top of its flight. */
    static double launchSpeed(double height) {
        return ThorKnockbackPhysics.launchSpeed(height);
    }

    /**
     * The way of a weapon when it meets somebody.
     *
     * @param from  where whoever swings it stands
     * @param right 1 if they swing it to their right, -1 to their left, and 0 straight ahead
     */
    public static Vec3 weaponWay(LivingEntity target, Vec3 from, int right) {
        Vec3 ahead = horizontalDirection(target, from);
        return right == 0 ? ahead : new Vec3(-ahead.z * right, 0.0D, ahead.x * right);
    }

    private static Vec3 horizontalDirection(LivingEntity target, Vec3 from) {
        Vec3 away = new Vec3(target.getX() - from.x, 0.0D, target.getZ() - from.z);
        if (away.lengthSqr() < 1.0E-4D) {
            away = Vec3.directionFromRotation(0.0F, target.getYRot()).reverse();
        }
        return away.normalize();
    }

    /**
     * Blocks travelled per block/tick of horizontal start speed by an entity launched upwards at {@code lift} from level
     * ground of {@code friction}. Each tick it moves, then keeps (friction × 0.91) of its speed while on the ground
     * (including the launch tick) or 0.91 in the air.
     */
    static double distancePerSpeed(float friction, double lift) {
        return ThorKnockbackPhysics.travelDistance(1.0D, friction, lift);
    }
}
