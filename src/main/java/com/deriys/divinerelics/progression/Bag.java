package com.deriys.divinerelics.progression;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** Gives a player something that is meant for nobody else. */
public final class Bag {
    private Bag() {
    }

    /** Whether a player carries something like that, or keeps it in their ender chest. */
    public static boolean has(Player player, Predicate<ItemStack> what) {
        for (Container place : new Container[]{player.getInventory(), player.getEnderChestInventory()}) {
            for (int i = 0; i < place.getContainerSize(); i++) {
                if (!place.getItem(i).isEmpty() && what.test(place.getItem(i))) {
                    return true;
                }
            }
        }
        return false;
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
