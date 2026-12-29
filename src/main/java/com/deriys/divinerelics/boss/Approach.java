package com.deriys.divinerelics.boss;

import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One flight of a boss to its enemy: the way of its animation, made longer or shorter and pointed at them. It depends on nothing but these numbers and the tick, so the server and every client
 * have the boss in the same place.
 *
 * @param from   where it took off
 * @param yaw    which way it flies, in degrees
 * @param blocks how far it gets
 * @param rise   how much higher its enemy stands than it did
 */
record Approach(Vec3 from, double yaw, double blocks, double rise) {
    /** The animation has to go at least so far by itself, or it says nothing about when it is how far. */
    private static final double OWN_WAY = 0.3D;
    /** When it becomes much shorter than in the animation, an additional soft beginning and end would make it go backwards. */
    private static final double MUCH_SHORTER = -0.6D;

    /** Where it is at a tick of this flight. */
    Vec3 at(BossMove move, BossFlight flight, double tick) {
        double now = Mth.clamp(tick, flight.from(), flight.to());
        double begins = move.ahead(flight.from());
        double own = move.ahead(flight.to()) - begins;
        boolean goes = Math.abs(own) > OWN_WAY;
        double part = Mth.clamp(goes ? (move.ahead(now) - begins) / own : (now - flight.from()) / (flight.to() - flight.from()), 0.0D, 1.0D);
        double share = !goes || (this.blocks - own) / own > MUCH_SHORTER ? Curves.smooth(part) : part;
        double ahead = move.ahead(now) - begins + (this.blocks - own) * share;
        double up = move.up(now) - move.up(flight.from()) + this.rise * share;
        double angle = this.yaw * Mth.DEG_TO_RAD;
        return this.from.add(-Math.sin(angle) * ahead, up, Math.cos(angle) * ahead);
    }
}
