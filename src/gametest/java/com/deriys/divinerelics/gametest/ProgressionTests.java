package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGrave;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.event.DRGameEvents;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRBlocks;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.progression.BossKind;
import com.deriys.divinerelics.progression.Deeds;
import com.deriys.divinerelics.progression.Fought;
import com.deriys.divinerelics.progression.Gathering;
import com.deriys.divinerelics.progression.RuneFinds;
import com.deriys.divinerelics.progression.find.Find;
import com.deriys.divinerelics.progression.find.FindPlace;
import com.deriys.divinerelics.progression.map.DwarvenMap;
import com.deriys.divinerelics.progression.map.MapPlace;
import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.Runes;
import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicServer;
import com.deriys.divinerelics.structures.StructureLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/** The way to the relics: what the mini bosses leave to whoever has fought them, and how they meet somebody who has beaten their kind before. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ProgressionTests {
    private static final String BATCH = "progression";

    private static int shards(Player player, BossKind kind) {
        return player.getInventory().countItem(kind.shard());
    }

    @SuppressWarnings("unchecked")
    static MiniBoss still(Arena arena, BossKind kind, double x, double z) {
        return MiniBossTests.still(arena, (EntityType<? extends MiniBoss>) kind.type(), x, z);
    }

    /** One blow, whatever the boss has taken right before. */
    static float strikes(LivingEntity who, LivingEntity whom, float damage) {
        float before = whom.getHealth();
        whom.invulnerableTime = 0;
        whom.hurt(who instanceof Player player ? DamageSource.playerAttack(player) : DamageSource.mobAttack(who), damage);
        return before - whom.getHealth();
    }

    /** They beat one of this kind, without a fight. */
    static void beats(Arena arena, TestPlayer player, BossKind kind) {
        MiniBoss boss = still(arena, kind, 0, -8);
        strikes(player, boss, 100000.0F);
        arena.expect(boss.isDeadOrDying(), "Set-up: " + kind + " should be dead");
        boss.discard();
    }

    /**
     * WHAT: Everybody who has fought a mini boss gets a shard of their own, right into the bag: who has struck it, and who was only struck by it. Who has only watched gets nothing, and nothing of it lies on
     * the ground.
     * WHY: WR-1.
     * HOW: Each kind is struck by one player, strikes a second one and is killed by the first, while a third one looks on.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void shards_everybodyWhoFoughtGetsTheirOwn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer fighter = arena.player("Fighter", -4, 0, 4);
        TestPlayer shield = arena.player("Shield", 0, 0, 4);
        TestPlayer watcher = arena.player("Watcher", 4, 0, 4);
        for (BossKind kind : BossKind.values()) {
            MiniBoss boss = still(arena, kind, 0, -6);
            strikes(boss, shield, 1.0F);
            strikes(fighter, boss, 100000.0F);
            arena.expect(boss.isDeadOrDying(), "Set-up: " + kind + " should be dead");
            arena.expect(shards(fighter, kind) == 1, "Who killed " + kind + " should have 1 shard, has " + shards(fighter, kind));
            arena.expect(shards(shield, kind) == 1, "Who was struck by " + kind + " should have 1 shard, has " + shards(shield, kind));
            arena.expect(shards(watcher, kind) == 0, "Who only looked on got " + shards(watcher, kind) + " shards of " + kind);
            arena.expect(arena.itemsOnGround(kind.shard()) == 0, "Shards of " + kind + " lie on the ground");
            boss.discard();
        }
        arena.succeed();
    }

    /**
     * WHAT: The first victory over a kind gives one shard, every later one two, also when the player has died in between. Other kinds count for themselves.
     * WHY: WR-1, WR-2, WR-4.
     * HOW: A player beats a Hateful, dies and comes back, beats two more, and then a Dreki. The shards are taken away after each.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void shards_laterVictoriesGiveTwo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer mortal = arena.player("Hunter", 0, 0, 4);
        beats(arena, mortal, BossKind.HATEFUL);
        arena.expect(shards(mortal, BossKind.HATEFUL) == 1, "The first Hateful gave " + shards(mortal, BossKind.HATEFUL) + " shards");
        mortal.getInventory().clearContent();
        mortal.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
        TestPlayer hunter = mortal.respawn(arena.at(0, 0, 4));
        for (int i = 2; i <= 3; i++) {
            beats(arena, hunter, BossKind.HATEFUL);
            arena.expect(shards(hunter, BossKind.HATEFUL) == 2, "Hateful number " + i + " gave " + shards(hunter, BossKind.HATEFUL) + " shards");
            arena.expect(Deeds.beaten(hunter, BossKind.HATEFUL) == i, "The player has beaten " + Deeds.beaten(hunter, BossKind.HATEFUL) + " Hatefuls, should be " + i);
            hunter.getInventory().clearContent();
        }
        beats(arena, hunter, BossKind.DREKI);
        arena.expect(shards(hunter, BossKind.DREKI) == 1, "The first Dreki gave " + shards(hunter, BossKind.DREKI) + " shards");
        arena.succeed();
    }

    /**
     * WHAT: For somebody who has beaten its kind before, a mini boss is stronger: their blows take a third less of its health, and its blows hurt them a quarter more. For somebody new beside them nothing
     * changes, and neither does another kind.
     * WHY: WR-3.
     * HOW: A veteran and a newcomer, who are both in the fight already, strike the same Traveller equally hard, and it strikes both, who wear no armor. Then the veteran strikes a Frost Ancient, and so does the newcomer.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void veterans_meetAStrongerBoss(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer veteran = arena.player("Veteran", -3, 0, 4);
        TestPlayer newcomer = arena.player("Newcomer", 3, 0, 4);
        for (TestPlayer player : new TestPlayer[]{veteran, newcomer}) {
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            player.setHealth(200.0F);
        }
        beats(arena, veteran, BossKind.TRAVELLER);
        MiniBoss boss = still(arena, BossKind.TRAVELLER, 0, -4);
        MiniBoss other = still(arena, BossKind.FROST_ANCIENT, 8, -4);
        for (TestPlayer player : new TestPlayer[]{veteran, newcomer}) { // or the second one would make it harder for themselves
            strikes(player, boss, 1.0F);
            strikes(player, other, 1.0F);
        }
        arena.expectNear(strikes(newcomer, boss, 20.0F) / strikes(veteran, boss, 20.0F), 1.5D, 0.01D, "So many times as much as the veteran takes the newcomer with the same blow");
        arena.expectNear(strikes(boss, veteran, 8.0F) / strikes(boss, newcomer, 8.0F), 1.25D, 0.01D, "So many times as much as the newcomer loses the veteran by the same blow");
        arena.expectNear(strikes(newcomer, other, 20.0F) / strikes(veteran, other, 20.0F), 1.0D, 0.01D, "Against a kind that neither has beaten both should do the same");
        arena.succeed();
    }

    /**
     * WHAT: The more players fight a boss, the harder it is for all of them, because each of them gets their own: two need twice as many blows, and it strikes them 15 of 100 harder. Whoever has left the fight
     * so long ago that they get nothing does not count any more.
     * WHY: WR-27.
     * HOW: One player strikes a boss of every kind and is struck. Then a second one joins with a single weak blow, and both happens once more. In the end the second one has not been in the fight for more than two minutes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void severalPlayers_makeABossHarder(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer first = arena.player("First", -3, 0, 4);
        TestPlayer second = arena.player("Second", 3, 0, 4);
        first.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900.0D);
        first.setHealth(900.0F);
        List<LivingEntity> bosses = new ArrayList<>();
        for (EntityType<? extends MiniBoss> kind : List.of(DREntityTypes.HATEFUL.get(), DREntityTypes.TRAVELLER.get(), DREntityTypes.FROST_ANCIENT.get(), DREntityTypes.DREKI.get(), DREntityTypes.SIGRUN.get(), DREntityTypes.HROLF.get())) {
            bosses.add(MiniBossTests.still(arena, kind, 0, -6));
        }
        bosses.add(ThorDefeatTests.puppet(arena, 0, -6));
        for (LivingEntity boss : bosses) {
            String name = boss.getName().getString();
            float alone = strikes(first, boss, 20.0F);
            float struckAlone = strikes(boss, first, 10.0F);
            strikes(second, boss, 1.0F);
            float together = strikes(first, boss, 20.0F);
            arena.expect(alone > 0.0F && struckAlone > 0.0F, "Set-up: nothing happened between the player and " + name);
            arena.expectNear(alone / together, 2.0D, 0.02D, "So many times as much as together a player takes alone from " + name);
            arena.expectNear(strikes(boss, first, 10.0F) / struckAlone, 1.15D, 0.01D, "So many times as much as alone a player loses together by a blow of " + name);
            ((Fought) boss).getFighters().fights(second.getUUID(), arena.level().getGameTime() - 2401);
            arena.expectNear(strikes(first, boss, 20.0F) / alone, 1.0D, 0.02D, "After the second player has left the fight, a blow against " + name + " compared with before");
            boss.discard();
        }
        arena.succeed();
    }

    /**
     * WHAT: Whoever is dead or has lost their connection when the boss falls gets what they have earned as soon as they are back, and only once. Who has left the fight long before gets nothing.
     * WHY: WR-1, WR-5.
     * HOW: Four players strike a Dreki. One dies, one leaves the game, one has struck it more than two minutes ago, and the fourth kills it. Then the first two come back, twice.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void shards_waitForWhoeverIsNotThere(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer fallen = arena.player("Fallen", -4, 0, 4);
        TestPlayer lost = arena.player("Lost line", -2, 0, 4);
        TestPlayer bored = arena.player("Bored", 2, 0, 4);
        TestPlayer last = arena.player("Last", 4, 0, 4);
        MiniBoss boss = still(arena, BossKind.DREKI, 0, -6);
        for (TestPlayer player : new TestPlayer[]{fallen, lost, bored, last}) {
            strikes(player, boss, 2.0F);
        }
        boss.getFighters().fights(bored.getUUID(), arena.level().getGameTime() - 2401);
        fallen.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
        lost.leave();
        strikes(last, boss, 100000.0F);
        arena.expect(shards(last, BossKind.DREKI) == 1, "Set-up: the last one should have a shard");
        arena.expect(shards(bored, BossKind.DREKI) == 0, "Who left the fight two minutes ago got a shard");
        arena.expect(shards(fallen, BossKind.DREKI) == 0 && arena.itemsOnGround(BossKind.DREKI.shard()) == 0, "A dead player should not get anything yet");
        TestPlayer risen = fallen.respawn(arena.at(-4, 0, 4));
        TestPlayer found = lost.rejoin();
        arena.expect(shards(risen, BossKind.DREKI) == 1, "Who had died should have 1 shard after coming back, has " + shards(risen, BossKind.DREKI));
        arena.expect(shards(found, BossKind.DREKI) == 1, "Who had lost the connection should have 1 shard after coming back, has " + shards(found, BossKind.DREKI));
        TestPlayer again = found.reconnect();
        arena.expect(shards(again, BossKind.DREKI) == 1, "After joining once more they have " + shards(again, BossKind.DREKI) + " shards");
        arena.succeed();
    }

    /**
     * WHAT: A boss still knows who has fought it after its part of the world was loaded again.
     * WHY: WR-5.
     * HOW: A player strikes a Frost Ancient, which is then saved and loaded. Another one kills it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void shards_theBossRemembersWhoFoughtIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer first = arena.player("First", -4, 0, 4);
        TestPlayer second = arena.player("Second", 4, 0, 4);
        MiniBoss before = still(arena, BossKind.FROST_ANCIENT, 0, -6);
        strikes(first, before, 2.0F);
        CompoundTag saved = new CompoundTag();
        before.save(saved);
        before.discard();
        MiniBoss loaded = (MiniBoss) arena.add(EntityType.loadEntityRecursive(saved, arena.level(), entity -> entity));
        strikes(second, loaded, 100000.0F);
        arena.expect(shards(first, BossKind.FROST_ANCIENT) == 1, "The boss has forgotten who struck it before it was saved");
        arena.succeed();
    }

    /**
     * WHAT: With a full bag the shard lies at the player's feet, and nobody else can pick it up. Neither lava nor an explosion destroys it, and it never vanishes.
     * WHY: WR-1, WR-6.
     * HOW: A player whose bag is full of dirt beats a Hateful. Somebody else stands on the shard, then it lies in lava and is blown up; an ordinary diamond beside it must burn. Then the player makes room.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void shards_areNotLostOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Owner", 0, 0, 8);
        TestPlayer thief = arena.player("Thief", 8, 0, 8);
        for (int i = 0; i < owner.getInventory().items.size(); i++) {
            owner.getInventory().items.set(i, new ItemStack(Blocks.DIRT, 64));
        }
        beats(arena, owner, BossKind.HATEFUL);
        ItemEntity shard = arena.find(ItemEntity.class).stream().filter(item -> item.getItem().is(DRItems.CHAOS_FLAME_EMBER.get())).findFirst().orElse(null);
        arena.expect(shard != null, "With a full bag the shard should lie on the ground");
        shard.playerTouch(thief);
        arena.expect(shards(thief, BossKind.HATEFUL) == 0 && shard.isAlive(), "Somebody else has picked up the shard");
        arena.setBlock(-6, 0, 0, Blocks.LAVA);
        Vec3 lava = arena.at(-6, 0.2D, 0);
        shard.setPos(lava);
        ItemEntity diamond = arena.add(new ItemEntity(arena.level(), lava.x, lava.y, lava.z, new ItemStack(Items.DIAMOND)));
        arena.after(60, () -> {
            arena.expect(diamond.isRemoved(), "Set-up: a diamond should have burned in the lava");
            arena.expect(shard.isAlive(), "The shard has burned in the lava");
            shard.hurt(DamageSource.explosion((LivingEntity) null), 1000.0F);
            arena.expect(shard.isAlive(), "An explosion has destroyed the shard");
            arena.expect(shard.lifespan > 1_000_000, "The shard vanishes after " + shard.lifespan + " ticks");
            owner.getInventory().items.set(5, ItemStack.EMPTY);
            shard.playerTouch(owner);
            arena.expect(shards(owner, BossKind.HATEFUL) == 1, "Its owner cannot pick up the shard");
            arena.succeed();
        });
    }

    /**
     * WHAT: A boss that something else has killed, or that nobody has fought, gives nothing.
     * WHY: WR-1, MB-14.
     * HOW: A player strikes a Hateful, and a Traveller kills it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void shards_notWhenAnotherBossKillsIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Helper", 0, 0, 4);
        MiniBoss victim = still(arena, BossKind.HATEFUL, -3, -6);
        MiniBoss killer = MiniBossTests.still(arena, DREntityTypes.TRAVELLER.get(), 3, -6);
        strikes(player, victim, 2.0F);
        strikes(killer, victim, 100000.0F);
        arena.expect(victim.isDeadOrDying(), "Set-up: the Hateful should be dead");
        arena.expect(shards(player, BossKind.HATEFUL) == 0 && Deeds.beaten(player, BossKind.HATEFUL) == 0, "A victory of another boss counts for the player");
        arena.succeed();
    }

    // ---------------------------------------------------------------- finds

    /** Puts a find there. */
    private static BlockPos find(Arena arena, int x, int y, int z, FindPlace place, Item thing) {
        arena.setBlock(x, y, z, DRBlocks.FIND.get().defaultBlockState().setValue(Find.PLACE, place));
        CompoundTag tag = new CompoundTag();
        tag.put("Thing", new ItemStack(thing).save(new CompoundTag()));
        arena.level().getBlockEntity(arena.block(x, y, z)).load(tag);
        return arena.block(x, y, z);
    }

    /**
     * WHAT: What lies in an old place is there for everybody: each player gets one, and only one, also after the place was loaded again.
     * WHY: WR-8.
     * HOW: One player right-clicks a find twice. It is saved and loaded, and they try once more. Then a second player takes theirs.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void finds_everybodyTakesTheirsOnce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer first = arena.player("First", 0, 0, 2);
        TestPlayer second = arena.player("Second", 2, 0, 2);
        BlockPos pos = find(arena, 0, 0, 0, FindPlace.LYING, DRItems.CHAOS_CHAINS.get());
        first.rightClickBlock(pos, Direction.UP);
        first.rightClickBlock(pos, Direction.UP);
        arena.expect(first.getInventory().countItem(DRItems.CHAOS_CHAINS.get()) == 1, "After two clicks the first player has " + first.getInventory().countItem(DRItems.CHAOS_CHAINS.get()));
        CompoundTag saved = arena.level().getBlockEntity(pos).saveWithoutMetadata();
        arena.setBlock(0, 0, 0, Blocks.AIR);
        arena.setBlock(0, 0, 0, DRBlocks.FIND.get());
        arena.level().getBlockEntity(pos).load(saved);
        first.rightClickBlock(pos, Direction.UP);
        arena.expect(first.getInventory().countItem(DRItems.CHAOS_CHAINS.get()) == 1, "After it was loaded again it gives the first player another one");
        second.rightClickBlock(pos, Direction.UP);
        arena.expect(second.getInventory().countItem(DRItems.CHAOS_CHAINS.get()) == 1, "There is none left for the second player");
        arena.succeed();
    }

    /**
     * WHAT: What is frozen into ice only comes out with a pickaxe or with fire.
     * WHY: WR-8.
     * HOW: A player tries it with an empty hand, with a sword, and then with a wooden pickaxe. Another one uses flint and steel.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void finds_iceHasToBeOpened(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer miner = arena.player("Miner", 0, 0, 2);
        TestPlayer burner = arena.player("Burner", 2, 0, 2);
        BlockPos pos = find(arena, 0, 0, 0, FindPlace.FROZEN, DRItems.LEVIATHAN_HEAD.get());
        for (Item tool : new Item[]{Items.AIR, Items.DIAMOND_SWORD}) {
            miner.hold(tool);
            miner.rightClickBlock(pos, Direction.SOUTH);
            arena.expect(miner.getInventory().countItem(DRItems.LEVIATHAN_HEAD.get()) == 0, "It came out of the ice with " + tool);
        }
        miner.hold(Items.WOODEN_PICKAXE);
        miner.rightClickBlock(pos, Direction.SOUTH);
        arena.expect(miner.getInventory().countItem(DRItems.LEVIATHAN_HEAD.get()) == 1, "A pickaxe should open the ice");
        burner.hold(Items.FLINT_AND_STEEL);
        burner.rightClickBlock(pos, Direction.SOUTH);
        arena.expect(burner.getInventory().countItem(DRItems.LEVIATHAN_HEAD.get()) == 1, "Fire should open the ice");
        arena.succeed();
    }

    /**
     * WHAT: Neither a player nor an explosion nor water takes a find away from the others.
     * WHY: WR-8.
     * HOW: A player in survival mode tries to break one, TNT goes off on it, and water flows over it for three seconds. A torch beside it must be washed away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 120)
    public static void finds_cannotBeBroken(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer vandal = arena.player("Vandal", 0, 0, 2);
        vandal.hold(Items.NETHERITE_PICKAXE);
        BlockPos pos = find(arena, 0, 0, 0, FindPlace.LYING, DRItems.URD_CLAY.get());
        arena.expect(arena.level().getBlockState(pos).getDestroyProgress(vandal, arena.level(), pos) <= 0.0F, "A player can break it");
        arena.expect(DRBlocks.FIND.get().getExplosionResistance() > 1000.0F, "An explosion breaks it");
        arena.setBlock(2, 0, 0, Blocks.TORCH);
        arena.setBlock(1, 0, 0, Blocks.WATER);
        arena.after(60, () -> {
            arena.expect(!arena.level().getBlockState(arena.block(2, 0, 0)).is(Blocks.TORCH), "Set-up: the water should have washed the torch away");
            arena.expect(arena.level().getBlockState(pos).is(DRBlocks.FIND.get()), "Water has washed it away");
            arena.setBlock(1, 0, 0, Blocks.AIR);
            arena.succeed();
        });
    }

    /**
     * WHAT: Every ice statue, temple, tavern and mine brings its piece along, four kinds of places a ring of their own, and every meteor its crystal.
     * WHY: WR-9, WR-20, WR-21.
     * HOW: The files of the structures are built in memory, and the finds in them are read.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void finds_lieInTheirPlaces(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Item rings = DRItems.DRAUPNIR_RINGS.get();
        Map<String, List<Item>> lies = Map.of("ice_statues", List.of(DRItems.LEVIATHAN_HEAD.get()), "kratos_temple", List.of(DRItems.CHAOS_CHAINS.get(), rings), "tavern", List.of(DRItems.CRACKED_SHIELD.get(), rings),
                "dwarven_mines/left_side", List.of(DRItems.URD_CLAY.get()), "dwarven_mines/right_side", List.of(rings), "asgardian_crater/bottom", List.of(rings));
        Set<Integer> ringsThere = new HashSet<>();
        lies.forEach((place, things) -> {
            StructureTemplate template = arena.level().getStructureManager().get(new ResourceLocation("divinerelics", place)).orElseThrow();
            List<ItemStack> stacks = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), DRBlocks.FIND.get()).stream().map(block -> ItemStack.of(block.nbt.getCompound("Thing"))).toList();
            stacks.stream().filter(stack -> stack.is(rings)).forEach(stack -> ringsThere.add(Gathering.getParts(stack)));
            List<Item> found = stacks.stream().map(ItemStack::getItem).toList();
            arena.expect(new HashSet<>(found).equals(new HashSet<>(things)) && found.size() == things.size(), "In " + place + " should lie " + things + ", but there is " + found);
        });
        arena.expect(ringsThere.equals(Set.of(16, 32, 64, 128)), "The four places should have four different rings, but have " + ringsThere);
        for (int i = 1; i <= 4; i++) {
            StructureTemplate meteor = arena.level().getStructureManager().get(new ResourceLocation("divinerelics", "asgardian_crater/meteors/meteor" + i)).orElseThrow();
            arena.expect(meteor.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), DRBlocks.BIFROST_CRYSTAL.get()).size() == 1, "There is no crystal in meteor " + i);
        }
        arena.succeed();
    }

    // ---------------------------------------------------------------- Thor, the seed and the hilt

    /**
     * WHAT: Every victory gives a trophy, and with one of each kind the mead for Thor can be made.
     * WHY: WR-11, MT-9.
     * HOW: A player beats each kind once. They must have one trophy of each, and the recipe of the mead must ask for exactly these.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void trophies_openTheWayToThor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hunter = arena.player("Hunter", 0, 0, 4);
        List<ItemStack> wanted = arena.level().getRecipeManager().byKey(new ResourceLocation("divinerelics", "divine_mead")).orElseThrow().getIngredients().stream().flatMap(one -> Arrays.stream(one.getItems())).toList();
        for (BossKind kind : BossKind.values()) {
            beats(arena, hunter, kind);
            arena.expect(hunter.getInventory().countItem(kind.trophy()) == 1, kind + " gave " + hunter.getInventory().countItem(kind.trophy()) + " trophies");
            arena.expect(wanted.stream().filter(stack -> stack.is(kind.trophy())).count() == 1, "The mead does not ask for the trophy of " + kind);
        }
        arena.succeed();
    }

    /**
     * WHAT: Thor leaves everybody who has fought him 5 perfect ingots and a spark of their own.
     * WHY: TH-15.
     * HOW: Two players strike a nearly dead Thor, one of them is dead when he goes and comes back later. A third one only looks on.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void thor_leavesEverybodyTheirOwnSteel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victor = arena.player("Victor", 0, 0, 4);
        TestPlayer fallen = arena.player("Fallen", 3, 0, 4);
        TestPlayer watcher = arena.player("Watcher", 12, 0, 12);
        ThorEntity thor = arena.calmThor(0, 0, 0);
        strikes(fallen, thor, 1.0F);
        fallen.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
        strikes(victor, thor, 100000.0F);
        arena.when(thor::isRemoved, () -> {
            TestPlayer risen = fallen.respawn(arena.at(3, 0, 4));
            for (TestPlayer player : new TestPlayer[]{victor, risen}) {
                int steel = player.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get());
                arena.expect(steel == 5 && player.getInventory().countItem(DRItems.BIFROST_SPARK.get()) == 1, player.getName().getString() + " has " + steel + " ingots and " + player.getInventory().countItem(DRItems.BIFROST_SPARK.get()) + " sparks");
            }
            arena.expect(watcher.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) == 0, "Who only looked on got steel");
            arena.succeed();
        });
    }

    /**
     * WHAT: The chest of each kind of boss place holds its own piece of the seed, and the pieces of all four join in the bag. Two equal ones stay apart. The Traveller's chest holds the hilt as well.
     * WHY: WR-12, WR-13.
     * HOW: Each loot table is rolled into the bag of a player, the first one twice. After two seconds there must be one whole piece and one single one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 120)
    public static void seed_itsPiecesJoinInTheBag(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer finder = arena.player("Finder", 0, 0, 4);
        for (String place : List.of("frost_ancient_ring", "frost_ancient_ring", "hateful_hole", "traveller_ruins", "dreki_den")) {
            List<ItemStack> loot = arena.level().getServer().getLootTables().get(new ResourceLocation("divinerelics", "chests/" + place))
                    .getRandomItems(new LootContext.Builder(arena.level()).withRandom(arena.level().random).withParameter(LootContextParams.ORIGIN, finder.position()).create(LootContextParamSets.CHEST));
            List<ItemStack> pieces = loot.stream().filter(stack -> stack.is(DRItems.YGGDRASIL_SEED_PIECE.get())).toList();
            arena.expect(pieces.size() == 1 && Integer.bitCount(Gathering.getParts(pieces.get(0))) == 1, "In the chest of " + place + " there should be one piece of the seed");
            arena.expect(loot.stream().anyMatch(stack -> stack.is(DRItems.SKOFNUNG_HILT.get())) == place.equals("traveller_ruins"), "The hilt should lie with the Traveller and nowhere else, wrong in " + place);
            finder.getInventory().add(pieces.get(0));
        }
        arena.after(60, () -> {
            List<Integer> parts = finder.getInventory().items.stream().filter(stack -> stack.is(DRItems.YGGDRASIL_SEED_PIECE.get())).map(stack -> Integer.bitCount(Gathering.getParts(stack))).sorted().toList();
            arena.expect(parts.equals(List.of(1, 4)), "There should be one whole seed and one single piece, but the pieces have so many parts: " + parts);
            arena.succeed();
        });
    }

    /**
     * WHAT: The hilt of Skofnung wakes rune by rune with every kind of mini boss its bearer has beaten, also before they found it. Only awake it opens the grave.
     * WHY: WR-13.
     * HOW: A player beats three kinds and then gets the hilt: three runes glow, and the grave stays shut. They beat the fourth, and the grave opens.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hilt_wakesWithEveryKind(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hunter = arena.player("Hunter", 0, 0, 4);
        beats(arena, hunter, BossKind.FROST_ANCIENT);
        beats(arena, hunter, BossKind.HATEFUL);
        beats(arena, hunter, BossKind.DREKI);
        ItemStack hilt = hunter.hold(DRItems.SKOFNUNG_HILT.get());
        BlockState stone = DRBlocks.HROLF_GRAVE.get().defaultBlockState();
        arena.setBlock(0, 0, 0, stone);
        arena.setBlock(0, 1, 0, stone.setValue(HrolfGrave.HALF, DoubleBlockHalf.UPPER));
        arena.after(20, () -> {
            arena.expect(Integer.bitCount(Gathering.getParts(hilt)) == 3, "Three runes should glow, but " + Integer.bitCount(Gathering.getParts(hilt)) + " do");
            hunter.rightClickBlock(arena.block(0, 0, 0), Direction.SOUTH);
            arena.expect(arena.level().getBlockState(arena.block(0, 0, 0)).getValue(HrolfGrave.STATE) == GraveState.ASLEEP && !hilt.isEmpty(), "The grave opens although one rune is dark");
            beats(arena, hunter, BossKind.TRAVELLER);
            arena.after(20, () -> {
                arena.expect(Gathering.isWhole(hilt, DRItems.SKOFNUNG_HILT.get()), "With all four kinds beaten the hilt should be awake");
                hunter.rightClickBlock(arena.block(0, 0, 0), Direction.SOUTH);
                arena.expect(arena.level().getBlockState(arena.block(0, 0, 0)).getValue(HrolfGrave.STATE) == GraveState.WAKE, "The awake hilt does not open the grave");
                arena.setBlock(0, 1, 0, Blocks.AIR);
                arena.setBlock(0, 0, 0, Blocks.AIR);
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- runes

    private static int known(ItemStack weapon) {
        return (int) Arrays.stream(RunicAttack.values()).filter(attack -> Runes.knows(weapon, attack)).count();
    }

    /**
     * WHAT: A weapon fresh from the anvil knows one light runic attack and no heavy one. A stone teaches it another one for good, and then the mouse wheel finds it. A weapon of old knows all.
     * WHY: WR-14, WR-15, RU-2.
     * HOW: A player holds a new axe and asks for the heavy attack by the message their own game would send: nothing may happen. Then they use the stone, and the same message works. The stone is used up, and a
     * second one is not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void runes_haveToBeFound(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Runes", 0, 0, 0);
        for (RunicAttack.Weapon weapon : RunicAttack.Weapon.values()) {
            Item item = weapon.item();
            ItemStack fresh = Runes.forged(item);
            arena.expect(known(fresh) == 1 && Runes.in(fresh, false) == Runes.first(weapon) && Runes.in(fresh, true) == null, weapon + " should begin with one light attack, but knows " + known(fresh));
            arena.expect(known(new ItemStack(item)) == weapon.attacks(false).size() + weapon.attacks(true).size(), weapon + " of old has forgotten some of its attacks");
        }
        ItemStack axe = player.hold(Runes.forged(DRItems.LEVIATHAN_AXE.get()));
        RunicServer.handle(player, RunicAction.begin(RunicAttack.BREATH_OF_THAMUR));
        arena.expect(RunicServer.of(player) == null || RunicServer.of(player).act() == null, "The axe does an attack that it does not know");
        player.getInventory().setItem(20, axe);
        player.hold(RuneStone.of(RunicAttack.BREATH_OF_THAMUR));
        player.rightClick();
        arena.expect(Runes.in(axe, true) == RunicAttack.BREATH_OF_THAMUR && known(axe) == 2 && player.getMainHandItem().isEmpty(), "The stone has not taught the axe its rune");
        ItemStack again = player.hold(RuneStone.of(RunicAttack.BREATH_OF_THAMUR));
        player.rightClick();
        arena.expect(again.getCount() == 1, "A rune that the axe knows already was used up");
        player.getInventory().setItem(20, ItemStack.EMPTY);
        player.hold(axe);
        RunicServer.handle(player, RunicAction.begin(RunicAttack.BREATH_OF_THAMUR));
        arena.expect(RunicServer.of(player).act() != null && RunicServer.of(player).act().attack() == RunicAttack.BREATH_OF_THAMUR, "The axe does not do what it has learned");
        arena.after(5, () -> {
            player.hold(Items.AIR);
            arena.after(5, arena::succeed);
        });
    }

    /**
     * WHAT: Each boss gives the runes that fit it, one with every victory, until the player has them all. Every rune can be had somewhere.
     * WHY: WR-16, WR-17.
     * HOW: A player beats five Frost Ancients and counts the stones. Then the lists of all sources together have to hold every attack once.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void runes_comeFromTheBossTheyFit(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hunter = arena.player("Hunter", 0, 0, 4);
        for (int i = 1; i <= 5; i++) {
            beats(arena, hunter, BossKind.FROST_ANCIENT);
            long stones = hunter.getInventory().items.stream().map(RuneStone::on).filter(Objects::nonNull).distinct().count();
            arena.expect(stones == Math.min(i, 3) && hunter.getInventory().countItem(DRItems.RUNE_STONE.get()) == stones, "After " + i + " victories the player has " + hunter.getInventory().countItem(DRItems.RUNE_STONE.get()) + " stones with "
                    + stones + " runes");
        }
        List<RunicAttack> all = new ArrayList<>(RuneFinds.LIGHT);
        Arrays.stream(BossKind.values()).forEach(kind -> all.addAll(kind.runes()));
        all.addAll(RunicAttack.Weapon.MJOLNIR.attacks(true));
        Arrays.stream(RunicAttack.Weapon.values()).forEach(weapon -> all.add(Runes.first(weapon)));
        arena.expect(all.size() == RunicAttack.values().length && new HashSet<>(all).size() == all.size(), "Some attacks cannot be had, or twice: " + all);
        arena.succeed();
    }

    /**
     * WHAT: Whoever brings Sindri a heavy rune can choose among the heavy ones they lack, and among nothing else, least of all what a boss carries that they have not beaten. Without a stone he exchanges nothing.
     * WHY: WR-18.
     * HOW: A player who has beaten a Traveller, a Dreki and a Hateful opens his offers without a stone, and then with the Breath of Thamur and an old pair of blades, which know everything. Only the runes of the
     *      spear are left for them: they have not beaten Thor or the Frost Ancient.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 60)
    public static void runes_sindriExchangesThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Trader", 0, 0, 3);
        beats(arena, player, BossKind.TRAVELLER);
        beats(arena, player, BossKind.DREKI);
        beats(arena, player, BossKind.HATEFUL);
        player.getInventory().clearContent();
        AbstractVillager sindri = arena.spawn(DREntityTypes.SINDRI.get(), 0, 0, 0);
        player.rightClickEntity(sindri);
        arena.expect(sindri.getOffers().stream().noneMatch(offer -> offer.getResult().is(DRItems.RUNE_STONE.get())), "Sindri offers runes to somebody who brings none");
        player.closeContainer();
        player.getInventory().add(RuneStone.of(RunicAttack.BREATH_OF_THAMUR));
        player.getInventory().add(new ItemStack(DRItems.BLADES_OF_CHAOS.get()));
        player.rightClickEntity(sindri);
        List<MerchantOffer> offers = sindri.getOffers().stream().filter(offer -> offer.getResult().is(DRItems.RUNE_STONE.get())).toList();
        Set<RunicAttack> lacking = Set.of(RunicAttack.ARTILLERY_OF_THE_ANCIENTS, RunicAttack.FINGER_OF_RUIN);
        arena.expect(offers.stream().map(offer -> RuneStone.on(offer.getResult())).collect(Collectors.toSet()).equals(lacking), "He should offer " + lacking + ", but offers " + offers.stream().map(offer -> RuneStone.on(offer.getResult())).toList());
        ItemStack silver = new ItemStack(DRItems.HACKSILVER_INGOT.get(), 8);
        arena.expect(offers.get(0).satisfiedBy(RuneStone.of(RunicAttack.BREATH_OF_THAMUR), silver), "He does not take a heavy rune");
        arena.expect(!offers.get(0).satisfiedBy(RuneStone.of(RunicAttack.HELIOS_FLARE), silver), "He takes a light rune for a heavy one");
        player.closeContainer();
        arena.succeed();
    }

    /**
     * WHAT: No rune lies in a chest outside of the mod's own places.
     * WHY: WR-16.
     * HOW: A chest of a village is opened 400 times here, where no such place is: no rune may be in it. That they are in the real places is looked at in the game.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void runes_notInChestsElsewhere(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        LootContext.Builder here = new LootContext.Builder(arena.level()).withRandom(arena.level().random).withParameter(LootContextParams.ORIGIN, arena.at(0, 0, 0));
        for (int i = 0; i < 400; i++) {
            List<ItemStack> loot = arena.level().getServer().getLootTables().get(new ResourceLocation("minecraft", "chests/village/village_toolsmith")).getRandomItems(here.create(LootContextParamSets.CHEST));
            arena.expect(loot.stream().noneMatch(stack -> stack.is(DRItems.RUNE_STONE.get())), "A rune lies in a chest outside of the mod's places");
        }
        arena.succeed();
    }

    // ---------------------------------------------------------------- the fork and the rings

    /**
     * WHAT: The mute fork takes a tone from every kind of mini boss its bearer beats from then on, and wakes with the fourth. What was beaten before does not count. It also hears a victory during which its bearer
     * was dead.
     * WHY: WR-19.
     * HOW: A player beats a Hateful and then gets a fork: no tone. They beat all kinds, the last one while they are dead, with the fork kept for them until they are back.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void fork_takesFourTonesAndWakes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Bearer", 0, 0, 4);
        beats(arena, player, BossKind.HATEFUL);
        ItemStack fork = new ItemStack(DRItems.MUTE_FORK.get());
        player.getInventory().setItem(9, fork);
        arena.after(20, () -> {
            arena.expect(Gathering.getParts(fork) == 0, "The fork has a tone of a boss that was beaten before");
            beats(arena, player, BossKind.HATEFUL);
            beats(arena, player, BossKind.TRAVELLER);
            beats(arena, player, BossKind.DREKI);
            arena.after(20, () -> {
                arena.expect(Integer.bitCount(Gathering.getParts(fork)) == 3, "The fork should have three tones, has " + Integer.bitCount(Gathering.getParts(fork)));
                MiniBoss last = still(arena, BossKind.FROST_ANCIENT, 0, -8);
                strikes(player, last, 2.0F);
                player.getInventory().setItem(9, ItemStack.EMPTY);
                player.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
                strikes(player, last, 100000.0F);
                TestPlayer risen = player.respawn(arena.at(0, 0, 4));
                risen.getInventory().setItem(9, fork);
                arena.after(20, () -> {
                    arena.expect(risen.getInventory().getItem(9).is(DRItems.MOTOSIGNIR.get()), "The fork should have become Motosignir, but there is " + risen.getInventory().getItem(9));
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Every kind of mini boss has one of the eight rings, for everybody once, and the rings join in one place of the bag.
     * WHY: WR-20.
     * HOW: A player beats all four kinds, and one of them twice. A moment later they must have a single thing with four of eight rings.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void rings_oneFromEachKind(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hunter = arena.player("Hunter", 0, 0, 4);
        for (BossKind kind : BossKind.values()) {
            beats(arena, hunter, kind);
        }
        arena.after(50, () -> {
            beats(arena, hunter, BossKind.DREKI);
            arena.after(20, () -> {
                List<ItemStack> rings = hunter.getInventory().items.stream().filter(stack -> stack.is(DRItems.DRAUPNIR_RINGS.get())).toList();
                arena.expect(rings.size() == 1 && Gathering.getParts(rings.get(0)) == 15, "There should be one thing with the first four rings, but there are " + rings.stream().map(Gathering::getParts).toList());
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A boss gives each of its runes once, also if the weapon that has it is not in the bag. Whoever carries a new weapon without it gets it again.
     * WHY: WR-17.
     * HOW: A player beats a Dreki, puts the stone away and beats another one: no stone. Then they hold a spear fresh from the anvil and beat a third one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void runes_noneComesTwice(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hunter = arena.player("Hunter", 0, 0, 4);
        beats(arena, hunter, BossKind.DREKI);
        arena.expect(hunter.getInventory().countItem(DRItems.RUNE_STONE.get()) == 1, "Set-up: the first Dreki should give its rune");
        hunter.getInventory().clearContent();
        beats(arena, hunter, BossKind.DREKI);
        arena.expect(hunter.getInventory().countItem(DRItems.RUNE_STONE.get()) == 0, "The same rune comes again, although it may be in a spear that was thrown");
        hunter.hold(Runes.forged(DRItems.DRAUPNIR_SPEAR.get()));
        beats(arena, hunter, BossKind.DREKI);
        arena.expect(hunter.getInventory().countItem(DRItems.RUNE_STONE.get()) == 1, "With a new spear the rune should come again");
        arena.succeed();
    }

    /**
     * WHAT: A boss does not give what a weapon of the player knows already, also if that weapon is not in the bag at that moment.
     * WHY: WR-17.
     * HOW: A player carries a spear from before there were stones for a second, then it is gone as if it was thrown, and they beat a Dreki. Somebody who never had a spear gets its rune.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void runes_notWhatAWeaponKnewBefore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("Owner", -3, 0, 4);
        TestPlayer other = arena.player("Other", 3, 0, 4);
        owner.hold(DRItems.DRAUPNIR_SPEAR.get());
        arena.after(25, () -> {
            owner.getInventory().clearContent();
            beats(arena, owner, BossKind.DREKI);
            beats(arena, other, BossKind.DREKI);
            arena.expect(owner.getInventory().countItem(DRItems.RUNE_STONE.get()) == 0, "The Dreki gives a rune that the spear of the player has known for long");
            arena.expect(other.getInventory().countItem(DRItems.RUNE_STONE.get()) == 1, "Somebody without a spear should get the rune");
            arena.succeed();
        });
    }

    /**
     * WHAT: What one gets from Thor and what is made of it is not lost on the ground either.
     * WHY: WR-6.
     * HOW: Asks each of these things how long it lies there, and whether fire or an explosion destroys it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void treasures_areNotLostOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (Item item : List.of(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), DRItems.DRAUPNIR_RING.get(), DRItems.DRAUPNIR_SPEAR_BASE.get(), DRItems.MJOLNIR_HANDLE.get(), DRItems.MJOLNIR_HEAD.get(), DRItems.DIVINE_MEAD.get(), DRItems.SKOFNUNG_HILT.get(),
                DRItems.VALKYRIE_WINGS.get(), DRItems.BERSERKERS_WRATH.get(), DRItems.RUNE_STONE.get())) {
            arena.expect(item.getEntityLifespan(new ItemStack(item), arena.level()) > 1_000_000, item + " vanishes");
            arena.expect(!item.canBeHurtBy(DamageSource.LAVA) && !item.canBeHurtBy(DamageSource.explosion((LivingEntity) null)), item + " can be destroyed");
        }
        arena.succeed();
    }

    /**
     * WHAT: Thor also leaves his things if nobody was near him for a long time after his defeat.
     * WHY: TH-15, WR-5.
     * HOW: A player beats him. A second later he is saved as somebody would find him whose part of the world was not loaded for 2401 ticks: in his file the fight is so much longer ago. Then he is loaded again.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void thor_leavesHisThingsAlsoMuchLater(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victor = arena.player("Victor", 0, 0, 4);
        ThorEntity thor = arena.calmThor(0, 0, 0);
        strikes(victor, thor, 100000.0F);
        arena.after(20, () -> {
            CompoundTag saved = new CompoundTag();
            thor.save(saved);
            CompoundTag fighters = saved.getCompound("Fighters");
            fighters.getAllKeys().forEach(key -> fighters.putLong(key, fighters.getLong(key) - 2401));
            thor.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            arena.expect(victor.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) == 0, "Set-up: he should not have left anything yet");
            arena.add(EntityType.loadEntityRecursive(saved, arena.level(), entity -> entity));
            arena.after(20, () -> {
                arena.expect(victor.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) == 5, "The steel is lost, the player has " + victor.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()));
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Every new Brok has a rune of his own, also those that come with a shop, whose file knows nothing of runes.
     * WHY: WR-16.
     * HOW: Loads 24 Broks from such a file and looks at what they sell: there must be at least three different runes.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void runes_everyBrokHasHisOwn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        AbstractVillager brok = arena.spawn(DREntityTypes.BROK.get(), 0, 0, 0);
        CompoundTag file = brok.saveWithoutId(new CompoundTag());
        file.remove("Rune");
        file.remove("Offers");
        Set<RunicAttack> runes = new HashSet<>();
        for (int i = 0; i < 24; i++) {
            AbstractVillager other = DREntityTypes.BROK.get().create(arena.level());
            other.load(file);
            other.getOffers().stream().map(offer -> RuneStone.on(offer.getResult())).filter(Objects::nonNull).forEach(runes::add);
        }
        arena.expect(runes.size() >= 3, "24 Broks only have these runes: " + runes);
        arena.succeed();
    }

    /**
     * WHAT: A Leviathan Handle from an older world becomes the one perfect steel it has cost.
     * WHY: WR-10.
     * HOW: Tells the mod what Forge tells it when a world knows an item that no longer exists, and looks at what it puts in its place.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void handle_ofOldWorldsBecomesSteel(GameTestHelper helper) throws ReflectiveOperationException {
        Arena arena = Arena.of(helper);
        MissingMappingsEvent.Mapping<Item> handle = new MissingMappingsEvent.Mapping<>(ForgeRegistries.ITEMS, ForgeRegistries.ITEMS, new ResourceLocation("divinerelics", "leviathan_handle"), 4711);
        DRGameEvents.onMissingMappings(new MissingMappingsEvent(ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS, List.of(handle)));
        Field target = MissingMappingsEvent.Mapping.class.getDeclaredField("target");
        target.setAccessible(true);
        arena.expect(target.get(handle) == DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get(), "The handle becomes " + target.get(handle));
        arena.succeed();
    }

    /**
     * WHAT: A Thor who was saved on his way out by an older version leaves steel and spark on the ground, because nobody knows who has fought him.
     * WHY: TH-15.
     * HOW: A player beats him. A second later he is saved, what he knows about his fight is taken out of the file, and he is loaded again.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void thor_ofAnOlderVersionLeavesSteelOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victor = arena.player("Victor", 0, 0, 12);
        ThorEntity thor = arena.calmThor(0, 0, 0);
        strikes(victor, thor, 100000.0F);
        arena.after(20, () -> {
            CompoundTag saved = new CompoundTag();
            thor.save(saved);
            saved.remove("Fighters");
            thor.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            arena.add(EntityType.loadEntityRecursive(saved, arena.level(), entity -> entity));
            arena.after(20, () -> {
                int steel = arena.itemsOnGround(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) + victor.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get());
                arena.expect(steel == 5 && arena.itemsOnGround(DRItems.BIFROST_SPARK.get()) + victor.getInventory().countItem(DRItems.BIFROST_SPARK.get()) == 1, "There should be 5 ingots and a spark, but there are " + steel + " ingots");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- maps

    /**
     * WHAT: A map always shows its cross, wherever the place lies.
     * WHY: WR-26.
     * HOW: Draws maps to places at the corners and edges of the grid in which Minecraft's own maps lie, and to one in the middle, and a player looks at each of them.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 60)
    public static void maps_alwaysShowTheirCross(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Traveller", 0, 0, 0);
        ServerLevel land = arena.level().getServer().overworld();
        for (int x : new int[]{-64, -60, 192, 444, 447}) {
            for (int z : new int[]{-64, 192, 447}) {
                BlockPos place = new BlockPos(x, 0, z);
                ItemStack map = DwarvenMap.draw(land, MapPlace.ASGARDIAN_CRATER, place);
                MapItemSavedData paper = MapItem.getSavedData(map, land);
                arena.expect(paper != null, "There is no map for " + place);
                player.setItemInHand(InteractionHand.MAIN_HAND, map);
                paper.tickCarriedBy(player, map);
                long crosses = StreamSupport.stream(paper.getDecorations().spliterator(), false).filter(sign -> sign.getType() == MapDecoration.Type.RED_X).count();
                arena.expect(crosses == 1, "The map to " + place + " shows " + crosses + " crosses");
            }
        }
        arena.succeed();
    }

    /**
     * WHAT: Two maps that were bought at once do not lead to the same place.
     * WHY: WR-26.
     * HOW: A player carries two maps to a tavern whose searches have both just ended at the same place. One must become a map to it. The other has to search again, finds nothing in this flat world and gives the price
     *      back.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void maps_twoAtOnceLeadToTwoPlaces(GameTestHelper helper) throws ReflectiveOperationException {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Traveller", 0, 0, 0);
        for (int slot = 9; slot < 11; slot++) {
            ItemStack map = MapPlace.TAVERN.map();
            map.getTag().putLong("Search", searchThatFound(arena, new BlockPos(3000, 0, 3000)));
            player.getInventory().setItem(slot, map);
        }
        arena.when(() -> mapsIn(player).isEmpty(), () -> {
            arena.expect(player.getInventory().countItem(Items.FILLED_MAP) == 1, "There should be one map to this tavern, but there are " + player.getInventory().countItem(Items.FILLED_MAP));
            arena.expect(player.getInventory().countItem(DRItems.HACKSILVER_INGOT.get()) == 12, "The second map should have looked for another tavern in vain");
            arena.succeed();
        });
    }

    private static List<ItemStack> mapsIn(Player player) {
        return player.getInventory().items.stream().filter(stack -> stack.is(DRItems.DWARVEN_MAP.get())).toList();
    }

    /** What the search leaves behind when it has found something, without a world in which there is something. */
    @SuppressWarnings("unchecked")
    private static long searchThatFound(Arena arena, BlockPos place) throws ReflectiveOperationException {
        Class<?> ticket = Class.forName(StructureLocator.class.getName() + "$Ticket");
        Constructor<?> maker = ticket.getDeclaredConstructor(ResourceKey.class, CompletableFuture.class);
        maker.setAccessible(true);
        Field all = StructureLocator.class.getDeclaredField("TICKETS");
        all.setAccessible(true);
        long id = arena.level().random.nextLong();
        ((Map<Long, Object>) all.get(null)).put(id, maker.newInstance(Level.OVERWORLD, CompletableFuture.completedFuture(Optional.of(place))));
        return id;
    }

    /**
     * WHAT: No map leads a second time to the same place. A temple where a player has only taken one of two things is still worth a way, until they have both.
     * WHY: WR-26.
     * HOW: A player takes the chains out of a find, and it must not count as done. They take a ring 15 blocks beside it, lose both, and now it must. A map that has led them to another temple must be remembered.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void maps_rememberWhatWasTaken(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Traveller", 0, 0, 2);
        BlockPos chains = find(arena, 0, 0, 0, FindPlace.LYING, DRItems.CHAOS_CHAINS.get());
        BlockPos ring = find(arena, 12, 0, 9, FindPlace.LYING, DRItems.DRAUPNIR_RINGS.get());
        player.rightClickBlock(chains, Direction.UP);
        player.getInventory().clearContent();
        arena.expect(MapPlace.KRATOS_TEMPLE.avoidedBy(player).isEmpty(), "A temple counts as done although its ring is still there");
        player.setPos(arena.at(12, 0, 7));
        player.rightClickBlock(ring, Direction.UP);
        player.getInventory().clearContent();
        arena.expect(MapPlace.KRATOS_TEMPLE.avoidedBy(player).equals(List.of(chains)), "The temple should be done now, but these are: " + MapPlace.KRATOS_TEMPLE.avoidedBy(player));
        arena.expect(MapPlace.TAVERN.avoidedBy(player).isEmpty(), "A tavern counts as done because of a temple");
        BlockPos other = new BlockPos(5000, 70, 5000);
        MapPlace.KRATOS_TEMPLE.hasLed(player, other);
        player.hurt(DamageSource.OUT_OF_WORLD, 100000.0F);
        TestPlayer risen = player.respawn(arena.at(0, 0, 2));
        arena.expect(MapPlace.KRATOS_TEMPLE.avoidedBy(risen).contains(other), "After a death a map would lead to the same place again");
        arena.succeed();
    }

    /**
     * WHAT: Brok has maps to the places where a customer still has something to get, and to no others. If there is no such place in the world, the price comes back.
     * WHY: WR-26.
     * HOW: A player without anything opens his offers, and once more with an axe and a whole hilt: then the statues are done, but the Frost Ancient is not, because he was never beaten. Then they carry a map in the flat world of the tests, where no structures are.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void maps_leadWhereSomethingIsLeft(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Traveller", 0, 0, 3);
        AbstractVillager brok = arena.spawn(DREntityTypes.BROK.get(), 0, 0, 0);
        player.rightClickEntity(brok);
        Set<String> first = mapsOf(brok);
        arena.expect(first.size() == 9 && first.contains("ice_statues") && first.contains("dwarven_mines") && !first.contains("hrolf_grave"), "For a beginner there should be maps to everything but the king, but there are " + first);
        player.closeContainer();
        player.getInventory().add(new ItemStack(DRItems.LEVIATHAN_AXE.get()));
        player.getInventory().add(Gathering.whole(DRItems.SKOFNUNG_HILT.get()));
        player.rightClickEntity(brok);
        Set<String> second = mapsOf(brok);
        arena.expect(!second.contains("ice_statues") && second.contains("frost_ancient_ring") && second.contains("hrolf_grave") && second.contains("tavern"), "With the axe and the hilt there are maps to " + second);
        ItemStack map = brok.getOffers().stream().map(MerchantOffer::getResult).filter(stack -> stack.is(DRItems.DWARVEN_MAP.get())).findFirst().orElseThrow().copy();
        player.closeContainer();
        player.getInventory().setItem(20, map);
        arena.when(() -> player.getInventory().countItem(DRItems.DWARVEN_MAP.get()) == 0, () -> {
            arena.expect(player.getInventory().countItem(DRItems.HACKSILVER_INGOT.get()) == 12 && player.getInventory().countItem(Items.PAPER) == 1, "The price has not come back");
            arena.succeed();
        });
    }

    private static Set<String> mapsOf(AbstractVillager brok) {
        return brok.getOffers().stream().map(MerchantOffer::getResult).filter(stack -> stack.is(DRItems.DWARVEN_MAP.get())).map(stack -> stack.getTag().getString("Place")).collect(Collectors.toSet());
    }
}
