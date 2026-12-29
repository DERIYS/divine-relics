package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.miniboss.BossBody;
import net.minecraft.world.phys.Vec3;

/** The places on him that strike. */
enum HrolfPlace implements BossBody.Place {
    WRIST("right_hand", 14.0D, 38.0D, 0.0D),
    KNUCKLES("right_hand", 14.0D, 27.0D, 0.0D),
    /** Where the head of the maul begins, and its end. */
    MAUL_NECK("maul", 14.0D, 32.0D, -22.0D),
    MAUL_HEAD("maul", 14.0D, 32.0D, -42.0D),
    HILT("sword", -14.0D, 32.0D, -12.0D),
    TIP("sword", -14.0D, 32.0D, -50.0D),
    RIGHT_FIST("right_hand", 14.0D, 32.0D, 0.0D),
    LEFT_FIST("left_hand", -14.0D, 32.0D, 0.0D);

    private final String bone;
    private final Vec3 rest;

    HrolfPlace(String bone, double x, double y, double z) {
        this.bone = bone;
        this.rest = BossBody.Place.onModel(x, y, z);
    }

    @Override
    public String bone() {
        return this.bone;
    }

    @Override
    public Vec3 rest() {
        return this.rest;
    }
}
