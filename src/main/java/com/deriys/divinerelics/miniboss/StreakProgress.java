package com.deriys.divinerelics.miniboss;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Server: which streak a mini boss is in the middle of, and what comes next. Whatever else it begins meanwhile, such as a stagger, ends the streak. */
public final class StreakProgress {
    /** For so many ticks it waits until its enemy is where the next attack gets to them. As soon as its last movement is over it goes after them. */
    static final int PATIENCE = 14;

    @Nullable
    private BossStreak streak;
    /** Whom it is after. */
    @Nullable
    private LivingEntity enemy;
    /** How many of its moves have begun. */
    private int begun;
    private int waited;

    void start(BossStreak streak, @Nullable LivingEntity enemy) {
        this.streak = streak;
        this.enemy = enemy;
        this.begun = 0;
        this.waited = 0;
    }

    void end() {
        this.streak = null;
        this.enemy = null;
    }

    boolean isAfter(LivingEntity target) {
        return this.enemy == target;
    }

    /** The rest of it is for this one. */
    void goesFor(LivingEntity enemy) {
        this.enemy = enemy;
    }

    /** Whether its last attack has begun. */
    boolean isLast() {
        return this.streak != null && this.next() == null;
    }

    /** The streak that is on. After its last attack that is so until it begins something else. */
    @Nullable
    public BossStreak get() {
        return this.streak;
    }

    /** What comes next, or null if nothing does. */
    @Nullable
    public BossMove next() {
        return this.streak == null || this.begun >= this.streak.moves().size() ? null : this.streak.moves().get(this.begun);
    }

    /** It begins a move. The same one again, as with several slams in a row, belongs to the streak too. */
    void begins(BossMove move) {
        if (this.streak == null) {
            return;
        }
        if (move == this.next()) {
            this.begun++;
            this.waited = 0;
        } else if (this.begun == 0 || move != this.streak.moves().get(this.begun - 1)) {
            this.end();
        }
    }

    /** Another tick in which the next attack could not begin. */
    void waits() {
        if (++this.waited > PATIENCE) {
            this.end();
        }
    }
}
