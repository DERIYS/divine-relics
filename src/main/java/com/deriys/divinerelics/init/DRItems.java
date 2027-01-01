package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.gateway.YggdrasilSeed;
import com.deriys.divinerelics.items.*;
import com.deriys.divinerelics.progression.BossKind;
import com.deriys.divinerelics.progression.Gathering;
import com.deriys.divinerelics.progression.MuteFork;
import com.deriys.divinerelics.progression.RingPlace;
import com.deriys.divinerelics.progression.SkofnungHilt;
import com.deriys.divinerelics.progression.Treasure;
import com.deriys.divinerelics.progression.map.DwarvenMap;
import com.deriys.divinerelics.progression.reward.ValkyrieWings;
import com.deriys.divinerelics.runic.RuneStone;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DRItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DivineRelics.MODID);

    public static final RegistryObject<Item> MOTOSIGNIR = ITEMS.register("motosignir",
            () -> new Motosignir(new Item.Properties().fireResistant().stacksTo(1).tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> HEIMDALL_GAUNTLET = ITEMS.register("heimdall_gauntlet",
            () -> new HeimdallGauntlet(new Item.Properties().fireResistant().stacksTo(1).tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> DRAUPNIR_RING = ITEMS.register("draupnir_ring",
            () -> new Treasure(new Item.Properties().stacksTo(1).tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> DRAUPNIR_SPEAR_BASE = ITEMS.register("draupnir_spear_base",
            () -> new Treasure(new Item.Properties().stacksTo(1).tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> DRAUPNIR_SPEAR = ITEMS.register("draupnir_spear",
            () -> new DraupnirSpear(DRTiers.DRAUPNIR, 0, 0, new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> THROWN_DRAUPNIR_SPEAR = ITEMS.register("thrown_draupnir_spear_item",
            () -> new Item(new Item.Properties())); // for stuck spears rendering

    public static final RegistryObject<Item> MJOLNIR_HANDLE = ITEMS.register("mjolnir_handle",
            () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB).stacksTo(1)));
    public static final RegistryObject<Item> MJOLNIR_HEAD = ITEMS.register("mjolnir_head",
            () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB).stacksTo(1)));
    public static final RegistryObject<Item> MJOLNIR = ITEMS.register("mjolnir",
            () -> new Mjolnir(DRTiers.MJOLNIR, 0, 0, new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> GUARDIAN_SHIELD = ITEMS.register("guardian_shield",
            () -> new GuardianShield(new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> YGGDRASIL_BRANCH = ITEMS.register("yggdrasil_branch",
            () -> new YggdrasilBranch(new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> LEVIATHAN_HEAD = ITEMS.register("leviathan_head",
            () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> FROZEN_FLAME = ITEMS.register("frozen_flame",
            () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> LEVIATHAN_AXE = ITEMS.register("leviathan_axe",
            () -> new LeviathanAxe(DRTiers.LEVIATHAN, 0, 0, new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> BLADES_OF_CHAOS = ITEMS.register("blades_of_chaos",
            () -> new BladesOfChaos(DRTiers.CHAOS, 0, 0, new Item.Properties().stacksTo(1).fireResistant().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> DIVINE_MEAD = ITEMS.register("divine_mead",
            () -> new DivineMead(new Item.Properties().tab(DRCreativeTab.MAINTAB).stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> HACKSILVER = ITEMS.register("hacksilver",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> COMPRESSED_HACKSILVER = ITEMS.register("compressed_hacksilver",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> HACKSILVER_INGOT = ITEMS.register("hacksilver_ingot",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_NUGGET = ITEMS.register("svartalfheim_steel_nugget",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> RAW_SVARTALFHEIM_STEEL = ITEMS.register("raw_svartalfheim_steel",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_INGOT = ITEMS.register("svartalfheim_steel_ingot",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_SWORD = ITEMS.register("svartalfheim_steel_sword",
            () -> new SwordItem(DRTiers.SVARTALFHEIM_STEEL_TIER, 2, -2.2f, new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_SHOVEL = ITEMS.register("svartalfheim_steel_shovel",
            () -> new ShovelItem(DRTiers.SVARTALFHEIM_STEEL_TIER, 1.5F, -3.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_PICKAXE = ITEMS.register("svartalfheim_steel_pickaxe",
            () -> new PickaxeItem(DRTiers.SVARTALFHEIM_STEEL_TIER, 1, -2.8f, new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_AXE = ITEMS.register("svartalfheim_steel_axe",
            () -> new AxeItem(DRTiers.SVARTALFHEIM_STEEL_TIER, 4.0F, -3.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> SVARTALFHEIM_STEEL_HOE = ITEMS.register("svartalfheim_steel_hoe",
            () -> new HoeItem(DRTiers.SVARTALFHEIM_STEEL_TIER, -4, 0.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> ASGARDIAN_STEEL_NUGGET = ITEMS.register("asgardian_steel_nugget",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> RAW_ASGARDIAN_STEEL = ITEMS.register("raw_asgardian_steel",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_INGOT = ITEMS.register("asgardian_steel_ingot",
            () -> new Item(new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_SWORD = ITEMS.register("asgardian_steel_sword",
            () -> new SwordItem(DRTiers.ASGARDIAN_STEEL_TIER, 3, -2.4f, new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_SHOVEL = ITEMS.register("asgardian_steel_shovel",
            () -> new ShovelItem(DRTiers.ASGARDIAN_STEEL_TIER, 2.5F, -3.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_PICKAXE = ITEMS.register("asgardian_steel_pickaxe",
            () -> new PickaxeItem(DRTiers.ASGARDIAN_STEEL_TIER, 2, -2.3f, new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_AXE = ITEMS.register("asgardian_steel_axe",
            () -> new AxeItem(DRTiers.ASGARDIAN_STEEL_TIER, 5.0F, -3.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ASGARDIAN_STEEL_HOE = ITEMS.register("asgardian_steel_hoe",
            () -> new HoeItem(DRTiers.ASGARDIAN_STEEL_TIER, -4, 0.0f, new Item.Properties().tab(DRCreativeTab.MAINTAB).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> PERFECT_ASGARDIAN_STEEL_INGOT = ITEMS.register("perfect_asgardian_steel_ingot",
            () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> DWARVEN_COMPASS = ITEMS.register("dwarven_compass",
            () -> new DwarvenCompass(new Item.Properties().tab(DRCreativeTab.MAINTAB).stacksTo(1)));

    public static final RegistryObject<Item> THOR_FIGHT_MUSIC_DISC = ITEMS.register("thor_fight_music_disc",
            () -> new RecordItem(6, DRSounds.THOR_FIGHT_MUSIC, new Item.Properties().tab(CreativeModeTab.TAB_MISC).stacksTo(1).rarity(Rarity.RARE), 4013));

    public static final RegistryObject<Item> HARMONY_MUSIC_DISK = ITEMS.register("harmony_music_disc",
            () -> new RecordItem(6, DRSounds.HARMONY, new Item.Properties().tab(CreativeModeTab.TAB_MISC).stacksTo(1).rarity(Rarity.RARE), 3760));

    public static final RegistryObject<Item> SCAPE_THEME_MUSIC_DISK = ITEMS.register("scape_theme_music_disc",
            () -> new RecordItem(6, DRSounds.SCAPE_THEME, new Item.Properties().tab(CreativeModeTab.TAB_MISC).stacksTo(1).rarity(Rarity.RARE), 3920));

    public static final RegistryObject<Item> DRAUGR_SPAWN_EGG = ITEMS.register("draugr_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.DRAUGR, 0x77341A, 0xFA3F00, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> HEL_WALKER_SPAWN_EGG = ITEMS.register("hel_walker_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.HEL_WALKER, 0x537196, 0x5dceff, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> HATEFUL_SPAWN_EGG = ITEMS.register("hateful_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.HATEFUL, 0x3E2F2B, 0xFF7A1F, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> TRAVELLER_SPAWN_EGG = ITEMS.register("traveller_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.TRAVELLER, 0x2E7068, 0xB28E4C, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> FROST_ANCIENT_SPAWN_EGG = ITEMS.register("frost_ancient_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.FROST_ANCIENT, 0x35566B, 0x9FE8FF, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> DREKI_SPAWN_EGG = ITEMS.register("dreki_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.DREKI, 0x3B3547, 0xB5402E, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> SIGRUN_SPAWN_EGG = ITEMS.register("sigrun_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.SIGRUN, 0xD9B45A, 0xFFF1C2, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> HROLF_SPAWN_EGG = ITEMS.register("hrolf_spawn_egg",
            () -> new ForgeSpawnEggItem(DREntityTypes.HROLF, 0x5A1F1C, 0x35D07F, new Item.Properties().tab(CreativeModeTab.TAB_MISC)));

    /** What is left of King Hrolf's sword: the key to his grave. */
    public static final RegistryObject<Item> SKOFNUNG_HILT = ITEMS.register("skofnung_hilt",
            () -> new SkofnungHilt(new Item.Properties().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB)));

    /** What the Mystic Gateways answer to. */
    public static final RegistryObject<Item> YGGDRASIL_SEED = ITEMS.register("yggdrasil_seed",
            () -> new YggdrasilSeed(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB)));

    // What the mini bosses carry: pieces of the hearts of four relics, and the hearts that the dwarves make of them.
    public static final RegistryObject<Item> FROZEN_FLAME_SHARD = treasure("frozen_flame_shard");
    public static final RegistryObject<Item> CHAOS_FLAME_EMBER = treasure("chaos_flame_ember");
    public static final RegistryObject<Item> TRAVELLER_PLATE = treasure("traveller_plate");
    public static final RegistryObject<Item> WORLD_TREE_SPLINTER = treasure("world_tree_splinter");
    public static final RegistryObject<Item> CHAOS_FLAME = treasure("chaos_flame");
    public static final RegistryObject<Item> TRAVELLER_BREASTPLATE = treasure("traveller_breastplate");
    public static final RegistryObject<Item> WORLD_TREE_HEARTWOOD = treasure("world_tree_heartwood");

    // Their second pieces, which lie in old places.
    public static final RegistryObject<Item> CHAOS_CHAINS = treasure("chaos_chains");
    public static final RegistryObject<Item> CRACKED_SHIELD = treasure("cracked_shield");
    public static final RegistryObject<Item> URD_CLAY = treasure("urd_clay");

    // What Thor wants to see before he comes, and what he leaves.
    public static final RegistryObject<Item> FROST_ANCIENT_CORE = treasure("frost_ancient_core");
    public static final RegistryObject<Item> HATEFUL_SKULL = treasure("hateful_skull");
    public static final RegistryObject<Item> TRAVELLER_HELM = treasure("traveller_helm");
    public static final RegistryObject<Item> DREKI_FANG = treasure("dreki_fang");
    public static final RegistryObject<Item> BIFROST_SPARK = treasure("bifrost_spark");
    /** One piece of the seed lies in each kind of place of the mini bosses. */
    public static final RegistryObject<Item> YGGDRASIL_SEED_PIECE = ITEMS.register("yggdrasil_seed_piece",
            () -> new Gathering(new Item.Properties().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB), BossKind.values().length));

    // What the great bosses leave.
    public static final RegistryObject<Item> VALKYRIE_WINGS = ITEMS.register("valkyrie_wings",
            () -> new ValkyrieWings(new Item.Properties().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB)));
    public static final RegistryObject<Item> BERSERKERS_WRATH = ITEMS.register("berserkers_wrath",
            () -> new Treasure(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB)));

    public static final RegistryObject<Item> BIFROST_CRYSTAL = treasure("bifrost_crystal");
    public static final RegistryObject<Item> DWARVEN_MAP = ITEMS.register("dwarven_map", () -> new DwarvenMap(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MUTE_FORK = ITEMS.register("mute_fork",
            () -> new MuteFork(new Item.Properties().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB)));
    /** The eight rings that have dripped from Draupnir, see {@link RingPlace}. */
    public static final RegistryObject<Item> DRAUPNIR_RINGS = ITEMS.register("draupnir_rings",
            () -> new Gathering(new Item.Properties().rarity(Rarity.EPIC).tab(DRCreativeTab.MAINTAB), RingPlace.values().length));

    /** One item for all runic attacks: which one it is stands in the stone. */
    public static final RegistryObject<Item> RUNE_STONE = ITEMS.register("rune_stone",
            () -> new RuneStone(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).tab(DRCreativeTab.MAINTAB)));

    private static RegistryObject<Item> treasure(String name) {
        return ITEMS.register(name, () -> new Treasure(new Item.Properties().tab(DRCreativeTab.MAINTAB)));
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
