package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import net.minecraft.world.phys.Vec3;

/**
 * The hammer at one moment of a pull.
 *
 * @param comesDown whether it bounces off right now: the ground on which it will stand has to stay whole, as around a hammer that is stuck
 */
record HammerSpot(Vec3 place, Vec3 motion, boolean stuck, boolean comesDown) {
    static HammerSpot of(ThrownMjolnir hammer) {
        return new HammerSpot(hammer.position(), hammer.isStuck() ? Vec3.ZERO : hammer.getDeltaMovement(), hammer.isStuck(), hammer.bounce().isFlying());
    }
}
