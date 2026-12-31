package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.peaks.ValkyriePeaks;
import com.deriys.divinerelics.recall.ReturnFlight;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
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

    /** Nobody is pulled farther than this, in blocks. */
    private static final double FARTHEST_PUT_BACK = 150.0D;

    private BreakThrough() {
    }

    /** How far the player will fly soon. @param farthest how far that may be at most */
    static Vec3 soon(Vec3 movement, double farthest) {
        return ahead(movement, Math.min(farthest, Math.max(LEAST_AHEAD, movement.length() * TICKS_AHEAD)));
    }

    /** How far the player flies in this tick. */
    static Vec3 now(Vec3 movement, double farthest) {
        return ahead(movement, Math.min(farthest, movement.length()));
    }

    /**
     * The server smashes everything on this way of the player.
     *
     * @param bursts see {@link #smash(ServerPlayer, BlockPos, BlockState, int[])}
     * @return whether there was anything to smash
     */
    static boolean smash(ServerPlayer player, Vec3 way, int[] bursts) {
        if (!mayBreak(player)) {
            return false;
        }
        Level level = player.level;
        int before = bursts[0];
        forEachInTheWay(player, way, (pos, state) -> {
            if (!ReturnFlight.canSmash(level, player, pos, state)) {
                if (looksBreakable(level, pos, state)) { // their game may have taken it away already
                    player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
                }
                return;
            }
            smash(player, pos, state, bursts);
        });
        return bursts[0] > before;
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

    /**
     * The player's own client does not wait for the server if that is slow, or they would get stuck. The server has the last word.
     *
     * @param cleared the blocks it has already taken away in this pull. One that is there again may not be broken: the server has put it back, and would do the same with a player
     *                who goes through it.
     */
    static void clearOnClient(Player player, Vec3 way, LongSet cleared) {
        if (mayBreak(player)) {
            Level level = player.level;
            forEachInTheWay(player, way, (pos, state) -> {
                if (looksBreakable(level, pos, state) && cleared.add(pos.asLong())) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            });
        }
    }

    /** Server: the player's own game has taken these blocks away. It hears of those that are still there. */
    static void putBack(ServerPlayer player, long[] cleared) {
        for (long block : cleared) {
            BlockPos pos = BlockPos.of(block);
            if (pos.closerToCenterThan(player.position(), FARTHEST_PUT_BACK) && player.level.isLoaded(pos) && !player.level.getBlockState(pos).isAir()) {
                player.connection.send(new ClientboundBlockUpdatePacket(player.level, pos));
            }
        }
    }

    /** Both sides have to agree about this, or the player would be pulled into rock that is still there on the server. */
    private static boolean mayBreak(Player player) {
        return player.mayBuild() && !ValkyriePeaks.isProtected(player.level, player);
    }

    private static boolean looksBreakable(Level level, BlockPos pos, BlockState state) {
        return state.getDestroySpeed(level, pos) >= 0.0F && !ReturnFlight.isChestOrShulkerBox(state);
    }

    /** Whoever gets into one of these is held in it. Server and client would not agree how far they have come, and nobody would get out again. */
    private static boolean holdsFast(BlockState state) {
        return state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH);
    }

    private static Vec3 ahead(Vec3 movement, double length) {
        return length <= 0.0D ? Vec3.ZERO : movement.normalize().scale(length);
    }

    /** Every block that would stop or hold the player on this way, the nearest first. Water, grass and torches do not do that. */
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
                if (holdsFast(state) || !shape.isEmpty() && shape.bounds().move(cursor).intersects(place)) {
                    BlockPos pos = cursor.immutable();
                    seen.add(pos.asLong());
                    action.accept(pos, state);
                }
            }
        }
    }
}
