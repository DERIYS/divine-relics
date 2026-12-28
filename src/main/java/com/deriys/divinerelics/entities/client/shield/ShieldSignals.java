package com.deriys.divinerelics.entities.client.shield;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** Which movement begins, going by what a client gets to know: whether somebody holds the shield up, for how long, and that they have parried. */
@OnlyIn(Dist.CLIENT)
final class ShieldSignals {
    /** Whoever still holds the shield up so many ticks after a parry has raised it again at once. */
    private static final double RAISED_AGAIN = 4.0D;

    private boolean raised;
    private int raisedFor;
    private boolean parries;
    private boolean parried;

    /** The server says so, some time between two ticks. */
    void parry() {
        this.parries = true;
    }

    /**
     * Once per tick.
     *
     * @param up    whether the shield is held up now
     * @param ticks for how long already
     * @param age   how long the last movement has been going on
     * @return the movement that begins now, or {@code null} if the last one goes on
     */
    @Nullable
    ShieldMotion next(boolean up, int ticks, double age) {
        ShieldMotion next = null;
        if (this.parries) {
            this.parried = true; // the shield goes down by itself after it
            next = ShieldMotion.PARRY;
        } else if (up && (!this.raised || ticks < this.raisedFor || this.parried && age > RAISED_AGAIN)) {
            this.parried = false;
            next = ShieldMotion.RAISE;
        } else if (!up && this.raised && !this.parried) {
            next = ShieldMotion.LOWER;
        }
        this.parries = false;
        this.raised = up;
        this.raisedFor = up ? ticks : 0;
        return next;
    }
}
