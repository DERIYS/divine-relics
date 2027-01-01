package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.progression.BossKind;
import com.deriys.divinerelics.progression.Deeds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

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
     * HOW: A veteran and a newcomer strike the same Traveller equally hard, and it strikes both, who wear no armor. Then the veteran strikes a Frost Ancient, and so does the newcomer.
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
        arena.expectNear(strikes(newcomer, boss, 20.0F) / strikes(veteran, boss, 20.0F), 1.5D, 0.01D, "So many times as much as the veteran takes the newcomer with the same blow");
        arena.expectNear(strikes(boss, veteran, 8.0F) / strikes(boss, newcomer, 8.0F), 1.25D, 0.01D, "So many times as much as the newcomer loses the veteran by the same blow");
        MiniBoss other = still(arena, BossKind.FROST_ANCIENT, 8, -4);
        arena.expectNear(strikes(newcomer, other, 20.0F) / strikes(veteran, other, 20.0F), 1.0D, 0.01D, "Against a kind that neither has beaten both should do the same");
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
}
