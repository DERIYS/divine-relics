package com.deriys.divinerelics.boss.hrolf.ship;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.HrolfShipS2CPacket;
import com.deriys.divinerelics.init.DREntityTypes;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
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
    /** So long after the last block has moved everybody still falls softly. */
    private static final int LINGERS = 20;
    /** It looks for its king so often, and gives him up if he is nowhere for so long although somebody is there. */
    private static final int LOOKS_FOR_KING = 20;
    private static final int GIVES_UP = 100;
    private static final double SOMEBODY = 64.0D;
    private static final ResourceLocation GIFTS = new ResourceLocation(DivineRelics.MODID, "chests/hrolf_ship");
    /** Before the beast, and where else if something stands there: blocks behind the grave, and to its side. */
    private static final int[][] CHEST = {{14, 0}, {14, 1}, {14, -1}, {13, 0}, {13, 1}, {13, -1}, {12, 0}, {11, 0}, {10, 0}};

    /** @param before what was there @param now what is there because of the ship, also air. The same as before if it has not touched it yet */
    private record Kept(BlockState before, BlockState now) {
    }

    /** Where the ship's own grave stands, or stood: everything is counted from here. */
    private final BlockPos middle;
    private final Direction looks;
    /** The grave out of which he has come. If something has been built on the first one, it is beside that. */
    private BlockPos grave;
    /** Where the king was last. */
    private BlockPos king;
    private Way way = Way.RISES;
    private int tick;
    private int melted;
    /** How many ticks ago the last thing has happened to it. 0 as long as there is something to do. */
    private int ended;
    /** It has been loaded. After a crash the world may be ahead of it, and what the ship puts somewhere may be there already. */
    private boolean isLoaded;
    private int missesKing;
    /** Everything that it may change. It is remembered before the first block moves; what is somebody's own is not among it. */
    private final Map<BlockPos, Kept> kept = new HashMap<>();
    /** Somebody stands there: it changes as soon as they are gone. */
    private final Set<BlockPos> waiting = new HashSet<>();
    /** What the ship has wanted last, counted from the middle. Null after loading: then it is reckoned again. */
    @Nullable
    private Map<BlockPos, BlockState> wanted = Map.of();
    private final Bystanders bystanders;

    RisenShip(BlockPos middle, BlockPos grave, Direction looks, int tick) {
        this.middle = middle;
        this.grave = grave;
        this.king = grave;
        this.looks = looks;
        this.tick = tick;
        this.bystanders = new Bystanders(middle);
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

    /** Remembers everything that it may change, before it changes anything. */
    void remember(ServerLevel level) {
        BurialShip ship = BurialShip.looking(this.looks);
        for (BlockPos from : ship.places()) {
            BlockPos place = this.middle.offset(from);
            BlockState there = level.getBlockState(place);
            if (!level.isOutsideBuildHeight(place) && isNobodys(level, ship, from, place, there)) {
                this.kept.put(place, new Kept(there, there));
            }
        }
        for (BlockPos place : List.copyOf(this.kept.keySet())) { // the snow on it goes with it
            BlockState above = level.getBlockState(place.above());
            if (above.is(Blocks.SNOW)) {
                this.kept.putIfAbsent(place.above(), new Kept(above, above));
            }
        }
    }

    /** Somebody wakes him again while it still sinks: it comes up from where it is. */
    void rises(BlockPos grave, int tick) {
        this.grave = grave;
        this.king = grave;
        this.tick = Math.max(this.tick, tick);
        this.way = Way.RISES;
        this.ended = 0;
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

    /** Whether the block that is there now is the ship's own. */
    boolean holds(ServerLevel level, BlockPos place) {
        Kept own = this.kept.get(place);
        return own != null && this.ended == 0 && this.isOwn(level, place, own);
    }

    /** A few blocks are the same before and after: those are the ship's as long as it wants them there. */
    private boolean isOwn(ServerLevel level, BlockPos place, Kept own) {
        return !own.now.isAir() && level.getBlockState(place).is(own.now.getBlock()) && (own.now != own.before || this.wanted != null && this.wanted.containsKey(place.subtract(this.middle)));
    }

    // ---------------------------------------------------------------- every tick

    /** What has to be done for it after a tick. */
    enum After {
        NOTHING,
        /** Something has come to an end: it is written down at once, because the blocks are, too. */
        SAVE,
        FORGET
    }

    After tick(ServerLevel level) {
        BlockPos corner = this.middle.offset(-BurialShip.REACH, 0, -BurialShip.REACH);
        if (!level.hasChunksAt(corner, this.middle.offset(BurialShip.REACH, 0, BurialShip.REACH))) {
            return After.NOTHING; // it goes on when somebody comes back
        }
        if (this.ended > 0) {
            this.bystanders.look(level);
            this.bystanders.fallSoftly();
            return ++this.ended > LINGERS ? After.FORGET : After.NOTHING;
        }
        BurialShip ship = BurialShip.looking(this.looks);
        if (this.wanted == null) {
            this.wanted = ship.at(this.tick, this.ice());
        }
        if (this.way == Way.RISES && level.getGameTime() % LOOKS_FOR_KING == 0 && this.hasLostKing(level)) {
            this.comesHome(level);
        }
        boolean moves = this.advance();
        if (moves || !this.waiting.isEmpty() && level.getGameTime() % LOOKS_AGAIN == 0) {
            this.move(level, ship, moves);
        }
        if (this.way == Way.RISES) {
            return moves && this.tick == BurialShip.WHOLE ? After.SAVE : After.NOTHING;
        }
        if (moves || this.way == Way.SINKS && !this.waiting.isEmpty()) {
            return After.NOTHING; // whoever still stands in the way of a wreck keeps what is under them
        }
        if (this.way == Way.MELTS) {
            this.leaveGifts(level);
        }
        this.ended = 1;
        return After.SAVE;
    }

    private void move(ServerLevel level, BurialShip ship, boolean moves) {
        this.bystanders.look(level);
        Set<BlockPos> changed = new HashSet<>();
        if (moves) {
            Map<BlockPos, BlockState> now = ship.at(this.tick, this.ice());
            Set<BlockPos> places = new HashSet<>(this.wanted.keySet());
            places.addAll(now.keySet());
            for (BlockPos place : places) {
                BlockState next = now.get(place);
                if (this.wanted.get(place) != next) {
                    this.change(level, ship, place, next, changed);
                }
            }
            this.wanted = now;
            if (this.way == Way.SINKS && this.tick == 0) { // whatever is not as it was by now: the snow on something, or a block that this ship does not have any more
                this.kept.forEach((place, own) -> {
                    if (level.getBlockState(place) != own.before) {
                        this.waiting.add(place.subtract(this.middle));
                    }
                });
            }
            this.bystanders.fallSoftly();
        }
        List<BlockPos> late = new ArrayList<>(this.waiting);
        late.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)); // snow needs what is below it
        for (BlockPos place : late) {
            this.change(level, ship, place, this.wanted.get(place), changed);
        }
        this.dropSnow(level, changed);
        this.letOut(level);
    }

    /** @return whether it has got any further */
    private boolean advance() {
        if (this.way == Way.SINKS) {
            boolean moves = this.tick > 0;
            this.tick = Math.max(0, this.tick - SINKS_FASTER);
            return moves;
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

    // ---------------------------------------------------------------- the king

    /** Chunks are saved more often than those who are in them. After a crash a ship may stand there without him, and nobody would ever get rid of it. */
    private boolean hasLostKing(ServerLevel level) {
        List<? extends Hrolf> kings = level.getEntities(DREntityTypes.HROLF.get(), some -> some.isOutOf(this.grave));
        if (!kings.isEmpty()) {
            this.king = kings.get(0).blockPosition();
            this.missesKing = 0;
        } else if (level.areEntitiesLoaded(ChunkPos.asLong(this.king)) && level.hasNearbyAlivePlayer(this.middle.getX(), this.middle.getY(), this.middle.getZ(), SOMEBODY)) {
            this.missesKing += LOOKS_FOR_KING;
        }
        return this.missesKing > GIVES_UP;
    }

    /** The grave stands there again and the ship sinks. There is no hilt: whoever has given it has it again, because they have forgotten the same time as the world. */
    private void comesHome(ServerLevel level) {
        if (level.getBlockEntity(this.grave) instanceof HrolfGraveEntity stone && stone.getState().isWhole()) {
            this.goes(level, Way.SINKS);
        } else {
            HrolfGraveEntity.rise(level, this.grave, this.looks, false);
        }
    }

    // ---------------------------------------------------------------- one block

    /** @param next what belongs there now, counted from the middle, or null for what was there before */
    private void change(ServerLevel level, BurialShip ship, BlockPos from, @Nullable BlockState next, Set<BlockPos> changed) {
        this.waiting.remove(from);
        BlockPos place = this.middle.offset(from);
        Kept own = this.kept.get(place);
        if (own == null) {
            return;
        }
        BlockState there = level.getBlockState(place);
        if (!there.is(own.now.getBlock()) && !isLoose(there) && !(this.isLoaded && ship.puts(from, there))) { // somebody has put something of their own there
            this.kept.remove(place);
            return;
        }
        if (this.bystanders.hangsOn(place)) {
            return;
        }
        BlockState now = next == null ? own.before : next;
        if (this.bystanders.areInTheWay(level, place, now)) {
            this.waiting.add(from);
            return;
        }
        if (now.is(Blocks.SNOW) && !now.canSurvive(level, place)) { // what it has lain on is not back yet, or somebody stands there
            now = Blocks.AIR.defaultBlockState();
            if (this.waiting.contains(from.below())) {
                this.waiting.add(from);
            }
        }
        this.kept.put(place, new Kept(own.before, now));
        if (there != now) {
            level.setBlock(place, now, QUIETLY);
            changed.add(place);
        }
    }

    /** Snow that lay on something which is gone does not stay in the air. */
    private void dropSnow(ServerLevel level, Set<BlockPos> changed) {
        for (BlockPos place : changed) {
            BlockPos above = place.above();
            BlockState snow = level.getBlockState(above);
            Kept own = this.kept.get(above);
            if (!snow.is(Blocks.SNOW) || snow.canSurvive(level, above) || own != null && own.now.is(Blocks.SNOW) && own.now != own.before) {
                continue; // the ship's own snow goes in its turn
            }
            level.setBlock(above, Blocks.AIR.defaultBlockState(), QUIETLY);
            if (own != null) {
                this.kept.put(above, new Kept(own.before, Blocks.AIR.defaultBlockState()));
            }
        }
    }

    /** Whoever is shut in by the blocks around them gets a way to the deck. It closes behind them. */
    private void letOut(ServerLevel level) {
        List<AABB> ways = this.bystanders.shutIn(level);
        if (ways.isEmpty()) {
            return;
        }
        this.kept.replaceAll((place, own) -> {
            AABB block = new AABB(place);
            if (ways.stream().noneMatch(block::intersects) || !this.isOwn(level, place, own) || this.bystanders.hangsOn(place)) {
                return own;
            }
            level.setBlock(place, Blocks.AIR.defaultBlockState(), QUIETLY);
            this.waiting.add(place.subtract(this.middle));
            return new Kept(own.before, Blocks.AIR.defaultBlockState());
        });
    }

    /** It grows or lies there by itself, or it is of the quiet place. */
    private static boolean isNobodys(ServerLevel level, BurialShip ship, BlockPos from, BlockPos place, BlockState there) {
        return there.isAir() || level.getFluidState(place).isEmpty() && (isLoose(there) || there.getBlock() instanceof LeavesBlock && !there.getValue(LeavesBlock.PERSISTENT) || there.is(BlockTags.SMALL_FLOWERS)
                || !there.hasBlockEntity() && ship.isOfQuietPlace(from, there));
    }

    /** Nothing is there that anybody would miss. Water and lava that have only run there are gone together with their source. */
    private static boolean isLoose(BlockState there) {
        return there.isAir() || there.getMaterial().isReplaceable() && !there.getFluidState().isSource();
    }

    // ---------------------------------------------------------------- the end

    /** What was laid into the grave with him. The ship is forgotten right after this, so it comes once. */
    private void leaveGifts(ServerLevel level) {
        this.bystanders.look(level);
        Direction stern = this.looks.getOpposite();
        for (int[] spot : CHEST) {
            BlockPos place = this.middle.relative(stern, spot[0]).relative(stern.getClockWise(), spot[1]);
            BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, this.looks);
            if (isLoose(level.getBlockState(place)) && !isLoose(level.getBlockState(place.below())) && !this.bystanders.areInTheWay(level, place, chest) && !this.bystanders.hangsOn(place)) {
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
        tag.putInt("Ended", this.ended);
        tag.put("King", NbtUtils.writeBlockPos(this.king));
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
        ship.ended = tag.getInt("Ended");
        ship.isLoaded = true;
        ship.king = NbtUtils.readBlockPos(tag.getCompound("King"));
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
