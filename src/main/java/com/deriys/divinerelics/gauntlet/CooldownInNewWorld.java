package com.deriys.divinerelics.gauntlet;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** When a player goes into another world, the server goes on counting the cooldowns, but the player's game forgets them. It is told how long the gauntlet still has to rest, or it would look ready. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class CooldownInNewWorld {
    private CooldownInNewWorld() {
    }

    @SubscribeEvent
    public static void onNewWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        Item gauntlet = DRItems.HEIMDALL_GAUNTLET.get();
        if (event.getEntity() instanceof ServerPlayer player && player.getCooldowns().isOnCooldown(gauntlet)) {
            player.connection.send(new ClientboundCooldownPacket(gauntlet, left(player.getCooldowns(), gauntlet)));
        }
    }

    /** In ticks. The game only says how large a part of the cooldown is left; how much less that is a tick later tells how long all of it is. */
    static int left(ItemCooldowns cooldowns, Item item) {
        float now = cooldowns.getCooldownPercent(item, 0.0F);
        float then = cooldowns.getCooldownPercent(item, 1.0F);
        return now > then ? Math.round(now / (now - then)) : 0;
    }
}
