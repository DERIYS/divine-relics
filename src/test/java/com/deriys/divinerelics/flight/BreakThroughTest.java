package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.peaks.ValkyriePeaks;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;

/** Which blocks the player's own game takes away in a pull, before the server has said anything. */
class BreakThroughTest {
    @BeforeAll
    static void startMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Pulls somebody through a world of stone. @return whether their game has taken any of it away */
    private static boolean breaksIn(ResourceKey<Level> world, boolean inCreativeMode) {
        Level level = Mockito.mock(Level.class);
        Mockito.when(level.dimension()).thenReturn(world);
        Mockito.when(level.isLoaded(any(BlockPos.class))).thenReturn(true);
        Mockito.when(level.getBlockState(any())).thenReturn(Blocks.STONE.defaultBlockState());
        Player player = Mockito.mock(Player.class);
        player.level = level;
        Abilities abilities = new Abilities();
        abilities.instabuild = inCreativeMode;
        Mockito.when(player.getAbilities()).thenReturn(abilities);
        Mockito.when(player.mayBuild()).thenReturn(true);
        Mockito.when(player.getBoundingBox()).thenReturn(new AABB(0.0D, 64.0D, 0.0D, 0.6D, 65.8D, 0.6D));
        LongOpenHashSet cleared = new LongOpenHashSet();
        BreakThrough.clearOnClient(player, new Vec3(3.0D, 0.0D, 0.0D), cleared);
        Mockito.verify(level, cleared.isEmpty() ? Mockito.never() : Mockito.atLeastOnce()).setBlock(any(), any(), anyInt());
        return !cleared.isEmpty();
    }

    /** VP-3: the server would put every one of these blocks back, and the player with them. */
    @Test
    void nothingIsTakenAwayWhereNobodyMayBreakAnything() {
        assertFalse(breaksIn(ValkyriePeaks.WORLD, false));
        assertTrue(breaksIn(ValkyriePeaks.WORLD, true));
        assertTrue(breaksIn(Level.OVERWORLD, false));
    }
}
