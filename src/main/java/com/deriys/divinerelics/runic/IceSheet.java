package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.flight.BreakThrough;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The ice that a runic attack leaves on the ground. The clients draw it; on the server it breaks the grass and the flowers in its way.
 *
 * @param life how long it lies there, in ticks
 * @param half half of the slice in front of the player that it covers, in degrees; 180 is a whole circle
 */
public record IceSheet(double radius, double life, double half) {
    /** How long a whole circle needs to grow, and how fast a slice runs ahead, in blocks per tick. */
    private static final double GROWS = 5.0D;
    private static final double SLICE_SPEED = 1.05D;
    public static final double SLICE_FROM = 1.3D;

    /** A whole circle. */
    public static IceSheet round(double radius, double life) {
        return new IceSheet(radius, life, 180.0D);
    }

    public boolean isSlice() {
        return this.half < 180.0D;
    }

    /** How many ticks it takes until all of it is there. */
    public double grows() {
        return this.isSlice() ? (this.radius - SLICE_FROM) / SLICE_SPEED : GROWS;
    }

    /** After how much of that time it gets so far. */
    public double appears(double far) {
        return this.isSlice() ? (far - SLICE_FROM) / (this.radius - SLICE_FROM) : far / this.radius;
    }

    /** One block's worth of it. */
    private record Piece(LooseIce ice, double from) {
    }

    /** The server lets it grow around a place. */
    public void lay(Wielder wielder, Vec3 middle, Vec3 ahead) {
        ServerPlayer player = wielder.player();
        if (!player.mayBuild()) {
            return;
        }
        List<Piece> pieces = this.pieces(wielder.level(), middle, ahead);
        int[] age = {0};
        Lasting.start(wielder, () -> {
            age[0]++;
            int[] bursts = {0};
            for (Piece piece : pieces) {
                boolean lands = piece.ice.tick(wielder.level());
                if (lands && age[0] >= piece.from || age[0] == Mth.ceil(piece.from)) {
                    breakPlant(player, piece.ice.place(), bursts);
                }
            }
            return age[0] < this.life;
        });
    }

    private List<Piece> pieces(ServerLevel level, Vec3 middle, Vec3 ahead) {
        List<Piece> pieces = new ArrayList<>();
        for (int x = Mth.floor(middle.x - this.radius); x < middle.x + this.radius; x++) {
            for (int z = Mth.floor(middle.z - this.radius); z < middle.z + this.radius; z++) {
                Vec3 out = new Vec3(x + 0.5D - middle.x, 0.0D, z + 0.5D - middle.z);
                double far = out.length();
                if (far > this.radius || this.isSlice() && (far < SLICE_FROM || Wielder.degrees(out, ahead) > this.half)) {
                    continue;
                }
                double height = GroundSurface.nearest(level, x + 0.5D, z + 0.5D, middle.y, 1, 2);
                if (!Double.isInfinite(height)) {
                    pieces.add(new Piece(new LooseIce(new Vec3(x + 0.5D, height, z + 0.5D)), Math.max(1.0D, this.appears(far) * this.grows())));
                }
            }
        }
        return pieces;
    }

    /** What stands on the block that the ice lies on. */
    private static void breakPlant(ServerPlayer player, Vec3 place, int[] bursts) {
        BlockPos pos = new BlockPos(place.x, Math.ceil(place.y - 0.001D), place.z);
        BlockState state = player.level.getBlockState(pos);
        if (isInTheWay(state) && ReturnFlight.canSmash(player.level, player, pos, state)) {
            BreakThrough.smash(player, pos, state, bursts);
        }
    }

    /** Grass, ferns, flowers and the like. Nobody's field or saplings, and nothing in the water. */
    private static boolean isInTheWay(BlockState state) {
        return state.getBlock() instanceof BushBlock && state.getFluidState().isEmpty()
                && (state.getMaterial().isReplaceable() || state.is(BlockTags.SMALL_FLOWERS) || state.is(BlockTags.TALL_FLOWERS));
    }
}
