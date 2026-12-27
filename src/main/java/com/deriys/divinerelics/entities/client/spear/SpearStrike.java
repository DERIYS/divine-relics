package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.blades.Curves;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

/** One blow on the ground from the click on, and how it gets along with hits before and after it. */
@OnlyIn(Dist.CLIENT)
final class SpearStrike {
    /** In so many ticks a hit takes over from the blow. */
    private static final double TAKES_OVER = 2.0D;

    /** One thing that the spear does at a moment, and how much of it counts. */
    record Part(SpearMove move, double time, double weight) {
    }

    private int ticks;
    /** When a hit began to take over, or -1. */
    private int hitAt = -1;

    /**
     * One tick later.
     *
     * @param hitBegins whether a new swing has begun in this tick
     * @return whether the spear lands on the ground right now
     */
    boolean tick(boolean hitBegins) {
        if (hitBegins && this.hitAt < 0 && this.ticks > 0) {
            this.hitAt = this.ticks;
        }
        return this.ticks++ == SpearMove.LANDS;
    }

    boolean isOver() {
        return this.ticks > SpearMove.GROUND_STRIKE.length;
    }

    /** Whether the spear is still on its way to the ground. */
    boolean isOnItsWay() {
        return this.hitAt < 0 && this.ticks <= SpearMove.LANDS;
    }

    private double time(float partialTick) {
        return this.ticks - 1.0D + partialTick;
    }

    private double weight(float partialTick) {
        return this.hitAt < 0 ? 1.0D : 1.0D - Curves.smooth((this.time(partialTick) - this.hitAt) / TAKES_OVER);
    }

    /**
     * What the spear does, from the lowest part to the uppermost one.
     *
     * @param swing how far the game's swing is, from 0 to 1. In the tick in which a new one begins the game still ends the one before, and that one has to stay below
     */
    static List<Part> partsOf(@Nullable SpearStrike strike, double swing, float partialTick) {
        List<Part> hit = swing > 0.0D ? List.of(new Part(SpearMove.THRUST, swing * SpearMove.SWING, 1.0D)) : List.of();
        double weight = strike == null || strike.ticks == 0 || strike.isOver() ? 0.0D : strike.weight(partialTick);
        if (weight <= 0.0D) {
            return hit;
        }
        Part blow = new Part(SpearMove.GROUND_STRIKE, strike.time(partialTick), weight);
        if (hit.isEmpty()) {
            return List.of(blow);
        }
        boolean isBlowOnTop = strike.hitAt < 0 || strike.time(partialTick) < strike.hitAt + 1.0D;
        return isBlowOnTop ? List.of(hit.get(0), blow) : List.of(blow, hit.get(0));
    }
}
