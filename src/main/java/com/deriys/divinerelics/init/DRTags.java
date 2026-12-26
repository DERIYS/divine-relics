package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class DRTags {
    public static class Blocks {
        public static final TagKey<Block> NEEDS_SVARTALFHEIM_STEEL_TOOL
                = tag("needs_svartalfheim_steel_tool");

        public static final TagKey<Block> NEEDS_ASGARDIAN_STEEL_TOOL
                = tag("needs_asgardian_steel_tool");

        /**
         * Blocks only the legendary weapons could mine. Intentionally empty (there is no tag file): the weapons rank above
         * netherite, and every tier below a rank is refused the blocks in that rank's tag.
         */
        public static final TagKey<Block> NEEDS_RELIC_WEAPON
                = tag("needs_relic_weapon");

        private static TagKey<Block> tag(String name) {
            return BlockTags.create(new ResourceLocation(DivineRelics.MODID, name));
        }

        private static TagKey<Block> forgeTag(String name) {
            return BlockTags.create(new ResourceLocation("forge", name));
        }
    }

    public static class EntityTypes {
        /** Fire hurts them more: the Blades of Chaos do more damage to them. */
        public static final TagKey<EntityType<?>> CREATURES_OF_ICE = tag("creatures_of_ice");
        /** The chain of the Blades of Chaos pulls the player to them, however small they are. What is large and heavy counts anyway. */
        public static final TagKey<EntityType<?>> TOO_HEAVY_TO_PULL = tag("too_heavy_to_pull");

        private static TagKey<EntityType<?>> tag(String name) {
            return TagKey.create(Registry.ENTITY_TYPE_REGISTRY, new ResourceLocation(DivineRelics.MODID, name));
        }
    }

    public static class Items {
        public static final TagKey<Item> CANT_BE_DESTROYED_BY_LIGHTNING
                = tag("cant_be_destroyed_by_lightning");

        private static TagKey<Item> tag(String name) {
            return ItemTags.create(new ResourceLocation(DivineRelics.MODID, name));
        }

        private static TagKey<Item> forgeTag(String name) {
            return ItemTags.create(new ResourceLocation("forge", name));
        }
    }
}
