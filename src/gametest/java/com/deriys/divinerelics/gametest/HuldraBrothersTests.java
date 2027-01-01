package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import io.netty.buffer.Unpooled;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Brok and Sindri, the Huldra brothers: what they sell, how they gain levels and restock, and that nothing can harm, change or
 * remove them.
 * <p>
 * All trading here goes through the real trading screen: right-click, put the payment in, take the result.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HuldraBrothersTests {

    // ---------------------------------------------------------------- trading

    /**
     * WHAT: Right-clicking Brok or Sindri opens the trading screen with their offers.
     * WHY: BS-1 (Guide).
     * HOW: A player right-clicks each of them. The player's client must be told to open a trading screen and what is on offer.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers")
    public static void brothers_openTheirOffersOnRightClick(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (AbstractVillager brother : bothBrothers(arena)) {
            TestPlayer player = arena.player("customer", 0, 0, 3);
            arena.expect(!(player.containerMenu instanceof MerchantMenu), "Set-up: no trading screen should be open yet");
            ClientboundMerchantOffersPacket shop = open(arena, player, brother);
            arena.expect(player.packets(ClientboundOpenScreenPacket.class).size() == 1, name(brother) + ": the screen should be opened once");
            arena.expect(!shop.getOffers().isEmpty(), name(brother) + " offers nothing");
            player.closeContainer();
        }
        arena.succeed();
    }

    /**
     * WHAT: Both brothers start with two offers of materials and get two more with every level, up to six at level 3. What they join to relics is on offer from the beginning.
     * WHY: BS-2, BS-11 (Changes, Minecraft, Decision).
     * HOW: A player buys everything again and again until each brother has nothing more to learn, and counts the offers at every visit. Between two
     * visits the shelves are refilled by the test, so nobody has to wait for the restocking.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers", timeoutTicks = 1500)
    public static void brothers_unlockTwoOffersPerLevel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Set<AbstractVillager> masters = new HashSet<>();
        for (AbstractVillager brother : bothBrothers(arena)) {
            Set<Integer> levels = new HashSet<>();
            becomeMaster(arena, arena.player("regular", 0, 0, 3), brother, shop -> {
                levels.add(shop.getVillagerLevel());
                long materials = shop.getOffers().stream().filter(HuldraBrothersTests::isMaterial).count();
                arena.expect(materials == 2L * shop.getVillagerLevel(), name(brother) + " has " + materials + " offers of materials at level " + shop.getVillagerLevel() + ", should be " + 2 * shop.getVillagerLevel());
                arena.expect(shop.getOffers().stream().anyMatch(HuldraBrothersTests::isJoining), name(brother) + " joins nothing at level " + shop.getVillagerLevel());
            }, () -> {
                arena.expect(levels.equals(Set.of(1, 2, 3)), name(brother) + " should go through the levels 1 to 3, but it was " + levels);
                masters.add(brother);
                if (masters.size() == 2) {
                    arena.succeed();
                }
            });
        }
    }

    /**
     * WHAT: One Brok and one Sindri together sell everything the guidebook sends you to them for, and the trades really work.
     * WHY: WR-7 (Decision), BS-3 (Guide).
     * HOW: Three pairs of brothers are made masters by trading. In every single pair, each promised item must be on offer, with the
     * ingredients the guidebook names, and a player must be able to buy it.
     */
    @GameTest(template = Arena.LARGE, batch = "brothers", timeoutTicks = 4000)
    public static void brothers_togetherSellEverythingFromTheGuidebook(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<Item, List<Item>> promised = new LinkedHashMap<>(); // item -> ingredients the guidebook names
        promised.put(DRItems.MUTE_FORK.get(), List.of());
        promised.put(DRItems.GUARDIAN_SHIELD.get(), List.of(DRItems.TRAVELLER_BREASTPLATE.get(), DRItems.CRACKED_SHIELD.get()));
        promised.put(DRItems.LEVIATHAN_AXE.get(), List.of(DRItems.FROZEN_FLAME.get(), DRItems.LEVIATHAN_HEAD.get()));
        promised.put(DRItems.BLADES_OF_CHAOS.get(), List.of(DRItems.CHAOS_FLAME.get(), DRItems.CHAOS_CHAINS.get()));
        promised.put(DRItems.HEIMDALL_GAUNTLET.get(), List.of(DRItems.BIFROST_CRYSTAL.get(), DRItems.ASGARDIAN_STEEL_INGOT.get()));
        promised.put(DRItems.YGGDRASIL_BRANCH.get(), List.of(DRItems.WORLD_TREE_HEARTWOOD.get(), DRItems.URD_CLAY.get()));
        promised.put(DRItems.FROZEN_FLAME.get(), List.of(DRItems.FROZEN_FLAME_SHARD.get(), DRItems.ASGARDIAN_STEEL_INGOT.get()));
        promised.put(DRItems.CHAOS_FLAME.get(), List.of(DRItems.CHAOS_FLAME_EMBER.get(), DRItems.ASGARDIAN_STEEL_INGOT.get()));
        promised.put(DRItems.TRAVELLER_BREASTPLATE.get(), List.of(DRItems.TRAVELLER_PLATE.get(), DRItems.ASGARDIAN_STEEL_INGOT.get()));
        promised.put(DRItems.WORLD_TREE_HEARTWOOD.get(), List.of(DRItems.WORLD_TREE_SPLINTER.get(), DRItems.ASGARDIAN_STEEL_INGOT.get()));
        promised.put(DRItems.DRAUPNIR_RING.get(), List.of(DRItems.DRAUPNIR_RINGS.get()));
        promised.put(DRItems.YGGDRASIL_SEED.get(), List.of(DRItems.YGGDRASIL_SEED_PIECE.get(), DRItems.BIFROST_SPARK.get()));
        promised.put(DRItems.MJOLNIR.get(), List.of(DRItems.MJOLNIR_HANDLE.get(), DRItems.MJOLNIR_HEAD.get()));
        promised.put(DRItems.DRAUPNIR_SPEAR.get(), List.of(DRItems.DRAUPNIR_SPEAR_BASE.get(), DRItems.DRAUPNIR_RING.get()));
        promised.put(DRItems.ASGARDIAN_STEEL_INGOT.get(), List.of(DRItems.RAW_ASGARDIAN_STEEL.get()));

        int[] finishedPairs = {0};
        for (int pair = 0; pair < 3; pair++) {
            Set<Item> bought = new HashSet<>();
            int[] masters = {0};
            for (AbstractVillager brother : List.of(arena.spawn(DREntityTypes.BROK.get(), pair * 6 - 6, 0, 0), arena.spawn(DREntityTypes.SINDRI.get(), pair * 6 - 6, 0, 6))) {
                TestPlayer player = arena.player("collector", 0, 0, 12);
                becomeMaster(arena, player, brother, shop -> {
                }, () -> {
                    ClientboundMerchantOffersPacket shop = open(arena, player, brother);
                    for (int i = 0; i < shop.getOffers().size(); i++) {
                        MerchantOffer offer = shop.getOffers().get(i);
                        List<Item> ingredients = promised.get(offer.getResult().getItem());
                        if (ingredients != null && ingredients.stream().allMatch(item -> offer.getCostA().is(item) || offer.getCostB().is(item))) {
                            buy(arena, player, shop, i);
                            bought.add(offer.getResult().getItem());
                        }
                    }
                    player.closeContainer();
                    if (++masters[0] == 2) {
                        List<Item> missing = promised.keySet().stream().filter(item -> !bought.contains(item)).toList();
                        arena.expect(missing.isEmpty(), "This Brok and this Sindri do not sell (or not for the ingredients in the guidebook): " + missing);
                        if (++finishedPairs[0] == 3) {
                            arena.succeed();
                        }
                    }
                });
            }
        }
    }

    /**
     * WHAT: Trading with either brother grants the advancement "Trade Relations".
     * WHY: BS-10 (Text: "Trade with Brok and Sindri").
     * HOW: Two players each buy one thing, one from Brok, the other from Sindri. Before the purchase they must not have the advancement, afterwards they must.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers")
    public static void brothers_tradingGrantsTradeRelations(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Advancement tradeRelations = arena.level().getServer().getAdvancements().getAdvancement(new ResourceLocation("divinerelics", "brok_and_sindri_trade"));
        arena.expect(tradeRelations != null, "The advancement \"Trade Relations\" does not exist in the game");
        for (AbstractVillager brother : bothBrothers(arena)) {
            TestPlayer player = arena.player("trader", 0, 0, 3);
            ClientboundMerchantOffersPacket shop = open(arena, player, brother);
            arena.expect(!player.getAdvancements().getOrStartProgress(tradeRelations).isDone(), "Looking at the offers of " + name(brother) + " is not trading yet");
            buy(arena, player, shop, 0);
            player.closeContainer();
            arena.expect(player.getAdvancements().getOrStartProgress(tradeRelations).isDone(), "A trade with " + name(brother) + " did not grant \"Trade Relations\"");
        }
        arena.succeed();
    }

    /**
     * WHAT: Trading with somebody else does not grant "Trade Relations".
     * WHY: BS-10 (Text: "Trade with Brok and Sindri").
     * HOW: A player buys something from a wandering trader and must not have the advancement afterwards.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers")
    public static void brothers_tradingWithOthersGrantsNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Advancement tradeRelations = arena.level().getServer().getAdvancements().getAdvancement(new ResourceLocation("divinerelics", "brok_and_sindri_trade"));
        arena.expect(tradeRelations != null, "The advancement \"Trade Relations\" does not exist in the game");
        TestPlayer player = arena.player("stranger", 0, 0, 3);
        AbstractVillager trader = arena.spawn(EntityType.WANDERING_TRADER, 0, 0, 0);
        buy(arena, player, open(arena, player, trader), 0);
        player.closeContainer();
        arena.expect(!player.getAdvancements().getOrStartProgress(tradeRelations).isDone(), "A trade with a wandering trader granted \"Trade Relations\"");
        arena.succeed();
    }

    /**
     * WHAT: Level, experience and offers of the brothers are the same after the game was saved and loaded.
     * WHY: BS-9 (Changes).
     * HOW: A player trades with each of them until they are at level 2 and buys once more. They are saved, removed and loaded
     * again, as it happens with the area around a shop. The trading screen must show the same as before.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers", timeoutTicks = 300)
    public static void brothers_keepLevelAndExperienceWhenLoaded(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] checked = {0};
        for (AbstractVillager brother : bothBrothers(arena)) {
            TestPlayer player = arena.player("old friend", 0, 0, 3);
            sellOut(arena, player, brother);
            arena.after(60, () -> {
                ClientboundMerchantOffersPacket shop = open(arena, player, brother);
                arena.expect(shop.getVillagerLevel() == 2, "Set-up: " + name(brother) + " should be at level 2, is at " + shop.getVillagerLevel());
                buy(arena, player, shop, 2);
                player.closeContainer();
                ClientboundMerchantOffersPacket before = open(arena, player, brother);
                player.closeContainer();
                AbstractVillager loaded = load(arena, saveAndRemove(brother));
                arena.after(5, () -> {
                    ClientboundMerchantOffersPacket after = open(arena, player, loaded);
                    arena.expect(after.getVillagerLevel() == before.getVillagerLevel() && after.getVillagerXp() == before.getVillagerXp(), name(brother) + " had level "
                            + before.getVillagerLevel() + " and " + before.getVillagerXp() + " experience, after loading it is level " + after.getVillagerLevel() + " and " + after.getVillagerXp());
                    arena.expect(after.getOffers().createTag().equals(before.getOffers().createTag()), name(brother) + " has other offers after loading");
                    if (++checked[0] == 2) {
                        arena.succeed();
                    }
                });
            });
        }
    }

    /**
     * WHAT: A brother from a world of an older version, who saved offers that no longer exist, has the new ones as soon as he is loaded, and what was sold out still is.
     * WHY: BS-12 (Decision).
     * HOW: Brok is saved as such a master: with level 5, his first offer sold out, and the Frozen Flame for perfect steel. After loading, that trade must be gone and the shards must be on offer.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers")
    public static void brothers_fromOldWorldsHaveTheNewOffers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("old friend", 0, 0, 3);
        AbstractVillager brok = bothBrothers(arena).stream().filter(brother -> brother.getType() == DREntityTypes.BROK.get()).findFirst().orElseThrow();
        MerchantOffer first = brok.getOffers().get(0);
        while (!first.isOutOfStock()) {
            first.increaseUses();
        }
        brok.getOffers().removeIf(HuldraBrothersTests::isJoining);
        brok.getOffers().add(new MerchantOffer(new ItemStack(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), 2), new ItemStack(DRItems.FROZEN_FLAME.get()), 1, 120, 40F));
        CompoundTag saved = saveAndRemove(brok);
        saved.putInt("TradeLevel", 5);
        AbstractVillager loaded = load(arena, saved);
        ClientboundMerchantOffersPacket shop = open(arena, player, loaded);
        List<MerchantOffer> flames = shop.getOffers().stream().filter(offer -> offer.getResult().is(DRItems.FROZEN_FLAME.get())).toList();
        arena.expect(flames.size() == 1 && flames.get(0).getCostA().is(DRItems.FROZEN_FLAME_SHARD.get()), "Brok should make the Frozen Flame of shards and nothing else, but offers it " + flames.size() + " times");
        arena.expect(shop.getVillagerLevel() == 3 && shop.getOffers().stream().filter(HuldraBrothersTests::isMaterial).count() == 6, "He should be at level 3 with six offers of materials, is at " + shop.getVillagerLevel());
        arena.expect(shop.getOffers().get(0).isOutOfStock(), "What was sold out is there again after loading");
        arena.succeed();
    }

    // ---------------------------------------------------------------- safety

    /**
     * WHAT: Players cannot hurt the brothers, neither with a sword nor with an arrow.
     * WHY: BS-6 (Changes).
     * HOW: A player strikes Brok, Sindri and an ordinary villager with a netherite sword and shoots an arrow at each. Only the villager may lose health.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers", timeoutTicks = 200)
    public static void brothers_cannotBeHurtByPlayers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("bully", 0, 0, 4);
        player.hold(Items.NETHERITE_SWORD);
        AbstractVillager villager = arena.passive(EntityType.VILLAGER, 5, 0, 0);
        List<AbstractVillager> all = List.of(arena.passive(DREntityTypes.BROK.get(), -5, 0, 0), arena.passive(DREntityTypes.SINDRI.get(), 0, 0, 0), villager);
        Map<Entity, Float> health = new LinkedHashMap<>();
        arena.after(3, () -> {
            for (AbstractVillager target : all) {
                target.setNoAi(true); // stays where it is
                health.put(target, target.getHealth());
                player.leftClick(target);
            }
            arena.expect(villager.getHealth() < health.get(villager), "Set-up: the sword should hurt a villager");
            for (AbstractVillager brother : all.subList(0, 2)) {
                arena.expect(brother.getHealth() == health.get(brother), name(brother) + " lost " + (health.get(brother) - brother.getHealth()) + " health by the player's sword");
            }
        });
        arena.after(30, () -> all.forEach(target -> {
            health.put(target, target.getHealth());
            Arrow arrow = new Arrow(arena.level(), player);
            arrow.setPos(target.position().add(0, 1, 2));
            arrow.setDeltaMovement(0, 0, -1.5);
            arena.add(arrow);
        }));
        arena.after(50, () -> {
            arena.expect(villager.getHealth() < health.get(villager), "Set-up: the arrow should hurt a villager");
            for (AbstractVillager brother : all.subList(0, 2)) {
                arena.expect(brother.getHealth() == health.get(brother), name(brother) + " lost " + (health.get(brother) - brother.getHealth()) + " health by the player's arrow");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Lightning does not turn the brothers into witches, as it does with villagers.
     * WHY: BS-6 (Changes).
     * HOW: One lightning bolt each strikes Brok, Sindri and an ordinary villager. The villager must become a witch; the brothers must still be there.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers", timeoutTicks = 200)
    public static void brothers_lightningDoesNotChangeThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        // Lightning reaches three blocks far, so every bolt strikes only one of them.
        List<Mob> all = List.of(arena.passive(DREntityTypes.BROK.get(), -5, 0, 0), arena.passive(DREntityTypes.SINDRI.get(), 0, 0, 0), arena.passive(EntityType.VILLAGER, 5, 0, 0));
        List<Entity> bolts = new ArrayList<>();
        arena.after(3, () -> all.forEach(target -> {
            Vec3 pos = arena.relative(target.position());
            bolts.add(arena.spawn(EntityType.LIGHTNING_BOLT, pos.x, pos.y, pos.z));
        }));
        arena.when(() -> !bolts.isEmpty() && bolts.stream().allMatch(Entity::isRemoved), () -> {
            arena.expect(all.get(2).isRemoved(), "Set-up: the villager should have become a witch");
            arena.expect(all.get(0).isAlive() && !all.get(0).isRemoved(), "Brok is gone after the lightning");
            arena.expect(all.get(1).isAlive() && !all.get(1).isRemoved(), "Sindri is gone after the lightning");
            arena.expect(arena.find(Witch.class).size() == 1, "There should be exactly one witch (from the villager), but there are " + arena.find(Witch.class).size());
            arena.succeed();
        });
    }

    /**
     * WHAT: The brothers never turn into zombies.
     * WHY: BS-6 (Changes).
     * HOW: A zombie kills eight Broks and eight Sindris, then 16 villagers. On Normal every second villager becomes a zombie
     * villager, so there must be some of these; there must be none after the death of the brothers.
     */
    @GameTest(template = Arena.SMALL, batch = "brothers", timeoutTicks = 200)
    public static void brothers_neverBecomeZombies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        DraugrTests.onNormalDifficulty(arena);
        Zombie zombie = arena.passive(EntityType.ZOMBIE, 0, 0, 5);
        for (int i = 0; i < 8; i++) {
            killedBy(arena, zombie, DREntityTypes.BROK.get());
            killedBy(arena, zombie, DREntityTypes.SINDRI.get());
        }
        int fromBrothers = arena.find(Zombie.class).size() - 1;
        for (int i = 0; i < 16; i++) {
            killedBy(arena, zombie, EntityType.VILLAGER);
        }
        arena.expect(!arena.find(ZombieVillager.class).isEmpty(), "Set-up: some villagers should have become zombies");
        arena.expect(fromBrothers == 0, fromBrothers + " of the 16 brothers became zombies");
        arena.succeed();
    }

    private static void killedBy(Arena arena, Zombie zombie, EntityType<? extends Mob> type) {
        Mob victim = arena.passive(type, 0, 0, 0);
        victim.hurt(DamageSource.mobAttack(zombie), 1000);
        arena.expect(!victim.isAlive() || victim.isRemoved(), "Set-up: the zombie should have killed " + type.toShortString());
        victim.discard();
    }

    /**
     * WHAT: The brothers never take a job: a work place next to them stays free, and their offers do not change.
     * WHY: BS-6 (Changes).
     * HOW: Brok and Sindri stand next to a lectern in one half of the arena, a jobless villager next to another lectern in the other half.
     * When the villager has become a librarian, a second villager joins the brothers and must be able to take the lectern there.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersJobs", timeoutTicks = 1500)
    public static void brothers_neverTakeJobs(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        long timeBefore = arena.level().getDayTime();
        arena.level().setDayTime(3000); // working hours
        divide(arena);
        arena.setBlock(-3, 0, -3, Blocks.LECTERN);
        arena.setBlock(3, 0, -3, Blocks.LECTERN);
        TestPlayer player = arena.player("observer", -4, 0, 4);
        List<AbstractVillager> brothers = List.of(arena.spawn(DREntityTypes.BROK.get(), -2, 0, 0), arena.spawn(DREntityTypes.SINDRI.get(), -4, 0, 0));
        List<String> offers = brothers.stream().map(brother -> offersOf(arena, player, brother)).toList();
        Villager jobless = arena.spawn(EntityType.VILLAGER, 3, 0, 0);
        arena.when(() -> isLibrarian(jobless), () -> arena.after(200, () -> {
            arena.expect(brothers.stream().map(brother -> offersOf(arena, player, brother)).toList().equals(offers), "The brothers changed their offers next to a lectern");
            Villager second = arena.spawn(EntityType.VILLAGER, -3, 0, 1);
            DraugrTests.within(arena, 800, () -> isLibrarian(second), () -> "The lectern next to the brothers is taken, no villager can work there", () -> {
                arena.level().setDayTime(timeBefore);
                arena.succeed();
            });
        }));
        arena.after(600, () -> arena.expect(isLibrarian(jobless), "Set-up: the villager should have become a librarian"));
    }

    private static boolean isLibrarian(Villager villager) {
        return villager.getVillagerData().getProfession() == VillagerProfession.LIBRARIAN;
    }

    private static String offersOf(Arena arena, TestPlayer player, AbstractVillager brother) {
        String offers = open(arena, player, brother).getOffers().createTag().toString();
        player.closeContainer();
        return offers;
    }

    /**
     * WHAT: The brothers never have children.
     * WHY: BS-6 (Changes).
     * HOW: Two Broks and two Sindris get bread and free beds in one half of the arena, two villagers in the other half.
     * When the villagers have a child, there must still be exactly four brothers, all of them grown up.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersFamily", timeoutTicks = 4000)
    public static void brothers_neverBreed(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        long timeBefore = arena.level().getDayTime();
        arena.level().setDayTime(1000); // villagers only do this in their free time
        divide(arena);
        for (int x : new int[]{-5, -4, -3, -2, 2, 3, 4, 5}) {
            arena.setBlock(x, 0, -6, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
            arena.setBlock(x, 0, -5, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH));
        }
        List<AgeableMob> brothers = List.of(arena.spawn(DREntityTypes.BROK.get(), -2, 0, 0), arena.spawn(DREntityTypes.BROK.get(), -4, 0, 0),
                arena.spawn(DREntityTypes.SINDRI.get(), -2, 0, 2), arena.spawn(DREntityTypes.SINDRI.get(), -4, 0, 2));
        arena.spawn(EntityType.VILLAGER, 2, 0, 0);
        arena.spawn(EntityType.VILLAGER, 4, 0, 0);
        for (double x : new double[]{-4, -3, -2, 2, 3, 4}) {
            Vec3 pos = arena.at(x, 0.5, 1);
            arena.add(new ItemEntity(arena.level(), pos.x, pos.y, pos.z, new ItemStack(Items.BREAD, 16)));
        }
        DraugrTests.within(arena, 3800, () -> arena.find(Villager.class).size() > 2, () -> "Set-up: the villagers should have had a child", () -> {
            arena.level().setDayTime(timeBefore);
            List<AgeableMob> now = arena.find(AgeableMob.class).stream().filter(mob -> !(mob instanceof Villager)).toList();
            arena.expect(now.size() == brothers.size() && now.stream().noneMatch(AgeableMob::isBaby), "There were four brothers, now there are " + now.size());
            arena.succeed();
        });
    }

    /**
     * WHAT: A brother who is attacked by a monster strikes back.
     * WHY: BS-7 (Changes).
     * HOW: A husk with a lot of health hunts Brok, another one hunts Sindri, each pair in its own half of the arena. Each husk must
     * first hurt its brother and then be hurt by him.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersFight", timeoutTicks = 700)
    public static void brothers_strikeBackWhenAttacked(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        divide(arena);
        int[] done = {0};
        for (AbstractVillager brother : bothBrothers(arena)) {
            Husk husk = arena.spawn(EntityType.HUSK, arena.relative(brother.position()).x, 0, 5);
            husk.setBaby(false);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            husk.setHealth(1000);
            float unhurt = brother.getHealth();
            DraugrTests.within(arena, 400, () -> husk.getLastHurtByMob() == brother, () -> name(brother) + " did not strike back within 20 seconds, he lost " + (unhurt - brother.getHealth()) + " health", () -> {
                arena.expect(brother.getHealth() < unhurt, name(brother) + " struck first, he was not attacked yet");
                if (++done[0] == 2) {
                    arena.succeed();
                }
            });
        }
    }

    /**
     * WHAT: When a monster hits one of the brothers, the other one helps him.
     * WHY: BS-7 (Changes: they "stand by each other").
     * HOW: Brok and Sindri stand side by side, a harmless husk right in front of both, and nobody can be pushed away, so nobody has to walk.
     * They ignore it for three seconds. Then it hits Brok once; both must strike it. After that the same with Sindri as the victim.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersHelp", timeoutTicks = 700)
    public static void brothers_helpEachOther(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        bothStrikeBack(arena, true, () -> bothStrikeBack(arena, false, arena::succeed));
    }

    private static void bothStrikeBack(Arena arena, boolean brokIsHit, Runnable then) {
        Husk husk = arena.dummy(0, 0, 1.1, 1000);
        AbstractVillager brok = arena.spawn(DREntityTypes.BROK.get(), -0.5, 0, 0);
        AbstractVillager sindri = arena.spawn(DREntityTypes.SINDRI.get(), 0.5, 0, 0);
        List.of(husk, brok, sindri).forEach(mob -> mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1));
        AbstractVillager attacked = brokIsHit ? brok : sindri;
        AbstractVillager brother = brokIsHit ? sindri : brok;
        Set<Entity> attackers = DraugrTests.AttackLog.of(husk);
        arena.after(60, () -> {
            arena.expect(attackers.isEmpty(), "The brothers attacked the husk although it had not done anything");
            husk.doHurtTarget(attacked);
            arena.after(200, () -> {
                arena.expect(attackers.contains(attacked), name(attacked) + " was hit but did not strike back");
                arena.expect(attackers.contains(brother), name(attacked) + " was hit and struck back, but " + name(brother) + " did not help him");
                List.of(husk, brok, sindri).forEach(Entity::discard);
                then.run();
            });
        });
    }

    /** Builds a wall through the middle of a small arena, so that there is a west and an east half. */
    private static void divide(Arena arena) {
        for (int z = -6; z <= 6; z++) {
            for (int y = 0; y < 3; y++) {
                arena.setBlock(0, y, z, Blocks.STONE);
            }
        }
    }

    /**
     * WHAT: The brothers never disappear, no matter how far away the players are, and not on Peaceful either.
     * WHY: BS-8 (Minecraft: villagers do not despawn).
     * HOW: The only player floats 200 blocks above the arena. An ordinary husk disappears at that distance, the brothers must stay.
     * Then the difficulty is Peaceful for a moment; they must still be there.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersAlone", timeoutTicks = 200)
    public static void brothers_neverDespawn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.player("far away", 0, 200, 0).setNoGravity(true);
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : List.of(DREntityTypes.BROK.get(), DREntityTypes.SINDRI.get(), EntityType.HUSK)) {
            Mob mob = type.create(arena.level()); // not arena.spawn: that would forbid it to disappear
            mob.moveTo(arena.at(mobs.size() * 3 - 3, 0, 0));
            mobs.add(arena.add(mob));
        }
        arena.after(100, () -> {
            arena.expect(mobs.get(2).isRemoved(), "Set-up: the husk should have disappeared");
            arena.expect(!mobs.get(0).isRemoved(), "Brok disappeared");
            arena.expect(!mobs.get(1).isRemoved(), "Sindri disappeared");
            Difficulty before = arena.level().getDifficulty();
            arena.level().getServer().setDifficulty(Difficulty.PEACEFUL, true);
            arena.after(5, () -> {
                arena.level().getServer().setDifficulty(before, true);
                arena.expect(!mobs.get(0).isRemoved() && !mobs.get(1).isRemoved(), "The brothers disappeared on Peaceful");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- restocking

    /**
     * WHAT: When everything is sold out, the brothers have new supplies after 18000 ticks (15 minutes) at the latest.
     * WHY: BS-4 (Guide: sold out by morning, restocked by midnight; Setting: 18000 ticks, which is the same).
     * HOW: A player buys both brothers' two offers until they are sold out. After 15 seconds they must still be sold out. After 18000 ticks
     * the same two must be available again, and buying must work.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersRestock", timeoutTicks = 18400)
    public static void brothers_restockAfterSellingOut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("bulk buyer", 0, 0, 3);
        List<AbstractVillager> brothers = bothBrothers(arena);
        brothers.forEach(brother -> sellOut(arena, player, brother));
        arena.after(300, () -> brothers.forEach(brother -> expectSoldOut(arena, player, brother, true, "15 seconds after everything was sold")));
        arena.after(18000 + 40, () -> {
            for (AbstractVillager brother : brothers) {
                expectSoldOut(arena, player, brother, false, "18000 ticks after everything was sold");
                buy(arena, player, open(arena, player, brother), 0);
                player.closeContainer();
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The time until the restock also passes while nobody is near the shop or the game is closed.
     * WHY: BS-5 (Decision).
     * HOW: Brok is sold out, and soon after saved and removed, as if the area was unloaded. He is loaded again shortly before the 18000 ticks
     * are over and must have new supplies when they are. Sindri is sold out much later and saved and loaded in the same way: he must
     * still be sold out, so it is not the loading that refills the shelves.
     */
    @GameTest(template = Arena.SMALL, batch = "brothersRestock", timeoutTicks = 18400)
    public static void brothers_restockTimerRunsWhileUnloaded(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("traveller", 0, 0, 3);
        List<AbstractVillager> brothers = bothBrothers(arena);
        List<CompoundTag> saved = new ArrayList<>();
        sellOut(arena, player, brothers.get(0));
        arena.after(1000, () -> saved.add(saveAndRemove(brothers.get(0))));
        arena.after(15000, () -> sellOut(arena, player, brothers.get(1)));
        arena.after(15500, () -> saved.add(saveAndRemove(brothers.get(1))));
        arena.after(17900, () -> {
            AbstractVillager brok = load(arena, saved.get(0));
            AbstractVillager sindri = load(arena, saved.get(1));
            arena.after(140, () -> {
                expectSoldOut(arena, player, brok, false, "18000 ticks after everything was sold, most of them unloaded");
                expectSoldOut(arena, player, sindri, true, "3000 ticks after everything was sold");
                arena.succeed();
            });
        });
    }

    /** Looks at the first two offers, the ones a new customer finds. */
    private static void expectSoldOut(Arena arena, TestPlayer player, AbstractVillager brother, boolean soldOut, String when) {
        ClientboundMerchantOffersPacket shop = open(arena, player, brother);
        player.closeContainer();
        for (MerchantOffer offer : shop.getOffers().subList(0, 2)) {
            arena.expect(offer.isOutOfStock() == soldOut, name(brother) + "'s offer of " + offer.getResult() + " should be " + (soldOut ? "sold out " : "available again ") + when);
        }
    }

    // ---------------------------------------------------------------- how a player trades

    private static List<AbstractVillager> bothBrothers(Arena arena) {
        return List.of(arena.spawn(DREntityTypes.BROK.get(), -3, 0, 0), arena.spawn(DREntityTypes.SINDRI.get(), 3, 0, 0));
    }

    private static String name(Entity entity) {
        return entity.getType().getDescription().getString();
    }

    /** Right-clicks a merchant and returns what the player's trading screen shows at this moment. */
    private static ClientboundMerchantOffersPacket open(Arena arena, TestPlayer player, AbstractVillager brother) {
        player.clearMailbox();
        player.rightClickEntity(brother);
        List<ClientboundMerchantOffersPacket> shown = player.packets(ClientboundMerchantOffersPacket.class);
        arena.expect(player.containerMenu instanceof MerchantMenu && !shown.isEmpty(), "A right-click on " + name(brother) + " did not open the trading screen");
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        shown.get(shown.size() - 1).write(buffer); // a copy, otherwise it would change with the next trade
        return new ClientboundMerchantOffersPacket(buffer);
    }

    /** Buys an offer once in the open trading screen: clicks the offer, the payment moves in, takes the result with shift + click. */
    private static void buy(Arena arena, TestPlayer player, ClientboundMerchantOffersPacket shop, int index) {
        MerchantOffer offer = shop.getOffers().get(index);
        player.getInventory().clearContent();
        player.getInventory().add(offer.getCostA().copy());
        player.getInventory().add(offer.getCostB().copy());
        player.connection.handleSelectTrade(new ServerboundSelectTradePacket(index));
        player.containerMenu.clicked(2, 0, ClickType.QUICK_MOVE, player);
        ItemStack result = offer.getResult();
        int received = player.getInventory().countItem(result.getItem());
        arena.expect(received == result.getCount(), "The player paid for " + result + " but received " + received);
        arena.expect(player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).allMatch(stack -> stack.is(result.getItem())), "The payment for " + result + " was not taken");
        player.getInventory().clearContent();
    }

    /** What they make of the parts somebody brings. It never sells out. */
    private static boolean isJoining(MerchantOffer offer) {
        return offer.getMaxUses() > 1000;
    }

    private static boolean isMaterial(MerchantOffer offer) {
        return !isJoining(offer) && !offer.getResult().is(DRItems.RUNE_STONE.get());
    }

    /** Buys all materials that are on offer until they are sold out. */
    private static void sellOut(Arena arena, TestPlayer player, AbstractVillager brother) {
        ClientboundMerchantOffersPacket shop = open(arena, player, brother);
        for (int i = 0; i < shop.getOffers().size(); i++) {
            MerchantOffer offer = shop.getOffers().get(i);
            for (int left = isJoining(offer) ? 0 : offer.getMaxUses() - offer.getUses(); left > 0; left--) {
                buy(arena, player, shop, i);
            }
        }
        player.closeContainer();
    }

    /** Visits a brother every three seconds and buys everything until he is a master. {@code everyVisit} sees the offers first. */
    private static void becomeMaster(Arena arena, TestPlayer player, AbstractVillager brother, Consumer<ClientboundMerchantOffersPacket> everyVisit, Runnable master) {
        brother.getOffers().forEach(MerchantOffer::resetUses); // refills the shelves
        ClientboundMerchantOffersPacket shop = open(arena, player, brother);
        everyVisit.accept(shop);
        if (shop.getVillagerLevel() >= 3) {
            player.closeContainer();
            master.run();
        } else {
            player.closeContainer();
            sellOut(arena, player, brother);
            arena.after(60, () -> becomeMaster(arena, player, brother, everyVisit, master));
        }
    }

    // ---------------------------------------------------------------- saving and loading

    /** What happens to a mob when the area around it is unloaded or the game is closed. */
    private static CompoundTag saveAndRemove(Entity entity) {
        CompoundTag saved = new CompoundTag();
        entity.save(saved);
        entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        return saved;
    }

    private static AbstractVillager load(Arena arena, CompoundTag saved) {
        return (AbstractVillager) arena.add(EntityType.loadEntityRecursive(saved, arena.level(), entity -> entity));
    }
}
