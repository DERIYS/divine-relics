package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGrave;
import com.deriys.divinerelics.miniboss.spot.BossSpot;
import com.deriys.divinerelics.progression.crater.BifrostCrystal;
import com.deriys.divinerelics.progression.find.Find;

import com.deriys.divinerelics.gateway.MysticGateway;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class DRBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, DivineRelics.MODID);

    public static final RegistryObject<Block> HACKSILVER_ORE = registerBlock("hacksilver_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(4f).requiresCorrectToolForDrops()), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> DEEPSLATE_HACKSILVER_ORE = registerBlock("deepslate_hacksilver_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(4f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> HACKSILVER_BLOCK = registerBlock("hacksilver_block",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(4f).requiresCorrectToolForDrops().sound(SoundType.METAL)), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> SVARTALFHEIM_STEEL_ORE = registerBlock("svartalfheim_steel_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(6f).requiresCorrectToolForDrops()), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> DEEPSLATE_SVARTALFHEIM_STEEL_ORE = registerBlock("deepslate_svartalfheim_steel_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(6f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> ASGARDIAN_STEEL_ORE = registerBlock("asgardian_steel_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(6f).requiresCorrectToolForDrops()), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> DEEPSLATE_ASGARDIAN_STEEL_ORE = registerBlock("deepslate_asgardian_steel_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(6f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)), DRCreativeTab.MAINTAB);

    public static final RegistryObject<Block> OBSIDIAN_ASGARDIAN_STEEL_ORE = registerBlock("obsidian_asgardian_steel_ore",
            () -> new Block(BlockBehaviour.Properties.of(Material.STONE)
                    .strength(8f).requiresCorrectToolForDrops().sound(SoundType.ANCIENT_DEBRIS)), DRCreativeTab.MAINTAB);

    /** King Hrolf's grave. Only creative players can break it. */
    public static final RegistryObject<Block> HROLF_GRAVE = registerBlock("hrolf_grave",
            () -> new HrolfGrave(BlockBehaviour.Properties.of(Material.STONE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .lightLevel(state -> state.getValue(HrolfGrave.STATE).getLight())), DRCreativeTab.MAINTAB);

    /** Where a boss belongs in its structure. There is no item for it: structures bring it along. */
    public static final RegistryObject<Block> BOSS_SPOT = BLOCKS.register("boss_spot",
            () -> new BossSpot(BlockBehaviour.Properties.of(Material.BARRIER).strength(-1.0F, 3600000.0F).noLootTable().noCollission().noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)));

    /** Something precious in an old place, which everybody may take once. There is no item for it: structures bring it along. */
    public static final RegistryObject<Block> FIND = BLOCKS.register("find",
            () -> new Find(BlockBehaviour.Properties.of(Material.BARRIER).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.GLASS)
                    .isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));

    /** A crystal in the core of an Asgardian meteor. Nobody can mine it: its light has to be endured. */
    public static final RegistryObject<Block> BIFROST_CRYSTAL = BLOCKS.register("bifrost_crystal",
            () -> new BifrostCrystal(BlockBehaviour.Properties.of(Material.BARRIER).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.AMETHYST_CLUSTER)
                    .lightLevel(state -> state.getValue(BifrostCrystal.STATE).getLight()).isValidSpawn((state, level, pos, type) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));

    /** A Mystic Gateway, broken at first. Only creative players can break it. */
    public static final RegistryObject<Block> MYSTIC_GATEWAY = registerBlock("mystic_gateway",
            () -> new MysticGateway(BlockBehaviour.Properties.of(Material.STONE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .lightLevel(state -> state.getValue(MysticGateway.STATE).getLight())), DRCreativeTab.MAINTAB);

    private static <T extends Block> RegistryObject<T> registerBlock(String name, Supplier<T> block, CreativeModeTab tab) {
        RegistryObject<T> toReturn = BLOCKS.register(name, block);
        registerBlockItem(name, toReturn, tab);
        return toReturn;
    }

    private static <T extends Block> RegistryObject<Item> registerBlockItem(String name, RegistryObject<T> block,
                                                                            CreativeModeTab tab) {
        return DRItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().tab(tab)));
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
