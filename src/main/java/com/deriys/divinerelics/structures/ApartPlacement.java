package com.deriys.divinerelics.structures;

import com.deriys.divinerelics.init.DRStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.RegistryFileCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.List;
import java.util.Optional;

/**
 * Spreads structures like Minecraft's "random_spread" does, but keeps so many chunks away from any number of other kinds. Minecraft itself knows only
 * one. None of the others may keep away from this one in turn: they would ask each other for ever. All sets in "apart_from" have to exist. Besides them
 * only the salt, the spacing, the separation and Minecraft's own "exclusion_zone" count, which keeps one more set away by another distance: "frequency", "locate_offset" and
 * "spread_type" are not read.
 */
public class ApartPlacement extends RandomSpreadStructurePlacement {
    public static final Codec<ApartPlacement> CODEC = RecordCodecBuilder.<ApartPlacement>mapCodec(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(placement -> placement.salt()),
            Codec.intRange(0, 4096).fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(RandomSpreadStructurePlacement::separation),
            RegistryFileCodec.create(Registry.STRUCTURE_SET_REGISTRY, StructureSet.DIRECT_CODEC, false).listOf().fieldOf("apart_from").forGetter(placement -> placement.others),
            Codec.intRange(1, 16).fieldOf("apart_by").forGetter(placement -> placement.chunks),
            ExclusionZone.CODEC.optionalFieldOf("exclusion_zone").forGetter(placement -> placement.exclusionZone())
    ).apply(instance, ApartPlacement::new)).flatXmap(ApartPlacement::check, DataResult::success).codec();

    private final List<Holder<StructureSet>> others;
    private final int chunks;

    private ApartPlacement(int salt, int spacing, int separation, List<Holder<StructureSet>> others, int chunks, Optional<ExclusionZone> oneMore) {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, salt, oneMore, spacing, separation, RandomSpreadType.LINEAR);
        this.others = others;
        this.chunks = chunks;
    }

    private static DataResult<ApartPlacement> check(ApartPlacement placement) {
        return placement.spacing() > placement.separation() ? DataResult.success(placement) : DataResult.error("Spacing has to be larger than separation");
    }

    @Override
    public boolean isStructureChunk(ChunkGenerator generator, RandomState random, long seed, int x, int z) {
        return super.isStructureChunk(generator, random, seed, x, z)
                && this.others.stream().noneMatch(other -> generator.hasStructureChunkInRange(other, random, seed, x, z, this.chunks));
    }

    @Override
    public StructurePlacementType<?> type() {
        return DRStructures.APART.get();
    }
}
