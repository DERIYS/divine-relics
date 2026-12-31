package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.HookedPlayer;
import com.deriys.divinerelics.core.networking.packets.BladesActionS2CPacket;

import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/** What a player's own game knows of the Blades of Chaos of everybody else: like BladesClient, which does not exist on a server. If one of them hooks this player, it moves them. */
final class Chains {
    private record Other(BladesFight fight, HookedPlayer self) {
    }

    private final Map<Integer, Other> others = new HashMap<>();

    /** The server says something. */
    void hear(Packet<?> packet, Player self) {
        if (!(TestPlayer.read(packet) instanceof BladesActionS2CPacket told) || told.playerId() == self.getId()) {
            return;
        }
        Other other = this.others.computeIfAbsent(told.playerId(), id -> {
            BladesFight fight = new BladesFight(false);
            return new Other(fight, new HookedPlayer(fight));
        });
        if (told.action().type() == BladesAction.Type.SECOND) {
            other.self.secondCuts(self);
        } else {
            other.fight.follow(told.action());
        }
    }

    /** Before the player moves. */
    void drag(Player self) {
        this.others.forEach((id, other) -> {
            if (self.level.getEntity(id) instanceof Player puller) {
                other.self.drag(puller, self);
            }
            other.fight.tick();
        });
    }

    boolean hold() {
        return this.others.values().stream().anyMatch(other -> other.self.isHeld());
    }
}
