package com.deriys.divinerelics.boss.hrolf.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The ship in which King Hrolf lies, as it is built, and where each of its blocks is at every moment while it comes out of the ground. It only reckons and changes nothing, see {@link RisenShip}.
 * All places are counted from his grave. The blocks come from {@code data/divinerelics/boss/hrolf_ship.nbt}, which a script makes together with the quiet place.
 */
public final class BurialShip {
    /** The ship is whole after so many ticks, counted from the hilt. The stone bursts at tick 52, and he has introduced himself at tick 160. */
    public static final int WHOLE = 158;
    /** Nothing of it reaches farther from the grave. */
    public static final int REACH = 24;
    public static final int HEIGHT = 27;
    /** The ice falls from the top down, in so many ticks. */
    public static final int MELTS = 26;

    private static final String FILE = "/data/divinerelics/boss/hrolf_ship.nbt";
    private static final Map<Rotation, BurialShip> SHIPS = new EnumMap<>(Rotation.class);

    /** What each block of the file belongs to. Their order is that in the file: what comes later stands where both would. */
    private enum Part {
        /** The ground as it was, only to compare. */
        GROUND(0.0D, 0.0D, 0),
        /** The snow flies off it, from the grave outwards. */
        DECK(52.0D, 32.0D, 0),
        /** The stones of the quiet place sink. */
        STONES(56.0D, 4.0D, 8),
        /** Ribs and planks rise, amidships first. */
        HULL(64.0D, 3.0D, 9),
        /** The beast at the stern rises behind him. */
        BEAST(72.0D, 4.0D, 17),
        /** Ice creeps up between the ribs. */
        ICE(98.0D, 2.0D, 0),
        /** A lantern for each of his men, one after the other. */
        LAMPS(130.0D, 2.2D, 0);

        private final double begins;
        private final double step;
        private final int deep;

        Part(double begins, double step, int deep) {
            this.begins = begins;
            this.step = step;
            this.deep = deep;
        }
    }

    /** The hull and the ice are so many ticks later at the ends than amidships. */
    private static final double WAVE = 18.0D;
    private static final double HALF_LONG = 20.0D;

    /** @param place where it is in the end @param begins the tick at which it comes, or begins to move */
    private record Piece(Part part, BlockPos place, BlockState state, double begins) {
        /** How many blocks it has moved at that tick. */
        private int moved(double tick) {
            return tick < this.begins ? 0 : Math.min(this.part.deep, (int) ((tick - this.begins) / this.part.step + 1.0E-6D) + 1);
        }

        /** Where it is when it has moved so many blocks. */
        private BlockPos at(int moved) {
            return this.place.below(this.part == Part.STONES ? moved : this.part.deep - moved);
        }
    }

    private final Map<BlockPos, Block> quiet = new HashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    /** Every place in which something of the ship is at any time, and what that is. */
    private final Map<BlockPos, Set<Block>> places = new HashMap<>();

    private BurialShip(CompoundTag file, Rotation rotation) {
        int[] grave = ints(file, "grave");
        ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
        BlockState[] states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) {
            states[i] = NbtUtils.readBlockState(palette.getCompound(i)).rotate(rotation);
        }
        ListTag blocks = file.getList("blocks", Tag.TAG_COMPOUND);
        List<BlockPos> lamps = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            int[] at = ints(block, "pos");
            BlockPos place = new BlockPos(at[0] - grave[0], at[1] - grave[1], at[2] - grave[2]);
            BlockState state = states[block.getInt("state")];
            Part part = Part.values()[block.getInt("part")];
            if (part == Part.GROUND) {
                this.quiet.put(place.rotate(rotation), state.getBlock());
                continue;
            }
            if (part == Part.LAMPS && state.is(Blocks.SOUL_LANTERN)) {
                lamps.add(place);
            }
            this.pieces.add(new Piece(part, place, state, begins(part, place)));
        }
        lamps.sort(Comparator.<BlockPos>comparingInt(lamp -> Math.abs(lamp.getZ())).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        this.pieces.replaceAll(piece -> {
            double begins = piece.begins;
            if (piece.part == Part.LAMPS) { // a chain comes with its lantern
                int number = 0;
                while (lamps.get(number).getX() != piece.place.getX() || lamps.get(number).getZ() != piece.place.getZ()) {
                    number++;
                }
                begins += number * piece.part.step;
            }
            return new Piece(piece.part, piece.place.rotate(rotation), piece.state, begins);
        });
        for (Piece piece : this.pieces) {
            BlockPos before = piece.at(0);
            if (piece.part.deep > 0 && before.getY() >= 0) {
                this.quiet.put(before, piece.state.getBlock());
            }
            if (piece.part.deep == 0) {
                this.add(piece.place, piece.state);
                if (piece.part == Part.DECK) {
                    this.add(piece.place.above(), Blocks.AIR.defaultBlockState());
                }
            }
            for (int moved = 0; moved <= piece.part.deep && piece.part.deep > 0; moved++) {
                if (piece.at(moved).getY() >= 0) {
                    this.add(piece.at(moved), piece.state);
                }
            }
        }
    }

    private void add(BlockPos place, BlockState state) {
        this.places.computeIfAbsent(place, some -> new HashSet<>()).add(state.getBlock());
    }

    private static double begins(Part part, BlockPos place) {
        double wave = Math.abs(place.getZ()) / HALF_LONG * WAVE;
        double far = Math.hypot(place.getX(), place.getZ());
        return switch (part) {
            case GROUND, BEAST, LAMPS -> part.begins;
            case DECK -> part.begins + far / 21.0D * part.step;
            case STONES -> part.begins + far / 14.0D * 10.0D;
            case HULL -> part.begins + wave;
            case ICE -> part.begins + wave + place.getY() * part.step;
        };
    }

    private static int[] ints(CompoundTag tag, String name) {
        ListTag list = tag.getList(name, Tag.TAG_INT);
        return new int[]{list.getInt(0), list.getInt(1), list.getInt(2)};
    }

    /** @param looks where the grave looks: there one comes in, and the beast is behind him */
    public static synchronized BurialShip looking(Direction looks) {
        return SHIPS.computeIfAbsent(switch (looks) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        }, rotation -> {
            try (InputStream file = BurialShip.class.getResourceAsStream(FILE)) {
                return new BurialShip(NbtIo.readCompressed(file), rotation);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /**
     * What the ship changes at that tick: the block that belongs in each place, air where something has gone. Whatever is not in it is as it was before.
     *
     * @param iceUpTo from this height on there is no ice, and no lantern burns below {@link #HEIGHT}
     */
    public Map<BlockPos, BlockState> at(double tick, int iceUpTo) {
        Map<BlockPos, BlockState> now = new HashMap<>();
        for (Piece piece : this.pieces) {
            if (piece.part == Part.DECK && tick >= piece.begins) {
                now.put(piece.place, piece.state);
                now.put(piece.place.above(), Blocks.AIR.defaultBlockState());
            } else if (piece.part.deep > 0 && piece.moved(tick) > 0) { // it leaves the place in which it has waited
                BlockPos before = piece.at(0);
                if (before.getY() >= 0) {
                    now.put(before, Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (Piece piece : this.pieces) {
            if (piece.part.deep > 0) {
                int moved = piece.moved(tick);
                BlockPos place = piece.at(moved);
                if (place.getY() >= 0 && moved > 0) {
                    now.put(place, piece.state);
                }
            } else if (tick >= piece.begins && (piece.part == Part.ICE && piece.place.getY() < iceUpTo || piece.part == Part.LAMPS && iceUpTo >= HEIGHT)) {
                now.put(piece.place, piece.state);
            }
        }
        return now;
    }

    /** Whether it is a block of the quiet place: its ground, one of its stones, or what stands out of the ground. Grass may have grown on the ground, or snow may have fallen. */
    boolean isOfQuietPlace(BlockPos place, BlockState state) {
        Block before = this.quiet.get(place);
        return before != null && (state.is(before) || place.getY() < 0 && (state.is(BlockTags.DIRT) || state.is(Blocks.SNOW_BLOCK)));
    }

    /** Every place that the ship changes at any time. */
    Set<BlockPos> places() {
        return this.places.keySet();
    }

    /** Whether the ship puts such a block there at any time. */
    boolean puts(BlockPos place, BlockState state) {
        return this.places.getOrDefault(place, Set.of()).contains(state.getBlock());
    }

    /** Every place of the hull's foot, for the effects. */
    public List<BlockPos> foot() {
        return this.pieces.stream().filter(piece -> piece.part == Part.HULL && piece.place.getY() == 0).map(Piece::place).toList();
    }

    /** How many ticks later than amidships the hull moves there. */
    public static double wave(double along) {
        return Math.abs(along) / HALF_LONG * WAVE;
    }
}
