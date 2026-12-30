package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.leviathan.Stance;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/**
 * One piece of the ice after it has broken: it stays in its place until the break reaches it, flies away, slows down in the air, jumps once or twice on the ground and melts. About
 * half of them crumble in the air already. Its whole way is worked out in the beginning.
 */
@OnlyIn(Dist.CLIENT)
final class FlyingIce {
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final double GRAVITY = 0.055D;
    private static final double FALLS_FROM = 1.0D;

    /** What makes the ice go: torn open by the axe, torn open by the legs in it, or nothing but time. */
    enum Force {AXE, LEGS, TIME}

    @Nullable
    private final IceCast.Piece piece;
    @Nullable
    private final IceCast.Spike spike;
    /** Its middle, seen from between the feet. */
    private final Vec3 middle;
    private final double size;
    private final double late;
    private final int life;
    private final boolean crumbles;
    private final Vec3 axis;
    private final Vec3[] places;
    private final double[] turned;

    /** @param body how large the creature is, see {@link IceGrip#size} */
    FlyingIce(IceCast cast, @Nullable IceCast.Piece piece, @Nullable IceCast.Spike spike, Stance stance, Force force, Vec3 blow, double body, ClientLevel level) {
        this.piece = piece;
        this.spike = spike;
        this.middle = piece != null ? piece.middle() : spike.foot().add(spike.lean().scale(spike.height() * 0.5D));
        this.size = piece != null ? piece.size() : Math.cbrt(4.0D) * cast.grid;
        double away = Math.max(0.0D, piece != null ? piece.away() : spike.away());
        Vec3 start = stance.at(this.middle);
        Vec3 inside = stance.at(new Vec3(this.middle.x * 0.15D + (cast.low.x + cast.high.x) * 0.425D, this.middle.y, (cast.low.z + cast.high.z) * 0.5D));
        Vec3 out = start.subtract(inside).lengthSqr() < 1.0E-6D ? around(some() * Mth.TWO_PI) : start.subtract(inside).normalize();
        this.late = switch (force) {
            case TIME -> away * 6.0D + 7.0D * some();
            case LEGS -> 2.5D * some();
            case AXE -> away * 1.1D;
        };
        Vec3 speed = switch (force) {
            case TIME -> out.scale(0.016D * some());
            case LEGS -> out.scale(0.10D + 0.16D * some()).add(0.0D, 0.02D + 0.14D * some(), 0.0D);
            case AXE -> out.scale(0.26D + 0.40D * some()).add(both() * 0.08D, 0.04D + 0.36D * some(), both() * 0.08D).subtract(blow.normalize().scale(0.20D * some()));
        };
        speed = speed.scale(Mth.clamp(0.34D / (this.size + 0.1D), 0.6D, 1.35D) * (0.65D + 0.35D * body));
        this.crumbles = force == Force.AXE && some() < 0.52D;
        this.life = Mth.floor(this.crumbles ? 4.0D + 6.0D * some() : 18.0D + 16.0D * some());
        this.axis = any(1.0D).add(0.0D, 0.001D, 0.0D).normalize();
        this.places = new Vec3[this.life + 1];
        this.turned = new double[this.life + 1];
        this.fly(start, speed, (force == Force.TIME ? 2.0D + 7.0D * some() : 16.0D + 30.0D * some()) * (some() < 0.5D ? -1.0D : 1.0D), force == Force.TIME, level);
    }

    private void fly(Vec3 start, Vec3 first, double spin, boolean falls, ClientLevel level) {
        Vec3 place = start;
        Vec3 speed = first;
        double turns = spin;
        int jumps = 0;
        this.places[0] = place;
        for (int i = 0; i < this.life; i++) {
            speed = speed.scale(falls ? 0.97D : Mth.lerp(Curves.smooth(i / 7.0D), 0.70D, 0.95D)).subtract(0.0D, GRAVITY, 0.0D);
            Vec3 next = place.add(speed);
            this.turned[i + 1] = this.turned[i] + turns;
            turns *= 0.955D;
            double ground = GroundSurface.at(level, next.x, next.z, place.y, FALLS_FROM, 3);
            double lowest = (Double.isInfinite(ground) ? next.y - 1.0D : ground) + this.size * 0.30D;
            if (ground == GroundSurface.WALL) {
                next = new Vec3(place.x, next.y, place.z);
                speed = new Vec3(0.0D, speed.y, 0.0D);
            } else if (next.y < lowest) {
                next = new Vec3(next.x, lowest, next.z);
                boolean jumpsUp = speed.y < -0.10D && jumps++ < 2;
                speed = jumpsUp ? new Vec3(speed.x * 0.55D, -speed.y * 0.28D, speed.z * 0.55D) : new Vec3(speed.x * 0.5D, 0.0D, speed.z * 0.5D);
                turns *= jumpsUp ? 0.55D : 0.3D;
            }
            place = next;
            this.places[i + 1] = place;
        }
    }

    /** When it is gone, in ticks after the ice has broken. */
    double ends() {
        return this.late + this.life;
    }

    /** What is seen of it when it crumbles or melts. */
    void vanish(double body) {
        Vec3 place = this.places[this.life];
        Vec3 speed = place.subtract(this.places[this.life - 1]);
        if (this.crumbles) {
            for (int i = 0; i < many(4.0D); i++) {
                Vec3 flies = speed.scale(0.7D).add(both() * 0.07D, 0.10D * some(), both() * 0.07D);
                if (i % 4 == 0) {
                    flake(place, flies);
                } else {
                    shard(place.add(any(this.size * 0.25D)), flies);
                }
            }
            mist(place, speed.scale(0.4D), 0.32D * body + 0.08D);
        } else if (some() < 0.5D) {
            mist(place, new Vec3(0.0D, 0.008D, 0.0D), 0.32D * body);
        }
    }

    /**
     * @param since  how long ago the ice has broken
     * @param stance how the creature stood then
     * @param cover  how much of what is behind it the ice hid before
     */
    void draw(IceBrush brush, double since, Stance stance, double cover) {
        double age = since - this.late;
        if (age >= this.life) {
            return;
        }
        double dense = Mth.lerp(Curves.smooth(age / 2.0D), cover + 0.1D, 0.82D);
        if (age <= 0.0D) {
            this.draw(brush, stance.at(this.middle), stance.turn(), 1.0D, dense);
            return;
        }
        int tick = Math.min(this.life - 1, (int) age);
        double part = age - tick;
        double left = this.crumbles ? 1.0D - 0.45D * age / this.life : Math.min(1.0D - 0.25D * Curves.smooth(age / 8.0D), (this.life - age) / 10.0D);
        this.draw(brush, this.places[tick].lerp(this.places[tick + 1], part), Turn.around(this.axis, Mth.lerp(part, this.turned[tick], this.turned[tick + 1])).times(stance.turn()), left, dense);
    }

    private void draw(IceBrush brush, Vec3 place, Turn turn, double size, double dense) {
        if (this.piece != null) {
            brush.place(place, turn, size);
            brush.piece(this.piece, dense);
        } else {
            brush.place(place, turn.times(leaning(this.spike)), size);
            brush.spike(this.spike, 1.0D, this.spike.height() * 0.5D, 0.9D);
        }
    }

    /** From upright to how the spike stands. */
    static Turn leaning(IceCast.Spike spike) {
        return Turn.between(UP, spike.lean()).times(Turn.y(spike.seed() * 90.0D));
    }
}
