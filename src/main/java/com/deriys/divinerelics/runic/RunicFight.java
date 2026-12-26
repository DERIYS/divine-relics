package com.deriys.divinerelics.runic;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * What the runes of one player are doing. The server has one for everybody who uses them, and so has every client that sees them. They all follow the same
 * {@link RunicAction}s; who may do what is up to {@link RunicControl} on the player's own client and {@link RunicServer} on the server.
 */
public final class RunicFight {
    @Nullable
    private RunicAct act;
    private boolean paid;
    private boolean restChanged;
    /** Every weapon has a light and a heavy attack, and each of them rests for itself. */
    private final int[] waits = new int[2 * RunicAttack.Weapon.values().length];
    private final int[] whole = new int[this.waits.length];

    /** {@code null} while no attack is running. */
    @Nullable
    public RunicAct act() {
        return this.act;
    }

    /** Whether an attack still holds the player. */
    public boolean isBusy() {
        return this.act != null && !this.act.isFree();
    }

    private static int slot(RunicAttack attack) {
        return 2 * attack.weapon.ordinal() + (attack.heavy ? 1 : 0);
    }

    /** For how many ticks this attack still has to rest. Another one of the same kind in the same weapon has to wait just as long. */
    public int wait(RunicAttack attack) {
        return this.waits[slot(attack)];
    }

    /** Whether any attack still has to rest. */
    public boolean isResting() {
        return Arrays.stream(this.waits).anyMatch(wait -> wait > 0);
    }

    /** How long that rest was at its beginning. */
    public int wholeWait(RunicAttack attack) {
        return Math.max(1, this.whole[slot(attack)]);
    }

    /** Whether an attack has begun to rest since somebody asked the last time. */
    boolean hasRestChanged() {
        boolean changed = this.restChanged;
        this.restChanged = false;
        return changed;
    }

    /** All waiting times, and behind them how long each of them was at its beginning. */
    public int[] rests() {
        int[] rests = Arrays.copyOf(this.waits, 2 * this.waits.length);
        System.arraycopy(this.whole, 0, rests, this.waits.length, this.whole.length);
        return rests;
    }

    /** The server knows better, for example after the player has come back. */
    public void rest(int[] rests) {
        if (rests.length == 2 * this.waits.length) {
            System.arraycopy(rests, 0, this.waits, 0, this.waits.length);
            System.arraycopy(rests, this.waits.length, this.whole, 0, this.whole.length);
        }
    }

    /** So many ticks have gone by while nobody was there to count them. */
    void passes(int ticks) {
        for (int i = 0; i < this.waits.length; i++) {
            this.waits[i] = Math.max(0, this.waits[i] - Math.max(0, ticks));
        }
    }

    /** Follows an action without asking whether it is allowed. */
    public void follow(RunicAction action, float yaw) {
        switch (action.type()) {
            case BEGIN -> {
                this.cancel();
                this.act = new RunicAct(action.attack(), yaw);
                this.paid = false;
            }
            case LET_GO -> {
                if (this.act != null) {
                    this.act.letGo();
                }
            }
            case RESET -> { // it never happened, so it costs nothing
                this.paid = true;
                this.cancel();
            }
        }
    }

    /** One tick. The rest of an attack begins as soon as the player is free again. */
    public void tick(float yaw) {
        this.passes(1);
        if (this.act == null) {
            return;
        }
        this.act.tick(yaw);
        if (this.act.isFree()) {
            this.pay();
        }
        if (this.act.time() >= this.act.duration()) {
            this.act = null;
        }
    }

    private void pay() {
        if (this.act != null && !this.paid) {
            this.paid = true;
            int slot = slot(this.act.attack());
            this.waits[slot] = this.act.attack().cooldown();
            this.whole[slot] = this.waits[slot];
            this.restChanged = true;
        }
    }

    /** Everything stops at once, for example because the player holds something else now. An attack that was broken off has to rest all the same. */
    public void cancel() {
        this.pay();
        if (this.act != null) {
            this.act.breakOff();
            this.act = null;
        }
    }
}
