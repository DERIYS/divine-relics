package com.deriys.divinerelics.blades;

import net.minecraft.world.phys.Vec3;

/**
 * Where the game shows somebody whom the second blade has just kicked away. It shows them flying at once, but the server has them there only a little later, and another player still later: what
 * their own game does has to get here first. Whoever was put back to where the server has them too soon came sliding back to the player who had kicked them.
 */
public final class KickedAway {
    /** So long the flight lasts. By then they have landed. */
    static final int FLIES = 10;
    /** At most so many ticks more they are shown there while the server has not caught up yet. */
    static final int WAITS = 20;
    /** This close, in blocks, counts as the same place. */
    private static final double NEAR = 0.3D;
    /** Whoever has not got any farther for so many ticks is there. */
    private static final int STANDS = 4;

    private final Vec3 from;
    private final Vec3 push;
    private final Vec3 ahead;
    private int age;
    /** As far as one has heard from the server: whether the pull is over there as well, and how far they have flown since then. */
    private boolean flies;
    private double before = Double.MAX_VALUE;
    private double farthest;
    private int stands;

    public KickedAway(Vec3 from, Vec3 push) {
        this.from = from;
        this.push = push;
        this.ahead = push.multiply(1.0D, 0.0D, 1.0D).normalize();
    }

    /** Goes on by one tick. @return where they are shown now */
    public Vec3 next() {
        this.age++;
        return this.from.add(BladesTargets.flown(this.push, Math.min(this.age, FLIES)));
    }

    /**
     * Once per tick, after {@link #next}.
     *
     * @param told where the server has them
     * @return whether that place counts again from now on
     */
    public boolean isOver(Vec3 told) {
        double way = told.subtract(this.from).dot(this.ahead);
        // At first the server still has them on their way here, on the same side. Only when they go away again it has kicked them as well.
        this.flies |= way > this.before + 0.01D;
        this.before = way;
        if (this.flies) {
            this.stands = way > this.farthest + 0.01D ? 0 : this.stands + 1;
            this.farthest = Math.max(this.farthest, way);
        }
        if (this.age < FLIES) {
            return false;
        }
        boolean isThere = this.flies && way >= BladesTargets.flown(this.push, FLIES).dot(this.ahead) - NEAR;
        boolean stays = this.flies && this.stands >= STANDS; // they have not flown as far as they should, because of a wall or because they run the other way
        return isThere || stays || this.age >= FLIES + WAITS;
    }
}
