package com.deriys.divinerelics.peaks;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What nobody can do in {@link ValkyriePeaks Sigrun's world} who is not in creative mode: change it, or leave it but through the gateway. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class PeaksRules {
    private PeaksRules() {
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        PeaksLand.bring(event.getServer());
    }

    // ---------------------------------------------------------------- nobody breaks anything

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (ValkyriePeaks.isProtected(event.getPlayer().level, event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    /** Without this the player's own game would show cracks, and the block gone for a moment. */
    @SubscribeEvent
    public static void onMine(PlayerEvent.BreakSpeed event) {
        if (ValkyriePeaks.isProtected(event.getEntity().level, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCreatureBreaks(LivingDestroyBlockEvent event) {
        if (ValkyriePeaks.isIn(event.getEntity().level)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (ValkyriePeaks.isIn(event.getLevel())) {
            event.getAffectedBlocks().clear();
        }
    }

    // ---------------------------------------------------------------- nobody builds anything

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() != null && ValkyriePeaks.isProtected(event.getEntity().level, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * As in adventure mode: what one holds does nothing to a block, or the player's own game would show it standing there for a moment. It can still be eaten, thrown or shot, and the relics do what they
     * always do.
     */
    @SubscribeEvent
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        boolean isRelic = DivineRelics.MODID.equals(Registry.ITEM.getKey(event.getItemStack().getItem()).getNamespace());
        if (!isRelic && ValkyriePeaks.isProtected(event.getLevel(), event.getEntity())) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent event) {
        if (ValkyriePeaks.isProtected(event.getLevel(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- nobody gets out

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && ValkyriePeaks.isProtected(player.level, player) && !player.isSpectator() && player.isAlive()
                && !ValkyriePeaks.isInside(player.position())) {
            ValkyriePeaks.setBack(player);
        }
    }
}
