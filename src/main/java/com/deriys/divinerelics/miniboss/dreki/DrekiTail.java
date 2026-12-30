package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.DrekiBody.Place;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Its tail blow. In a whole turn of its body the tail passes its left side, the front and its right side, so everybody is struck when the tail itself gets to
 * them, and flies along its way.
 */
final class DrekiTail {
    private static final Place[] TAIL = {Place.TAIL_ROOT, Place.TAIL_MIDDLE, Place.TAIL_END, Place.FAN, Place.TIP};
    /** So many looks at it in a tick: it turns by a quarter of a circle in one. */
    private static final int LOOKS = 4;
    private static final double REACH = 6.0D;
    /** Half its thickness. */
    private static final double THICK = 0.35D;
    /** So far below its middle it still strikes somebody. */
    private static final double BELOW = 0.9D;
    /** Whoever has jumped higher than this clears it everywhere, also where it comes a little higher. */
    private static final double JUMPED_OVER = 1.0D;
    /** Whoever stands so close to its body is swept along by it, although the tail itself passes behind them. Halfway round it gets to them. */
    private static final double UP_CLOSE = 0.2D;
    private static final int HALFWAY = 4;
    /** How far it throws: away from the Dreki, and along the way of the tail. */
    private static final double AWAY = 2.4D;
    private static final double ALONG = 3.4D;
    private static final double HEIGHT = 0.5D;

    private final Dreki dreki;
    /** Whom it has got to already in this blow. */
    private final IntSet struck = new IntOpenHashSet();

    DrekiTail(Dreki dreki) {
        this.dreki = dreki;
    }

    /** One stretch of its way, from this tick to the next one. */
    void sweep(BossMove move, int hit) {
        if (hit == 0) {
            this.struck.clear();
        }
        int tick = move.getHit(hit);
        for (LivingEntity target : this.dreki.level.getEntitiesOfClass(LivingEntity.class, this.dreki.getBoundingBox().inflate(REACH, 1.0D, REACH))) {
            if (target != this.dreki && !this.struck.contains(target.getId()) && (this.touches(target, tick) || hit == HALFWAY && this.isUpClose(target))) {
                this.struck.add(target.getId());
                this.strike(target);
            }
        }
    }

    private boolean isUpClose(LivingEntity target) {
        return this.dreki.distanceBetweenBodies(target) <= UP_CLOSE && !this.dreki.isBehind(target) && target.getY() - this.dreki.getY() < JUMPED_OVER;
    }

    private boolean touches(LivingEntity target, int tick) {
        Vec3 way = target.position().subtract(this.dreki.position());
        Vec3 forward = this.dreki.forward();
        double ahead = way.x * forward.x + way.z * forward.z;
        double right = way.z * forward.x - way.x * forward.z;
        double near = target.getBbWidth() / 2.0D + THICK;
        for (int look = 0; look < LOOKS; look++) {
            Vec3 before = null;
            for (Place place : TAIL) {
                Vec3 now = DrekiBody.at(place, DrekiMoves.TAIL.getName(), tick + (double) look / LOOKS);
                if (before != null) {
                    double x = now.x - before.x;
                    double z = now.z - before.z;
                    double part = Mth.clamp(((right - before.x) * x + (ahead - before.z) * z) / Math.max(1.0E-6D, x * x + z * z), 0.0D, 1.0D);
                    double height = Mth.lerp(part, before.y, now.y);
                    boolean isNear = Mth.square(before.x + part * x - right) + Mth.square(before.z + part * z - ahead) <= near * near;
                    boolean isAbove = way.y >= Math.min(height, JUMPED_OVER);
                    boolean isBelow = way.y + target.getBbHeight() <= height - BELOW;
                    if (isNear && !isAbove && !isBelow) {
                        return true;
                    }
                }
                before = now;
            }
        }
        return false;
    }

    private void strike(LivingEntity target) {
        Vec3 way = target.position().subtract(this.dreki.position());
        double yaw = Mth.atan2(-way.x, way.z) - this.dreki.getYRot() * Mth.DEG_TO_RAD; // 0 is ahead, more than 0 to its right
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        boolean charged = this.dreki.isCharged();
        BossBlow.of(this.dreki, DrekiSettings.TAIL_DAMAGE.get() + (charged ? DrekiSettings.TAIL_SHOCK_DAMAGE.get() : 0.0D))
                .throwing(AWAY * cos - ALONG * sin, AWAY * sin + ALONG * cos, HEIGHT).also(victim -> {
                    int ticks = BossMove.ticks(DrekiSettings.TAIL_SHOCK_SECONDS.get());
                    if (charged && ticks > 0) {
                        victim.addEffect(new MobEffectInstance(DREffects.ZAPPED.get(), ticks, 0, false, false, true), this.dreki);
                    }
                }).one(target);
    }
}
