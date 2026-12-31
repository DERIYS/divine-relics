package com.deriys.divinerelics.blades;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * The own game of a player who hangs on the chain of somebody else's Blades of Chaos. It moves them itself, along the same way as every other target. The server used to send them a push for every
 * tick instead: over a slow line some came late or two at once, and whoever still had the last one flew on past the player who had hooked them, the more so if they were running.
 */
public final class HookedPlayer {
    /** So long the second blade waits for a player who has arrived on their own screen, until the server knows it as well, and so long they stand still for it. In ticks. */
    static final int WAITS = 20;
    /** The server says at once if the hook has not held on. So long it takes at most until one hears that, over a usual line. */
    private static final double UNTIL_SURE = 2.0D;
    /** Whoever is let go of on the way slides on for so many times the way of one tick. */
    private static final double SLIDES = 5.0D;
    /** Whoever has arrived is pressed against the ground like everybody who stands: in the air the kick of the second blade would throw them twice as far. */
    private static final double STANDS = -0.08D;

    private final BladesFight fight;
    /** The pull that holds the player, and the last one that has let go of them. */
    @Nullable
    private BladesFight.Act act;
    @Nullable
    private BladesFight.Act over;
    @Nullable
    private Vec3 pulledFrom;
    private boolean holds;

    /** @param fight what the blades of the other player are doing, as this game knows it */
    public HookedPlayer(BladesFight fight) {
        this.fight = fight;
    }

    /** Whether the chain has them now: then they cannot walk, jump or sneak. */
    public boolean isHeld() {
        return this.holds;
    }

    /** Once per tick, before the player moves. */
    public void drag(Player puller, Player self) {
        this.holds = false;
        BladesFight.Act now = this.fight.act();
        if (this.act == null) {
            if (now == null || now == this.over || now.kind != BladesFight.Kind.PULL || now.target() != self.getId()) {
                return;
            }
            this.act = now;
        } else if (now != this.act) {
            if (now == null) { // broken off
                this.letGo(puller, self);
                return;
            }
            this.act.tick(); // the other player is at their next attack already, but this chain goes on
        }
        double next = this.act.time() + 1.0D;
        // Whoever has pulled them may be in the world that they have just left.
        if (this.act.letGo() > 0 || puller.isRemoved() || puller.level != self.level || !self.isAlive() || next > Timing.dragUntil(this.act.far()) + WAITS) {
            this.letGo(puller, self);
            return;
        }
        if (next < Timing.hookCuts(false, this.act.far()) + UNTIL_SURE || self.isPassenger()) { // the hook takes them off whatever they ride
            return;
        }
        this.holds = true;
        if (next <= Timing.dragFrom(this.act.far())) {
            self.setDeltaMovement(0.0D, self.getDeltaMovement().y, 0.0D);
            return;
        }
        if (this.pulledFrom == null) {
            this.pulledFrom = self.position();
        }
        Vec3 way = BladesTargets.dragged(BladesTargets.onTheChain(puller, self, this.pulledFrom, this.act.far(), next).subtract(self.position()));
        boolean stands = next >= Timing.dragUntil(this.act.far()) && way.y <= 0.0D;
        self.setDeltaMovement(way.x, stands ? way.y + STANDS : way.y, way.z);
        self.resetFallDistance();
    }

    /** The second blade has cut, or a shield has stopped it: what is left of the pull would take all the force out of its kick, which the server tells right after this. */
    public void secondCuts(Player self) {
        if (this.act != null) {
            self.setDeltaMovement(Vec3.ZERO);
            this.end();
        }
    }

    /** They keep some of their speed, but do not fly past whoever has pulled them. */
    private void letGo(Player puller, Player self) {
        if (this.pulledFrom != null) {
            Vec3 speed = self.getDeltaMovement();
            double left = BladesTargets.pulledTo(puller.position(), self.position(), self).subtract(self.position()).horizontalDistance() / SLIDES;
            double fast = speed.horizontalDistance();
            if (fast > left) {
                self.setDeltaMovement(speed.x * left / fast, speed.y, speed.z * left / fast);
            }
        }
        this.end();
    }

    private void end() {
        this.over = this.act;
        this.act = null;
        this.pulledFrom = null;
        this.holds = false;
    }
}
