package com.deriys.divinerelics.flight;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Server: how far the player's own game is behind while the hammer pulls them. It begins when it hears of the pull, and what it says about it takes its time as well. Meanwhile
 * the hammer flies on: whoever has caught up with it on their screen would never reach it here. So their game counts the steps of the pull, and the server remembers where the
 * hammer was at each of them.
 */
final class PullDelay {
    /** In ticks. With so much of it, everything goes as if there was none. */
    static final int USUAL = 2;
    /** More than this does not count: for that long somebody can really hold on to where the hammer has been. */
    static final int LONGEST = 20;

    private final List<HammerSpot> spots = new ArrayList<>();
    private int steps;

    /** Once per tick of the server: where the hammer is now. */
    void remember(HammerSpot now) {
        this.spots.add(now);
    }

    /** The player's own game has moved them on by one tick. */
    void step() {
        this.steps++;
    }

    /** Whether the player's own game has said anything about this pull. */
    boolean hasBegun() {
        return this.steps > 0;
    }

    /** In ticks. Nothing before it has said anything. */
    int ticks() {
        return !this.hasBegun() ? 0 : Mth.clamp(this.spots.size() - this.steps, 0, LONGEST);
    }

    boolean isSlow() {
        return this.ticks() > USUAL;
    }

    /** The hammer in all the moments that the player may see right now, the earliest first. */
    List<HammerSpot> seen() {
        return this.spots.subList(Math.max(0, this.spots.size() - 1 - this.ticks()), this.spots.size());
    }
}
