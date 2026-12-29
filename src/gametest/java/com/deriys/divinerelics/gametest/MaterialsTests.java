package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraftforge.common.Tags;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hacksilver, the two steels, their ores, tools and recipes: what drops from which ore with which tool, what can be
 * crafted, smelted and repaired, and how good the tools are.
 * <p>
 * Everything is done the way a player does it: blocks are mined with the tool in the hand, recipes are laid into a real
 * crafting table, a real furnace or a real anvil.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MaterialsTests {
    private static final String HACKSILVER = "divinerelics:hacksilver";
    private static final String SVARTALFHEIM_NUGGET = "divinerelics:svartalfheim_steel_nugget";
    private static final String ASGARDIAN_NUGGET = "divinerelics:asgardian_steel_nugget";
    private static final List<String> HACKSILVER_ORES = List.of("divinerelics:hacksilver_ore", "divinerelics:deepslate_hacksilver_ore");
    private static final List<String> SVARTALFHEIM_ORES = List.of("divinerelics:svartalfheim_steel_ore", "divinerelics:deepslate_svartalfheim_steel_ore");
    private static final List<String> ASGARDIAN_ORES = List.of("divinerelics:asgardian_steel_ore", "divinerelics:deepslate_asgardian_steel_ore", "divinerelics:obsidian_asgardian_steel_ore");
    private static final List<String> TOOL_KINDS = List.of("sword", "pickaxe", "axe", "shovel", "hoe");

    // ---------------------------------------------------------------- mining

    /**
     * WHAT: Hacksilver Ore (stone and deepslate) drops Hacksilver when mined with a pickaxe, and nothing without one.
     * WHY: MT-1 (Guide).
     * HOW: A player mines each ore once with an iron pickaxe and once with the bare hand; the items on the ground are counted.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void hacksilverOre_dropsHacksilver(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        for (String ore : HACKSILVER_ORES) {
            Map<String, Integer> drops = mine(arena, miner, ore, new ItemStack(Items.IRON_PICKAXE));
            arena.expect(drops.keySet().equals(Set.of(HACKSILVER)), ore + " should drop Hacksilver but dropped " + drops);
            drops = mine(arena, miner, ore, ItemStack.EMPTY);
            arena.expect(drops.isEmpty(), ore + " should drop nothing without a pickaxe but dropped " + drops);
        }
        arena.succeed();
    }

    /**
     * WHAT: Svartalfheim Steel Ore can be mined with a diamond pickaxe or better. Weaker pickaxes break it without any drop.
     * WHY: MT-2 (Guide): "Needs at least a Diamond Pickaxe to be mined."
     * HOW: A player mines both ore variants with every pickaxe, from wood to Asgardian Steel, and the drops are counted.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void svartalfheimOre_needsADiamondPickaxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        for (String ore : SVARTALFHEIM_ORES) {
            for (String tooWeak : List.of("wooden_pickaxe", "golden_pickaxe", "stone_pickaxe", "iron_pickaxe")) {
                Map<String, Integer> drops = mine(arena, miner, ore, stack(tooWeak));
                arena.expect(drops.isEmpty(), ore + " should drop nothing with a " + tooWeak + " but dropped " + drops);
            }
            for (String goodEnough : List.of("diamond_pickaxe", "netherite_pickaxe", "divinerelics:svartalfheim_steel_pickaxe", "divinerelics:asgardian_steel_pickaxe")) {
                Map<String, Integer> drops = mine(arena, miner, ore, stack(goodEnough));
                arena.expect(drops.keySet().equals(Set.of(SVARTALFHEIM_NUGGET)), ore + " should drop Svartalfheim Steel Nuggets with a " + goodEnough + " but dropped " + drops);
            }
        }
        arena.succeed();
    }

    /**
     * WHAT: Asgardian Steel Ore can be mined with a Svartalfheim Steel pickaxe and with nothing else: not with netherite,
     *       not with Asgardian Steel itself, and not with another Svartalfheim Steel tool.
     * WHY: MT-3 (Guide): "an endeavor impossible for tools made from any other material".
     * HOW: A player mines all three ore variants with every pickaxe and with a Svartalfheim Steel axe and shovel.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void asgardianOre_needsASvartalfheimPickaxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        for (String ore : ASGARDIAN_ORES) {
            for (String wrong : List.of("wooden_pickaxe", "golden_pickaxe", "stone_pickaxe", "iron_pickaxe", "diamond_pickaxe", "netherite_pickaxe",
                    "divinerelics:asgardian_steel_pickaxe", "divinerelics:svartalfheim_steel_axe", "divinerelics:svartalfheim_steel_shovel")) {
                Map<String, Integer> drops = mine(arena, miner, ore, stack(wrong));
                arena.expect(drops.isEmpty(), ore + " should drop nothing with a " + wrong + " but dropped " + drops);
            }
            Map<String, Integer> drops = mine(arena, miner, ore, stack("divinerelics:svartalfheim_steel_pickaxe"));
            arena.expect(drops.keySet().equals(Set.of(ASGARDIAN_NUGGET)), ore + " should drop Asgardian Steel Nuggets with a Svartalfheim Steel pickaxe but dropped " + drops);
        }
        arena.succeed();
    }

    /**
     * WHAT: A pickaxe with Fortune III gives clearly more Hacksilver and Svartalfheim nuggets than one without.
     * WHY: MT-5 (Minecraft).
     * HOW: A player mines 300 blocks of each ore with and without Fortune III. The average must grow by at least a quarter
     *      (in Minecraft, Fortune III roughly doubles the yield of ores).
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void ores_dropMoreWithFortune(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        int blocks = 300;
        for (String ore : both(HACKSILVER_ORES, SVARTALFHEIM_ORES)) {
            int normal = 0;
            int fortune = 0;
            for (int i = 0; i < blocks; i++) {
                normal += total(mine(arena, miner, ore, stack("netherite_pickaxe")));
                fortune += total(mine(arena, miner, ore, enchanted("netherite_pickaxe", Enchantments.BLOCK_FORTUNE, 3)));
            }
            arena.expect(normal > 0 && fortune > normal * 1.25, String.format(Locale.ROOT,
                    "%s should give clearly more with Fortune III: %.2f per block without, %.2f with it", ore, normal / (double) blocks, fortune / (double) blocks));
        }
        arena.succeed();
    }

    /**
     * WHAT: A pickaxe with Silk Touch gives the ore block itself, for all ores of the mod.
     * WHY: MT-5 (Minecraft).
     * HOW: A player mines every ore once with a Silk Touch pickaxe that is good enough for it; exactly that one block must drop.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void ores_dropThemselvesWithSilkTouch(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        for (String ore : both(both(HACKSILVER_ORES, SVARTALFHEIM_ORES), ASGARDIAN_ORES)) {
            Map<String, Integer> drops = mine(arena, miner, ore, enchanted("divinerelics:svartalfheim_steel_pickaxe", Enchantments.SILK_TOUCH, 1));
            arena.expect(drops.equals(Map.of(ore, 1)), ore + " should drop itself with Silk Touch but dropped " + drops);
        }
        arena.succeed();
    }

    /**
     * WHAT: No block of the mod vanishes without a trace when it is mined with the right tool. Only what nobody can break drops nothing.
     * WHY: MT-6 (Minecraft).
     * HOW: A player mines every block the mod adds with a Svartalfheim Steel pickaxe, the one tool that is right for all of them, except those that are as hard as bedrock.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void allBlocks_dropSomething(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        int checked = 0;
        for (Map.Entry<ResourceKey<Block>, Block> entry : ForgeRegistries.BLOCKS.getEntries()) {
            ResourceLocation id = entry.getKey().location();
            if (id.getNamespace().equals("divinerelics") && entry.getValue().defaultDestroyTime() >= 0.0F) {
                Map<String, Integer> drops = mine(arena, miner, id.toString(), stack("divinerelics:svartalfheim_steel_pickaxe"));
                arena.expect(!drops.isEmpty(), id + " drops nothing at all");
                checked++;
            }
        }
        arena.expect(checked >= 8, "The mod should have at least 8 blocks, only found " + checked);
        arena.expect(mine(arena, miner, "divinerelics:hacksilver_block", stack("iron_pickaxe")).equals(Map.of("divinerelics:hacksilver_block", 1)),
                "A Hacksilver Block should drop itself");
        arena.succeed();
    }

    /**
     * WHAT: Blocks which other mods mark as "needs netherite" can be mined with a netherite pickaxe, although this mod adds
     *       tool materials of its own. A diamond pickaxe stays too weak for them.
     * WHY: MT-10 (Minecraft).
     * HOW: For the length of this test the lodestone gets the "needs netherite tool" mark, like another mod would do it. A player
     *      then mines it with a netherite and with a diamond pickaxe.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void netheritePickaxe_minesBlocksThatNeedNetherite(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("miner", 0, 0, 0);
        List<TagKey<Block>> before = Blocks.LODESTONE.builtInRegistryHolder().tags().toList();
        List<TagKey<Block>> marked = new ArrayList<>(before);
        marked.add(Tags.Blocks.NEEDS_NETHERITE_TOOL);
        arena.expect(mine(arena, miner, "lodestone", stack("diamond_pickaxe")).size() == 1, "Test set-up: an unmarked lodestone should be easy to mine");
        setTags(Blocks.LODESTONE, marked);
        try {
            Map<String, Integer> diamond = mine(arena, miner, "lodestone", stack("diamond_pickaxe"));
            arena.expect(diamond.isEmpty(), "A diamond pickaxe should be too weak for a block that needs netherite, but got " + diamond);
            Map<String, Integer> netherite = mine(arena, miner, "lodestone", stack("netherite_pickaxe"));
            arena.expect(netherite.equals(Map.of("minecraft:lodestone", 1)), "A netherite pickaxe should mine a block that needs netherite, but got " + netherite);
        } finally {
            setTags(Blocks.LODESTONE, before);
        }
        arena.succeed();
    }

    // ---------------------------------------------------------------- crafting, smelting, repairing

    /**
     * WHAT: Four Hacksilver make one Compressed Hacksilver; nine nuggets make one raw steel, for both steels.
     * WHY: MT-1, MT-4 (Guide).
     * HOW: A player opens a crafting table, lays the items into the grid and takes the result. One nugget less must not work.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void nuggetsAndHacksilver_areCombinedInACraftingTable(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer crafter = arena.player("crafter", 0, 0, 0);
        String h = HACKSILVER;
        expectCrafted(arena, crafter, "divinerelics:compressed_hacksilver", h, h, "", h, h, "", "", "", "");
        for (String steel : List.of("svartalfheim_steel", "asgardian_steel")) {
            String n = "divinerelics:" + steel + "_nugget";
            expectCrafted(arena, crafter, "divinerelics:raw_" + steel, n, n, n, n, n, n, n, n, n);
            ItemStack fromEight = craft(arena, crafter, n, n, n, n, n, n, n, n, "");
            arena.expect(!fromEight.is(item("divinerelics:raw_" + steel)), "Eight nuggets should not be enough for raw " + steel);
        }
        arena.succeed();
    }

    /**
     * WHAT: Every recipe shown in the guidebook works in a crafting table (or furnace) and makes what the page is about.
     * WHY: MT-9 (Guide).
     * HOW: Reads all pages of the guidebook. For each crafting page a player lays the shown items into a real crafting table and
     *      takes the result; for each smelting page the game is asked what a furnace makes of the shown item. The results are
     *      compared with the list below, which was written by reading the book.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void guidebook_shownRecipesWork(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer crafter = arena.player("crafter", 0, 0, 0);
        Set<String> promised = new TreeSet<>(List.of("divine_mead", "draupnir_spear_base", "leviathan_handle", "leviathan_head", "leviathan_axe",
                "mjolnir_handle", "mjolnir_head", "compressed_hacksilver", "hacksilver_ingot", "raw_svartalfheim_steel", "svartalfheim_steel_ingot",
                "raw_asgardian_steel", "dwarven_compass"));
        for (String kind : TOOL_KINDS) {
            promised.add("svartalfheim_steel_" + kind);
            promised.add("asgardian_steel_" + kind);
        }
        RecipeManager recipes = arena.level().getRecipeManager();
        Set<String> made = new TreeSet<>();
        for (Map.Entry<String, JsonObject> entry : guidebookPages(arena)) {
            for (String field : List.of("recipe", "recipe2")) {
                if (!entry.getValue().has(field)) {
                    continue;
                }
                String shown = entry.getValue().get(field).getAsString();
                Recipe<?> recipe = recipes.byKey(new ResourceLocation(shown)).orElse(null);
                arena.expect(recipe != null, "The guidebook page " + entry.getKey() + " shows the recipe " + shown + ", which does not exist");
                ItemStack result;
                if (recipe instanceof ShapedRecipe shaped) {
                    List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
                    for (int i = 0; i < shaped.getIngredients().size(); i++) {
                        ItemStack[] choices = shaped.getIngredients().get(i).getItems();
                        grid.set(i / shaped.getWidth() * 3 + i % shaped.getWidth(), choices.length == 0 ? ItemStack.EMPTY : choices[0]);
                    }
                    result = craft(arena, crafter, grid);
                } else {
                    SimpleContainer oven = new SimpleContainer(recipe.getIngredients().get(0).getItems()[0]);
                    result = recipes.getRecipeFor(RecipeType.SMELTING, oven, arena.level()).map(r -> r.assemble(oven)).orElse(ItemStack.EMPTY);
                }
                arena.expect(!result.isEmpty(), "The recipe " + shown + " on the guidebook page " + entry.getKey() + " makes nothing");
                made.add(id(result.getItem()).replace("divinerelics:", ""));
            }
        }
        arena.expect(made.containsAll(promised), "These things should be craftable as shown in the guidebook, but are not: " + promised.stream().filter(name -> !made.contains(name)).toList());
        arena.succeed();
    }

    /**
     * WHAT: Whoever lost the guidebook can craft it from a book and Hacksilver.
     * WHY: EX-2 (Guide recipe).
     * HOW: A player crafts it in a crafting table and compares it with the one they were given when they joined.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void guidebook_canBeCrafted(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer reader = arena.player("reader", 0, 0, 0);
        arena.after(10, () -> {
            ItemStack given = reader.getInventory().items.stream().filter(stack -> stack.getHoverName().getString().equals("Divine Relics Guidebook"))
                    .findFirst().orElse(ItemStack.EMPTY).copy();
            arena.expect(!given.isEmpty(), "Test set-up: the player should have been given a guidebook to compare with");
            ItemStack crafted = craft(arena, reader, "book", HACKSILVER, "", "", "", "", "", "", "");
            arena.expect(ItemStack.matches(crafted, given), "A book and Hacksilver should make the guidebook, but made " + crafted.getHoverName().getString());
            arena.succeed();
        });
    }

    /**
     * WHAT: Nothing in the guidebook leads nowhere: every item, recipe, advancement, picture and link on its pages exists.
     * WHY: MT-9 (Guide).
     * HOW: Reads all files of the guidebook and looks up everything they mention.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void guidebook_everythingItMentionsExists(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, JsonObject> files = guidebookFiles(arena);
        List<String> missing = new ArrayList<>();
        files.forEach((name, file) -> {
            if (file.has("category") && !files.containsKey("categories/" + withoutMod(file.get("category").getAsString()))) {
                missing.add(name + ": category " + file.get("category"));
            }
            checkMentions(arena, name, file, files, missing);
        });
        arena.expect(files.size() >= 23, "The guidebook should have 5 categories and 18 entries, only found " + files.keySet());
        arena.expect(missing.isEmpty(), "The guidebook mentions things that do not exist: " + missing);
        arena.succeed();
    }

    /** Follows everything in a guidebook file (and in the pages inside it) that names something else. */
    private static void checkMentions(Arena arena, String name, JsonObject part, Map<String, JsonObject> files, List<String> missing) {
        for (Map.Entry<String, JsonElement> field : part.entrySet()) {
            List<String> values = new ArrayList<>();
            if (field.getValue().isJsonPrimitive()) {
                values.add(field.getValue().getAsString());
            } else if (field.getValue().isJsonArray()) {
                for (JsonElement element : field.getValue().getAsJsonArray()) {
                    if (element.isJsonObject()) {
                        checkMentions(arena, name, element.getAsJsonObject(), files, missing);
                    } else {
                        values.add(element.getAsString());
                    }
                }
            }
            for (String value : values) {
                boolean exists = switch (field.getKey()) {
                    case "icon", "item" -> ForgeRegistries.ITEMS.containsKey(new ResourceLocation(value));
                    case "recipe", "recipe2" -> arena.level().getRecipeManager().byKey(new ResourceLocation(value)).isPresent();
                    case "advancement" -> arena.level().getServer().getAdvancements().getAdvancement(new ResourceLocation(value)) != null;
                    case "entries" -> files.containsKey("entries/" + withoutMod(value));
                    case "images" -> Files.exists(ModList.get().getModFileById("divinerelics").getFile().findResource("assets", "divinerelics", withoutMod(value)));
                    default -> true;
                };
                if (!exists) {
                    missing.add(name + ": " + field.getKey() + " " + value);
                }
                // Links inside a text look like $(l:relics/mjolnir)Mjolnir$()
                Matcher link = Pattern.compile("\\$\\(l:([^)]*)\\)").matcher(value);
                while (link.find()) {
                    String target = withoutMod(link.group(1));
                    if (!files.containsKey("entries/" + target) && !files.containsKey("categories/" + target)) {
                        missing.add(name + ": link to " + target);
                    }
                }
            }
        }
    }

    /**
     * WHAT: A furnace turns Compressed Hacksilver into a Hacksilver Ingot and Raw Svartalfheim Steel into a Svartalfheim Steel
     *       Ingot. Raw Asgardian Steel cannot be smelted: only Brok and Sindri can do that.
     * WHY: MT-1, MT-4 (Guide).
     * HOW: Real furnaces with coal, one kind of material in each, plus blast furnaces and smokers with Raw Asgardian Steel.
     *      As soon as the two ingots are ready, the test waits 200 more ticks and checks that the Asgardian Steel is still raw.
     */
    @GameTest(template = Arena.SMALL, batch = "materials", timeoutTicks = 1000)
    public static void furnace_smeltsAllButAsgardianSteel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        AbstractFurnaceBlockEntity hacksilver = furnace(arena, -4, Blocks.FURNACE, "divinerelics:compressed_hacksilver");
        AbstractFurnaceBlockEntity svartalfheim = furnace(arena, -2, Blocks.FURNACE, "divinerelics:raw_svartalfheim_steel");
        List<AbstractFurnaceBlockEntity> impossible = List.of(
                furnace(arena, 0, Blocks.FURNACE, "divinerelics:raw_asgardian_steel"),
                furnace(arena, 2, Blocks.BLAST_FURNACE, "divinerelics:raw_asgardian_steel"),
                furnace(arena, 4, Blocks.SMOKER, "divinerelics:raw_asgardian_steel"));
        // Slot 2 is where a furnace puts the result, slot 0 is what is being smelted.
        arena.when(() -> !hacksilver.getItem(2).isEmpty() && !svartalfheim.getItem(2).isEmpty(), () -> {
            arena.expect(hacksilver.getItem(2).is(item("divinerelics:hacksilver_ingot")), "Compressed Hacksilver should become an ingot, not " + hacksilver.getItem(2));
            arena.expect(svartalfheim.getItem(2).is(item("divinerelics:svartalfheim_steel_ingot")), "Raw Svartalfheim Steel should become an ingot, not " + svartalfheim.getItem(2));
            arena.after(200, () -> {
                for (AbstractFurnaceBlockEntity furnace : impossible) {
                    arena.expect(furnace.getItem(2).isEmpty() && furnace.getItem(0).is(item("divinerelics:raw_asgardian_steel")),
                            "Raw Asgardian Steel should not be smeltable, but a " + id(furnace.getBlockState().getBlock().asItem()) + " made " + furnace.getItem(2));
                }
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Each tool of both steels can be repaired in an anvil with an ingot of its own steel, but not with the other one.
     * WHY: MT-11 (Minecraft).
     * HOW: A player puts a half broken tool and an ingot into a real anvil and looks at the result slot.
     */
    @GameTest(template = Arena.SMALL, batch = "materials")
    public static void steelTools_areRepairedWithTheirOwnIngot(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer smith = arena.player("smith", 0, 0, 0);
        arena.setBlock(2, 0, 0, Blocks.ANVIL);
        smith.rightClickBlock(arena.block(2, 0, 0), Direction.UP);
        arena.expect(smith.containerMenu instanceof AnvilMenu, "Test set-up: the anvil should open");
        for (String steel : List.of("svartalfheim_steel", "asgardian_steel")) {
            String otherSteel = steel.equals("asgardian_steel") ? "svartalfheim_steel" : "asgardian_steel";
            for (String kind : TOOL_KINDS) {
                ItemStack worn = stack("divinerelics:" + steel + "_" + kind);
                worn.setDamageValue(worn.getMaxDamage() / 2);
                ItemStack repaired = anvil(smith, worn, stack("divinerelics:" + steel + "_ingot"));
                arena.expect(repaired.is(worn.getItem()) && repaired.getDamageValue() < worn.getDamageValue(),
                        "A " + steel + " " + kind + " should be repaired by its own ingot; the anvil offers " + repaired + " with damage " + repaired.getDamageValue() + " of before " + worn.getDamageValue());
                ItemStack wrong = anvil(smith, worn, stack("divinerelics:" + otherSteel + "_ingot"));
                arena.expect(wrong.isEmpty(), "A " + steel + " " + kind + " should not be repaired by a " + otherSteel + " ingot, but the anvil offers " + wrong);
            }
        }
        arena.succeed();
    }

    // ---------------------------------------------------------------- how good the tools are

    /**
     * WHAT: Asgardian Steel tools last longer and hit harder than the Svartalfheim Steel ones.
     * WHY: MT-7 (Guide): "unparalleled in their power and durability within the mod".
     * HOW: For each kind of tool the durability shown in the tooltip is compared, and a player hits one dummy with each. A hoe
     *      only has to be as strong as the other, because in Minecraft all hoes hit equally hard.
     */
    @GameTest(template = Arena.SMALL, batch = "materials", timeoutTicks = 200)
    public static void asgardianTools_areTheStrongestAndMostDurable(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer fighter = arena.player("fighter", 0, 0, 0);
        for (int i = 0; i < TOOL_KINDS.size(); i++) {
            String kind = TOOL_KINDS.get(i);
            ItemStack asgardian = stack("divinerelics:asgardian_steel_" + kind);
            ItemStack svartalfheim = stack("divinerelics:svartalfheim_steel_" + kind);
            arena.expect(asgardian.getMaxDamage() > svartalfheim.getMaxDamage(), "An Asgardian Steel " + kind + " should last longer: "
                    + asgardian.getMaxDamage() + " uses against " + svartalfheim.getMaxDamage() + " of the Svartalfheim Steel one");
            Husk target = arena.dummy(i - 2, 0, 2, 100);
            arena.after(1 + 30 * i, () -> hitWith(arena, fighter, svartalfheim, target, weaker ->
                    // Ten ticks after a hit a mob can be hurt again.
                    arena.after(11, () -> hitWith(arena, fighter, asgardian, target, stronger ->
                            arena.expect(weaker > 0 && (kind.equals("hoe") ? stronger >= weaker : stronger > weaker), "An Asgardian Steel " + kind
                                    + " should hit harder: " + stronger + " damage against " + weaker + " of the Svartalfheim Steel one")))));
        }
        arena.after(160, arena::succeed);
    }

    /**
     * WHAT: The Svartalfheim Steel sword is ready for the next full blow sooner than any ordinary sword.
     * WHY: MT-8 (Guide): "allows for rapid strikes due to the material's lightness".
     * HOW: A player hits a dummy with each sword and the ticks are counted until the attack indicator is full again.
     */
    @GameTest(template = Arena.SMALL, batch = "materials", timeoutTicks = 400)
    public static void svartalfheimSword_strikesFasterThanOrdinarySwords(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer fighter = arena.player("fighter", 0, 0, 0);
        Husk target = arena.dummy(0, 0, 2, 1000);
        List<String> swords = List.of("divinerelics:svartalfheim_steel_sword", "wooden_sword", "stone_sword", "golden_sword", "iron_sword", "diamond_sword", "netherite_sword");
        measureSwords(arena, fighter, target, swords, new TreeMap<>());
    }

    private static void measureSwords(Arena arena, TestPlayer fighter, Husk target, List<String> left, Map<String, Integer> ticks) {
        if (left.isEmpty()) {
            int svartalfheim = ticks.remove("divinerelics:svartalfheim_steel_sword");
            ticks.forEach((sword, time) -> arena.expect(svartalfheim < time, "The Svartalfheim Steel sword should be faster: it needs "
                    + svartalfheim + " ticks between two full blows, a " + sword + " needs " + time));
            arena.succeed();
            return;
        }
        fighter.hold(stack(left.get(0)));
        arena.after(3, () -> {
            fighter.leftClick(target);
            int hitAt = arena.time();
            arena.expect(fighter.getAttackStrengthScale(0) < 1, "Test set-up: the attack indicator should start again after a blow");
            arena.when(() -> fighter.getAttackStrengthScale(0) >= 1, () -> {
                ticks.put(left.get(0), arena.time() - hitAt);
                measureSwords(arena, fighter, target, left.subList(1, left.size()), ticks);
            });
        });
    }

    // ---------------------------------------------------------------- helpers

    private static Item item(String id) {
        ResourceLocation location = new ResourceLocation(id);
        if (!ForgeRegistries.ITEMS.containsKey(location)) {
            throw new IllegalArgumentException("There is no item " + id);
        }
        return ForgeRegistries.ITEMS.getValue(location);
    }

    private static ItemStack stack(String id) {
        return new ItemStack(item(id));
    }

    private static String id(Item item) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(item));
    }

    private static ItemStack enchanted(String id, Enchantment enchantment, int level) {
        ItemStack stack = stack(id);
        stack.enchant(enchantment, level);
        return stack;
    }

    private static List<String> both(List<String> first, List<String> second) {
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    private static int total(Map<String, Integer> drops) {
        return drops.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** The player mines one block next to them with this tool. Returns what dropped (item name and number) and picks it up. */
    private static Map<String, Integer> mine(Arena arena, TestPlayer miner, String block, ItemStack tool) {
        arena.setBlock(2, 0, 2, ForgeRegistries.BLOCKS.getValue(new ResourceLocation(block)));
        miner.hold(tool);
        miner.gameMode.destroyBlock(arena.block(2, 0, 2));
        arena.expect(arena.level().isEmptyBlock(arena.block(2, 0, 2)), "Test set-up: " + block + " should be gone after mining it");
        Map<String, Integer> drops = new TreeMap<>();
        for (ItemEntity drop : arena.find(ItemEntity.class)) {
            drops.merge(id(drop.getItem().getItem()), drop.getItem().getCount(), Integer::sum);
            drop.discard();
        }
        return drops;
    }

    /** Gives a vanilla block other tags than its data files do, as another mod's data would. */
    private static void setTags(Block block, List<TagKey<Block>> tags) {
        try {
            Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
            bind.setAccessible(true);
            bind.invoke(Registry.BLOCK.getHolderOrThrow(Registry.BLOCK.getResourceKey(block).orElseThrow()), tags);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** All categories and entries of the guidebook, by their short name, for example "entries/relics/mjolnir". */
    private static Map<String, JsonObject> guidebookFiles(Arena arena) {
        Map<String, JsonObject> files = new TreeMap<>();
        String folder = "patchouli_books/divinerelics_guidebook/en_us";
        arena.level().getServer().getResourceManager().listResources(folder, file -> file.getPath().endsWith(".json")).forEach((file, resource) -> {
            try (Reader reader = resource.openAsReader()) {
                files.put(file.getPath().substring(folder.length() + 1).replace(".json", ""), JsonParser.parseReader(reader).getAsJsonObject());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        return files;
    }

    /** All pages of all entries, each with the name of its entry. */
    private static List<Map.Entry<String, JsonObject>> guidebookPages(Arena arena) {
        List<Map.Entry<String, JsonObject>> pages = new ArrayList<>();
        guidebookFiles(arena).forEach((name, file) -> {
            if (file.has("pages")) {
                file.getAsJsonArray("pages").forEach(page -> pages.add(Map.entry(name, page.getAsJsonObject())));
            }
        });
        return pages;
    }

    private static String withoutMod(String id) {
        return id.replace("divinerelics:", "");
    }

    /**
     * The player lays nine items (row by row, "" = empty) into a crafting table and takes what comes out. Returns the result,
     * or nothing if there is none.
     */
    private static ItemStack craft(Arena arena, TestPlayer crafter, String... grid) {
        List<ItemStack> stacks = new ArrayList<>();
        for (String id : grid) {
            stacks.add(id.isEmpty() ? ItemStack.EMPTY : stack(id));
        }
        return craft(arena, crafter, stacks);
    }

    private static ItemStack craft(Arena arena, TestPlayer crafter, List<ItemStack> grid) {
        arena.setBlock(0, 0, 2, Blocks.CRAFTING_TABLE);
        crafter.hold(ItemStack.EMPTY);
        crafter.rightClickBlock(arena.block(0, 0, 2), Direction.UP);
        arena.expect(crafter.containerMenu instanceof CraftingMenu, "Test set-up: the crafting table should open");
        // Slot 0 is the result, slots 1 to 9 are the grid.
        for (int i = 0; i < 9; i++) {
            crafter.containerMenu.getSlot(1 + i).set(grid.get(i).copy());
        }
        crafter.containerMenu.clicked(0, 0, ClickType.PICKUP, crafter);
        ItemStack result = crafter.containerMenu.getCarried().copy();
        if (!result.isEmpty()) {
            for (int i = 0; i < 9; i++) {
                ItemStack left = crafter.containerMenu.getSlot(1 + i).getItem();
                arena.expect(left.isEmpty(), "Crafting " + result + " should use up everything in the grid, but there still is " + left);
            }
        }
        for (int i = 0; i < 9; i++) {
            crafter.containerMenu.getSlot(1 + i).set(ItemStack.EMPTY);
        }
        crafter.containerMenu.setCarried(ItemStack.EMPTY);
        crafter.closeContainer();
        return result;
    }

    private static void expectCrafted(Arena arena, TestPlayer crafter, String result, String... grid) {
        ItemStack crafted = craft(arena, crafter, grid);
        arena.expect(crafted.is(item(result)) && crafted.getCount() == 1, "The crafting table should make one " + result + " but made " + crafted);
    }

    /** A burning furnace with one item in it, in the back of the arena. */
    private static AbstractFurnaceBlockEntity furnace(Arena arena, int x, Block kind, String content) {
        arena.setBlock(x, 0, 4, kind);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) arena.level().getBlockEntity(arena.block(x, 0, 4));
        furnace.setItem(0, stack(content));
        furnace.setItem(1, new ItemStack(Items.COAL, 4));
        return furnace;
    }

    /** What the open anvil offers for these two items. */
    private static ItemStack anvil(TestPlayer smith, ItemStack left, ItemStack right) {
        smith.containerMenu.getSlot(0).set(left.copy());
        smith.containerMenu.getSlot(1).set(right.copy());
        return smith.containerMenu.getSlot(2).getItem().copy();
    }

    /** The player takes the weapon, hits the target two ticks later and tells the damage. */
    private static void hitWith(Arena arena, TestPlayer fighter, ItemStack weapon, Husk target, Consumer<Float> damage) {
        fighter.hold(weapon);
        arena.after(3, () -> {
            float before = target.getHealth();
            fighter.leftClick(target);
            damage.accept(TestPlayer.lost(target, before));
        });
    }
}
