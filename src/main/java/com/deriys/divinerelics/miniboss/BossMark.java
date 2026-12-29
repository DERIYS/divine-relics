package com.deriys.divinerelics.miniboss;

/**
 * A place on the ground that a blow will hit. First it follows the enemy, then it stays, and they have to run out of it.
 *
 * @param shown  the tick at which one sees it
 * @param locked from then on it stays
 * @param blow   the tick of the blow
 * @param radius in blocks
 */
public record BossMark(int shown, int locked, int blow, double radius) {
    /** @param shown seconds, like all times of a move */
    public static BossMark of(double shown, double locked, double blow, double radius) {
        return new BossMark(BossMove.ticks(shown), BossMove.ticks(locked), BossMove.ticks(blow), radius);
    }

    public boolean isOn(int tick) {
        return tick >= this.shown && tick < this.blow;
    }
}
