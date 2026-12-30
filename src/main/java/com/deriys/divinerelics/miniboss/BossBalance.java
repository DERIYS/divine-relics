package com.deriys.divinerelics.miniboss;

import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.IntSupplier;
import java.util.function.ToIntFunction;

/**
 * Server: what throws a mini boss off its balance from outside, see {@link BossPush}. A runic attack does it with its first blow, and its further blows keep it down. It lies there shorter than when it
 * staggers because it is badly hurt. When it is up again nothing brings it down for a while, and what has just done it not for a longer while, or whoever repeats that would never have to fight.
 */
final class BossBalance {
    /** So many ticks after its first blow a runic attack does not hold it down any more. What it leaves behind, such as ice on the ground, may strike much later. */
    static final int LONGEST = 100;
    /** In {@link #getPauses}: this has brought it down and its pause has not even begun, because it still lies there. */
    private static final int LIES = -1;

    /** For how many ticks each of them does not bring it down again after it has got up, and for how many nothing does. */
    private final ToIntFunction<BossPush> pause;
    private final IntSupplier rest;
    /** For so many ticks it has to go down, as soon as no blow of its own is under way, and because of what. */
    private int pending;
    private final Set<BossPush> pushes = EnumSet.noneOf(BossPush.class);
    /** Whether it gets up as soon as it may. Otherwise it lies there as long as its movement takes. */
    private boolean isShort;
    /** It does not get up before it is this old. */
    private int downUntil;
    /** The runic attacks that have struck it, and how old it was when they did for the first time. */
    private final Map<Object, Integer> attacks = new WeakHashMap<>();
    /** What has brought it down or kept it there since it stood for the last time, and if that was a runic attack, which one. */
    private final Set<BossPush> spent = EnumSet.noneOf(BossPush.class);
    @Nullable
    private Object runes;
    /** How old it has to be before each of them brings it down again, and before anything does. */
    private final Map<BossPush, Integer> readyAt = new EnumMap<>(BossPush.class);
    private int restsUntil;

    BossBalance(ToIntFunction<BossPush> pause, IntSupplier rest) {
        this.pause = pause;
        this.rest = rest;
    }

    /** Whether this would bring it down now, or keep it there if it lies there already. */
    boolean yieldsTo(BossPush push, int age) {
        return !this.spent.contains(push) && age >= this.restsUntil && age >= this.readyAt.getOrDefault(push, 0);
    }

    /** Somebody has parried it. */
    void parry(int age, int ticks) {
        if (this.yieldsTo(BossPush.PARRY, age)) {
            this.push(BossPush.PARRY, ticks);
        }
    }

    /** @param attack the same object for all blows of one runic attack. While one of them holds it down no other one does it as well */
    void strike(Object attack, int age, int ticks) {
        int first = this.attacks.computeIfAbsent(attack, key -> age);
        boolean holdsIt = this.spent.contains(BossPush.RUNES) && attack == this.runes;
        if (holdsIt || this.yieldsTo(BossPush.RUNES, age)) {
            this.runes = attack;
            this.push(BossPush.RUNES, Math.min(ticks, first + LONGEST - age));
        }
    }

    private void push(BossPush push, int ticks) {
        if (ticks > 0) {
            this.pending = Math.max(this.pending, ticks);
            this.pushes.add(push);
        }
    }

    /** @return for how many ticks it has to go down now, or 0. If it does not, because nothing stops it right now, nothing has happened */
    int takePush() {
        int ticks = this.pending;
        this.pending = 0;
        return ticks;
    }

    /** What has pushed it was in vain. */
    void withstand() {
        this.pushes.clear();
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
        this.spend();
    }

    /** It was getting up already and falls back. */
    void fallBack(int age, int ticks) {
        this.isShort = true;
        this.downUntil = age + ticks;
        this.spend();
    }

    /** It lies there already, and stays for at least so many ticks from now on. */
    void hold(int age, int ticks) {
        this.downUntil = Math.max(this.downUntil, age + ticks);
        this.spend();
    }

    private void spend() {
        this.spent.addAll(this.pushes);
        this.pushes.clear();
    }

    /** It goes down because of this, for as long as its movement takes. */
    void spend(BossPush push) {
        this.spent.add(push);
    }

    /** It is up again. Only now the pauses begin. */
    void rise(int age) {
        this.restsUntil = age + this.rest.getAsInt();
        this.spent.forEach(push -> this.readyAt.put(push, age + this.pause.applyAsInt(push)));
        this.spent.clear();
        this.runes = null;
    }

    /** For how many more ticks nothing brings it down, and then the same for each of them, or {@link #LIES}. */
    int[] getPauses(int age) {
        BossPush[] all = BossPush.values();
        int[] left = new int[1 + all.length];
        left[0] = Math.max(0, this.restsUntil - age);
        for (BossPush push : all) {
            left[1 + push.ordinal()] = this.spent.contains(push) ? LIES : Math.max(0, this.readyAt.getOrDefault(push, 0) - age);
        }
        return left;
    }

    /** @param left from {@link #getPauses}, or nothing */
    void setPauses(int[] left, int age) {
        BossPush[] all = BossPush.values();
        if (left.length == 1 + all.length) {
            this.restsUntil = age + left[0];
            for (BossPush push : all) {
                int ticks = left[1 + push.ordinal()];
                if (ticks == LIES) {
                    this.spent.add(push);
                } else {
                    this.readyAt.put(push, age + ticks);
                }
            }
        }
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
