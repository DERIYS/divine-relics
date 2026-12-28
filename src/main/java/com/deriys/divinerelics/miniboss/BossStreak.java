package com.deriys.divinerelics.miniboss;

import java.util.List;

/**
 * Attacks of a mini boss that follow one another without a breath, because each one prepares the next: one throws somebody away, and the next one goes after them.
 *
 * @param below only when less than this part of its health is left, from 0 to 1. 1 is always
 * @param moves in this order
 */
public record BossStreak(double below, List<BossMove> moves) {
    public static BossStreak of(BossMove... moves) {
        return new BossStreak(1.0D, List.of(moves));
    }

    /** Only when it has lost so much of its health that no more than this part is left. */
    public BossStreak below(double part) {
        return new BossStreak(part, this.moves);
    }

    public BossMove first() {
        return this.moves.get(0);
    }
}
