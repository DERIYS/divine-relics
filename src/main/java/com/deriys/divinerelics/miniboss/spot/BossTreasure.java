package com.deriys.divinerelics.miniboss.spot;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A boss guards what lies in its place: whoever opens or breaks a treasure near it that nobody has opened yet wakes it, however quietly they have come. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class BossTreasure {
    /** The largest place of a boss is 40 blocks wide. */
    private static final double HEARS = 24.0D;

    private BossTreasure() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        disturb(event.getLevel(), event.getPos(), event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level) {
            disturb(level, event.getPos(), event.getPlayer());
        }
    }

    private static void disturb(Level level, BlockPos place, Player player) {
        // what a structure brings along has its loot table until somebody opens it for the first time
        if (!level.isClientSide && level.getBlockEntity(place) instanceof RandomizableContainerBlockEntity treasure && treasure.saveWithoutMetadata().contains(RandomizableContainerBlockEntity.LOOT_TABLE_TAG)) {
            level.getEntitiesOfClass(MiniBoss.class, new AABB(place).inflate(HEARS), MiniBoss::isAsleep).forEach(boss -> boss.disturb(player));
        }
    }
}
