package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.recall.ReturnFlight;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.BiConsumer;

/** Whoever is pulled along by Mjölnir smashes the blocks in their way, the same ones as the hammer itself when it flies back. */
public final class BreakThrough {
    /** How many ticks the server is ahead of the player: the blocks have to be gone on their screen before they get there. */
    private static final double TICKS_AHEAD = 4.0D;
    private static final double LEAST_AHEAD = 2.0D;
    /** Each of these bursts into dozens of particles with a sound of its own. The others just break: a whole mountain of them would stutter. */
    private static final int BURSTS_PER_TICK = 4;
    /** The way is a little wider than the player, but not lower: whoever flies over the ground does not dig a trench into it. */
    private static final double MARGIN = 0.1D;

    private BreakThrough() {
    }

    /**
     * The server smashes everything the player will fly into soon.
     *
     * @param farthest how far it may go at most
     * @return whether there was anything to smash
     */
    static boolean smash(ServerPlayer player, Vec3 movement, double farthest) {
        if (!player.mayBuild()) {
            return false;
        }
        Level level = player.level;
        int[] bursts = {0};
        forEachInTheWay(player, ahead(movement, Math.min(farthest, Math.max(LEAST_AHEAD, movement.length() * TICKS_AHEAD))), (pos, state) -> {
            if (!ReturnFlight.canSmash(level, player, pos, state)) {
                if (looksBreakable(level, pos, state)) { // their game may have taken it away already
                    player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
                }
                return;
            }
            smash(player, pos, state, bursts);
        });
        return bursts[0] > 0;
    }

    /**
     * Breaks one block for a player who may do that.
     *
     * @param bursts how many have burst with particles and a sound in this tick
     */
    public static void smash(ServerPlayer player, BlockPos pos, BlockState state, int[] bursts) {
        Level level = player.level;
        boolean drops = !player.getAbilities().instabuild;
        if (bursts[0]++ < BURSTS_PER_TICK) {
            level.destroyBlock(pos, drops, player);
            return;
        }
        if (drops) {
            Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null, player, ItemStack.EMPTY);
        }
        level.removeBlock(pos, false);
    }

    /** The player's own client does not wait for the server if that is slow, or they would get stuck. The server has the last word. */
    static void clearOnClient(Player player, Vec3 movement, double farthest) {
        if (player.mayBuild()) {
            Level level = player.level;
            forEachInTheWay(player, ahead(movement, Math.min(farthest, movement.length())), (pos, state) -> {
                if (looksBreakable(level, pos, state)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            });
        }
    }

    private static boolean looksBreakable(Level level, BlockPos pos, BlockState state) {
        return state.getDestroySpeed(level, pos) >= 0.0F && !ReturnFlight.isChestOrShulkerBox(state);
    }

    private static Vec3 ahead(Vec3 movement, double length) {
        return length <= 0.0D ? Vec3.ZERO : movement.normalize().scale(length);
    }

    /** Every block that would stop the player on this way, the nearest first. Water, grass and torches do not stop anybody. */
    private static void forEachInTheWay(Player player, Vec3 way, BiConsumer<BlockPos, BlockState> action) {
        if (way.lengthSqr() < 1.0E-4D) {
            return;
        }
        Level level = player.level;
        AABB body = player.getBoundingBox();
        body = new AABB(body.minX - MARGIN, body.minY + 0.05D, body.minZ - MARGIN, body.maxX + MARGIN, body.maxY + MARGIN, body.maxZ + MARGIN);
        LongOpenHashSet seen = new LongOpenHashSet();
        int steps = Mth.ceil(way.length() / 0.45D);
        for (int step = 0; step <= steps; step++) {
            AABB place = body.move(way.scale((double) step / steps));
            for (BlockPos cursor : BlockPos.betweenClosed(Mth.floor(place.minX), Mth.floor(place.minY), Mth.floor(place.minZ), Mth.floor(place.maxX), Mth.floor(place.maxY), Mth.floor(place.maxZ))) {
                if (!level.isLoaded(cursor)) {
                    continue;
                }
                BlockState state = level.getBlockState(cursor);
                if (state.isAir() || seen.contains(cursor.asLong())) {
                    continue;
                }
                VoxelShape shape = state.getCollisionShape(level, cursor);
                if (!shape.isEmpty() && shape.bounds().move(cursor).intersects(place)) {
                    BlockPos pos = cursor.immutable();
                    seen.add(pos.asLong());
                    action.accept(pos, state);
                }
            }
        }
    }
}
