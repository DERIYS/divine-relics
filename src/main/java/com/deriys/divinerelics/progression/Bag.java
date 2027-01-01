package com.deriys.divinerelics.progression;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Gives a player something that is meant for nobody else. */
public final class Bag {
    private Bag() {
    }

    /** What does not fit into their bag lies at their feet, and only they can pick it up. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            ItemEntity rest = player.drop(stack, false);
            if (rest != null) {
                rest.setNoPickUpDelay();
                rest.setOwner(player.getUUID());
            }
        }
        player.containerMenu.broadcastChanges();
    }
}
