package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server: whoever strikes him again and again from close by is left standing there, and then Skofnung comes. */
final class HrolfPressed {
    /** Three blows in a row from so close by, none longer than so many ticks after the last, and he gives way. */
    private static final int CROWDED = 3;
    private static final double CLOSE = 3.0D;
    private static final int IN_A_ROW = 60;
    /** So far behind him the ground has to be free then. */
    private static final int GIVES_WAY = 6;

    private final Hrolf hrolf;
    private int closeBlows;
    private int lastCloseBlow;

    HrolfPressed(Hrolf hrolf) {
        this.hrolf = hrolf;
    }

    /** A blow has hurt him. */
    void countBlow(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity striker && source.getDirectEntity() == striker && this.hrolf.distanceBetweenBodies(striker) <= CLOSE) {
            this.closeBlows = this.hrolf.tickCount - this.lastCloseBlow > IN_A_ROW ? 1 : this.closeBlows + 1;
            this.lastCloseBlow = this.hrolf.tickCount;
        }
    }

    /** He leaps away: the blows before that do not count any more. */
    void forget() {
        this.closeBlows = 0;
    }

    void tick() {
        LivingEntity target = this.hrolf.getTarget();
        if (this.hrolf.getMove() == null && this.hrolf.isIntroduced() && target != null && target.isAlive() && this.hrolf.canFollow(HrolfMoves.LEAP_BACK, target)) {
            this.hrolf.begin(HrolfMoves.AWAY_AND_BACK, target);
        }
    }

    boolean canGiveWayTo(LivingEntity enemy) {
        return this.isCrowded() && this.hasRoomAwayFrom(enemy);
    }

    private boolean isCrowded() {
        return this.closeBlows >= CROWDED && this.hrolf.tickCount - this.lastCloseBlow <= IN_A_ROW && this.hrolf.isReady(HrolfMoves.LEAP_BACK);
    }

    /** He turns to his enemy before he leaps, so what counts is not what lies behind him now. */
    private boolean hasRoomAwayFrom(LivingEntity enemy) {
        Vec3 back = this.hrolf.position().subtract(enemy.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        AABB body = this.hrolf.getBoundingBox().deflate(0.05D);
        for (int i = 1; i <= GIVES_WAY; i++) {
            Vec3 place = this.hrolf.position().add(back.scale(i));
            double ground = GroundSurface.nearest(this.hrolf.level, place.x, place.z, place.y, 1, 2);
            if (Double.isInfinite(ground) || !this.hrolf.level.noCollision(this.hrolf, body.move(back.scale(i)).move(0.0D, 1.0D, 0.0D))) {
                return false;
            }
        }
        return true;
    }
}
