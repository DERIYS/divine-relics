package com.deriys.divinerelics.items;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Which way a hard hit pushes the shield that is held up against it, seen by whoever holds it. */
public enum BrokenGuard {
    LEFT, RIGHT, DOWN, BACK;

    /** @param weapon the way the weapon goes, as long as it likes */
    public static BrokenGuard of(Player player, Vec3 weapon) {
        if (weapon.y < -weapon.horizontalDistance()) {
            return DOWN;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, player.getYRot());
        double back = -weapon.x * ahead.x - weapon.z * ahead.z;
        double left = weapon.x * ahead.z - weapon.z * ahead.x;
        return back >= Math.abs(left) ? BACK : left > 0.0D ? LEFT : RIGHT;
    }
}
