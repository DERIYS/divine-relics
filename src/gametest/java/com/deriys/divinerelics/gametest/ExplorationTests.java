package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Gathering;
import com.deriys.divinerelics.progression.find.FindEntity;
import com.deriys.divinerelics.structures.StructureLocator;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Finding things and making progress: the guidebook, advancements, the Dwarven Compass, the structures in the world, world
 * creation and the music discs.
 * <p>
 * The world of the arenas is flat and has no structures of the mod. Tests that need them send their player to an "explorer
 * world": a normal Minecraft overworld with a fixed seed, made only for these tests next to the test world.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ExplorationTests {
    private static final String SHOP = "brok_and_sindri_shop";
    private static final String MINES = "dwarven_mines";
    private static final String CRATER = "asgardian_crater";
    private static final List<String> STRUCTURES = List.of(SHOP, MINES, CRATER, "tavern", "kratos_temple", "ice_statues", "traveller_ruins", "hateful_hole", "frost_ancient_ring", "dreki_den", "hrolf_grave");
    /** The places of the mini bosses in the wild, and who sleeps there. */
    private static final Map<String, String> WILD_PLACES = Map.of("hateful_hole", "hateful", "frost_ancient_ring", "frost_ancient", "dreki_den", "dreki");

    // ---------------------------------------------------------------- the guidebook

    /**
     * WHAT: A new player finds the guidebook in the inventory, exactly one. Joining again or dying does not bring another one.
     * WHY: EX-1 (Changes, Text).
     * HOW: A player joins for the first time, reconnects, dies and respawns; the guidebooks they carry are counted each time.
     *      A second newcomer must get a book of their own.
     */
    @GameTest(template = Arena.SMALL, batch = "exploration")
    public static void guidebook_isGivenToNewPlayersOnce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer newcomer = arena.player("newcomer", 0, 0, 0);
        arena.after(10, () -> {
            arena.expect(guidebooks(newcomer) == 1, "A new player should have one guidebook but has " + guidebooks(newcomer));
            TestPlayer again = newcomer.reconnect();
            arena.after(10, () -> {
                arena.expect(guidebooks(again) == 1, "After joining again the player should still have one guidebook but has " + guidebooks(again));
                again.hurt(DamageSource.OUT_OF_WORLD, 1000);
                TestPlayer reborn = again.respawn(arena.at(4, 0, 4));
                TestPlayer second = arena.player("second", -4, 0, -4);
                arena.after(10, () -> {
                    arena.expect(guidebooks(reborn) == 0, "The book is a one-time gift, but after dying the player got " + guidebooks(reborn) + " more");
                    arena.expect(guidebooks(second) == 1, "Another new player should get a guidebook too but has " + guidebooks(second));
                    arena.succeed();
                });
            });
        });
    }

    // ---------------------------------------------------------------- advancements

    /**
     * WHAT: Getting an item grants the advancement whose text describes it, and no other.
     * WHY: EX-3 (Text: the descriptions of the advancements, for example "Acquire Hacksilver").
     * HOW: One new player per item gets only that item. A moment later exactly the matching advancement of the mod must be done,
     *      apart from "Divine Relics", which everyone gets at the start.
     */
    @GameTest(template = Arena.SMALL, batch = "exploration", timeoutTicks = 400)
    public static void advancements_areGrantedForTheirItems(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<String[]> cases = new ArrayList<>(List.of(
                new String[]{"hacksilver", "Who chopped it?"},
                new String[]{"svartalfheim_steel_nugget", "Dwarven Remnants"},
                new String[]{"asgardian_steel_nugget", "Why so little?"},
                new String[]{"asgardian_steel_ingot", "The Gold of the Aesir"},
                new String[]{"divine_mead", "The Drink of the Worthy"},
                new String[]{"frozen_flame_shard", "A Piece of the Heart"},
                new String[]{"world_tree_splinter", "A Piece of the Heart"},
                new String[]{"urd_clay", "Finders, Keepers"},
                new String[]{"rune_stone", "Written in Stone"},
                new String[]{"mjolnir", "The Hammer of Thor"},
                new String[]{"leviathan_axe", "The Frostbound Fury"},
                new String[]{"draupnir_spear", "Lethal Reproduction"},
                new String[]{"guardian_shield", "Shield that guards the realm of men"},
                new String[]{"heimdall_gauntlet", "His favourite toy"},
                new String[]{"motosignir", "Don't show this to the Wall of Asgard"},
                new String[]{"yggdrasil_branch", "One Branch to unite them all..."}));
        for (String kind : List.of("sword", "pickaxe", "axe", "shovel", "hoe")) {
            cases.add(new String[]{"svartalfheim_steel_" + kind, "Wow... Dwarfes really knew their stuff"});
            cases.add(new String[]{"asgardian_steel_" + kind, "It's sharp!"});
        }
        for (int i = 0; i < cases.size(); i++) {
            String item = cases.get(i)[0];
            String advancement = cases.get(i)[1];
            arena.after(1 + 6 * i, () -> {
                TestPlayer finder = arena.player("finder", 0, 0, 0);
                arena.after(2, () -> {
                    arena.expect(advancements(finder).equals(Set.of("Divine Relics")), "A new player should only have the first advancement but has " + advancements(finder));
                    finder.getInventory().add(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("divinerelics", item))));
                    arena.after(3, () -> {
                        arena.expect(advancements(finder).equals(Set.of("Divine Relics", advancement)),
                                "Getting " + item + " should grant \"" + advancement + "\", but the player now has " + advancements(finder));
                        finder.leave();
                    });
                });
            });
        }
        arena.after(10 + 6 * cases.size(), arena::succeed);
    }

    /**
     * WHAT: "Obtain Asgardian Steel" is about the nuggets that ore gives. Raw Asgardian Steel alone does not count.
     * WHY: EX-9 (Decision).
     * HOW: A new player gets raw steel: no new advancement. Then a nugget: now it must be granted.
     */
    @GameTest(template = Arena.SMALL, batch = "exploration")
    public static void advancements_rawAsgardianSteelDoesNotCount(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer finder = arena.player("finder", 0, 0, 0);
        arena.after(2, () -> {
            finder.getInventory().add(new ItemStack(DRItems.RAW_ASGARDIAN_STEEL.get()));
            arena.after(3, () -> {
                arena.expect(advancements(finder).equals(Set.of("Divine Relics")), "Raw steel should not grant anything, but the player has " + advancements(finder));
                finder.getInventory().add(new ItemStack(DRItems.ASGARDIAN_STEEL_NUGGET.get()));
                arena.after(3, () -> {
                    arena.expect(advancements(finder).contains("Why so little?"), "A nugget should grant \"Why so little?\"");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Entering a Brok and Sindri Shop, the Dwarven Mines or an Asgardian Crater grants the advancement for finding it.
     * WHY: EX-3 (Text: "Find Brok and Sindri Shop", "Find Ancient Dwarven Mines", "Find Asgardian Crater").
     * HOW: In the explorer world a player floats high above each of the three places for more than a second, which must not count,
     *      and is then put inside for as long. (Once a second the game looks where its players are.)
     */
    @GameTest(template = Arena.SMALL, batch = "explorerWorld", timeoutTicks = 6000)
    public static void advancements_areGrantedForFoundPlaces(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        TestPlayer scout = arena.player("scout", 0, 0, 0);
        scout.setNoGravity(true);
        scout.getAbilities().invulnerable = true;
        visit(arena, world, scout, new ArrayList<>(List.of(
                new String[]{SHOP, "Huldra Brothers"}, new String[]{MINES, "Mines of Dwarvia"}, new String[]{CRATER, "Echoes of Asgard"})));
    }

    private static void visit(Arena arena, ServerLevel world, TestPlayer scout, List<String[]> places) {
        if (places.isEmpty()) {
            arena.succeed();
            return;
        }
        String[] place = places.remove(0);
        Site site = ExplorerWorld.nearest(world, place[0], Vec3.ZERO);
        whenLoaded(arena, world, site.box(), () -> {
            // Inside means inside one of the rooms, not just somewhere between them.
            Vec3 inside = Vec3.atCenterOf(site.start().getPieces().get(0).getBoundingBox().getCenter());
            scout.travelTo(world, new Vec3(inside.x, 300, inside.z));
            arena.after(25, () -> {
                arena.expect(!advancements(scout).contains(place[1]), "Floating high above should not count as finding the " + place[0]);
                scout.travelTo(world, inside);
                arena.after(25, () -> {
                    arena.expect(advancements(scout).contains(place[1]), "Being in the " + place[0] + " should grant \"" + place[1] + "\", but the player only has " + advancements(scout));
                    visit(arena, world, scout, places);
                });
            });
        });
    }

    // ---------------------------------------------------------------- the Dwarven Compass

    /**
     * WHAT: The Dwarven Compass tells the distance to the nearest Brok and Sindri Shop and, after shift + right-click, to the
     *       nearest Dwarven Mines. The game keeps running smoothly while it searches.
     * WHY: EX-4 (Guide, Text), EX-5 (no freezing).
     * HOW: A player in the explorer world uses the compass, at a place where one shop is about 850 blocks away and another one
     *      about 1850. The test works out by itself where the nearest shop and mines are (it checks every possible place around)
     *      and compares the distances. They may differ by 40 blocks, because the places are that big and it is not defined which
     *      part of them the compass means. No tick may take longer than one second meanwhile. Then the player goes to the mines
     *      and asks again.
     */
    @GameTest(template = Arena.SMALL, batch = "compassInExplorerWorld", timeoutTicks = 6000)
    public static void compass_findsTheNearestShopAndMines(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        TestPlayer traveller = arena.player("traveller", 0, 0, 0);
        traveller.setNoGravity(true);
        traveller.getAbilities().invulnerable = true;
        Vec3 start = new Vec3(0, 200, -700);
        double shop = ExplorerWorld.nearest(world, SHOP, start).distanceTo(start);
        Site mines = ExplorerWorld.nearest(world, MINES, start);
        double wayToTheMines = mines.distanceTo(start);
        long[] longestTick = keepNormalSpeed(arena);
        // The world has to be there before the player: the game stands still while it makes the place somebody is sent to.
        whenLoaded(arena, world, around(start, 80), () -> {
            traveller.travelTo(world, start);
            traveller.hold(ForgeRegistries.ITEMS.getValue(new ResourceLocation("divinerelics", "dwarven_compass")));
            longestTick[0] = 0;
            traveller.rightClick();
            arena.when(() -> toldDistance(traveller, "Shop") >= 0, () -> {
                arena.expectNear(toldDistance(traveller, "Shop"), shop, 40, "The distance to the nearest Brok and Sindri Shop");
                traveller.setShiftKeyDown(true);
                traveller.rightClick();
                traveller.setShiftKeyDown(false);
                arena.when(() -> toldDistance(traveller, "Mines") >= 0, () -> {
                    arena.expectNear(toldDistance(traveller, "Mines"), wayToTheMines, 40, "The distance to the nearest Dwarven Mines");
                    arena.expect(longestTick[0] < 1000, "The game should keep running while the compass searches, but stood still for " + longestTick[0] + " ms");
                    Vec3 aboveTheMines = mines.centre().add(0, 100, 0);
                    whenLoaded(arena, world, around(aboveTheMines, 16), () -> {
                        traveller.travelTo(world, aboveTheMines);
                        traveller.clearMailbox();
                        traveller.rightClick();
                        arena.when(() -> toldDistance(traveller, "Mines") >= 0, () -> {
                            arena.expectNear(toldDistance(traveller, "Mines"), 0, 40, "The distance to the Dwarven Mines when the player is right above them");
                            arena.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * WHAT: The dwarves' maps find the places of the bosses, which share one set of rules, and a place the player knows is left out. The game keeps running smoothly meanwhile.
     * WHY: WR-26, EX-5.
     * HOW: In the explorer world each kind of boss place is searched twice, the second time without the first result. Where one was found the world itself has to say that it will build it there, and the two
     *      results must be different ones. No tick may take longer than one second while the search is on.
     */
    @GameTest(template = Arena.SMALL, batch = "mapsInExplorerWorld", timeoutTicks = 6000)
    public static void maps_findThePlacesOfTheBosses(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        long[] longestTick = keepNormalSpeed(arena);
        Map<String, List<BlockPos>> found = new HashMap<>();
        arena.after(10, () -> { // opening the world has taken its time as well
            longestTick[0] = 0;
            for (String kind : List.of("frost_ancient_ring", "hateful_hole", "traveller_ruins", "dreki_den")) {
                ResourceLocation id = new ResourceLocation("divinerelics", kind);
                whenSearched(arena, StructureLocator.submit(world, id, BlockPos.ZERO, 30, List.of()), first ->
                        whenSearched(arena, StructureLocator.submit(world, id, BlockPos.ZERO, 30, List.of(first)), second -> found.put(kind, List.of(first, second))));
            }
        });
        arena.when(() -> found.size() == 4, () -> {
            arena.expect(longestTick[0] < 1000, "The game stood still for " + longestTick[0] + " ms");
            found.forEach((kind, places) -> {
                arena.expect(!places.get(0).closerThan(places.get(1), 96.0D), "The place of " + kind + " that was to be left out was found again");
                Structure structure = world.registryAccess().registryOrThrow(Registry.STRUCTURE_REGISTRY).get(new ResourceLocation("divinerelics", kind));
                for (BlockPos place : places) { // from here on the test itself makes parts of the world, and that takes its time
                    StructureStart start = world.getChunk(place.getX() >> 4, place.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                    arena.expect(start != null && start.isValid(), "At " + place + " there will be no " + kind);
                }
            });
            arena.succeed();
        });
    }

    private static void whenSearched(Arena arena, long ticket, Consumer<BlockPos> then) {
        StructureLocator.Result[] result = {null};
        arena.when(() -> {
            StructureLocator.Result now = StructureLocator.poll(ticket);
            result[0] = now.status() == StructureLocator.Status.PENDING ? null : now;
            return result[0] != null;
        }, () -> {
            arena.expect(result[0].status() == StructureLocator.Status.FOUND, "The search ended with " + result[0].status());
            then.accept(result[0].pos());
        });
    }

    /** The part of the world this many blocks around a position. */
    private static BoundingBox around(Vec3 middle, int blocks) {
        return new BoundingBox(new BlockPos(middle)).inflatedBy(blocks);
    }

    /**
     * WHAT: Where there is nothing to find, the compass says so. It neither names a distance nor freezes the game.
     * WHY: EX-5 (Text: "Could not find the structure.", Changes).
     * HOW: A player uses the compass in the flat test world, which has no shops and no mines, for both kinds of places. Within a
     *      minute the message must come each time, and no tick may take longer than one second.
     */
    @GameTest(template = Arena.SMALL, batch = "compassInFlatWorld", timeoutTicks = 2400)
    public static void compass_saysWhenNothingIsFound(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer traveller = arena.player("traveller", 0, 0, 0);
        traveller.hold(ForgeRegistries.ITEMS.getValue(new ResourceLocation("divinerelics", "dwarven_compass")));
        long[] longestTick = keepNormalSpeed(arena);
        Predicate<String> notFound = line -> line.contains("Could not find");
        traveller.rightClick();
        arena.when(() -> traveller.chat().stream().anyMatch(notFound), () -> {
            int afterFirst = arena.time();
            arena.expect(toldDistance(traveller, "Shop") == -1, "There is nothing here, but the compass says " + traveller.chat());
            traveller.clearMailbox();
            traveller.setShiftKeyDown(true);
            traveller.rightClick();
            traveller.setShiftKeyDown(false);
            arena.when(() -> traveller.chat().stream().anyMatch(notFound), () -> {
                arena.expect(traveller.chat().stream().anyMatch(line -> line.contains("Mines")), "Shift + right-click should switch to the Dwarven Mines, the chat says " + traveller.chat());
                arena.expect(toldDistance(traveller, "Mines") == -1, "There is nothing here, but the compass says " + traveller.chat());
                arena.expect(longestTick[0] < 1000, "The game should keep running while the compass searches, but stood still for " + longestTick[0] + " ms");
                arena.expect(afterFirst < 1200 && arena.time() - afterFirst < 1200, "The answer should come within a minute each time, not after " + afterFirst + " and " + (arena.time() - afterFirst) + " ticks");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- structures and world creation

    /**
     * WHAT: Every structure of the mod can appear in a normal world.
     * WHY: EX-6 (Guide), WP-3, WP-4 (Decision).
     * HOW: Goes through a wide area of a normal world with a fixed seed, asks the world generator to build each kind of structure at
     *      the places where it may stand, and expects at least one of each.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void structures_allAppearInANormalWorld(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Plan plan = Plan.forSeed(arena.level().getServer(), ExplorerWorld.SEED);
        for (String name : STRUCTURES) {
            arena.expect(setWith(plan.registries(), name) != null, "There are no rules where to generate the " + name);
            // About 10 x 10 possible places for each kind.
            List<Site> sites = plan.sites(arena.level(), name, 5);
            arena.expect(!sites.isEmpty(), "Not a single " + name + " would be generated in a large part of the world");
        }
        arena.succeed();
    }

    /**
     * WHAT: Every part that was built for the mod's structures really appears somewhere, for example each side room of the mines.
     * WHY: EX-6 (Guide). A room that is never generated is one that no player will ever see.
     * HOW: Lets the world generator plan the structures of several worlds and notes which building parts it uses. In the end every
     *      structure file of the mod must have been used at least once.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void structures_allTheirPartsAreUsed(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MinecraftServer server = arena.level().getServer();
        Set<String> unused = new TreeSet<>();
        server.getResourceManager().listResources("structures", file -> file.getPath().endsWith(".nbt")).keySet().stream()
                .filter(file -> file.getNamespace().equals("divinerelics") && !file.getPath().contains("gametest"))
                .forEach(file -> unused.add(file.getPath().replace("structures/", "").replace(".nbt", "")));
        arena.expect(unused.size() >= 30, "Test set-up: the mod has more than 30 structure files, found " + unused.size());
        for (String name : STRUCTURES) {
            // The rarest rooms of the mines are one in nine, so one world is not enough to see them all.
            for (long seed = 0; seed < 20 && unused.stream().anyMatch(part -> part.startsWith(name)); seed++) {
                Plan.forSeed(server, seed).sites(arena.level(), name, 3).forEach(site -> unused.removeAll(site.parts()));
            }
        }
        arena.expect(unused.isEmpty(), "These parts were built but never appear in any world: " + unused);
        arena.succeed();
    }

    /**
     * WHAT: Every Brok and Sindri Shop contains both brothers.
     * WHY: EX-6 (Guide: "it is here that you can forge profitable trade relations with the legendary Huldra brothers").
     * HOW: Lets the explorer world generate the shop nearest to the middle, waits two seconds and counts the brothers in it.
     */
    @GameTest(template = Arena.SMALL, batch = "explorerWorld", timeoutTicks = 6000)
    public static void shop_containsBrokAndSindri(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        Site shop = ExplorerWorld.nearest(world, SHOP, Vec3.ZERO);
        whenLoaded(arena, world, shop.box(), () -> arena.after(40, () -> {
            for (String brother : List.of("brok", "sindri")) {
                long found = world.getEntitiesOfClass(LivingEntity.class, AABB.of(shop.box()).inflate(8), LivingEntity::isAlive).stream()
                        .filter(entity -> new ResourceLocation("divinerelics", brother).equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()))).count();
                arena.expect(found == 1, "The shop at " + shop.centre() + " should have one " + brother + " but has " + found);
            }
            arena.succeed();
        }));
    }

    /**
     * WHAT: Some chests in the mod's own places hold a light rune, also in a place that was saved by an older version. A chest that a player has put there holds nothing, and neither does one beside the place.
     * WHY: WR-16.
     * HOW: The shop nearest to the middle of the explorer world is saved and loaded as it stands in the file of a world. Then a chest in it is filled 400 times, as the game does when somebody opens it for the
     *      first time: between 30 and 90 times there must be a rune. An empty chest in the shop is opened as well, and one is filled 200 blocks away.
     */
    @GameTest(template = Arena.SMALL, batch = "explorerWorld", timeoutTicks = 6000)
    public static void runes_lieInChestsOfTheModsPlaces(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        Site shop = ExplorerWorld.nearest(world, SHOP, Vec3.ZERO);
        whenLoaded(arena, world, shop.box(), () -> {
            Structure structure = world.registryAccess().registryOrThrow(Registry.STRUCTURE_REGISTRY).get(new ResourceLocation("divinerelics", "brok_and_sindri_shop"));
            ChunkPos begins = shop.start().getChunkPos();
            ChunkAccess chunk = world.getChunk(begins.x, begins.z, ChunkStatus.STRUCTURE_STARTS);
            StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(world);
            StructureStart loaded = StructureStart.loadStaticStart(context, chunk.getStartForStructure(structure).createTag(context, begins), world.getSeed());
            chunk.setStartForStructure(structure, loaded);
            BlockPos inside = new BlockPos(shop.centre());
            arena.expect(world.structureManager().getStructureWithPieceAt(inside, structure).isValid(), "Set-up: the middle of the shop should belong to it");
            int runes = runesIn(world, inside);
            arena.expect(runes >= 30 && runes <= 90, "Of 400 chests in the shop " + runes + " have a rune, should be about 60");
            arena.expect(runesIn(world, inside.offset(200, 0, 0)) == 0, "A chest 200 blocks beside the shop has a rune");
            BlockState before = world.getBlockState(inside);
            world.setBlockAndUpdate(inside, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity own = (ChestBlockEntity) world.getBlockEntity(inside);
            own.unpackLootTable(arena.player("owner", 0, 0, 0));
            arena.expect(own.isEmpty(), "There is something in a chest that a player has put into the shop");
            world.setBlockAndUpdate(inside, before);
            arena.succeed();
        });
    }

    /** What lies in the finds of a place, with its parts. */
    private static Set<String> finds(ServerLevel world, Site site) {
        return BlockPos.betweenClosedStream(site.box()).map(world::getBlockEntity).filter(FindEntity.class::isInstance).map(one -> ((FindEntity) one).getThing())
                .map(thing -> ForgeRegistries.ITEMS.getKey(thing.getItem()).getPath() + " " + Gathering.getParts(thing)).collect(Collectors.toSet());
    }

    private static int runesIn(ServerLevel world, BlockPos place) {
        int runes = 0;
        for (int i = 0; i < 400; i++) {
            LootContext context = new LootContext.Builder(world).withRandom(world.random).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(place)).create(LootContextParamSets.CHEST);
            runes += world.getServer().getLootTables().get(new ResourceLocation("minecraft", "chests/village/village_toolsmith")).getRandomItems(context).stream().anyMatch(stack -> stack.is(DRItems.RUNE_STONE.get())) ? 1 : 0;
        }
        return runes;
    }

    /**
     * WHAT: The Dwarven Mines contain Svartalfheim Steel Ore, and Asgardian Craters contain Asgardian Steel Ore. What belongs to the way to the relics is there too: clay and a ring, a ring and a crystal.
     * WHY: EX-6, WR-9, WR-21 (Guide: "the best place to seek it", "the primary source of the rarest Asgardian Steel").
     * HOW: Lets the explorer world generate the mines and the crater nearest to the middle and counts the ore blocks inside. The mines
     *      must have at least ten, more than a chance find in ordinary caves.
     */
    @GameTest(template = Arena.SMALL, batch = "explorerWorld", timeoutTicks = 6000)
    public static void minesAndCraters_containTheirOres(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ServerLevel world = ExplorerWorld.open(arena);
        Site mines = ExplorerWorld.nearest(world, MINES, Vec3.ZERO);
        Site crater = ExplorerWorld.nearest(world, CRATER, Vec3.ZERO);
        whenLoaded(arena, world, mines.box(), () -> whenLoaded(arena, world, crater.box(), () -> {
            int svartalfheim = countBlocks(world, mines, Set.of("svartalfheim_steel_ore", "deepslate_svartalfheim_steel_ore"));
            arena.expect(svartalfheim >= 10, "The mines at " + mines.centre() + " should be rich in Svartalfheim Steel Ore but have " + svartalfheim);
            int asgardian = countBlocks(world, crater, Set.of("asgardian_steel_ore", "deepslate_asgardian_steel_ore", "obsidian_asgardian_steel_ore"));
            arena.expect(asgardian >= 1, "The crater at " + crater.centre() + " should contain Asgardian Steel Ore but has none");
            // Parts that are built later may stand where an earlier one has put something down.
            arena.expect(finds(world, mines).equals(Set.of("urd_clay 0", "draupnir_rings 16")), "In the mines there should be the white clay and their ring, but there are " + finds(world, mines));
            arena.expect(finds(world, crater).equals(Set.of("draupnir_rings 32")), "In the crater there should be its ring, but there are " + finds(world, crater));
            arena.expect(countBlocks(world, crater, Set.of("bifrost_crystal")) == 1, "In the crater there should be one crystal of the Bifröst");
            arena.succeed();
        }));
    }

    /**
     * WHAT: No mines and no crater come out empty: each one has its ore, wherever it is generated.
     * WHY: EX-6 (Guide).
     * HOW: Lets the world generator plan the mines and craters of several worlds and counts the ore blocks in the building parts it
     *      chose for each of them.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void minesAndCraters_areNeverEmpty(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, String> ores = Map.of(MINES, "svartalfheim_steel_ore", CRATER, "asgardian_steel_ore");
        Map<String, Integer> oresInPart = new HashMap<>();
        ores.forEach((name, ore) -> {
            int places = 0;
            for (long seed = 0; seed < 8; seed++) {
                for (Site site : Plan.forSeed(arena.level().getServer(), seed).sites(arena.level(), name, 3)) {
                    int found = 0;
                    for (String part : site.parts()) {
                        found += oresInPart.computeIfAbsent(part, file -> countInFile(arena, file, ore));
                    }
                    arena.expect(found > 0, "The " + name + " at " + site.centre() + " in the world with the seed " + seed + " has no " + ore + ", only " + site.parts());
                    places++;
                }
            }
            arena.expect(places >= 10, "Test set-up: there should be more than " + places + " " + name + " to look at");
        });
        arena.succeed();
    }

    /** Ore blocks (in stone, deepslate or obsidian) in one structure file. */
    private static int countInFile(Arena arena, String file, String ore) {
        StructureTemplate template = arena.level().getStructureManager().getOrCreate(new ResourceLocation("divinerelics", file));
        int count = 0;
        for (String variant : List.of("", "deepslate_", "obsidian_")) {
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("divinerelics", variant + ore));
            count += block == null || block == Blocks.AIR ? 0 : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block).size();
        }
        return count;
    }

    /**
     * WHAT: The rules which structure keeps its distance from which other one never go round in a circle.
     * WHY: EX-7 (Decision). If A looks for B, B for C and C for A again, Minecraft never finishes and the world cannot be created.
     * HOW: Follows the "keep away from" rules of every kind of structure in the game, also those of Minecraft, and expects to reach
     *      an end each time.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation")
    public static void structureSpacing_neverGoesInACircle(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        RegistryAccess registries = arena.level().registryAccess();
        Map<String, List<String>> avoids = new TreeMap<>();
        registries.registryOrThrow(Registry.STRUCTURE_SET_REGISTRY).entrySet().forEach(entry -> {
            JsonElement rules = StructurePlacement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), entry.getValue().placement()).getOrThrow(false, problem -> { });
            List<String> others = new ArrayList<>();
            if (rules.getAsJsonObject().has("exclusion_zone")) {
                others.add(rules.getAsJsonObject().getAsJsonObject("exclusion_zone").get("other_set").getAsString());
            }
            if (rules.getAsJsonObject().has("apart_from")) {
                rules.getAsJsonObject().getAsJsonArray("apart_from").forEach(other -> others.add(other.getAsString()));
            }
            avoids.put(entry.getKey().location().toString(), others);
        });
        arena.expect(avoids.values().stream().anyMatch(others -> !others.isEmpty()), "Test set-up: at least Minecraft's own pillager outposts keep away from villages");
        for (String start : avoids.keySet()) {
            followRules(arena, avoids, List.of(start));
        }
        arena.succeed();
    }

    private static void followRules(Arena arena, Map<String, List<String>> avoids, List<String> path) {
        for (String next : avoids.getOrDefault(path.get(path.size() - 1), List.of())) {
            arena.expect(!path.contains(next), "These structures avoid each other in a circle: " + String.join(" -> ", path) + " -> " + next);
            List<String> longer = new ArrayList<>(path);
            longer.add(next);
            followRules(arena, avoids, longer);
        }
    }

    /**
     * WHAT: The places of the bosses keep at least six chunks away from every other structure of the mod, from villages and from pillager outposts. There are
     *      three sets: the Traveller and the Dreki; Hateful and the Frost Ancient, who keep as far away from the first; King Hrolf's grave, which keeps as far away from the first and four chunks from the second.
     * WHY: EX-11 (Decision).
     * HOW: Reads their rules, which have to name all these kinds of structures. In two worlds it goes through the places the rules allow
     *      and looks around each of them for another structure. Some places have to be refused because of that.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void bossPlaces_keepAwayFromOtherStructures(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int kept = 0;
        int refused = 0;
        for (int run = 0; run < 6; run++) {
            long seed = run / 3;
            String own = List.of("boss_places", "boss_places_cold", "hrolf_grave").get(run % 3);
            Plan plan = Plan.forSeed(arena.level().getServer(), seed);
            Map<String, StructureSet> others = structureSets(plan.registries());
            RandomSpreadStructurePlacement places = (RandomSpreadStructurePlacement) others.remove(own).placement();
            if (!own.equals("hrolf_grave")) { // the later ones keep away from those before them, not the other way round
                others.remove("hrolf_grave");
            }
            if (own.equals("boss_places")) {
                others.remove("boss_places_cold");
            }
            for (String name : List.of("villages", "pillager_outposts")) {
                others.put(name, plan.registries().registryOrThrow(Registry.STRUCTURE_SET_REGISTRY).getOptional(new ResourceLocation(name)).orElseThrow());
            }
            for (int cellX = -10; cellX <= 10; cellX++) {
                for (int cellZ = -10; cellZ <= 10; cellZ++) {
                    ChunkPos chunk = places.getPotentialStructureChunk(seed, cellX * places.spacing(), cellZ * places.spacing());
                    boolean isAllowed = places.isStructureChunk(plan.generator(), plan.random(), seed, chunk.x, chunk.z);
                    String near = null;
                    for (int x = chunk.x - 6; x <= chunk.x + 6; x++) {
                        for (int z = chunk.z - 6; z <= chunk.z + 6; z++) {
                            for (Map.Entry<String, StructureSet> other : others.entrySet()) {
                                boolean isNear = !other.getKey().equals("boss_places_cold") || Math.max(Math.abs(x - chunk.x), Math.abs(z - chunk.z)) <= 4;
                                near = isNear && other.getValue().placement().isStructureChunk(plan.generator(), plan.random(), seed, x, z) ? other.getKey() : near;
                            }
                        }
                    }
                    arena.expect(isAllowed == (near == null), "The place of a boss at " + chunk + " in the world with the seed " + seed + (isAllowed ? " is allowed beside: " : " is refused, near: ") + near);
                    kept += isAllowed ? 1 : 0;
                    refused += isAllowed ? 0 : 1;
                }
            }
        }
        arena.expect(kept > 500 && refused > 50, "Test set-up: most places should be allowed and some refused, but it was " + kept + " and " + refused);
        arena.succeed();
    }

    /**
     * WHAT: King Hrolf's grave is at most 5000 blocks from the spawn, in at least 95 of 100 worlds.
     * WHY: KH-27 (Decision: "his arena was 12k blocks from spawn, this is too rare, 5k tops").
     * HOW: In forty worlds the world generator plans the places around the spawn, the nearest first, until it finds one where the grave would really be built. At most two worlds may have none within
     *      5000 blocks, and in half of them it has to be much nearer.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void hrolfGrave_isNotTooFarFromTheSpawn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int worlds = 40;
        List<Double> found = new ArrayList<>();
        for (long seed = 1; seed <= worlds; seed++) {
            found.addAll(nearest(arena.level(), seed, "hrolf_grave").values());
        }
        Collections.sort(found);
        arena.expect(found.size() >= worlds - 2, "Only " + found.size() + " of " + worlds + " worlds have his grave within " + NOT_TOO_FAR + " blocks of the spawn");
        arena.expect(found.get(worlds / 2) < NOT_TOO_FAR / 2.0D, "In half of the worlds his grave is farther than " + found.get(worlds / 2) + " blocks from the spawn");
        arena.succeed();
    }

    /**
     * WHAT: Each of the four mini bosses has a place at most 5000 blocks from the spawn, in most worlds.
     * WHY: EX-14 (Decision).
     * HOW: In twelve worlds the world generator plans the places around the spawn, the nearest first. At least nine of them have to have each of the four within 5000 blocks; on average it is more than
     *      eleven, and less than eleven only for the Frost Ancient.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void miniBosses_areNotTooFarFromTheSpawn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, Integer> found = new TreeMap<>();
        for (long seed = 1; seed <= 12; seed++) {
            nearest(arena.level(), seed, "traveller_ruins", "dreki_den").keySet().forEach(name -> found.merge(name, 1, Integer::sum));
            nearest(arena.level(), seed, "hateful_hole", "frost_ancient_ring").keySet().forEach(name -> found.merge(name, 1, Integer::sum));
        }
        arena.expect(found.size() == 4 && Collections.min(found.values()) >= 9, "In so many of 12 worlds there is one within " + NOT_TOO_FAR + " blocks of the spawn: " + found);
        arena.succeed();
    }

    private static final double NOT_TOO_FAR = 5000.0D;

    /** How far the nearest place of each of these structures of one set is from the spawn, of those that are not too far. */
    private static Map<String, Double> nearest(ServerLevel level, long seed, String... names) {
        Plan plan = Plan.forSeed(level.getServer(), seed);
        StructureSet set = setWith(plan.registries(), names[0]);
        RandomSpreadStructurePlacement places = (RandomSpreadStructurePlacement) set.placement();
        BlockPos spawn = plan.random().sampler().findSpawnPosition();
        int cells = (int) Math.ceil(NOT_TOO_FAR / 16.0D / places.spacing()) + 2;
        List<ChunkPos> near = new ArrayList<>();
        for (int x = -cells; x <= cells; x++) {
            for (int z = -cells; z <= cells; z++) {
                near.add(places.getPotentialStructureChunk(seed, (spawn.getX() >> 4) + x * places.spacing(), (spawn.getZ() >> 4) + z * places.spacing()));
            }
        }
        near.removeIf(chunk -> far(chunk, spawn) > NOT_TOO_FAR);
        near.sort(Comparator.comparingDouble(chunk -> far(chunk, spawn)));
        Map<Structure, String> wanted = new HashMap<>();
        for (String name : names) {
            wanted.put(structure(plan.registries(), name), name);
        }
        Map<String, Double> found = new HashMap<>();
        for (ChunkPos chunk : near) {
            if (found.size() < names.length && places.isStructureChunk(plan.generator(), plan.random(), seed, chunk.x, chunk.z)) {
                StructureStart start = plan.built(level, set, chunk);
                if (start.isValid() && wanted.containsKey(start.getStructure())) {
                    found.putIfAbsent(wanted.get(start.getStructure()), far(chunk, spawn));
                }
            }
        }
        return found;
    }

    private static double far(ChunkPos chunk, BlockPos from) {
        return Math.hypot(chunk.getMiddleBlockX() - from.getX(), chunk.getMiddleBlockZ() - from.getZ());
    }

    /**
     * WHAT: Shops, taverns, temples, ice statues, craters and the entrances of the mines are not cut into the side of a mountain: the land under them is even enough.
     * WHY: EX-12 (Decision).
     * HOW: Lets the world generator plan them in three worlds and measures the land under each one in a grid of its own. Its highest and lowest point may not lie
     *      further apart than allowed for this kind, with two blocks to spare for what lies between the columns the structure looks at itself. The four highest
     *      and the four lowest of 81 columns do not count: a cave may open there.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void structures_standOnEvenLand(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, Integer> most = Map.of(SHOP, 7, "tavern", 8, "kratos_temple", 8, "ice_statues", 10, CRATER, 7, MINES, 10);
        most.forEach((name, limit) -> {
            int found = 0;
            for (long seed = 1; seed <= 3; seed++) {
                Plan plan = Plan.forSeed(arena.level().getServer(), seed);
                for (Site site : plan.sites(arena.level(), name, 3)) {
                    BoundingBox box = site.start().getPieces().get(0).getBoundingBox();
                    List<Integer> land = new ArrayList<>();
                    for (int i = 0; i <= 8; i++) {
                        for (int k = 0; k <= 8; k++) {
                            land.add(plan.landAt(arena.level(), box.minX() + (box.getXSpan() - 1) * i / 8, box.minZ() + (box.getZSpan() - 1) * k / 8));
                        }
                    }
                    Collections.sort(land);
                    int uneven = land.get(land.size() - 5) - land.get(4); // the mouths of caves are holes of a few columns, no slope
                    arena.expect(uneven <= limit + 2, "The land under the " + name + " at " + box.getCenter() + " in the world with the seed " + seed + " is " + uneven + " blocks uneven");
                    found++;
                }
            }
            arena.expect(found > 0, "Test set-up: not a single " + name + " to look at");
        });
        arena.succeed();
    }

    /**
     * WHAT: Nobody has to walk for ever to the first shop of Brok and Sindri: everything in the mod begins there.
     * WHY: EX-13 (Decision).
     * HOW: Lets the world generator plan the shops of six worlds. In five of them the nearest one may be 3600 blocks from where players start, and in half of them 2600.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void shop_isNearWherePlayersStart(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Integer> distances = new ArrayList<>();
        for (long seed = 1; seed <= 6; seed++) {
            Plan plan = Plan.forSeed(arena.level().getServer(), seed);
            Vec3 start = Vec3.atCenterOf(plan.random().sampler().findSpawnPosition());
            distances.add(plan.sites(arena.level(), SHOP, 5).stream().mapToInt(site -> (int) site.distanceTo(start)).min().orElse(Integer.MAX_VALUE));
        }
        Collections.sort(distances);
        arena.expect(distances.get(4) <= 3600 && distances.get(2) <= 2600, "The nearest shops are too far away: " + distances);
        arena.succeed();
    }

    /**
     * WHAT: A structure with a foundation stands with its floor on the ground and its foundation in it, and only where the land is even enough and dry
     *      and all four corners lie in a biome it belongs to.
     *      Structures without one stand where they always did.
     * WHY: EX-10 (Decision).
     * HOW: Takes the rules of the tavern, once without anything about its land and once with three layers of foundation and at most five blocks of unevenness, and lets the
     *      world generator plan both at many places. Then the land under each place is measured at 81 places.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void structures_withAFoundationFitTheirLand(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int layers = 3;
        int most = 5;
        Plan plan = Plan.forSeed(arena.level().getServer(), 1);
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, plan.registries());
        JsonElement rules = Structure.DIRECT_CODEC.encodeStart(ops, structure(plan.registries(), "tavern")).getOrThrow(false, problem -> { });
        rules.getAsJsonObject().remove("foundation_layers");
        rules.getAsJsonObject().remove("max_unevenness");
        rules.getAsJsonObject().remove("turn_to_fit");
        Structure plain = Structure.DIRECT_CODEC.parse(ops, rules).getOrThrow(false, problem -> { });
        rules.getAsJsonObject().addProperty("foundation_layers", layers);
        rules.getAsJsonObject().addProperty("max_unevenness", most);
        Structure founded = Structure.DIRECT_CODEC.parse(ops, rules).getOrThrow(false, problem -> { });
        int built = 0;
        int refused = 0;
        for (int x = -60; x <= 60; x += 4) {
            for (int z = -60; z <= 60 && (built < 6 || refused < 6); z += 4) {
                ChunkPos chunk = new ChunkPos(x, z);
                StructureStart before = plan.start(arena.level(), plain, chunk);
                if (!before.isValid()) {
                    continue;
                }
                BoundingBox old = before.getPieces().get(0).getBoundingBox();
                arena.expect(old.minY() == plan.landAt(arena.level(), chunk.getMinBlockX(), chunk.getMinBlockZ()) + 1, "Without a foundation it does not stand where it always did, at " + chunk);
                // The structure measures its land itself, every seven blocks at most. This looks at other columns, except at the edges.
                List<Integer> land = new ArrayList<>();
                boolean dry = true;
                for (int i = 0; i <= 8; i++) {
                    for (int k = 0; k <= 8; k++) {
                        int columnX = old.minX() + (old.getXSpan() - 1) * i / 8;
                        int columnZ = old.minZ() + (old.getZSpan() - 1) * k / 8;
                        int top = plan.landAt(arena.level(), columnX, columnZ);
                        land.add(top);
                        dry &= top != plan.generator().getSeaLevel() - 1;
                    }
                }
                int uneven = Collections.max(land) - Collections.min(land);
                StructureStart after = plan.start(arena.level(), founded, chunk);
                if (!after.isValid()) {
                    refused++;
                    arena.expect(uneven > most - 2 || !dry || !plan.isAtHome(founded, old), "Refused at " + chunk + " although the land is dry and only " + uneven + " blocks uneven");
                    continue;
                }
                arena.expect(plan.isAtHome(founded, after.getPieces().get(0).getBoundingBox()), "The structure at " + chunk + " reaches into a biome where it does not belong");
                built++;
                PoolElementStructurePiece piece = (PoolElementStructurePiece) after.getPieces().get(0);
                int ground = piece.getBoundingBox().minY() + layers;
                arena.expect(uneven <= most + 2, "Built at " + chunk + " although the land is " + uneven + " blocks uneven");
                arena.expect(ground >= Collections.min(land) && ground <= Collections.max(land), "Its floor is at " + ground + ", but the land at " + chunk + " lies between "
                        + Collections.min(land) + " and " + Collections.max(land));
                arena.expect(piece.getGroundLevelDelta() == layers + 1, "The land would be shaped to layer " + piece.getGroundLevelDelta() + " of the structure and not to its floor");
            }
        }
        arena.expect(built >= 5 && refused >= 5, "Test set-up: too few places to say anything, " + built + " built and " + refused + " refused");
        arena.succeed();
    }

    /**
     * WHAT: Every place in the wild has its own boss, exactly one chest with loot, and room around the sleeper. Its plants do not fall off.
     * WHY: WP-1, WP-2 (Decision).
     * HOW: Looks into the structure files: one boss spot with the right boss, one chest whose loot table exists and gives something, solid ground under the spot
     *      and nothing but air within two blocks of it, five blocks high. Every plant and every layer of snow has to lie on ground that holds it. Around the chest
     *      the file says what is there, so that no earth of the land gets in. And no block of snow lies under plain air, where the game would grow a spike of ice.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation")
    public static void wildPlaces_haveTheirBossAndTheirLoot(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        WILD_PLACES.forEach((place, boss) -> {
            StructureTemplate template = arena.level().getStructureManager().getOrCreate(new ResourceLocation("divinerelics", place));
            List<StructureTemplate.StructureBlockInfo> spots = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), DRBlocks.BOSS_SPOT.get());
            arena.expect(spots.size() == 1 && spots.get(0).nbt.getString("Boss").equals("divinerelics:" + boss), place + " has the wrong bosses: " + spots);
            List<StructureTemplate.StructureBlockInfo> chests = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST);
            arena.expect(chests.size() == 1, place + " has " + chests.size() + " chests");
            LootTable loot = arena.level().getServer().getLootTables().get(new ResourceLocation(chests.get(0).nbt.getString("LootTable")));
            arena.expect(!loot.getRandomItems(new LootContext.Builder(arena.level()).withRandom(arena.level().random).withParameter(LootContextParams.ORIGIN, arena.at(0, 0, 0))
                    .create(LootContextParamSets.CHEST)).isEmpty(), "The chest of " + place + " is empty");
            BlockPos spot = spots.get(0).pos;
            CompoundTag file = template.save(new CompoundTag());
            Map<BlockPos, BlockState> blocks = new HashMap<>();
            ListTag palette = file.getList("palette", Tag.TAG_COMPOUND);
            for (Tag entry : file.getList("blocks", Tag.TAG_COMPOUND)) {
                ListTag at = ((CompoundTag) entry).getList("pos", Tag.TAG_INT);
                blocks.put(new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2)), NbtUtils.readBlockState(palette.getCompound(((CompoundTag) entry).getInt("state"))));
            }
            arena.expect(blocks.get(spot.below()).isCollisionShapeFullBlock(arena.level(), spot.below()), "The boss of " + place + " does not stand on solid ground");
            BlockPos.betweenClosed(spot.offset(-2, 0, -2), spot.offset(2, 4, 2)).forEach(near -> arena.expect(near.equals(spot) || isFree(blocks.get(near)),
                    place + " has something in the way of its boss: " + blocks.get(near) + " at " + near.subtract(spot)));
            blocks.forEach((at, state) -> arena.expect(!(state.getBlock() instanceof BushBlock) || !state.getFluidState().isEmpty() || holds(blocks.get(at.below()), state),
                    "In " + place + " a " + state.getBlock() + " at " + at + " stands on " + blocks.get(at.below()) + ", which does not hold it"));
            blocks.forEach((at, state) -> {
                BlockState below = blocks.get(at.below());
                arena.expect(!state.is(Blocks.SNOW) || below != null && !below.is(Blocks.ICE) && !below.is(Blocks.PACKED_ICE) && below.isCollisionShapeFullBlock(arena.level(), at),
                        "In " + place + " the snow at " + at + " lies on " + below + ", which does not hold it");
                BlockState above = blocks.get(at.above());
                arena.expect(!state.is(Blocks.SNOW_BLOCK) || at.getY() == template.getSize().getY() - 1 || above != null && !above.isAir(),
                        "In " + place + " a spike of the ice spikes could start on the bare snow at " + at);
            });
            BlockPos chest = chests.get(0).pos;
            arena.expect(blocks.containsKey(chest.above()) && Direction.Plane.HORIZONTAL.stream().allMatch(side -> blocks.containsKey(chest.relative(side))),
                    "In " + place + " the earth of the land could bury the chest at " + chest);
        });
        arena.succeed();
    }

    private static boolean isFree(BlockState state) {
        return state == null || state.isAir() || state.is(Blocks.LIGHT);
    }

    private static boolean holds(BlockState ground, BlockState plant) {
        return ground != null && ground.is(plant.is(Blocks.DEAD_BUSH) ? BlockTags.DEAD_BUSH_MAY_PLACE_ON : BlockTags.DIRT);
    }

    /**
     * WHAT: The bay of the Dreki lies on a shore: its ground at the height of the water, open water before it, land behind it.
     * WHY: WP-6 (Decision).
     * HOW: Lets the world generator plan the bay in several worlds. At each place the ground of the bay must be as high as the water of that world. Right before
     *      it and eight blocks out on its lake side most of the land must lie under water, and in its back row most of it must be dry and less than six blocks
     *      higher. Nowhere under it may the bed of the lake lie deeper than its foundation reaches.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation", timeoutTicks = 400)
    public static void drekiDen_liesOnAShore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int found = 0;
        for (long seed = 0; seed < 8 && found < 6; seed++) {
            Plan plan = Plan.forSeed(arena.level().getServer(), seed);
            int water = plan.generator().getSeaLevel() - 1;
            int foundation = 16;
            for (Site site : plan.sites(arena.level(), "dreki_den", 4)) {
                PoolElementStructurePiece bay = (PoolElementStructurePiece) site.start().getPieces().get(0);
                BoundingBox box = bay.getBoundingBox();
                Direction lake = bay.getRotation().rotate(Direction.SOUTH);
                arena.expect(box.minY() + foundation == water, "The ground of the bay is at " + (box.minY() + foundation) + " and the water at " + water + ", at " + box.getCenter());
                int near = 0;
                int wet = 0;
                int dry = 0;
                for (int along = 0; along < 36; along += 5) {
                    BlockPos out = edge(box, lake, along).relative(lake, 8);
                    BlockPos back = edge(box, lake.getOpposite(), along);
                    near += plan.isWet(arena.level(), edge(box, lake, along)) ? 1 : 0;
                    wet += plan.isWet(arena.level(), out) ? 1 : 0;
                    for (int deep = 0; deep < 36; deep += 12) {
                        BlockPos under = back.relative(lake, deep);
                        int bed = plan.bedAt(arena.level(), under);
                        arena.expect(bed >= box.minY() - 2, "The bay at " + box.getCenter() + " hangs over the lake: at " + under + " its bed is at " + bed + " and the bay ends at " + box.minY());
                    }
                    dry += plan.isWet(arena.level(), back) ? 0 : 1;
                    arena.expect(Math.abs(plan.landAt(arena.level(), back.getX(), back.getZ()) - water) < 6, "Behind the bay at " + box.getCenter() + " the land is too high or too low");
                }
                arena.expect(near >= 4 && wet >= 4 && dry >= 5, "At " + box.getCenter() + " only " + near + " of 8 places right before the bay and " + wet + " further out are water, and " + dry + " behind it land");
                found++;
            }
        }
        arena.expect(found >= 3, "Test set-up: too few bays to say anything, only " + found);
        arena.succeed();
    }

    /** A block at this side of the box, so many blocks along it. */
    private static BlockPos edge(BoundingBox box, Direction side, int along) {
        int x = side.getStepX() > 0 ? box.maxX() : side.getStepX() < 0 ? box.minX() : box.minX() + along;
        int z = side.getStepZ() > 0 ? box.maxZ() : side.getStepZ() < 0 ? box.minZ() : box.minZ() + along;
        return new BlockPos(x, 0, z);
    }

    /**
     * WHAT: The frozen travellers in the place of the Frost Ancient stay as they are: nobody gets their armor, puts anything on them or breaks them.
     * WHY: WP-5 (Decision).
     * HOW: Takes the figures out of the structure file. A player reaches for every part of them with an empty hand and with a helmet, and strikes them with an axe.
     */
    @GameTest(template = Arena.SMALL, batch = "exploration")
    public static void frozenTravellers_keepWhatTheyWear(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Thief", 0, 0, -2);
        StructureTemplate template = arena.level().getStructureManager().getOrCreate(new ResourceLocation("divinerelics", "frost_ancient_ring"));
        ListTag figures = template.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND);
        arena.expect(figures.size() == 2, "Test set-up: there should be two travellers, not " + figures.size());
        for (Tag figure : figures) {
            CompoundTag saved = ((CompoundTag) figure).getCompound("nbt");
            ArmorStand traveller = arena.spawn(EntityType.ARMOR_STAND, 0, 0, 0);
            Vec3 at = traveller.position();
            traveller.load(saved);
            traveller.setPos(at);
            List<ItemStack> worn = new ArrayList<>();
            traveller.getAllSlots().forEach(item -> worn.add(item.copy()));
            arena.expect(worn.stream().filter(item -> !item.isEmpty()).count() >= 4, "Test set-up: a traveller wears nothing");
            for (ItemStack hand : List.of(ItemStack.EMPTY, new ItemStack(Items.IRON_HELMET))) {
                for (double height = 0.1D; height < 2.0D; height += 0.2D) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, hand.copy());
                    traveller.interactAt(player, new Vec3(0.0D, height, 0.0D), InteractionHand.MAIN_HAND);
                }
            }
            for (int blow = 0; blow < 3; blow++) {
                traveller.hurt(DamageSource.playerAttack(player), 10.0F);
            }
            List<ItemStack> after = new ArrayList<>();
            traveller.getAllSlots().forEach(after::add);
            arena.expect(traveller.isAlive(), "A traveller was broken");
            arena.expect(IntStream.range(0, worn.size()).allMatch(i -> ItemStack.matches(worn.get(i), after.get(i))), "A traveller wore " + worn + " and now " + after);
            traveller.discard();
        }
        arena.succeed();
    }

    /**
     * WHAT: A world can be created with any seed.
     * WHY: EX-7 (Decision). The seeds 10, 22, 73, 86 and 98 are known to have been difficult.
     * HOW: For the seeds 0 to 300 the game decides for every chunk within 32 chunks of the middle whether a structure of the mod
     *      starts there, as it does while creating a world. It must come to a decision everywhere. No world is really created.
     */
    @GameTest(template = Arena.SMALL, batch = "worldCreation")
    public static void worldCreation_worksForManySeeds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Plan plan = Plan.forSeed(arena.level().getServer(), 0);
        List<Long> impossible = new ArrayList<>();
        int structures = 0;
        for (long seed = 0; seed <= 300; seed++) {
            try {
                for (StructureSet set : structureSets(plan.registries()).values()) {
                    for (int x = -32; x <= 32; x++) {
                        for (int z = -32; z <= 32; z++) {
                            structures += set.placement().isStructureChunk(plan.generator(), plan.random(), seed, x, z) ? 1 : 0;
                        }
                    }
                }
            } catch (StackOverflowError endless) {
                impossible.add(seed);
            }
        }
        arena.expect(impossible.isEmpty(), "Worlds with these seeds cannot be created: " + impossible);
        arena.expect(structures > 300, "Test set-up: there should be structures in most of the worlds, found only " + structures);
        arena.succeed();
    }

    // ---------------------------------------------------------------- music

    /**
     * WHAT: The three music discs play in a jukebox and can be taken out again.
     * WHY: EX-8 (Minecraft).
     * HOW: A player puts each disc into a jukebox. The player's game must be told to play exactly this disc, and the mod must bring a
     *      sound file for it. A second click must return the disc and stop the music.
     */
    @GameTest(template = Arena.SMALL, batch = "exploration")
    public static void musicDiscs_playInAJukebox(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer listener = arena.player("listener", 0, 0, 0);
        List<String> discs = List.of("thor_fight_music_disc", "harmony_music_disc", "scape_theme_music_disc");
        for (int i = 0; i < discs.size(); i++) {
            Item disc = ForgeRegistries.ITEMS.getValue(new ResourceLocation("divinerelics", discs.get(i)));
            BlockPos jukebox = arena.block(2 * i - 2, 0, 2);
            arena.level().setBlockAndUpdate(jukebox, Blocks.JUKEBOX.defaultBlockState());
            listener.clearMailbox();
            listener.hold(disc);
            listener.rightClickBlock(jukebox, Direction.UP);
            arena.expect(playedDisc(listener, jukebox) == Item.getId(disc), "The jukebox should play " + discs.get(i));
            arena.expect(listener.getMainHandItem().isEmpty(), "The disc " + discs.get(i) + " should be in the jukebox, not in the hand");
            ResourceLocation sound = ((RecordItem) disc).getSound().getLocation();
            arena.expect(hasSoundFile(sound), "The mod has no sound file for " + sound + ", so the disc " + discs.get(i) + " would be silent");
            listener.clearMailbox();
            listener.rightClickBlock(jukebox, Direction.UP);
            arena.expect(playedDisc(listener, jukebox) == 0, "The music should stop when the disc is taken out");
            arena.expect(arena.itemsOnGround(disc) == 1, "The jukebox should give the disc " + discs.get(i) + " back");
        }
        arena.succeed();
    }

    /** What the jukebox last told the player's game to play: the number of a disc, 0 for "stop", -1 for nothing. */
    private static int playedDisc(TestPlayer player, BlockPos jukebox) {
        int playing = -1;
        for (ClientboundLevelEventPacket packet : player.packets(ClientboundLevelEventPacket.class)) {
            if (packet.getType() == 1010 && packet.getPos().equals(jukebox)) {
                playing = packet.getData();
            }
        }
        return playing;
    }

    private static boolean hasSoundFile(ResourceLocation sound) {
        IModFile mod = ModList.get().getModFileById("divinerelics").getFile();
        try (Reader reader = Files.newBufferedReader(mod.findResource("assets", "divinerelics", "sounds.json"))) {
            JsonElement entry = JsonParser.parseReader(reader).getAsJsonObject().get(sound.getPath());
            if (entry == null || entry.getAsJsonObject().getAsJsonArray("sounds").isEmpty()) {
                return false;
            }
            JsonElement first = entry.getAsJsonObject().getAsJsonArray("sounds").get(0);
            String file = first.isJsonObject() ? first.getAsJsonObject().get("name").getAsString() : first.getAsString();
            return Files.exists(mod.findResource("assets", "divinerelics", "sounds", file.replace("divinerelics:", "") + ".ogg"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---------------------------------------------------------------- helpers

    private static boolean isGuidebook(ItemStack stack) {
        return stack.getHoverName().getString().equals("Divine Relics Guidebook");
    }

    private static int guidebooks(TestPlayer player) {
        return player.getInventory().items.stream().filter(ExplorationTests::isGuidebook).mapToInt(ItemStack::getCount).sum();
    }

    /** The titles of all advancements of the mod the player has. */
    private static Set<String> advancements(TestPlayer player) {
        Set<String> done = new TreeSet<>();
        for (Advancement advancement : player.getLevel().getServer().getAdvancements().getAllAdvancements()) {
            if (advancement.getId().getNamespace().equals("divinerelics") && advancement.getDisplay() != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                done.add(advancement.getDisplay().getTitle().getString());
            }
        }
        return done;
    }

    /** The last distance to this kind of place the player read in the chat, or -1. */
    private static int toldDistance(TestPlayer player, String place) {
        int distance = -1;
        for (String line : player.chat()) {
            Matcher number = Pattern.compile("(\\d+) blocks").matcher(line);
            if (line.contains(place) && number.find()) {
                distance = Integer.parseInt(number.group(1));
            }
        }
        return distance;
    }

    /**
     * The test server runs as fast as it can, but the compass searches in the background in real time. This slows the game down
     * to its normal 20 ticks per second. Returns the longest time (in milliseconds) a tick took so far.
     */
    private static long[] keepNormalSpeed(Arena arena) {
        long[] longest = {0};
        long[] lastEnd = {Util.getMillis()};
        arena.everyTick(() -> {
            long spent = Util.getMillis() - lastEnd[0];
            longest[0] = Math.max(longest[0], spent);
            pause(50 - spent);
            lastEnd[0] = Util.getMillis();
        });
        return longest;
    }

    private static void pause(long milliseconds) {
        if (milliseconds > 0) {
            try {
                Thread.sleep(milliseconds);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Has this part of the world generated, like for a player nearby, and goes on when it is there. Until then the game only
     * does its share of that work, for up to 50 milliseconds per tick (its normal speed), so the wait is as short as possible.
     */
    static void whenLoaded(Arena arena, ServerLevel world, BoundingBox box, Runnable action) {
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
        chunks.forEach(chunk -> world.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, 2, chunk));
        BooleanSupplier loaded = () -> chunks.stream().allMatch(chunk -> world.getChunkSource().getChunkNow(chunk.x, chunk.z) != null && world.areEntitiesLoaded(chunk.toLong()));
        long[] lastEnd = {Util.getMillis()};
        arena.when(() -> {
            if (loaded.getAsBoolean()) {
                return true;
            }
            while (Util.getMillis() - lastEnd[0] < 50) {
                if (!world.getChunkSource().pollTask()) {
                    pause(1);
                }
            }
            lastEnd[0] = Util.getMillis();
            return false;
        }, action);
    }

    private static int countBlocks(ServerLevel world, Site site, Set<String> names) {
        Set<BlockPos> found = new HashSet<>();
        for (StructurePiece room : site.start().getPieces()) {
            BoundingBox box = room.getBoundingBox();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                ResourceLocation block = ForgeRegistries.BLOCKS.getKey(world.getBlockState(pos).getBlock());
                if (block.getNamespace().equals("divinerelics") && names.contains(block.getPath())) {
                    found.add(pos.immutable());
                }
            }
        }
        return found.size();
    }

    // ---------------------------------------------------------------- the explorer world

    /** The normal overworld next to the test world. It is made when a test first needs it and stays until the server stops. */
    static final class ExplorerWorld extends ServerLevel {
        /** Has a shop, mines and a crater close to the middle. */
        static final long SEED = 66279L;

        private ExplorerWorld(MinecraftServer server, Executor executor, LevelStorageSource.LevelStorageAccess storage, ResourceKey<Level> name, LevelStem stem) {
            super(server, executor, storage, new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()), name, stem, new ChunkProgressListener() {
                @Override
                public void updateSpawnPos(ChunkPos pos) {
                }

                @Override
                public void onStatusChange(ChunkPos pos, ChunkStatus status) {
                }

                @Override
                public void start() {
                }

                @Override
                public void stop() {
                }
            }, false, BiomeManager.obfuscateSeed(SEED), List.of(), false);
        }

        @Override
        public long getSeed() {
            return SEED;
        }

        static ServerLevel open(Arena arena) {
            MinecraftServer server = arena.level().getServer();
            ResourceKey<Level> name = ResourceKey.create(Registry.DIMENSION_REGISTRY, new ResourceLocation("divinerelics", "explorer_world"));
            ServerLevel world = server.getLevel(name);
            if (world == null) {
                Plan plan = Plan.forSeed(server, SEED);
                // Minecraft has one seed for all worlds of a server. It is exchanged for the moment in which this one is made.
                Field settings = field(PrimaryLevelData.class, "worldGenSettings");
                try {
                    Object own = settings.get(server.getWorldData());
                    settings.set(server.getWorldData(), plan.settings());
                    try {
                        world = new ExplorerWorld(server, (Executor) field(MinecraftServer.class, "executor").get(server),
                                (LevelStorageSource.LevelStorageAccess) field(MinecraftServer.class, "storageSource").get(server), name,
                                plan.settings().dimensions().getOrThrow(LevelStem.OVERWORLD));
                    } finally {
                        settings.set(server.getWorldData(), own);
                    }
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
                server.forgeGetWorldMap().put(name, world);
                server.markWorldsDirty();
                MinecraftForge.EVENT_BUS.post(new LevelEvent.Load(world));
            }
            return world;
        }

        /** The nearest place with this structure in this world, found by looking at every possible place around the middle. */
        static Site nearest(ServerLevel world, String structure, Vec3 from) {
            // Structures that are choosy about their land are farther away.
            return IntStream.of(3, 9).mapToObj(spacings -> Plan.forSeed(world.getServer(), SEED).sites(world, structure, spacings)).filter(sites -> !sites.isEmpty()).findFirst().stream()
                    .flatMap(List::stream).min(Comparator.comparingDouble(site -> site.distanceTo(from)))
                    .orElseThrow(() -> new IllegalStateException("The explorer world has no " + structure + " near its middle. If you changed the rules where structures"
                            + " stand, look for another SEED for it; if not, this structure is not generated any more"));
        }

        private static Field field(Class<?> owner, String name) {
            try {
                Field field = owner.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** A place where a structure stands, as the world generator plans it. */
    record Site(StructureStart start) {
        BoundingBox box() {
            return this.start.getBoundingBox();
        }

        Vec3 centre() {
            return Vec3.atCenterOf(this.box().getCenter());
        }

        /** The structure files it is built from, for example "dwarven_mines/entrance". */
        List<String> parts() {
            List<String> parts = new ArrayList<>();
            for (StructurePiece piece : this.start.getPieces()) {
                Matcher file = Pattern.compile("divinerelics:([a-z0-9_/]+)").matcher(piece.toString());
                if (file.find()) {
                    parts.add(file.group(1));
                }
            }
            return parts;
        }

        /** Distance on the map, ignoring the height. */
        double distanceTo(Vec3 from) {
            return Math.hypot(this.centre().x - from.x, this.centre().z - from.z);
        }
    }

    /** What a normal overworld with this seed looks like, without creating it. */
    record Plan(RegistryAccess registries, WorldGenSettings settings, NoiseBasedChunkGenerator generator, RandomState random) {
        static Plan forSeed(MinecraftServer server, long seed) {
            RegistryAccess registries = server.registryAccess();
            WorldGenSettings settings = registries.registryOrThrow(Registry.WORLD_PRESET_REGISTRY).getHolderOrThrow(WorldPresets.NORMAL).value()
                    .createWorldGenSettings(seed, true, false);
            NoiseBasedChunkGenerator generator = (NoiseBasedChunkGenerator) settings.overworld();
            return new Plan(registries, settings, generator, RandomState.create(generator.generatorSettings().value(), registries.registryOrThrow(Registry.NOISE_REGISTRY), seed));
        }

        /** The structure as it would start in this chunk, whatever the rules about distances say. */
        StructureStart start(ServerLevel level, Structure structure, ChunkPos chunk) {
            return structure.generate(this.registries, this.generator, this.generator.getBiomeSource(), this.random, level.getServer().getStructureManager(),
                    this.settings.seed(), chunk, 0, level, biome -> structure.biomes().contains(biome));
        }

        /** The topmost block of the land here, before anything is built or grows. Water counts. */
        int landAt(ServerLevel level, int x, int z) {
            return this.generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, this.random);
        }

        /** Whether all four corners of this building lie in a biome its structure belongs to. */
        boolean isAtHome(Structure structure, BoundingBox box) {
            for (int corner = 0; corner < 4; corner++) {
                int x = corner % 2 == 0 ? box.minX() : box.maxX();
                int z = corner / 2 == 0 ? box.minZ() : box.maxZ();
                if (!structure.biomes().contains(this.generator.getBiomeSource().getNoiseBiome(x >> 2, box.getCenter().getY() >> 2, z >> 2, this.random.sampler()))) {
                    return false;
                }
            }
            return true;
        }

        /** Which structure of a set the game builds in this chunk: it draws one by weight, and if the land does not suit that one, another. */
        private StructureStart built(ServerLevel level, StructureSet set, ChunkPos chunk) {
            List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(set.structures());
            WorldgenRandom draw = new WorldgenRandom(new LegacyRandomSource(0L));
            draw.setLargeFeatureSeed(this.settings.seed(), chunk.x, chunk.z);
            while (!left.isEmpty()) {
                int drawn = left.size() == 1 ? 0 : draw.nextInt(left.stream().mapToInt(StructureSet.StructureSelectionEntry::weight).sum());
                int choice = 0;
                while ((drawn -= left.get(choice).weight()) >= 0) {
                    choice++;
                }
                StructureStart start = this.start(level, left.remove(choice).structure().value(), chunk);
                if (start.isValid()) {
                    return start;
                }
            }
            return StructureStart.INVALID_START;
        }

        /** Whether water covers the land here. */
        boolean isWet(ServerLevel level, BlockPos at) {
            return !this.generator.getBaseColumn(at.getX(), at.getZ(), level, this.random).getBlock(this.landAt(level, at.getX(), at.getZ())).getFluidState().isEmpty();
        }

        /** The topmost block here that is not water. */
        int bedAt(ServerLevel level, BlockPos at) {
            return this.generator.getFirstOccupiedHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, this.random);
        }

        /** All places with this structure, at most so many "spacings" (average distances between two of them) away from the middle. */
        List<Site> sites(ServerLevel level, String structureName, int spacings) {
            Structure structure = structure(this.registries, structureName);
            StructureSet set = setWith(this.registries, structureName);
            RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) set.placement();
            List<Site> sites = new ArrayList<>();
            for (int x = -spacings; x <= spacings; x++) {
                for (int z = -spacings; z <= spacings; z++) {
                    ChunkPos chunk = placement.getPotentialStructureChunk(this.settings.seed(), x * placement.spacing(), z * placement.spacing());
                    if (placement.isStructureChunk(this.generator, this.random, this.settings.seed(), chunk.x, chunk.z)) {
                        StructureStart start = this.built(level, set, chunk);
                        if (start.isValid() && start.getStructure() == structure) {
                            sites.add(new Site(start));
                        }
                    }
                }
            }
            return sites;
        }
    }

    private static Structure structure(RegistryAccess registries, String name) {
        Structure structure = registries.registryOrThrow(Registry.STRUCTURE_REGISTRY).get(new ResourceLocation("divinerelics", name));
        if (structure == null) {
            throw new IllegalStateException("The structure " + name + " does not exist");
        }
        return structure;
    }

    /** The set this structure belongs to, or null. */
    private static StructureSet setWith(RegistryAccess registries, String structureName) {
        Structure structure = structure(registries, structureName);
        return structureSets(registries).values().stream().filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == structure)).findFirst().orElse(null);
    }

    /** The rules where structures of the mod may stand, by name. */
    private static Map<String, StructureSet> structureSets(RegistryAccess registries) {
        Map<String, StructureSet> sets = new TreeMap<>();
        registries.registryOrThrow(Registry.STRUCTURE_SET_REGISTRY).entrySet().forEach(entry -> {
            if (entry.getKey().location().getNamespace().equals("divinerelics")) {
                sets.put(entry.getKey().location().getPath(), entry.getValue());
            }
        });
        return sets;
    }
}
