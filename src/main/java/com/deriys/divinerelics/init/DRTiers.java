package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.TierSortingRegistry;

import java.util.List;

public class DRTiers {
    public static final Tier ASGARDIAN_STEEL_TIER = TierSortingRegistry.registerTier(
            new ForgeTier(4, 3000, 9.0f, 6f, 20,
                    DRTags.Blocks.NEEDS_ASGARDIAN_STEEL_TOOL, () -> Ingredient.of(DRItems.ASGARDIAN_STEEL_INGOT.get())),
            new ResourceLocation(DivineRelics.MODID, "asgardian_steel"), List.of(Tiers.NETHERITE), List.of());

    public static final Tier SVARTALFHEIM_STEEL_TIER = TierSortingRegistry.registerTier(
            new ForgeTier(5, 2200, 10.0f, 4f, 15,
                    DRTags.Blocks.NEEDS_SVARTALFHEIM_STEEL_TOOL, () -> Ingredient.of(DRItems.SVARTALFHEIM_STEEL_INGOT.get())),
            new ResourceLocation(DivineRelics.MODID, "svartalfheim_steel"), List.of(DRTiers.ASGARDIAN_STEEL_TIER), List.of());

    public static final Tier DRAUPNIR = weapon("draupnir", 5f);
    public static final Tier MJOLNIR = weapon("mjolnir", 4f);
    public static final Tier LEVIATHAN = weapon("leviathan", 4f);
    public static final Tier CHAOS = weapon("chaos", 4f);

    /**
     * What a relic weapon is made of. It must not use Forge's "needs netherite tool" tag: these rank above netherite, so that tag would tell the game that
     * netherite pickaxes are too weak for it, and other mods' netherite-level blocks would drop nothing.
     */
    private static Tier weapon(String name, float attackDamageBonus) {
        return TierSortingRegistry.registerTier(
                new ForgeTier(5, 0, 9f, attackDamageBonus, 35,
                        DRTags.Blocks.NEEDS_RELIC_WEAPON, () -> Ingredient.of(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get())),
                new ResourceLocation(DivineRelics.MODID, name), List.of(DRTiers.SVARTALFHEIM_STEEL_TIER), List.of());
    }
}
