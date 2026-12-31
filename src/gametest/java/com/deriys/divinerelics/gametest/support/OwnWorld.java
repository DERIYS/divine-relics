package com.deriys.divinerelics.gametest.support;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.LevelTickAccess;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The world as one player's own game knows it: the blocks around the arena as they were when the game began, and since then only what the server has told that game, or
 * what the game has changed by itself. Nothing in here ever changes the real world. See {@link OwnGame}.
 */
final class OwnWorld extends Level {
    private final ServerLevel real;
    private final AABB known;
    /** Where nothing is noted within what is known, there is air. */
    private final Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>();
    private final List<Entity> entities = new ArrayList<>();
    private final Map<Integer, Player> others = new HashMap<>();
    private final ChunkSource chunks = new Chunks();

    OwnWorld(ServerLevel real, AABB known) {
        super((WritableLevelData) real.getLevelData(), real.dimension(), real.dimensionTypeRegistration(), real.getProfilerSupplier(), true, false, 0L, 512);
        this.real = real;
        this.known = known;
        BlockPos.betweenClosedStream(known).filter(pos -> !real.getBlockState(pos).isAir()).forEach(pos -> this.blocks.put(pos.asLong(), real.getBlockState(pos)));
    }

    void add(Entity entity) {
        this.entities.add(entity);
    }

    void remove(int id) {
        this.entities.removeIf(entity -> entity.getId() == id);
    }

    /** The server says what is here, or the game itself has put it here. */
    void know(BlockPos pos, BlockState state) {
        this.blocks.put(pos.asLong(), state);
    }

    // ---------------------------------------------------------------- blocks

    @Override
    public BlockState getBlockState(BlockPos pos) {
        BlockState noted = this.blocks.get(pos.asLong());
        return noted != null ? noted : this.known.contains(Vec3.atCenterOf(pos)) ? Blocks.AIR.defaultBlockState() : this.real.getBlockState(pos);
    }

    /** Where there is a block here and none in the real world, or the other way around. */
    List<BlockPos> mistakes() {
        List<BlockPos> mistakes = new ArrayList<>();
        BlockPos.betweenClosedStream(this.known).filter(pos -> this.getBlockState(pos).isAir() != this.real.getBlockState(pos).isAir()).forEach(pos -> mistakes.add(pos.immutable()));
        return mistakes;
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, int flags, int depth) {
        this.know(pos, state);
        return true;
    }

    /** What players bump into. Minecraft would ask the piece of the world itself, which is the real one here. */
    @Override
    public BlockGetter getChunkForCollisions(int x, int z) {
        return this;
    }

    /** Pieces of the real world: only where they are, and which there are. */
    private final class Chunks extends ChunkSource {
        @Nullable
        @Override
        public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean required) {
            return OwnWorld.this.real.getChunkSource().getChunk(x, z, status, required);
        }

        @Override
        public void tick(BooleanSupplier hasTime, boolean tickChunks) {
        }

        @Override
        public String gatherStats() {
            return "";
        }

        @Override
        public int getLoadedChunksCount() {
            return 0;
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return OwnWorld.this.real.getLightEngine();
        }

        @Override
        public BlockGetter getLevel() {
            return OwnWorld.this;
        }
    }

    @Override
    public ChunkSource getChunkSource() {
        return this.chunks;
    }

    // ---------------------------------------------------------------- entities

    @Nullable
    @Override
    public Entity getEntity(int id) {
        return this.entities.stream().filter(entity -> entity.getId() == id).findFirst().orElseGet(() -> this.real.getEntity(id) instanceof Player other ? this.picture(other) : null);
    }

    /** Other players are in this world as well, right where they are in the real one. */
    private Player picture(Player other) {
        Player picture = this.others.computeIfAbsent(other.getId(), id -> new Player(this, other.blockPosition(), other.getYRot(), other.getGameProfile(), null) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        });
        picture.setId(other.getId());
        picture.moveTo(other.getX(), other.getY(), other.getZ(), other.getYRot(), other.getXRot());
        return picture;
    }

    @Override
    public List<? extends Player> players() {
        return this.entities.stream().filter(Player.class::isInstance).map(Player.class::cast).toList();
    }

    @Override
    protected LevelEntityGetter<Entity> getEntities() {
        return new LevelEntityGetter<>() {
            @Nullable
            @Override
            public Entity get(int id) {
                return OwnWorld.this.getEntity(id);
            }

            @Nullable
            @Override
            public Entity get(UUID id) {
                return OwnWorld.this.entities.stream().filter(entity -> entity.getUUID().equals(id)).findFirst().orElse(null);
            }

            @Override
            public Iterable<Entity> getAll() {
                return List.copyOf(OwnWorld.this.entities);
            }

            @Override
            public <U extends Entity> void get(EntityTypeTest<Entity, U> type, Consumer<U> what) {
                for (Entity entity : this.getAll()) {
                    U fits = type.tryCast(entity);
                    if (fits != null) {
                        what.accept(fits);
                    }
                }
            }

            @Override
            public void get(AABB box, Consumer<Entity> what) {
                for (Entity entity : this.getAll()) {
                    if (entity.getBoundingBox().intersects(box)) {
                        what.accept(entity);
                    }
                }
            }

            @Override
            public <U extends Entity> void get(EntityTypeTest<Entity, U> type, AABB box, Consumer<U> what) {
                this.get(type, entity -> {
                    if (entity.getBoundingBox().intersects(box)) {
                        what.accept(entity);
                    }
                });
            }
        };
    }

    // ---------------------------------------------------------------- the rest is as in the real world, or of no interest here

    @Override
    public RegistryAccess registryAccess() {
        return this.real.registryAccess();
    }

    @Override
    public RecipeManager getRecipeManager() {
        return this.real.getRecipeManager();
    }

    @Override
    public Scoreboard getScoreboard() {
        return this.real.getScoreboard();
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int x, int y, int z) {
        return this.real.getUncachedNoiseBiome(x, y, z);
    }

    @Override
    public float getShade(Direction side, boolean shaded) {
        return 1.0F;
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Nullable
    @Override
    public MapItemSavedData getMapData(String name) {
        return null;
    }

    @Override
    public void setMapData(String name, MapItemSavedData data) {
    }

    @Override
    public int getFreeMapId() {
        return 0;
    }

    @Override
    public void sendBlockUpdated(BlockPos pos, BlockState before, BlockState after, int flags) {
    }

    @Override
    public void playSeededSound(@Nullable Player except, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch, long seed) {
    }

    @Override
    public void playSeededSound(@Nullable Player except, Entity entity, SoundEvent sound, SoundSource source, float volume, float pitch, long seed) {
    }

    @Override
    public void levelEvent(@Nullable Player except, int type, BlockPos pos, int data) {
    }

    @Override
    public void gameEvent(GameEvent event, Vec3 place, GameEvent.Context context) {
    }

    @Override
    public void destroyBlockProgress(int id, BlockPos pos, int progress) {
    }

    @Override
    public String gatherChunkSourceStats() {
        return "";
    }
}
