package com.deriys.divinerelics.boss.hrolf.ship;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.HrolfShipS2CPacket;
import com.deriys.divinerelics.miniboss.BossSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * King Hrolf's ship in a world, from the moment at which his grave bursts until he goes back or falls. It moves the blocks that {@link BurialShip} reckons, remembers what was there, and puts
 * exactly that back. It takes only what grows or lies there by itself and what belongs to the quiet place. What somebody has built or stored stays, and no block comes to where somebody is.
 */
class RisenShip {
    enum Way {
        /** It rises, and then it stands. */
        RISES,
        /** He goes back, and so does the ship, twice as fast. */
        SINKS,
        /** He has fallen: the ice breaks, and the wreck stays for good. */
        MELTS
    }

    /** Nobody gets anything, and nothing around is asked: whole parts of it move at once. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int SINKS_FASTER = 2;
    private static final int LOOKS_AGAIN = 5;
    private static final ResourceLocation GIFTS = new ResourceLocation(DivineRelics.MODID, "chests/hrolf_ship");
    /** Before the beast, and where else if something stands there: blocks behind the grave, and to its side. */
    private static final int[][] CHEST = {{14, 0}, {14, 1}, {14, -1}, {13, 0}, {13, 1}, {13, -1}, {12, 0}, {11, 0}, {10, 0}};

    /** @param before what was there @param now what the ship has put there, also air */
    private record Kept(BlockState before, BlockState now) {
    }

    /** Where the ship's own grave stands, or stood: everything is counted from here. */
    private final BlockPos middle;
    private final Direction looks;
    /** The grave out of which he has come. If something has been built on the first one, it is beside that. */
    private BlockPos grave;
    private Way way = Way.RISES;
    private int tick;
    private int melted;
    private final Map<BlockPos, Kept> kept = new HashMap<>();
    /** Somebody stands there: it changes as soon as they are gone. */
    private final Set<BlockPos> waiting = new HashSet<>();
    /** What the ship has wanted last, counted from the middle. Null after loading: then it is reckoned again. */
    @Nullable
    private Map<BlockPos, BlockState> wanted = Map.of();

    RisenShip(BlockPos middle, BlockPos grave, Direction looks, int tick) {
        this.middle = middle;
        this.grave = grave;
        this.looks = looks;
        this.tick = tick;
    }

    boolean isAt(BlockPos middle) {
        return this.middle.equals(middle);
    }

    boolean isOf(BlockPos grave) {
        return this.grave.equals(grave);
    }

    BlockPos middle() {
        return this.middle;
    }

    /** Somebody wakes him again while it still sinks: it comes up from where it is. */
    void rises(BlockPos grave, int tick) {
        this.grave = grave;
        this.tick = Math.max(this.tick, tick);
        this.way = Way.RISES;
    }

    void goes(ServerLevel level, Way way) {
        this.way = way;
        this.tellEverybody(level);
    }

    void tellEverybody(ServerLevel level) {
        BossSounds.play(level, Vec3.atBottomCenterOf(this.middle), "hrolf", switch (this.way) {
            case RISES -> "ship_rises";
            case SINKS -> "ship_sinks";
            case MELTS -> "ship_melts";
        }, 4.0F);
        DRMessages.sendToChunk(new HrolfShipS2CPacket(this.middle, this.looks, this.way.ordinal(), this.tick), level.getChunkAt(this.middle));
    }

    /** Whether this block is the ship's own now. */
    boolean holds(BlockPos place) {
        Kept own = this.kept.get(place);
        return own != null && !own.now.isAir();
    }

    // ---------------------------------------------------------------- every tick

    /** @return whether there is nothing left to do for it */
    boolean tick(ServerLevel level) {
        BlockPos corner = this.middle.offset(-BurialShip.REACH, 0, -BurialShip.REACH);
        if (!level.hasChunksAt(corner, this.middle.offset(BurialShip.REACH, 0, BurialShip.REACH))) {
            return false; // it goes on when somebody comes back
        }
        BurialShip ship = BurialShip.looking(this.looks);
        if (this.wanted == null) {
            this.wanted = ship.at(this.tick, this.ice());
        }
        boolean moves = this.advance();
        List<AABB> bodies = null;
        if (moves) {
            Map<BlockPos, BlockState> now = ship.at(this.tick, this.ice());
            Set<BlockPos> places = new HashSet<>(this.wanted.keySet());
            places.addAll(now.keySet());
            bodies = this.bodies(level);
            for (BlockPos place : places) {
                BlockState next = now.get(place);
                if (this.wanted.get(place) != next) {
                    this.change(level, ship, place, next, bodies);
                }
            }
            this.wanted = now;
        }
        if (!this.waiting.isEmpty() && (moves || level.getGameTime() % LOOKS_AGAIN == 0)) {
            bodies = bodies == null ? this.bodies(level) : bodies;
            for (BlockPos place : List.copyOf(this.waiting)) {
                this.change(level, ship, place, this.wanted.get(place), bodies);
            }
        }
        if (this.way == Way.MELTS && !moves) { // whoever still stands in the way of a block keeps what is under them
            this.leaveGifts(level);
            return true;
        }
        return this.way == Way.SINKS && !moves && this.waiting.isEmpty();
    }

    /** @return whether it has got any further */
    private boolean advance() {
        if (this.way == Way.SINKS) {
            this.tick = Math.max(0, this.tick - SINKS_FASTER);
            return this.tick > 0 || !this.wanted.isEmpty();
        }
        if (this.tick < BurialShip.WHOLE) {
            this.tick++;
            return true;
        }
        return this.way == Way.MELTS && this.melted++ < BurialShip.MELTS;
    }

    private int ice() {
        return this.way != Way.MELTS || this.tick < BurialShip.WHOLE ? BurialShip.HEIGHT : BurialShip.HEIGHT / 2 - this.melted * (BurialShip.HEIGHT / 2 + 1) / BurialShip.MELTS;
    }

    // ---------------------------------------------------------------- one block

    /** @param next what belongs there now, counted from the middle, or null for what was there before */
    private void change(ServerLevel level, BurialShip ship, BlockPos from, @Nullable BlockState next, List<AABB> bodies) {
        this.waiting.remove(from);
        BlockPos place = this.middle.offset(from);
        BlockState there = level.getBlockState(place);
        Kept own = this.kept.get(place);
        if (own == null) {
            if (next == null || level.isOutsideBuildHeight(place) || !isNobodys(level, ship, from, place, there)) {
                return;
            }
        } else if (!there.is(own.now.getBlock()) && !isLoose(there)) { // somebody has put something of their own there
            this.kept.remove(place);
            return;
        }
        BlockState now = next == null ? own.before : next;
        if (isInTheWay(level, place, now, bodies)) {
            this.waiting.add(from);
            return;
        }
        if (next == null) {
            this.kept.remove(place);
        } else {
            this.kept.put(place, new Kept(own == null ? there : own.before, next));
        }
        if (there != now) {
            level.setBlock(place, now, QUIETLY);
        }
    }

    /** It grows or lies there by itself, or it is of the quiet place. */
    private static boolean isNobodys(ServerLevel level, BurialShip ship, BlockPos from, BlockPos place, BlockState there) {
        return isLoose(there) || there.getBlock() instanceof LeavesBlock && !there.getValue(LeavesBlock.PERSISTENT) || there.is(BlockTags.SMALL_FLOWERS)
                || !there.hasBlockEntity() && level.getFluidState(place).isEmpty() && ship.isOfQuietPlace(from, there);
    }

    private static boolean isLoose(BlockState there) {
        return there.isAir() || there.getMaterial().isReplaceable() && there.getFluidState().isEmpty();
    }

    /** Whoever could be hurt by a block. Items are not: they are pushed out. */
    private List<AABB> bodies(ServerLevel level) {
        AABB everywhere = new AABB(this.middle).inflate(BurialShip.REACH, 0.0D, BurialShip.REACH).expandTowards(0.0D, BurialShip.HEIGHT, 0.0D).expandTowards(0.0D, -2.0D, 0.0D);
        return level.getEntities((Entity) null, everywhere, body -> body instanceof LivingEntity && !body.isSpectator() || body instanceof Boat || body instanceof AbstractMinecart)
                .stream().map(body -> body.getBoundingBox().deflate(1.0E-3D)).toList();
    }

    private static boolean isInTheWay(ServerLevel level, BlockPos place, BlockState now, List<AABB> bodies) {
        if (now.isAir() || bodies.isEmpty()) {
            return false;
        }
        AABB block = new AABB(place).expandTowards(0.0D, 0.5D, 0.0D); // a fence is higher than its block
        for (AABB body : bodies) {
            if (body.intersects(block)) {
                VoxelShape shape = now.getCollisionShape(level, place);
                for (AABB box : shape.toAabbs()) {
                    if (box.move(place).intersects(body)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- the end

    /** What was laid into the grave with him. The ship is forgotten right after this, so it comes once. */
    private void leaveGifts(ServerLevel level) {
        Direction stern = this.looks.getOpposite();
        for (int[] spot : CHEST) {
            BlockPos place = this.middle.relative(stern, spot[0]).relative(stern.getClockWise(), spot[1]);
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, this.looks);
            if (isLoose(level.getBlockState(place)) && !isLoose(level.getBlockState(place.below())) && !isInTheWay(level, place, chest, this.bodies(level))) {
                level.setBlock(place, chest, Block.UPDATE_ALL);
                RandomizableContainerBlockEntity.setLootTable(level, level.random, place, GIFTS);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- saving

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Middle", NbtUtils.writeBlockPos(this.middle));
        tag.put("Grave", NbtUtils.writeBlockPos(this.grave));
        tag.putInt("Looks", this.looks.get2DDataValue());
        tag.putInt("Way", this.way.ordinal());
        tag.putInt("Tick", this.tick);
        tag.putInt("Melted", this.melted);
        ListTag palette = new ListTag();
        Map<BlockState, Integer> numbers = new HashMap<>();
        long[] places = new long[this.kept.size()];
        int[] before = new int[places.length];
        int[] now = new int[places.length];
        int i = 0;
        for (Map.Entry<BlockPos, Kept> own : this.kept.entrySet()) {
            places[i] = own.getKey().asLong();
            before[i] = number(own.getValue().before, numbers, palette);
            now[i++] = number(own.getValue().now, numbers, palette);
        }
        tag.put("Palette", palette);
        tag.putLongArray("Places", places);
        tag.putIntArray("Before", before);
        tag.putIntArray("Now", now);
        tag.putLongArray("Waiting", this.waiting.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    private static int number(BlockState state, Map<BlockState, Integer> numbers, ListTag palette) {
        return numbers.computeIfAbsent(state, some -> {
            palette.add(NbtUtils.writeBlockState(some));
            return palette.size() - 1;
        });
    }

    static RisenShip load(CompoundTag tag) {
        RisenShip ship = new RisenShip(NbtUtils.readBlockPos(tag.getCompound("Middle")), NbtUtils.readBlockPos(tag.getCompound("Grave")), Direction.from2DDataValue(tag.getInt("Looks")), tag.getInt("Tick"));
        ship.wanted = null;
        ship.way = Way.values()[tag.getInt("Way")];
        ship.melted = tag.getInt("Melted");
        ListTag palette = tag.getList("Palette", Tag.TAG_COMPOUND);
        BlockState[] states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) {
            states[i] = NbtUtils.readBlockState(palette.getCompound(i));
        }
        long[] places = tag.getLongArray("Places");
        int[] before = tag.getIntArray("Before");
        int[] now = tag.getIntArray("Now");
        for (int i = 0; i < places.length; i++) {
            ship.kept.put(BlockPos.of(places[i]), new Kept(states[before[i]], states[now[i]]));
        }
        for (long place : tag.getLongArray("Waiting")) {
            ship.waiting.add(BlockPos.of(place));
        }
        return ship;
    }
}
