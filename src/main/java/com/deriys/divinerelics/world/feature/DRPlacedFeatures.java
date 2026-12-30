package com.deriys.divinerelics.world.feature;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import net.minecraft.core.Registry;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.placement.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public class DRPlacedFeatures {
    public static final DeferredRegister<PlacedFeature> PLACED_FEATURES =
            DeferredRegister.create(Registry.PLACED_FEATURE_REGISTRY, DivineRelics.MODID);

    public static final RegistryObject<PlacedFeature> HACKSILVER_ORE_PLACED = PLACED_FEATURES.register("hacksilver_ore_placed",
            () -> new PlacedFeature(DRConfiguredFeatures.HACKSILVER_ORE.getHolder().get(),
                    commonOrePlacement(DivineRelicsCommonConfig.HACKSILVER_ORE_VEINS_PER_CHUNK.get(),
                            HeightRangePlacement.triangle(VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80)))));

    public static final RegistryObject<PlacedFeature> SVARTALFHEIM_STEEL_ORE_PLACED = PLACED_FEATURES.register("svartalfheim_steel_ore_placed",
            () -> new PlacedFeature(DRConfiguredFeatures.SVARTALFHEIM_STEEL_ORE.getHolder().get(),
                    rareOrePlacement(DivineRelicsCommonConfig.SVARTALFHEIM_STEEL_ORE_VEINS_PER_CHUNK.get(),
                            HeightRangePlacement.triangle(VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80)))));

    public static final RegistryObject<PlacedFeature> ASGARDIAN_STEEL_ORE_PLACED = PLACED_FEATURES.register("asgardian_steel_ore_placed",
            () -> new PlacedFeature(DRConfiguredFeatures.ASGARDIAN_STEEL_ORE.getHolder().get(),
                    rareOrePlacement(DivineRelicsCommonConfig.ASGARDIAN_STEEL_ORE_VEINS_PER_CHUNK.get(),
                            HeightRangePlacement.triangle(VerticalAnchor.aboveBottom(-80), VerticalAnchor.aboveBottom(80)))));

    public static List<PlacementModifier> orePlacement(PlacementModifier howOften, PlacementModifier height) {
        return List.of(howOften, InSquarePlacement.spread(), height, BiomeFilter.biome());
    }

    public static List<PlacementModifier> commonOrePlacement(int veinsPerChunk, PlacementModifier height) {
        return orePlacement(CountPlacement.of(veinsPerChunk), height);
    }

    public static List<PlacementModifier> rareOrePlacement(int chunksPerVein, PlacementModifier height) {
        return orePlacement(RarityFilter.onAverageOnceEvery(chunksPerVein), height);
    }

    public static void register(IEventBus eventBus) {
        PLACED_FEATURES.register(eventBus);
    }
}
