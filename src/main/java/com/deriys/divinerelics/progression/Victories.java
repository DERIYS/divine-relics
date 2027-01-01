package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.map.VisitedPlaces;
import com.deriys.divinerelics.runic.RuneMemory;
import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** What players get for a boss they have beaten. Everybody who has fought it gets their own. Whoever is dead or has lost their connection right then gets it when they are back. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Victories {
    /** No boss, but also something that waits for whoever has lost their connection. */
    private static final String CRYSTAL = "crystal";
    /** Behind the name stands where it was. */
    private static final String AT = "@";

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
            owe(server, fighter, name, boss.level, boss.blockPosition());
        }
    }

    /** Somebody has won a crystal of the Bifröst, and is there or has just lost their connection. */
    public static void crystalWon(MinecraftServer server, UUID winner, Level level, BlockPos place) {
        owe(server, winner, CRYSTAL, level, place);
    }

    private static void owe(MinecraftServer server, UUID winner, String what, Level level, BlockPos place) {
        Owed.in(server).add(winner, level.dimension() == Level.OVERWORLD ? what + AT + place.asLong() : what);
        ServerPlayer player = server.getPlayerList().getPlayer(winner);
        if (player != null) {
            handOver(player);
        }
    }

    /** What its victory is called while it waits for somebody, or null if it has nothing to give. */
    @Nullable
    private static String nameOf(LivingEntity boss) {
        BossKind kind = BossKind.of(boss);
        return kind != null ? kind.id() : boss instanceof ThorEntity ? Deeds.THOR : boss instanceof Sigrun ? Deeds.SIGRUN : boss instanceof Hrolf ? Deeds.HROLF : null;
    }

    private static void handOver(Player someone) {
        if (someone instanceof ServerPlayer player && player.isAlive()) {
            for (String owed : Owed.in(player.server).take(player.getUUID())) {
                String[] parts = owed.split(AT);
                if (parts.length > 1) {
                    VisitedPlaces.add(player, parts[0].equals(CRYSTAL) ? DRItems.BIFROST_CRYSTAL.getId().getPath() : VisitedPlaces.BOSS, BlockPos.of(Long.parseLong(parts[1])));
                }
                handOver(player, parts[0]);
            }
        }
    }

    private static void handOver(ServerPlayer player, String what) {
        BossKind kind = BossKind.byId(what);
        if (kind != null) {
            reward(player, kind.type(), spoils(player, kind));
            return;
        }
        switch (what) {
            case CRYSTAL -> {
                Bag.give(player, new ItemStack(DRItems.BIFROST_CRYSTAL.get()));
                Bag.give(player, RuneStone.of(RuneFinds.draw(RuneFinds.LIGHT, player, player.getRandom())));
                player.sendSystemMessage(Component.translatable("block.divinerelics.bifrost_crystal.won").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            case Deeds.THOR -> reward(player, DREntityTypes.THOR.get(), List.of(new ItemStack(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), ProgressionSettings.THOR_STEEL.get()), new ItemStack(DRItems.BIFROST_SPARK.get()),
                    RuneMemory.give(player, RunicAttack.Weapon.MJOLNIR.attacks(true))));
            case Deeds.SIGRUN -> reward(player, DREntityTypes.SIGRUN.get(), List.of(once(player, DRItems.VALKYRIE_WINGS.get()), RuneMemory.give(player, heavy(player))));
            case Deeds.HROLF -> reward(player, DREntityTypes.HROLF.get(), List.of(once(player, DRItems.BERSERKERS_WRATH.get()), RuneMemory.give(player, heavy(player))));
            default -> {
                return; // from a version that knows more
            }
        }
        if (!what.equals(CRYSTAL)) {
            Deeds.hasBeaten(player, what);
        }
    }

    private static List<ItemStack> spoils(ServerPlayer player, BossKind kind) {
        int shards = Deeds.isVeteran(player, kind) ? ProgressionSettings.LATER_SHARDS.get() : ProgressionSettings.FIRST_SHARDS.get();
        Deeds.hasBeaten(player, kind.id());
        return List.of(new ItemStack(kind.shard(), shards), new ItemStack(kind.trophy()), ring(player, kind), RuneMemory.give(player, kind.runes()));
    }

    /** Nothing if they have one. */
    private static ItemStack once(ServerPlayer player, Item thing) {
        return Bag.has(player, stack -> stack.is(thing)) ? ItemStack.EMPTY : new ItemStack(thing);
    }

    /** All heavy runes, those for the weapons that the player carries first. */
    private static List<RunicAttack> heavy(ServerPlayer player) {
        return Arrays.stream(RunicAttack.values()).filter(attack -> attack.heavy).sorted(Comparator.comparing((RunicAttack attack) -> !Bag.has(player, stack -> stack.is(attack.weapon.item())))).toList();
    }

    /** Its ring of Draupnir, if the player does not have it, nor what becomes of it. */
    private static ItemStack ring(ServerPlayer player, BossKind kind) {
        boolean has = Bag.has(player, thing -> thing.is(DRItems.DRAUPNIR_RING.get()) || thing.is(DRItems.DRAUPNIR_SPEAR.get()) || thing.is(DRItems.DRAUPNIR_RINGS.get()) && Gathering.has(thing, kind.ordinal()));
        return has ? ItemStack.EMPTY : Gathering.of(DRItems.DRAUPNIR_RINGS.get(), kind.ordinal());
    }

    private static void reward(ServerPlayer player, EntityType<?> boss, List<ItemStack> spoils) {
        MutableComponent list = Component.empty();
        for (ItemStack thing : spoils) {
            if (!thing.isEmpty()) {
                list.append(list.getSiblings().isEmpty() ? "" : ", ").append(thing.getCount() > 1 ? thing.getCount() + " × " : "").append(thing.getHoverName());
                Bag.give(player, thing);
            }
        }
        if (list.getSiblings().isEmpty()) {
            return;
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
