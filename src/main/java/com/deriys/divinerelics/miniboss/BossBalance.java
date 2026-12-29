package com.deriys.divinerelics.miniboss;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Server: what throws a mini boss off its balance from outside. A parry does it every time, a runic attack with its first blow, and every further blow of that attack keeps it down. It lies there
 * shorter than when it staggers because it is badly hurt, or whoever parries well would never have to fight.
 */
final class BossBalance {
    /** One runic attack does not hold it down for longer than so many ticks. */
    static final int LONGEST = 100;

    /** For so many ticks it has to go down, as soon as its own tick is over: a blow may still be in the middle of striking somebody. */
    private int pending;
    /** The age up to which it stays down, or -1 when it lies there as long as its movement takes. */
    private int downUntil = -1;
    private int downSince;
    /** The runic attacks that have struck it. What one of them leaves behind, such as ice on the ground, may strike it again much later. */
    private final Set<Object> attacks = Collections.newSetFromMap(new WeakHashMap<>());

    /** @return whether that is a new attack, and not one more blow of the same */
    boolean isStruckBy(Object attack) {
        return this.attacks.add(attack);
    }

    void push(int ticks) {
        this.pending = Math.max(this.pending, ticks);
    }

    /** @return for how many ticks it has to go down now, or 0 */
    int takePush() {
        int ticks = this.pending;
        this.pending = 0;
        return ticks;
    }

    /** It goes down. @param move its stagger */
    void fall(BossMove move, int age, int ticks) {
        this.downSince = age;
        this.downUntil = age + move.getLies()[0] + ticks;
    }

    /** One more blow: it stays there at least so many ticks from now on. */
    void hold(int age, int ticks) {
        if (this.downUntil >= 0) {
            this.downUntil = Math.max(this.downUntil, Math.min(age + ticks, this.downSince + LONGEST));
        }
    }

    /** It does something else, or staggers for a reason of its own. */
    void forget() {
        this.downUntil = -1;
    }

    /**
     * Where its stagger goes on, when it is not simply the next tick: it stays down until its time is over, and then gets up at once.
     *
     * @return a tick of the stagger, or null
     */
    @Nullable
    Integer goesOnAt(BossMove move, int tick, int age) {
        int[] lies = move.getLies();
        if (this.downUntil < 0 || lies == null || tick < lies[0] || tick > lies[1]) {
            return null;
        }
        if (age >= this.downUntil) {
            this.downUntil = -1;
            return tick < lies[1] ? lies[1] : null;
        }
        return tick == lies[1] ? lies[0] : null;
    }
}
