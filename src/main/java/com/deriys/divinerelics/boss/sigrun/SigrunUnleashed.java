package com.deriys.divinerelics.boss.sigrun;

import org.jetbrains.annotations.Nullable;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server: what goes on by itself once she has let go of it, also when somebody brings her down meanwhile: feathers and ice in the air, the ring of light that runs out from her hammer, and
 * ground that burns.
 */
final class SigrunUnleashed {
    /** A shot meets everybody whose body is so close to its way. */
    private static final double WIDE = 0.3D;
    /** Burning ground hurts so far around its middle and so high, and so often. */
    private static final double BURNING = 1.3D;
    private static final double FLAMES = 1.0D;
    private static final int AGAIN = 10;

    private final Sigrun sigrun;
    private final List<Shot> shots = new ArrayList<>();
    private final List<Fire> fires = new ArrayList<>();
    /** The one that is on its way, if any. */
    @Nullable
    private Ring ring;

    /** Feathers of one lash, or a splinter of ice. */
    private static final class Shot {
        private final Vec3 from;
        private final Vec3 to;
        private final int lasts;
        private final boolean ice;
        /** Whether it is the last one of her attack. */
        private final boolean last;
        private final Set<UUID> struck = new HashSet<>();
        private int age;

        private Shot(Vec3 from, Vec3 to, int lasts, boolean ice, boolean last) {
            this.from = from;
            this.to = to;
            this.lasts = lasts;
            this.ice = ice;
            this.last = last;
        }
    }

    private static final class Fire {
        private final Vec3 place;
        private int left;

        private Fire(Vec3 place, int left) {
            this.place = place;
            this.left = left;
        }
    }

    private static final class Ring {
        private final Vec3 middle;
        /** At first those whom the light itself has struck already. */
        private final Set<UUID> struck;
        private int tick = SigrunMoves.HAMMER_RING.start();

        private Ring(Vec3 middle, Set<UUID> struck) {
            this.middle = middle;
            this.struck = struck;
        }
    }

    SigrunUnleashed(Sigrun sigrun) {
        this.sigrun = sigrun;
    }

    /**
     * @param lasts how many ticks it is on its way
     * @param last  whether it is the last one of her attack
     */
    void shoot(Vec3 from, Vec3 to, int lasts, boolean ice, boolean last) {
        this.shots.add(new Shot(from, to, Math.max(1, lasts), ice, last));
    }

    void burn(Vec3 place) {
        if (this.sigrun.getBurning() > 0) {
            this.fires.add(new Fire(place, this.sigrun.getBurning()));
        }
    }

    void ring(Vec3 middle, Set<UUID> struck) {
        this.ring = new Ring(middle, struck);
    }

    void tick() {
        this.shots.removeIf(shot -> this.fly(shot) || ++shot.age >= shot.lasts);
        this.fires.removeIf(fire -> {
            if (fire.left % AGAIN == 0) {
                this.burnWhoeverStandsIn(fire);
            }
            return --fire.left <= 0;
        });
        if (this.ring != null) {
            this.run(this.ring);
            if (!SigrunMoves.HAMMER_RING.runs(++this.ring.tick)) {
                this.ring = null;
            }
        }
    }

    // ---------------------------------------------------------------- shots

    /** One tick of its way. @return whether it ends here: at a wall, and ice in the first body it meets */
    private boolean fly(Shot shot) {
        Vec3 from = shot.from.lerp(shot.to, (double) shot.age / shot.lasts);
        Vec3 to = shot.from.lerp(shot.to, (shot.age + 1.0D) / shot.lasts);
        HitResult wall = this.sigrun.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.sigrun));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        List<LivingEntity> met = this.sigrun.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0D), victim -> victim != this.sigrun && victim.isAlive() && !victim.isSpectator() && meets(from, end, victim));
        met.sort(Comparator.comparingDouble(victim -> victim.distanceToSqr(from)));
        for (LivingEntity victim : met) {
            if (shot.struck.add(victim.getUUID())) {
                this.strike(shot, victim);
                if (shot.ice) {
                    return true;
                }
            }
        }
        return end != to;
    }

    private static boolean meets(Vec3 from, Vec3 to, LivingEntity victim) {
        AABB body = victim.getBoundingBox().inflate(WIDE);
        return body.contains(from) || body.clip(from, to).isPresent();
    }

    private void strike(Shot shot, LivingEntity victim) {
        victim.invulnerableTime = 0; // the lashes follow one another too quickly for Minecraft to count each of them
        BossBlow blow = BossBlow.of(this.sigrun, (shot.ice ? SigrunSettings.ICE_DAMAGE : SigrunSettings.FEATHERS_DAMAGE).get()).onShield(OnShield.HOLDS, 0.5D);
        if (shot.ice) {
            int slow = BossMove.ticks(SigrunSettings.ICE_SLOWS.get());
            blow.throwing(0.25D, 0.0D, 0.0D).also(struck -> struck.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slow, 1), this.sigrun));
        } else {
            blow.throwing(0.4D, 0.0D, 0.0D).also(struck -> this.sigrun.dim(struck, SigrunSettings.FEATHERS_BLIND.get()));
        }
        this.sigrun.strikeFromAfar(shot.last, () -> blow.one(victim));
    }

    // ---------------------------------------------------------------- the ring of her hammer

    private void run(Ring ring) {
        BossBlow.of(this.sigrun, SigrunSettings.HAMMER_RING_DAMAGE.get()).red().throwing(2.2D, 0.0D, 1.1D)
                .whom(victim -> SigrunMoves.HAMMER_RING.meets(ring.tick, ring.middle, victim) && Sigrun.isNew(victim, ring.struck))
                .burst(ring.middle, SigrunMoves.HAMMER_RING.far());
    }

    // ---------------------------------------------------------------- burning ground

    private void burnWhoeverStandsIn(Fire fire) {
        AABB flames = new AABB(fire.place, fire.place).inflate(BURNING, 0.3D, BURNING).expandTowards(0.0D, FLAMES, 0.0D);
        for (LivingEntity victim : this.sigrun.level.getEntitiesOfClass(LivingEntity.class, flames, victim -> victim != this.sigrun && victim.isAlive())) {
            if (victim.position().subtract(fire.place).horizontalDistance() <= BURNING + victim.getBbWidth() / 2.0D && victim.hurt(DamageSource.IN_FIRE, SigrunSettings.PILLAR_GROUND_DAMAGE.get().floatValue())) {
                victim.setSecondsOnFire((int) Math.round(SigrunSettings.PILLAR_GROUND_CATCHES.get()));
            }
        }
    }
}
