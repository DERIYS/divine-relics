package com.deriys.divinerelics.entities.client.spear;

import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How far the spear is lowered in the player's own view. The game lowers it after every hit until the next one is ready, and drops it at once when it is used. Neither may pull it down
 * in the middle of a movement of ours, so it only follows the game when that is on its way back.
 */
@OnlyIn(Dist.CLIENT)
final class OwnSpear {
    /** How far down the game takes something, in blocks. */
    static final double LOWERED = 0.6D;
    /** So far down it is out of the picture, wherever it was before. */
    static final double SINKS = 1.6D;
    /** The game lifts and lowers it by so much in a tick. */
    private static final double SPEED = 0.4D;
    private static final double LEAST = 1.0E-3D;
    /** After so many ticks without a picture nobody remembers where it was. */
    private static final double FORGOTTEN = 3.0D;

    private double when;
    private double low;
    private double game;
    private double putAway;

    /**
     * One picture later.
     *
     * @param now    in ticks
     * @param game   how far the game has lowered it, from 0 to 1
     * @param isHeld false if something else is in the hand already and the spear only on its way out of the picture
     * @param begins whether one of our movements is still on its way out
     */
    void follow(double now, double game, boolean isHeld, boolean begins) {
        double step = SPEED * Mth.clamp(now - this.when, 0.0D, 1.0D);
        this.when = now;
        this.game = game;
        if (!isHeld) {
            this.putAway = Math.min(1.0D, this.putAway + step);
        } else {
            this.putAway = 0.0D;
            if (!begins) {
                this.low += Mth.clamp(game - this.low, -step, step);
            }
        }
    }

    /** The game draws it, or a runic attack does. */
    void let(double now, double low) {
        this.when = now;
        this.low = low;
        this.game = low;
        this.putAway = 0.0D;
    }

    /** Whether the own view was drawn just before, and not somebody from outside, another weapon or another world. */
    boolean isInTheLastPicture(double now) {
        return now >= this.when && now - this.when < FORGOTTEN;
    }

    boolean isPutAway() {
        return this.putAway >= 1.0D;
    }

    boolean isWhereTheGameHasIt() {
        return Math.abs(this.low - this.game) < LEAST;
    }

    double low() {
        return this.low;
    }

    double putAway() {
        return this.putAway;
    }
}
