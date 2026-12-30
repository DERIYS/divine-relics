package com.deriys.divinerelics.entities.ai.foes;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Where an attack hurts, roughly: only to tell how many it would reach. The blows themselves are more exact.
 *
 * @param reach  in blocks
 * @param spread half its width in blocks, or half its angle in degrees
 */
public record AttackArea(Kind kind, double reach, double spread) {
    /** Whoever stands so much higher or lower is not reached. */
    private static final double HIGH = 3.0D;

    enum Kind {
        /** All round the boss. */
        AROUND,
        /** A straight strip from the boss through whom it is aimed at. */
        AHEAD,
        /** A part of a circle round the boss, in the middle of which stands whom it is aimed at. */
        SWEEP,
        /** All round whom it is aimed at. */
        THERE
    }

    public static AttackArea around(double reach) {
        return new AttackArea(Kind.AROUND, reach, 0.0D);
    }

    public static AttackArea ahead(double reach, double halfWidth) {
        return new AttackArea(Kind.AHEAD, reach, halfWidth);
    }

    public static AttackArea sweep(double reach, double halfDegrees) {
        return new AttackArea(Kind.SWEEP, reach, halfDegrees);
    }

    public static AttackArea there(double reach) {
        return new AttackArea(Kind.THERE, reach, 0.0D);
    }

    public boolean isAround() {
        return this.kind == Kind.AROUND;
    }

    boolean covers(LivingEntity boss, LivingEntity aimed, LivingEntity other) {
        double bodies = (boss.getBbWidth() + other.getBbWidth()) / 2.0D;
        return this.covers(boss.position(), aimed.position(), other.position(), this.kind == Kind.THERE ? other.getBbWidth() / 2.0D : bodies);
    }

    /** @param bodies so much closer the bodies are than their middles */
    boolean covers(Vec3 boss, Vec3 aimed, Vec3 other, double bodies) {
        Vec3 way = other.subtract(this.kind == Kind.THERE ? aimed : boss);
        double far = way.horizontalDistance();
        if (Math.abs(way.y) > HIGH || far - bodies > this.reach) {
            return false;
        }
        Vec3 ahead = aimed.subtract(boss).multiply(1.0D, 0.0D, 1.0D).normalize();
        double along = way.x * ahead.x + way.z * ahead.z;
        return switch (this.kind) {
            case AROUND, THERE -> true;
            case AHEAD -> along > 0.0D && Math.abs(way.x * ahead.z - way.z * ahead.x) <= this.spread + 0.3D;
            case SWEEP -> far < 1.0E-3D || Math.acos(Mth.clamp(along / far, -1.0D, 1.0D)) * Mth.RAD_TO_DEG <= this.spread;
        };
    }
}
