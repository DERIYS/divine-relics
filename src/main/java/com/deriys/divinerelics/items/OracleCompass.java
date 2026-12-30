package com.deriys.divinerelics.items;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class OracleCompass extends Item {
    public OracleCompass(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand) {
        if (!level.isClientSide) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
            players.sort(Collections.reverseOrder(Comparator.comparingDouble(p -> p.position().distanceToSqr(player.position()))));
            for (ServerPlayer other : players) {
                if (other != player) {
                    sendMessage(player, other.getDisplayName().getString() + ": ");
                    sendMessage(player, "DIM: " + getDimensionName(other) + "; X: " + other.getBlockX() + "; Y: " + other.getBlockY() + "; Z: " + other.getBlockZ() + "; DIST: " + Math.round(other.position().subtract(player.position()).length()));
                }
            }
            return InteractionResultHolder.consume(player.getItemInHand(interactionHand));
        }
        return InteractionResultHolder.fail(player.getItemInHand(interactionHand));
    }

    private String getDimensionName(ServerPlayer player) {
        return player.level.dimension().location().toString();
    }

    private static void sendMessage(Player player, String text) {
        Component message = Component.literal(text);
        player.sendSystemMessage(message);
    }
}
