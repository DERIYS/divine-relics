package com.deriys.divinerelics.miniboss;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Server: what throws a mini boss off its balance from outside. A parry of its last blow does it every time, a runic attack with its first blow, and its further blows keep it down. It lies there shorter than when
 * it staggers because it is badly hurt, or whoever parries well would never have to fight.
 */
final class BossBalance {
    /** So many ticks after its first blow a runic attack does not hold it down any more. What it leaves behind, such as ice on the ground, may strike much later. */
    static final int LONGEST = 100;

    /** For so many ticks it has to go down, as soon as no blow of its own is under way. */
    private int pending;
    /** Whether it gets up as soon as it may. Otherwise it lies there as long as its movement takes. */
    private boolean isShort;
    /** It does not get up before it is this old. */
    private int downUntil;
    /** The runic attacks that have struck it, and how old it was when they did for the first time. */
    private final Map<Object, Integer> attacks = new WeakHashMap<>();

    void push(int ticks) {
        this.pending = Math.max(this.pending, ticks);
    }

    /** @param attack the same object for all blows of one runic attack */
    void push(Object attack, int age, int ticks) {
        this.push(Math.min(ticks, this.attacks.computeIfAbsent(attack, key -> age) + LONGEST - age));
    }

    /** @return for how many ticks it has to go down now, or 0 */
    int takePush() {
        int ticks = this.pending;
        this.pending = 0;
        return ticks;
    }

    /** It staggers for a reason of its own, or does something else. */
    void forget() {
        this.isShort = false;
        this.downUntil = 0;
    }

    /** It goes down, and stays there for so many ticks. */
    void fall(BossMove stagger, int age, int ticks) {
        this.isShort = true;
        this.downUntil = age + stagger.getLies()[0] + ticks;
    }

    /** It was getting up already and falls back. */
    void fallBack(int age, int ticks) {
        this.isShort = true;
        this.downUntil = age + ticks;
    }

    /** It lies there already, and stays for at least so many ticks from now on. */
    void hold(int age, int ticks) {
        this.downUntil = Math.max(this.downUntil, age + ticks);
    }

    /**
     * Where its stagger goes on, when it is not simply the next tick: it stays down until its time is over, and then gets up at once.
     *
     * @return a tick of the stagger, or null
     */
    @Nullable
    Integer goesOnAt(BossMove stagger, int tick, int age) {
        int[] lies = stagger.getLies();
        if (lies == null || tick < lies[0] || tick > lies[1]) {
            return null;
        }
        if (age < this.downUntil) {
            return tick == lies[1] ? lies[0] : null;
        }
        return this.isShort && tick < lies[1] ? lies[1] : null;
    }
}
