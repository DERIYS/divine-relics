package com.deriys.divinerelics.runic;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/** Turns the keys that a player presses into runic attacks. It runs on the player's own client, so nothing has to wait for the server. */
public final class RunicControl {
    /** A click just before an attack is possible still counts. */
    private static final int CLICK_AHEAD = 3;
    private static final int SHOWN_REFUSAL = 7;

    /**
     * What is pressed right now.
     *
     * @param light whether the light attack was asked for since the last tick
     * @param heavy the same for the heavy one
     * @param holds whether the button of the running attack is still down
     */
    public record Buttons(boolean light, boolean heavy, boolean holds) {
        public static final Buttons NONE = new Buttons(false, false, false);
    }

    private final RunicFight fight;
    private final Consumer<RunicAction> server;
    private int sinceRefusal = Integer.MAX_VALUE;
    /** The attack that was asked for a moment too early, and for how much longer it is remembered. */
    @Nullable
    private RunicAttack early;
    private int earlyFor;

    public RunicControl(RunicFight fight, Consumer<RunicAction> server) {
        this.fight = fight;
        this.server = server;
    }

    public RunicFight fight() {
        return this.fight;
    }

    /** Whether a key was just pressed in vain, because the attack still has to rest. */
    public boolean wasJustRefused() {
        return this.sinceRefusal < SHOWN_REFUSAL;
    }

    private void act(RunicAction action, float yaw) {
        this.fight.follow(action, yaw);
        this.server.accept(action);
    }

    /**
     * One tick of the player's client.
     *
     * @param light the light attack in the weapon, or {@code null} without a weapon that has one
     * @param heavy the heavy one
     * @param ready whether nothing else keeps the player from beginning an attack
     */
    public void tick(Buttons buttons, @Nullable RunicAttack light, @Nullable RunicAttack heavy, boolean ready, float yaw) {
        this.sinceRefusal = this.sinceRefusal == Integer.MAX_VALUE ? Integer.MAX_VALUE : this.sinceRefusal + 1;
        this.earlyFor = Math.max(0, this.earlyFor - 1);
        if (buttons.light() || buttons.heavy()) {
            this.early = buttons.heavy() ? heavy : light;
            this.earlyFor = CLICK_AHEAD;
            if (this.early != null && this.fight.wait(this.early) > CLICK_AHEAD) {
                this.sinceRefusal = 0;
            }
        }
        RunicAttack wanted = this.earlyFor > 0 && (this.early == light || this.early == heavy) ? this.early : null;
        if (wanted != null && ready && !this.fight.isBusy() && this.fight.wait(wanted) <= 0) {
            this.earlyFor = 0;
            this.act(RunicAction.begin(wanted), yaw);
        }
        this.fight.tick(yaw);
        RunicAct act = this.fight.act();
        if (act != null && act.attack() == RunicAttack.WRATH_OF_THE_FROST_ANCIENT && !buttons.holds() && act.time() >= RunicAct.BEAM_MAY_END && act.time() < RunicAct.BEAM_ENDS) {
            this.act(RunicAction.LET_GO, yaw);
        }
    }
}
