package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A blow of a mini boss, on the server: whom it reaches, what it does to them, and which way they fly.
 * <p>
 * A sideways blow throws along the way of the weapon and a straight one straight ahead, so it depends on where the boss is facing. Only a burst throws
 * away from its middle. Minecraft itself always throws away from the attacker.
 */
public final class BossBlow {
    /** So far above and below the feet of the boss a blow reaches, on top of its own height. */
    private static final double SPARE_HEIGHT = 0.8D;
    /** Whoever is so high above the ground has jumped over what runs along it. */
    private static final double JUMPS = 0.4D;

    /** Where the weapon comes from, seen by the boss. */
    public enum From {
        AHEAD, LEFT, RIGHT, ABOVE
    }

    private final MiniBoss boss;
    private final double damage;
    private From from = From.AHEAD;
    /** Where its weapon really goes, if that is known. */
    @javax.annotation.Nullable
    private BossSweep sweep;
    private double ahead;
    private double right;
    private double height;
    private double blockedPart = 0.5D;
    private OnShield onShield = OnShield.LOWERS;
    private boolean red;
    private boolean round;
    /** Whoever is so close is struck as well, up to so many degrees from straight ahead. */
    private double close = -1.0D;
    private double closeAside;
    private Consumer<LivingEntity> also = victim -> {
    };
    private Consumer<LivingEntity> whenParried = victim -> {
    };
    private Predicate<LivingEntity> whom = victim -> true;

    private BossBlow(MiniBoss boss, double damage) {
        this.boss = boss;
        this.damage = damage;
    }

    public static BossBlow of(MiniBoss boss, double damage) {
        return new BossBlow(boss, damage);
    }

    /**
     * How far it throws, in blocks on level ground.
     *
     * @param ahead  away from the boss, the way it is facing. For a burst: away from its middle
     * @param right  to the boss's own right, negative to its left
     * @param height how high it lifts them
     */
    public BossBlow throwing(double ahead, double right, double height) {
        this.ahead = ahead;
        this.right = right;
        this.height = height;
        return this;
    }

    /** Where the weapon comes from, which is not always where it throws. A shield gives way before it. */
    public BossBlow from(From from) {
        this.from = from;
        return this;
    }

    /** The weapon goes all the way round: {@code ahead} counts away from the boss and {@code right} along the circle, wherever somebody stands, as the weapon meets them. */
    public BossBlow round() {
        this.round = true;
        return this;
    }

    /** Goes through every shield, blocked or parried. Armour helps. */
    public BossBlow red() {
        this.red = true;
        return this;
    }

    /**
     * Whoever stands so close that nothing fits in between is struck as well, even if the weapon itself comes down farther ahead. Without this one would be safest right in front of the
     * boss, where a small step aside changes the direction a lot.
     *
     * @param reach from body to body, in blocks
     * @param aside up to so many degrees from straight ahead, on both sides
     */
    public BossBlow upClose(double reach, double aside) {
        this.close = reach;
        this.closeAside = aside;
        return this;
    }

    /** What it does to a shield that stops it, and how much of the throw is left then. */
    public BossBlow onShield(OnShield onShield, double blockedPart) {
        this.onShield = onShield;
        this.blockedPart = blockedPart;
        return this;
    }

    /** What else happens to everybody it has hurt, such as burning. */
    public BossBlow also(Consumer<LivingEntity> effect) {
        this.also = effect;
        return this;
    }

    /**
     * What happens when somebody parries it. It is called when the blow is over. A parry strikes back, so by then the boss may be doing something else, or be
     * dying.
     */
    public BossBlow whenParried(Consumer<LivingEntity> effect) {
        this.whenParried = effect;
        return this;
    }

    /** Only these of all it reaches. It is asked last, so it may keep count of them: a blow that goes on for a while strikes everybody once. */
    public BossBlow whom(Predicate<LivingEntity> whom) {
        this.whom = whom;
        return this;
    }

    // ---------------------------------------------------------------- whom it reaches

    /**
     * A swing.
     *
     * @param reach from body to body, in blocks
     * @param from  where the swing begins, in degrees from straight ahead: negative is the boss's left
     * @param to    and where it ends, larger than {@code from}
     */
    public List<LivingEntity> swing(double reach, double from, double to) {
        return this.strike(this.around(this.boss.position(), reach + this.boss.getBbWidth() / 2.0D, victim -> this.isUpClose(victim) || this.isBetween(victim, from, to)), null);
    }

    /** Whether somebody stands between two directions, in degrees from straight ahead. */
    private boolean isBetween(LivingEntity victim, double from, double to) {
        Vec3 way = victim.position().subtract(this.boss.position());
        // Whoever stands almost inside the boss has no direction, and a wide victim is reached a little earlier.
        double half = Math.toDegrees(Math.atan2(victim.getBbWidth() / 2.0D, Math.max(0.3D, way.horizontalDistance())));
        double angle = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-way.x, way.z)) - this.boss.getYRot());
        return way.horizontalDistance() < 0.3D || angle + half >= from && angle - half <= to;
    }

    private boolean isUpClose(LivingEntity victim) {
        return this.boss.distanceBetweenBodies(victim) <= this.close && this.isBetween(victim, -this.closeAside, this.closeAside);
    }

    /** A straight strip on the ground in front of the boss, from so many blocks ahead of its middle to so many. */
    public List<LivingEntity> strip(double from, double to, double halfWidth) {
        return this.strip(from, to, -halfWidth, halfWidth);
    }

    /** The same beside its middle: from so many blocks to the boss's right to so many. Negative is its left. */
    public List<LivingEntity> strip(double from, double to, double left, double right) {
        Vec3 forward = this.boss.forward();
        return this.strike(this.around(this.boss.position(), to + 1.0D, victim -> {
            Vec3 way = victim.position().subtract(this.boss.position());
            double along = way.x * forward.x + way.z * forward.z;
            double aside = way.z * forward.x - way.x * forward.z;
            double half = victim.getBbWidth() / 2.0D;
            return this.isUpClose(victim) || along + half >= from && along - half <= to && aside + half >= left && aside - half <= right;
        }), null);
    }

    /** A burst: everybody so close to its middle flies away from it. */
    public List<LivingEntity> burst(Vec3 middle, double radius) {
        return this.strike(this.around(middle, radius, victim -> true), middle);
    }

    /** Everybody whom the weapon goes through in this tick. They are struck when the tick is over: only then has one seen it arrive. */
    public void through(BossSweep sweep) {
        this.sweep = sweep;
        this.boss.whenSeen(() -> this.strike(this.boss.level.getEntitiesOfClass(LivingEntity.class, sweep.bounds(),
                victim -> this.canStrike(victim) && sweep.touches(victim.getBoundingBox()) && this.whom.test(victim)), null));
    }

    /** Only this one, if it can be struck at all. */
    public boolean one(LivingEntity victim) {
        return this.canStrike(victim) && !this.strike(List.of(victim), null).isEmpty();
    }

    /**
     * Whether something that runs over the ground meets somebody's feet: whoever jumps over it or stands high above it is safe.
     *
     * @param from the height it comes from
     */
    public static boolean isOnTheGround(LivingEntity victim, double from) {
        // It climbs one block and falls two, as one sees it do. Into a higher wall it runs at its own height.
        double ground = GroundSurface.nearest(victim.level, victim.getX(), victim.getZ(), from, 1, 2);
        return victim.getY() - (ground == GroundSurface.WALL ? from : ground) < JUMPS;
    }

    private List<LivingEntity> around(Vec3 middle, double radius, Predicate<LivingEntity> also) {
        // The middle may lie far away from a boss that hangs in the air, on other ground.
        AABB box = new AABB(middle.x - radius, Math.min(this.boss.getY(), middle.y) - SPARE_HEIGHT, middle.z - radius,
                middle.x + radius, Math.max(this.boss.getY(), middle.y) + this.boss.getBbHeight() + SPARE_HEIGHT, middle.z + radius);
        return this.boss.level.getEntitiesOfClass(LivingEntity.class, box, victim -> this.canStrike(victim)
                && victim.position().subtract(middle).horizontalDistance() - victim.getBbWidth() / 2.0D <= radius && also.test(victim) && this.whom.test(victim));
    }

    private boolean canStrike(LivingEntity victim) {
        return victim != this.boss && victim.isAlive() && !victim.isSpectator() && this.boss.canReach(victim);
    }

    // ---------------------------------------------------------------- what it does

    /** @param middle of a burst, or null for a blow with a direction */
    private List<LivingEntity> strike(List<LivingEntity> victims, @javax.annotation.Nullable Vec3 middle) {
        List<LivingEntity> hurt = new ArrayList<>();
        DamageSource source = this.red ? new RedAttackDamage(this.boss, this.boss) : DamageSource.mobAttack(this.boss);
        for (LivingEntity victim : victims) {
            Vec3 way = this.way(victim, middle);
            ThorShieldKnockback.Outcome outcome = ThorShieldKnockback.hurtAndThrow(victim, way, middle == null ? this.boss.position() : middle, this.weapon(victim, way), this.height, this.blockedPart,
                    this.onShield, () -> victim.hurt(source, (float) this.damage));
            if (outcome.hurt()) {
                this.also.accept(victim);
                hurt.add(victim);
            }
            if (outcome.parried()) {
                this.whenParried.accept(victim);
            }
        }
        return hurt;
    }

    /** @param way where it throws */
    private Vec3 weapon(LivingEntity victim, Vec3 way) {
        if (this.sweep != null) {
            return this.sweep.wayThrough(victim.getBoundingBox());
        }
        return switch (this.from) {
            case AHEAD -> way;
            case LEFT -> ThorShieldKnockback.weaponWay(victim, this.boss.position(), 1);
            case RIGHT -> ThorShieldKnockback.weaponWay(victim, this.boss.position(), -1);
            case ABOVE -> new Vec3(0.0D, -1.0D, 0.0D);
        };
    }

    private Vec3 way(LivingEntity victim, @javax.annotation.Nullable Vec3 middle) {
        Vec3 forward = this.boss.forward();
        if (middle != null) {
            Vec3 away = victim.position().subtract(middle).multiply(1.0D, 0.0D, 1.0D);
            return (away.lengthSqr() < 1.0E-4D ? forward : away.normalize()).scale(this.ahead);
        }
        if (this.round) {
            Vec3 out = victim.position().subtract(this.boss.position()).multiply(1.0D, 0.0D, 1.0D);
            forward = out.lengthSqr() < 1.0E-4D ? forward : out.normalize();
        }
        return new Vec3(forward.x * this.ahead - forward.z * this.right, 0.0D, forward.z * this.ahead + forward.x * this.right);
    }
}
