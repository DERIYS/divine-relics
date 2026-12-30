package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;

/** How far the fire has climbed up the blades. Every hit feeds it, and it goes out again when they hurt nobody any more. */
final class BladesCharge {
    /** Half of the charge comes from cuts that hit, the other half from more of them or from a pull. */
    private static final float PER_CUT = 0.1F;
    private static final float HALF = 0.5F;
    private static final float PER_HOOK = 0.2F;
    /** How the fire goes out when the blades hurt nobody any more: in ten steps, 5 seconds in all. */
    private static final int DYING_STEPS = 10;
    private static final int DYING_STEP_TICKS = 10;
    /** This many of the five have to hit for a finished streak to count as a whole one. */
    private static final int ENOUGH_HITS = 3;

    /** Whether this one counts the charge. The clients only show what the server tells them. */
    private final boolean counts;
    private float cuts;
    private float pulls;
    /** What the five cuts that are on have brought so far. If they are broken off it is lost. */
    private float streak;
    /** And what the hook that is on has brought, until its second blade hits. */
    private float pending;
    /** For how many ticks the blades have not hurt anybody. */
    private int sinceHurt;

    BladesCharge(boolean counts) {
        this.counts = counts;
    }

    /** From 0 to 1. */
    float all() {
        return Math.min(1.0F, this.cuts + this.pulls + this.streak + this.pending);
    }

    /** Two times five cuts, or five cuts and one pull. */
    boolean isFull() {
        return this.cuts + this.pulls > 0.999F;
    }

    /** The blades have hurt somebody: the fire has new food. */
    void feed() {
        this.sinceHurt = 0;
    }

    void cutHits() {
        if (this.counts) {
            this.streak = Math.min(HALF, this.streak + PER_CUT);
        }
    }

    /** All five cuts are over. @param hits how many of them have hit somebody */
    void endStreak(int hits) {
        if (this.counts) {
            this.cuts = Math.min(1.0F, this.cuts + (hits >= ENOUGH_HITS ? HALF : this.streak));
            this.streak = 0.0F;
        }
    }

    void breakOffStreak() {
        this.streak = 0.0F;
    }

    void hookHits() {
        this.pending = Math.min(PER_HOOK, HALF - this.pulls);
    }

    /** Pulls make up one half of the charge at most. */
    void secondHits() {
        if (this.counts) {
            this.pending = 0.0F;
            this.pulls = HALF;
        }
    }

    void endHook() {
        this.pending = 0.0F;
    }

    /** Without new hits the fire goes out, evenly in {@link #DYING_STEPS} steps, however much of it there was. A wheel that is turning keeps what is left. */
    void dieDown(boolean isTurning) {
        int keeps = DivineRelicsCommonConfig.BLADES_OF_CHAOS_CHARGE_TIME.get();
        if (!isTurning || this.sinceHurt < keeps) {
            this.sinceHurt++;
        }
        int dying = this.sinceHurt - keeps;
        if (!this.counts || keeps <= 0 || isTurning || dying <= 0 || dying % DYING_STEP_TICKS != 0) {
            return;
        }
        int stepsLeft = Math.max(0, DYING_STEPS - dying / DYING_STEP_TICKS);
        float left = stepsLeft / (stepsLeft + 1.0F);
        this.cuts *= left;
        this.pulls *= left;
        this.streak *= left;
    }

    void lose() {
        this.cuts = 0.0F;
        this.pulls = 0.0F;
        this.streak = 0.0F;
        this.pending = 0.0F;
    }

    /** On the clients, which only show it. */
    void show(float charge, boolean full) {
        this.lose();
        this.cuts = full ? 1.0F : Math.min(charge, 0.99F);
    }
}
