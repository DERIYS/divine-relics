package com.deriys.divinerelics.miniboss;

/**
 * The game on somebody's computer: how far the move of a boss is that they see. It counts its own ticks from the moment at which it has heard of the move. The clocks of the game and of the server are
 * not the same: after a short stutter they differ by half a second until the server tells the time again, and in that moment a dash was over on the screen before it had begun, so that the boss was just
 * somewhere else.
 * <p>
 * After a stutter the game also catches up on as many as ten ticks between two pictures. A whole dash fits into that, so the move waits for the next picture and catches up while one looks.
 */
public final class MoveClock {
    /** At most so many ticks of a move pass between two pictures. */
    private static final int UNSEEN = 3;
    /** The game never does more ticks than this between two pictures. If there are more, it draws nothing at all, and nobody misses anything. */
    private static final int BETWEEN_PICTURES = 10;
    /** How many pictures the game has drawn. */
    private static int pictures;

    private boolean isWatching;
    /** The tick of the move at which the counting began. */
    private int from;
    private int counted;
    private int lastPicture = pictures;
    private int sincePicture = BETWEEN_PICTURES;
    /** So many ticks it still has to catch up on. */
    private int behind;

    /** The game has drawn a picture, no matter of what. */
    public static void countPicture() {
        pictures++;
    }

    /**
     * A move has begun, or goes on from another of its ticks. The next tick is that one.
     *
     * @param told    the tick at which it was when the server said so
     * @param byClock the tick at which it should be by the time of the world. That only counts for whoever has just come to see the boss: the move may be on for a while already
     */
    void hear(int told, int byClock) {
        this.from = this.isWatching ? told : Math.max(told, byClock);
        this.counted = -1;
        this.behind = 0;
    }

    /** At the beginning of every tick, before the boss moves. */
    void tick() {
        this.isWatching = true;
        if (this.lastPicture != pictures) {
            this.lastPicture = pictures;
            this.sincePicture = 0;
        }
        this.sincePicture = Math.min(this.sincePicture + 1, BETWEEN_PICTURES + 1);
        if (this.sincePicture > UNSEEN && this.sincePicture <= BETWEEN_PICTURES) {
            this.behind++;
            return;
        }
        this.counted++;
        if (this.behind > 0) {
            this.behind--;
            this.counted++;
        }
    }

    /** The tick of the move, with the part of the next one that has passed. */
    double getTick(float partialTick) {
        return this.from + Math.max(0.0D, this.counted + partialTick * (this.behind > 0 ? 2.0D : 1.0D));
    }
}
