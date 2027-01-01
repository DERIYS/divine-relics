package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** What players get for a mini boss they have beaten. Everybody who has fought it gets their own. Whoever is dead or has lost their connection right then gets it when they are back. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Victories {
    private Victories() {
    }

    /** Players have beaten this boss. */
    public static void over(MiniBoss boss) {
        BossKind kind = BossKind.of(boss);
        if (kind == null || boss.level.getServer() == null) {
            return;
        }
        for (UUID fighter : boss.getFighters().lately(boss.level.getGameTime())) {
            Owed.in(boss.level.getServer()).add(fighter, kind.id());
            ServerPlayer player = boss.level.getServer().getPlayerList().getPlayer(fighter);
            if (player != null) {
                handOver(player);
            }
        }
    }

    private static void handOver(Player someone) {
        if (someone instanceof ServerPlayer player && player.isAlive()) {
            for (String boss : Owed.in(player.server).take(player.getUUID())) {
                BossKind kind = BossKind.byId(boss);
                if (kind != null) {
                    reward(player, kind);
                }
            }
        }
    }

    private static void reward(ServerPlayer player, BossKind kind) {
        int shards = Deeds.isVeteran(player, kind) ? ProgressionSettings.LATER_SHARDS.get() : ProgressionSettings.FIRST_SHARDS.get();
        Deeds.hasBeaten(player, kind.id());
        if (shards > 0) {
            ItemStack found = new ItemStack(kind.shard(), shards);
            player.sendSystemMessage(Component.translatable("message.divinerelics.victory", kind.type().getDescription(), shards, found.getHoverName()).withStyle(ChatFormatting.GRAY));
            Bag.give(player, found);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        handOver(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        handOver(event.getEntity());
    }
}
