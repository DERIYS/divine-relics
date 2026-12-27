package com.deriys.divinerelics.blades;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Turns the buttons that a player holds into attacks with the Blades of Chaos. It runs on the player's own client, so nothing has to wait for the server, and knows
 * nothing about the game but what {@link Eyes} tells it.
 */
public final class BladesControl {
    /** How long a finished cut waits for the next click before the blades go back. */
    private static final int CLICK_IN_TIME = 5;
    /** A click just before the blades are ready still counts. */
    private static final int CLICK_AHEAD = 3;
    private static final int CLICKS_REMEMBERED = 2;
    /** Whoever keeps holding the right button starts again as soon as possible, but not without this short rest. */
    private static final int REST = 3;
    /** This close the big explosion happens at somebody who stands there, and not on the ground. */
    private static final double RIGHT_IN_FRONT = 2.0D;

    /** What the player sees. */
    public interface Eyes {
        /** Whom the player looks at, up to a distance. */
        @Nullable
        Aim aim(double reach);

        Vec3 place();

        float yaw();
    }

    /** @param heavy whether the chain would rather pull the player to them */
    public record Aim(int target, double far, boolean heavy, float yaw) {
    }

    /**
     * What is held down right now.
     *
     * @param clicks   how often the left button was pressed since the last tick, however short
     * @param rightNew whether the right button was pressed since the last tick
     */
    public record Buttons(boolean left, int clicks, boolean right, boolean rightNew, boolean sneak) {
        public static final Buttons NONE = new Buttons(false, 0, false, false, false);
    }

    private final BladesFight fight;
    private final Consumer<BladesAction> server;
    private int clicks;
    private int ticksSinceEarlyClick = Integer.MAX_VALUE;
    private int ticksSinceRefusal = Integer.MAX_VALUE;

    public BladesControl(BladesFight fight, Consumer<BladesAction> server) {
        this.fight = fight;
        this.server = server;
    }

    public BladesFight fight() {
        return this.fight;
    }

    /** Whether a button was just pressed in vain, because the attack still has to wait. */
    public boolean wasJustRefused() {
        return this.ticksSinceRefusal < 7;
    }

    private void act(BladesAction action) {
        this.fight.follow(action);
        this.server.accept(action);
    }

    /** One tick of the player's client. */
    public void tick(Buttons buttons, Eyes eyes) {
        this.ticksSinceEarlyClick = this.ticksSinceEarlyClick == Integer.MAX_VALUE ? Integer.MAX_VALUE : this.ticksSinceEarlyClick + 1;
        this.ticksSinceRefusal = this.ticksSinceRefusal == Integer.MAX_VALUE ? Integer.MAX_VALUE : this.ticksSinceRefusal + 1;
        BladesFight.Act act = this.fight.act();
        if (this.fight.isReady(0)) {
            this.begin(buttons, eyes);
        } else if (act.kind == BladesFight.Kind.CUTS && !act.isGoingBack()) {
            this.goOnCutting(act, buttons);
        } else {
            if (buttons.clicks() > 0) {
                this.ticksSinceEarlyClick = 0;
            }
            if (buttons.clicks() > 0 || buttons.rightNew()) {
                this.ticksSinceRefusal = 0;
            }
        }
        this.fight.tick();
        this.letGo(buttons, eyes);
    }

    /** Something new only begins when the blades are ready, or right after the last blow of a hook. */
    private void begin(Buttons buttons, Eyes eyes) {
        boolean clicked = buttons.clicks() > 0 || this.ticksSinceEarlyClick <= CLICK_AHEAD;
        this.clicks = 0;
        if (buttons.rightNew() || buttons.right() && this.fight.idle() > REST) {
            boolean waits = buttons.sneak() ? this.fight.wheelWait() > 0 : !this.fight.mayHook(0);
            if (waits) {
                this.ticksSinceRefusal = buttons.rightNew() ? 0 : this.ticksSinceRefusal;
            } else if (buttons.sneak()) {
                this.act(BladesAction.of(BladesAction.Type.WHEEL));
                return;
            } else {
                Aim aim = eyes.aim(BladesFight.REACH);
                this.act(aim == null ? new BladesAction(BladesAction.Type.MISS, 0, -1, 0.0D, eyes.place(), eyes.yaw())
                        : new BladesAction(aim.heavy() ? BladesAction.Type.FLY : BladesAction.Type.PULL, 0, aim.target(), aim.far(), eyes.place(), aim.yaw()));
                return;
            }
        }
        if (clicked) {
            this.ticksSinceEarlyClick = Integer.MAX_VALUE;
            this.act(BladesAction.of(BladesAction.Type.CUTS));
        }
    }

    private void goOnCutting(BladesFight.Act act, Buttons buttons) {
        if (act.cut() >= Timing.CUTS) {
            return;
        }
        this.clicks = Math.min(CLICKS_REMEMBERED, this.clicks + buttons.clicks());
        if (!this.fight.isCutOver()) {
            return;
        }
        if (this.clicks > 0 || buttons.left()) {
            this.clicks = Math.max(0, this.clicks - 1);
            this.act(BladesAction.of(BladesAction.Type.CUT));
        } else if (this.fight.waitedForClick() >= CLICK_IN_TIME) {
            this.act(BladesAction.of(BladesAction.Type.BACK));
        }
    }

    private void letGo(Buttons buttons, Eyes eyes) {
        BladesFight.Act act = this.fight.act();
        if (act == null || act.letGo() > 0) {
            return;
        }
        int tick = (int) Math.round(act.time());
        if (act.kind == BladesFight.Kind.WHEEL && act.time() > 0.0D && (!buttons.right() || tick >= Timing.LONGEST_SPIN - 1)) {
            if (tick < Timing.SHORTEST_SPIN) {
                this.act(BladesAction.at(BladesAction.Type.STOP, tick));
            } else {
                Aim aim = eyes.aim(RIGHT_IN_FRONT);
                this.act(new BladesAction(BladesAction.Type.STRIKE, tick, aim == null ? -1 : aim.target(), 0.0D, eyes.place(), eyes.yaw()));
            }
        } else if (act.isHook() && !buttons.right()) {
            boolean fly = act.kind == BladesFight.Kind.FLY;
            if (act.time() >= Timing.mayLetGo(fly, act.far()) && act.time() < Timing.tooLateToLetGo(fly, act.far())) {
                this.act(BladesAction.at(BladesAction.Type.LET_GO, tick));
            }
        }
    }
}
