package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** What players get for a boss they have beaten. Everybody who has fought it gets their own. Whoever is dead or has lost their connection right then gets it when they are back. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Victories {
    private static final String THOR = "thor";

    private Victories() {
    }

    /** Players have beaten this boss. */
    public static <B extends LivingEntity & Fought> void over(B boss) {
        MinecraftServer server = boss.level.getServer();
        String name = nameOf(boss);
        if (name == null || server == null || !boss.level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            return;
        }
        for (UUID fighter : boss.getFighters().lately(boss.level.getGameTime())) {
            Owed.in(server).add(fighter, name);
            ServerPlayer player = server.getPlayerList().getPlayer(fighter);
            if (player != null) {
                handOver(player);
            }
        }
    }

    /** What its victory is called while it waits for somebody, or null if it has nothing to give. */
    @Nullable
    private static String nameOf(LivingEntity boss) {
        BossKind kind = BossKind.of(boss);
        return kind != null ? kind.id() : boss instanceof ThorEntity ? THOR : null;
    }

    private static void handOver(Player someone) {
        if (someone instanceof ServerPlayer player && player.isAlive()) {
            for (String boss : Owed.in(player.server).take(player.getUUID())) {
                BossKind kind = BossKind.byId(boss);
                if (kind != null) {
                    reward(player, kind.type(), spoils(player, kind));
                } else if (boss.equals(THOR)) {
                    reward(player, DREntityTypes.THOR.get(), List.of(new ItemStack(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), ProgressionSettings.THOR_STEEL.get()), new ItemStack(DRItems.BIFROST_SPARK.get()),
                            rune(player, RunicAttack.Weapon.MJOLNIR.attacks(true))));
                }
            }
        }
    }

    private static List<ItemStack> spoils(ServerPlayer player, BossKind kind) {
        int shards = Deeds.isVeteran(player, kind) ? ProgressionSettings.LATER_SHARDS.get() : ProgressionSettings.FIRST_SHARDS.get();
        Deeds.hasBeaten(player, kind.id());
        return List.of(new ItemStack(kind.shard(), shards), new ItemStack(kind.trophy()), ring(player, kind), rune(player, kind.runes()));
    }

    /** Its ring of Draupnir, if the player does not have it, nor what becomes of it. */
    private static ItemStack ring(ServerPlayer player, BossKind kind) {
        boolean has = Bag.has(player, thing -> thing.is(DRItems.DRAUPNIR_RING.get()) || thing.is(DRItems.DRAUPNIR_SPEAR.get()) || thing.is(DRItems.DRAUPNIR_RINGS.get()) && Gathering.has(thing, kind.ordinal()));
        return has ? ItemStack.EMPTY : Gathering.of(DRItems.DRAUPNIR_RINGS.get(), kind.ordinal());
    }

    /** One of these runes that the player lacks. Nothing if they have all of them. */
    private static ItemStack rune(ServerPlayer player, List<RunicAttack> runes) {
        return runes.stream().filter(attack -> RuneStone.lacks(player, attack)).findFirst().map(RuneStone::of).orElse(ItemStack.EMPTY);
    }

    private static void reward(ServerPlayer player, EntityType<?> boss, List<ItemStack> spoils) {
        MutableComponent list = Component.empty();
        for (ItemStack thing : spoils) {
            if (!thing.isEmpty()) {
                list.append(list.getSiblings().isEmpty() ? "" : ", ").append(thing.getCount() > 1 ? thing.getCount() + " × " : "").append(thing.getHoverName());
                Bag.give(player, thing);
            }
        }
        player.sendSystemMessage(Component.translatable("message.divinerelics.victory", boss.getDescription(), list).withStyle(ChatFormatting.GRAY));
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
