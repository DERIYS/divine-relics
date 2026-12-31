package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.core.networking.packets.HammerPullC2SPacket;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** The player's own game: it tells the server of every step of a flight with the hammer, see {@link HammerFlight#hearStep} and {@link HammerFlight#hearFreeStep}. */
public final class PullSteps {
    /** The pull that has not ended yet, as far as the server has heard. */
    @Nullable
    private HammerFlight pull;

    /**
     * Once per tick, after the player has moved, and before the server hears where they are now.
     *
     * @return what it has to hear first, or {@code null}
     */
    @Nullable
    public HammerPullC2SPacket after(Player player) {
        HammerFlight flight = HammerFlight.of(player);
        if (flight != null && flight.isPowered()) {
            this.pull = flight;
            return HammerPullC2SPacket.step(flight.hammerId(), flight.clearedWay());
        }
        HammerFlight ended = this.pull;
        this.pull = null;
        if (ended != null) {
            return HammerPullC2SPacket.free(ended.hammerId(), ended.cleared());
        }
        return flight == null ? null : HammerPullC2SPacket.free(flight.hammerId(), LongSets.EMPTY_SET);
    }
}
