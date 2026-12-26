package com.deriys.divinerelics.runic;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** A shockwave that runs out along the ground, in a slice of a circle or all around, and reaches everybody once. */
public final class Wave {
    /** @param half half of the slice in degrees; 180 is a whole circle */
    public record Shape(double from, double far, double speed, double half, double tall) {
    }

    /** What happens to somebody it reaches. */
    @FunctionalInterface
    public interface Reached {
        /** @param away the direction in which the wave runs there */
        void by(LivingEntity target, Vec3 away);
    }

    private static final double A_LITTLE_WIDER = 4.0D;
    private static final double REACHES_AHEAD = 0.3D;

    private final Wielder wielder;
    private final Vec3 middle;
    private final Vec3 ahead;
    private final Shape shape;
    private final Reached reached;
    private final Set<Integer> done = new HashSet<>();
    private int age;

    private Wave(Wielder wielder, Vec3 middle, Vec3 ahead, Shape shape, Reached reached) {
        this.wielder = wielder;
        this.middle = middle;
        this.ahead = ahead;
        this.shape = shape;
        this.reached = reached;
    }

    public static void start(Wielder wielder, Vec3 middle, Vec3 ahead, Shape shape, Reached reached) {
        Lasting.start(wielder, new Wave(wielder, middle, ahead, shape, reached)::tick);
    }

    private boolean tick() {
        this.age++;
        double rim = this.shape.from + this.shape.speed * this.age;
        if (rim > this.shape.far + 0.2D) {
            return false;
        }
        for (LivingEntity target : this.wielder.around(this.middle, Math.min(rim, this.shape.far) + REACHES_AHEAD, this.shape.tall)) {
            Vec3 away = Wielder.away(this.middle, target, this.ahead);
            boolean inside = this.shape.half >= 179.0D || away.dot(this.ahead) > Math.cos((this.shape.half + A_LITTLE_WIDER) * Mth.DEG_TO_RAD);
            if (inside && this.done.add(target.getId())) {
                this.reached.by(target, away);
            }
        }
        return true;
    }
}
