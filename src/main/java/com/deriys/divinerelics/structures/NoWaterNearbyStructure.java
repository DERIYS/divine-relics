package com.deriys.divinerelics.structures;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DRStructures;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class NoWaterNearbyStructure extends Structure {

    public static final Codec<NoWaterNearbyStructure> CODEC = RecordCodecBuilder.<NoWaterNearbyStructure>mapCodec(instance ->
            instance.group(NoWaterNearbyStructure.settingsCodec(instance),
                    StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.startPool),
                    ResourceLocation.CODEC.optionalFieldOf("start_jigsaw_name").forGetter(structure -> structure.startJigsawName),
                    Codec.intRange(0, 7).fieldOf("size").forGetter(structure -> structure.size),
                    HeightProvider.CODEC.fieldOf("start_height").forGetter(structure -> structure.startHeight),
                    Heightmap.Types.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(structure -> structure.projectStartToHeightmap),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(structure -> structure.maxDistanceFromCenter),
                    Codec.intRange(0, 32).optionalFieldOf("foundation_layers").forGetter(structure -> structure.foundationLayers),
                    Codec.intRange(0, 64).optionalFieldOf("max_unevenness").forGetter(structure -> structure.maxUnevenness),
                    Direction.CODEC.optionalFieldOf("lake_side").forGetter(structure -> structure.lakeSide),
                    Codec.BOOL.optionalFieldOf("turn_to_fit", false).forGetter(structure -> structure.turnToFit)
            ).apply(instance, NoWaterNearbyStructure::new)).codec();

    public static final List<String> WATER_BIOMES = Arrays.asList(
            "minecraft:river",
            "minecraft:frozen_river",
            "minecraft:beach",
            "minecraft:snowy_beach",
            "minecraft:stony_shore",
            "minecraft:swamp",
            "minecraft:ocean",
            "minecraft:cold_ocean",
            "minecraft:deep_cold_ocean",
            "minecraft:deep_frozen_ocean",
            "minecraft:frozen_ocean",
            "minecraft:warm_ocean",
            "minecraft:lukewarm_ocean",
            "minecraft:deep_lukewarm_ocean",
            "minecraft:deep_ocean"
    );

    private static final Set<ResourceKey<Biome>> WATER_BIOME_KEYS = WATER_BIOMES.stream()
            .map(id -> ResourceKey.create(Registry.BIOME_REGISTRY, new ResourceLocation(id)))
            .collect(Collectors.toUnmodifiableSet());

    /** Starts whose terrain height (at the chunk corner) reaches this value are rejected. */
    private static final int MAX_START_HEIGHT = 90;
    /** Half-size of the area around the start piece that must not be covered by open water (the hut is 9x15). */
    private static final int SURFACE_CHECK_RADIUS = 7;

    private final Holder<StructureTemplatePool> startPool;
    private final Optional<ResourceLocation> startJigsawName;
    private final int size;
    private final HeightProvider startHeight;
    private final Optional<Heightmap.Types> projectStartToHeightmap;
    private final int maxDistanceFromCenter;
    /**
     * So many of the lowest layers of the first piece lie under the ground. The next layer takes the place of the topmost layer of the land, at its middle height.
     * Without it the lowest layer lies on the ground, at the height of one corner. {@code beard_thin} then fits the land to the ground, not to the bottom of the foundation.
     */
    private final Optional<Integer> foundationLayers;
    /** Land under the first piece whose highest and lowest point are further apart is refused, and so is land that lies partly under water. */
    private final Optional<Integer> maxUnevenness;
    /**
     * This side of the first piece, as it lies in its file, looks onto open water. Then the structure stands on a shore, its ground at the height of the water,
     * and {@code max_unevenness} says how high the land may rise above it.
     */
    private final Optional<Direction> lakeSide;
    /**
     * If the land does not suit it as it lies, it is turned to the other sides of its corner before the place is given up. That makes up for what the other rules
     * refuse, without more possible places: others keep their distance from every possible place, also from those where nothing stands.
     */
    private final boolean turnToFit;
    /** Minecraft turns a structure by chance. So often it may, until all four sides have been looked at. */
    private static final int TURNS = 24;

    public NoWaterNearbyStructure(Structure.StructureSettings config,
                                  Holder<StructureTemplatePool> startPool,
                                  Optional<ResourceLocation> startJigsawName,
                                  int size,
                                  HeightProvider startHeight,
                                  Optional<Heightmap.Types> projectStartToHeightmap,
                                  int maxDistanceFromCenter,
                                  Optional<Integer> foundationLayers,
                                  Optional<Integer> maxUnevenness,
                                  Optional<Direction> lakeSide,
                                  boolean turnToFit)
    {
        super(config);
        this.startPool = startPool;
        this.startJigsawName = startJigsawName;
        this.size = size;
        this.startHeight = startHeight;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.foundationLayers = foundationLayers;
        this.maxUnevenness = maxUnevenness;
        this.lakeSide = lakeSide;
        this.turnToFit = turnToFit;
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        ChunkGenerator generator = context.chunkGenerator();
        LevelHeightAccessor heightAccessor = context.heightAccessor();
        RandomState randomState = context.randomState();

        // One noise column is enough: MOTION_BLOCKING_NO_LEAVES and WORLD_SURFACE_WG are the same in it. Whoever changes
        // the start height moves the structures of every world that has not been explored yet.
        NoiseColumn cornerColumn = generator.getBaseColumn(chunkPos.getMinBlockX(), chunkPos.getMinBlockZ(), heightAccessor, randomState);
        int startY = surfaceY(cornerColumn, heightAccessor);
        if (this.lakeSide.isPresent()) {
            return this.onShore(context, startY);
        }
        if (startY >= MAX_START_HEIGHT || isFluid(cornerColumn, startY)) {
            return Optional.empty();
        }

        BlockPos blockPos = new BlockPos(chunkPos.getMinBlockX(), startY + 2, chunkPos.getMinBlockZ());

        boolean[] looked = new boolean[Rotation.values().length];
        for (int turn = 0; turn < (this.turnToFit ? TURNS : 1); turn++) {
            Optional<Structure.GenerationStub> planned = JigsawPlacement.addPieces(
                    context,
                    this.startPool,
                    this.startJigsawName,
                    this.size,
                    blockPos,
                    false,
                    Optional.empty(), // Adds the terrain height's y value to the passed in blockpos's y value. (This uses WORLD_SURFACE_WG heightmap which stops at top water too)
                    this.maxDistanceFromCenter); // Maximum limit for how far pieces can spawn from center. You cannot set this bigger than 128 or else pieces gets cutoff.
            if (planned.isEmpty()) {
                return planned;
            }
            // It is turned round the corner of the chunk, so its middle tells how.
            BlockPos center = planned.get().position();
            int side = (center.getX() < blockPos.getX() ? 1 : 0) + (center.getZ() < blockPos.getZ() ? 2 : 0);
            if (looked[side]) {
                continue;
            }
            looked[side] = true;
            Optional<Structure.GenerationStub> suited = this.ifSuited(context, planned.get(), startY);
            if (suited.isPresent()) {
                return suited;
            }
        }
        return Optional.empty();
    }

    /** What is planned, fitted to its land, if the land suits it. */
    private Optional<Structure.GenerationStub> ifSuited(Structure.GenerationContext context, Structure.GenerationStub planned, int startY) {
        // The pieces themselves are only assembled later (lazily), so the checks below are cheap and do not
        // consume any randomness: accepted structures generate exactly as before.
        BlockPos center = planned.position();
        if (!isValidBiome(context, center)
                || isOnOpenWater(context.chunkGenerator(), context.heightAccessor(), context.randomState(), center)
                || (DivineRelicsCommonConfig.NO_WATER_NEARBY_USE.get() && !isFarFromWaterBiomes(context, center.getX(), startY, center.getZ()))) {
            return Optional.empty();
        }
        return this.foundationLayers.isEmpty() && this.maxUnevenness.isEmpty() ? Optional.of(planned) : this.fitToLand(context, planned);
    }

    /** Turns the structure until its lake side looks onto water and the other one leans on land. */
    private Optional<Structure.GenerationStub> onShore(Structure.GenerationContext context, int startY) {
        ShoreUnder shore = new ShoreUnder(context.chunkGenerator(), context.heightAccessor(), context.randomState());
        int most = this.maxUnevenness.orElse(0);
        if (Math.abs(startY - shore.waterLevel()) > most) {
            return Optional.empty();
        }
        int ground = shore.waterLevel();
        BlockPos start = new BlockPos(context.chunkPos().getMinBlockX(), ground, context.chunkPos().getMinBlockZ());
        Set<Rotation> refused = EnumSet.noneOf(Rotation.class);
        for (int turn = 0; turn < TURNS && refused.size() < Rotation.values().length; turn++) {
            Optional<Structure.GenerationStub> planned = JigsawPlacement.addPieces(context, this.startPool, this.startJigsawName, this.size, start, false, Optional.empty(), this.maxDistanceFromCenter);
            if (planned.isEmpty()) {
                return Optional.empty();
            }
            List<StructurePiece> pieces = planned.get().getPiecesBuilder().build().pieces();
            if (pieces.isEmpty() || !(pieces.get(0) instanceof PoolElementStructurePiece first)) {
                return Optional.empty();
            }
            if (refused.contains(first.getRotation())) {
                continue;
            }
            Direction water = first.getRotation().rotate(this.lakeSide.get());
            if (isValidBiome(context, planned.get().position()) && isLandBehindValid(context, first.getBoundingBox(), water, ground)
                    && shore.suits(first.getBoundingBox(), water, most, this.foundationLayers.orElse(0) + 1)) {
                return Optional.of(this.founded(context, planned.get().position(), pieces, ground));
            }
            refused.add(first.getRotation());
        }
        return Optional.empty();
    }

    /** Measures the land under the first piece, refuses it if it is too uneven, and puts the foundation into the ground. */
    private Optional<Structure.GenerationStub> fitToLand(Structure.GenerationContext context, Structure.GenerationStub planned) {
        StructurePiecesBuilder pieces = planned.getPiecesBuilder();
        List<StructurePiece> list = pieces.build().pieces();
        if (list.isEmpty()) {
            return Optional.empty();
        }
        BoundingBox footprint = list.get(0).getBoundingBox();
        if (this.maxUnevenness.isPresent() && !areCornersInValidBiomes(context, footprint, planned.position().getY())) {
            return Optional.empty();
        }
        LandUnder land = LandUnder.measure(context.chunkGenerator(), context.heightAccessor(), context.randomState(), footprint, this.maxUnevenness);
        if (!land.suits(this.maxUnevenness)) {
            return Optional.empty();
        }
        if (this.foundationLayers.isEmpty()) {
            return Optional.of(new Structure.GenerationStub(planned.position(), Either.right(pieces)));
        }
        return Optional.of(this.founded(context, planned.position(), list, land.middle()));
    }

    /** Moves the pieces so that the first layer above the foundation takes the place of the land at this height. */
    private Structure.GenerationStub founded(Structure.GenerationContext context, BlockPos position, List<StructurePiece> pieces, int ground) {
        int up = ground - this.foundationLayers.orElse(0) - pieces.get(0).getBoundingBox().minY();
        StructurePiecesBuilder founded = new StructurePiecesBuilder();
        pieces.forEach(piece -> founded.addPiece(foundedAt(context, piece, up, ground + 1)));
        return new Structure.GenerationStub(position.above(up), Either.right(founded));
    }

    /** The water in front may be any river, lake or sea, but the land behind has to be of an allowed kind. */
    private static boolean isLandBehindValid(Structure.GenerationContext context, BoundingBox footprint, Direction water, int y) {
        int x = water.getStepX() < 0 ? footprint.maxX() : footprint.minX();
        int z = water.getStepZ() < 0 ? footprint.maxZ() : footprint.minZ();
        int otherX = water.getStepX() == 0 ? footprint.maxX() : x;
        int otherZ = water.getStepZ() == 0 ? footprint.maxZ() : z;
        return isValidBiome(context, new BlockPos(x, y, z)) && isValidBiome(context, new BlockPos(otherX, y, otherZ));
    }

    /** The middle alone would let a wide building reach out of its forest onto a beach. */
    private static boolean areCornersInValidBiomes(Structure.GenerationContext context, BoundingBox footprint, int y) {
        return isValidBiome(context, new BlockPos(footprint.minX(), y, footprint.minZ())) && isValidBiome(context, new BlockPos(footprint.minX(), y, footprint.maxZ()))
                && isValidBiome(context, new BlockPos(footprint.maxX(), y, footprint.minZ())) && isValidBiome(context, new BlockPos(footprint.maxX(), y, footprint.maxZ()));
    }

    /** The same piece, so much higher, which knows that the ground ends below {@code groundEnd}. Minecraft takes the lowest layer but one of every piece for it. */
    private static StructurePiece foundedAt(Structure.GenerationContext context, StructurePiece piece, int up, int groundEnd) {
        piece.move(0, up, 0);
        if (!(piece instanceof PoolElementStructurePiece old)) {
            return piece;
        }
        PoolElementStructurePiece founded = new PoolElementStructurePiece(context.structureTemplateManager(), old.getElement(), old.getPosition(),
                groundEnd - old.getBoundingBox().minY(), old.getRotation(), old.getBoundingBox());
        old.getJunctions().forEach(joint -> founded.addJunction(new JigsawJunction(joint.getSourceX(), joint.getSourceGroundY() + up, joint.getSourceZ(),
                joint.getDeltaY(), joint.getDestProjection())));
        return founded;
    }

    /**
     * The same biome test {@code Structure#generate} performs after this method (1.19.3+ does it here as well).
     * Rejecting early lets {@code /locate}, the Dwarven Compass and the structure check skip chunk loads for starts
     * that would be discarded anyway.
     */
    private static boolean isValidBiome(Structure.GenerationContext context, BlockPos pos) {
        Holder<Biome> biome = context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()),
                QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()), context.randomState().sampler());
        return context.validBiome().test(biome);
    }

    /**
     * Rejects starts whose surface pieces would stand in a river, lake or ocean: samples a 3x3 grid of raw noise
     * columns across the start piece and checks whether the topmost block is a fluid.
     */
    private static boolean isOnOpenWater(ChunkGenerator generator, LevelHeightAccessor heightAccessor, RandomState randomState, BlockPos center) {
        for (int dx = -SURFACE_CHECK_RADIUS; dx <= SURFACE_CHECK_RADIUS; dx += SURFACE_CHECK_RADIUS) {
            for (int dz = -SURFACE_CHECK_RADIUS; dz <= SURFACE_CHECK_RADIUS; dz += SURFACE_CHECK_RADIUS) {
                NoiseColumn column = generator.getBaseColumn(center.getX() + dx, center.getZ() + dz, heightAccessor, randomState);
                if (isFluid(column, surfaceY(column, heightAccessor))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Optional stricter check (config "Use NoWaterNearby structure type"): no water biome within the configured
     * distance. Samples a disc at surface height, because further down there are only cave biomes.
     */
    private static boolean isFarFromWaterBiomes(Structure.GenerationContext context, int x, int y, int z) {
        int radius = QuartPos.fromBlock(Math.max(0, DivineRelicsCommonConfig.NO_WATER_NEARBY_DISTANCE.get()));
        int radiusSqr = radius * radius;
        int quartX = QuartPos.fromBlock(x);
        int quartY = QuartPos.fromBlock(y);
        int quartZ = QuartPos.fromBlock(z);
        BiomeSource biomeSource = context.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = context.randomState().sampler();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radiusSqr && isWaterBiome(biomeSource.getNoiseBiome(quartX + dx, quartY, quartZ + dz, sampler))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isWaterBiome(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH)
                || biome.unwrapKey().filter(WATER_BIOME_KEYS::contains).isPresent();
    }

    /** Y of the topmost non-air block, i.e. {@code getFirstOccupiedHeight(WORLD_SURFACE_WG)}. */
    static int surfaceY(NoiseColumn column, LevelHeightAccessor heightAccessor) {
        for (int y = heightAccessor.getMaxBuildHeight() - 1; y >= heightAccessor.getMinBuildHeight(); y--) {
            if (!column.getBlock(y).isAir()) {
                return y;
            }
        }
        return heightAccessor.getMinBuildHeight() - 1;
    }

    static boolean isFluid(NoiseColumn column, int y) {
        return !column.getBlock(y).getFluidState().isEmpty();
    }

    @Override
    public StructureType<?> type() {
        return DRStructures.NO_WATER_NEARBY.get();
    }
}
