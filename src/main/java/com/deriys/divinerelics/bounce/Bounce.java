package com.deriys.divinerelics.bounce;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** The way of a thrown weapon off what it has hit and into the ground, worked out beforehand. {@link BounceFlight} moves the weapon along it. */
public interface Bounce {
    /** How long it stays where it hit before it comes off, in ticks. With 0 it comes off in the moment in which it hits, also between two ticks. */
    int hold();

    /** From coming off to the ground, in ticks. */
    double duration();

    /** How long it still moves after that, in ticks. */
    int quiver();

    /** Where the weapon is {@code age} ticks after it came off, and how it is turned. */
    WeaponPose pose(double age);

    /** How it stays when nothing moves any more. */
    WeaponPose still();

    /** Where it stands on the ground. */
    Vec3 surface();

    /** A place inside the block it stands on. */
    Vec3 inTheGround();

    CompoundTag save();
}
