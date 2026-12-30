package com.deriys.divinerelics.leviathan;

import net.minecraft.world.phys.Vec3;

/** Where the legs of a player are frozen to the ground. The server and every client look after it by themselves. */
public final class Foothold {
    /** Whoever gets so many blocks away all the same, with a hammer or an ender pearl for example, has torn themselves loose. */
    private static final double TEARS = 1.5D;
    /** Players are moved by their own game. Until it has heard of the ice, and everybody else has seen them stop, they walk on for so many ticks. */
    private static final int SETTLES = 10;
    /** Nobody walks as far as this in one tick. */
    private static final double STEP = 1.0D;

    private Vec3 place;
    private int age;

    public Foothold(Vec3 place) {
        this.place = place;
    }

    /** Every tick. @return whether they are not there any more */
    public boolean isLost(Vec3 now) {
        double far = now.subtract(this.place).horizontalDistance();
        if (this.age++ < SETTLES && far < STEP) {
            this.place = now;
        }
        return far > TEARS;
    }
}
