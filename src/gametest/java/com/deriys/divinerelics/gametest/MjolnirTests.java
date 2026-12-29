package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.bounce.HammerBounce;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.entity.LightningStrike;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.BounceWatch;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.HammerPull;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.gametest.support.WayBack;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Mjölnir in the hands of a player: throwing, calling it back, flying and diving with it, its loyalty, and that it can
 * never be lost.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MjolnirTests {
    /** For tests that watch the hammer on a player's screen, see {@link LeviathanAxeTests}. */
    private static final String ON_SCREENS = "mjolnirOnScreens";
    /** A little longer than the 13 ticks the hammer has to be charged. */
    private static final int FULL_CHARGE = 15;
    /** With this charge the flight lasts as long as it can. */

    // ================================================================ throwing

    /**
     * WHAT: Where the thrown hammer lands, everybody within 5 blocks is hurt and thrown back, much further than by a
     * normal blow, and lightning strikes. Who stands further away is left alone.
     * WHY: MJ-1 (Guide).
     * HOW: The hammer is thrown at the empty ground in the middle. A husk, a cow and a player stand 3 to 4 blocks around
     * that spot and must lose health and be thrown away from it, more than twice as far as a husk that is hit with the bare
     * fist at the same time. A husk 7 blocks away must not move (lightning may still reach it, but lightning does not
     * push). A husk and a cow more than 9 blocks away must not notice anything.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_strikesEverybodyWithinFiveBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -4);
        TestPlayer boxer = arena.player("boxer", 14, 0, 12);
        Husk punched = arena.dummy(14, 0, 14, 100);
        Map<String, LivingEntity> near = new LinkedHashMap<>();
        near.put("husk 3 blocks away", arena.dummy(2.1, 0, 2.1, 100));
        near.put("cow 4 blocks away", arena.passive(EntityType.COW, 0, 0, 4));
        near.put("player 3 blocks away", arena.player("bystander", -3, 0, 0));
        Husk outside = arena.dummy(7, 0, -1, 100);
        Map<String, LivingEntity> far = new LinkedHashMap<>();
        far.put("husk 9 blocks away", arena.dummy(9.5, 0, -1, 100));
        far.put("cow 9 blocks away", arena.passive(EntityType.COW, -9, 0, -3));
        Set<Integer> bolts = countLightning(arena);
        Map<LivingEntity, Vec3> placeBefore = new LinkedHashMap<>();
        arena.after(20, () -> {
            List.of(near, far).forEach(group -> group.values().forEach(creature -> placeBefore.put(creature, creature.position())));
            placeBefore.put(outside, outside.position());
            placeBefore.put(punched, punched.position());
            throwAt(arena, owner, arena.at(0, 0, 0), () -> {
                boxer.leftClick(punched);
                arena.after(20, () -> {
                    double normalPush = punched.position().distanceTo(placeBefore.get(punched));
                    arena.expect(normalPush > 0.3, "The fist should push the husk a little, so this test proves nothing");
                    near.forEach((name, creature) -> {
                        double pushed = arena.relative(creature.position()).horizontalDistance() - arena.relative(placeBefore.get(creature)).horizontalDistance();
                        arena.expect(creature.getHealth() < creature.getMaxHealth(), "The " + name + " should have been hurt by the impact");
                        arena.expect(pushed > 2 * normalPush, "The " + name + " should have been thrown back, but moved only " + round(pushed)
                                + " blocks away from the impact; a fist already pushes " + round(normalPush) + " blocks");
                    });
                    double moved = outside.position().distanceTo(placeBefore.get(outside));
                    arena.expect(moved < 0.1, "The husk 7 blocks away is out of reach, but was thrown " + round(moved) + " blocks");
                    far.forEach((name, creature) -> {
                        double shift = creature.position().distanceTo(placeBefore.get(creature));
                        arena.expect(creature.getHealth() == creature.getMaxHealth() && shift < 0.1,
                                "The " + name + " is out of reach, but has " + creature.getHealth() + " health left and moved " + round(shift) + " blocks");
                    });
                    arena.expect(!bolts.isEmpty(), "There should have been lightning at the impact");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: The strike reaches equally far to all sides of the creature that was hit, also behind it.
     * WHY: MJ-1 (Guide: "within a 5-block radius").
     * HOW: The hammer is thrown over 14 blocks at a husk. Four more husks stand about 4 blocks from the first one, two
     * before and two behind it, beside the hammer's path. All four must lose more than 6 health: lightning, which also comes
     * down at random places, does only 5, so more than that must be the strike.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_strikeReachesBehindTheVictim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -14);
        target(arena, 0, 0, 0);
        List<Husk> before = List.of(target(arena, 2, 0, -3.5), target(arena, -2, 0, -3.5));
        List<Husk> behind = List.of(target(arena, 2, 0, 3.5), target(arena, -2, 0, 3.5));
        throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.after(6, () -> {
            List<Float> lostBefore = before.stream().map(husk -> TestPlayer.lost(husk, 200)).toList();
            List<Float> lostBehind = behind.stream().map(husk -> TestPlayer.lost(husk, 200)).toList();
            arena.expect(lostBefore.stream().allMatch(lost -> lost > 6), "The husks 4 blocks before the victim should be hurt by the strike, but lost " + lostBefore);
            arena.expect(lostBehind.stream().allMatch(lost -> lost > 6), "The husks 4 blocks behind the victim should be hurt by the strike like those before it, but lost " + lostBehind + " against " + lostBefore);
            arena.succeed();
        }));
    }

    /**
     * WHAT: After the impact the hammer rests quietly on the player's screen, wherever it is stuck.
     * WHY: MJ-20 (Decision: the hammer jumped up and down several times a second after hitting a block).
     * HOW: Three hammers are thrown: at a bedrock wall, which stops them at once, at a thick stone wall, into which they dig, and
     * at the ground. Next to each one its owner's client is played through: a copy of the hammer that only knows what the server
     * tells the client and moves by itself in between. From the moment the hammer lies still on the server, the copy must not be
     * more than a finger's breadth away from it for three seconds.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_restsQuietlyOnTheScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forWall((x, y) -> arena.setBlock(-10 + x, y, 12, Blocks.BEDROCK));
        for (int z = 12; z < 18; z++) {
            int depth = z;
            forWall((x, y) -> arena.setBlock(x, y, depth, Blocks.STONE));
        }
        Map<String, Vec3> targets = new LinkedHashMap<>();
        targets.put("bedrock wall", arena.at(-10, 1.6, 12));
        targets.put("stone wall", arena.at(0, 1.6, 12));
        targets.put("ground", arena.at(10, 0, 8));
        List<String> jitters = new ArrayList<>();
        Set<String> watched = new HashSet<>();
        targets.forEach((where, target) -> {
            TestPlayer owner = arena.player("owner", arena.relative(target).x, 0, -8);
            throwAt(arena, owner, target, () -> arena.when(() -> hammerOf(arena, owner) != null && ClientCopy.of(owner, hammerOf(arena, owner)) != null, () -> {
                ThrownMjolnir hammer = hammerOf(arena, owner);
                ClientCopy<ThrownMjolnir> screen = ClientCopy.of(owner, hammer);
                int[] rested = {0};
                double[] furthest = {0.0D};
                int[] jumps = {0};
                Vec3[] last = {hammer.position()};
                arena.everyTick(() -> {
                    if (hammer.isRemoved() || rested[0] > 65) {
                        return;
                    }
                    screen.tick();
                    boolean still = hammer.position().distanceTo(last[0]) < 1.0E-4D;
                    last[0] = hammer.position();
                    rested[0] = still ? rested[0] + 1 : 0;
                    if (rested[0] > 5) {
                        double away = screen.entity().position().distanceTo(hammer.position());
                        furthest[0] = Math.max(furthest[0], away);
                        jumps[0] += away > 0.05D ? 1 : 0;
                    }
                    if (rested[0] == 65) {
                        watched.add(where);
                        if (furthest[0] > 0.05D) {
                            jitters.add(where + ": up to " + round(furthest[0]) + " blocks away, in " + jumps[0] + " of 60 ticks");
                        }
                    }
                });
            }));
        });
        arena.when(() -> watched.size() == targets.size(), () -> {
            arena.expect(jitters.isEmpty(), "The hammer should rest quietly on the screen, but strayed at the " + String.join("; at the ", jitters));
            arena.succeed();
        });
    }

    /**
     * WHAT: Wherever the hammer hits, it ends up standing on a block. It never ends up inside of blocks, where it could hardly be seen.
     * WHY: MJ-21 (Decision: the hammer sometimes disappeared in the ground).
     * HOW: Eight hammers are thrown at once: at the stone ground, at thick walls of dirt, stone, obsidian and netherite blocks, up
     * against a stone ceiling, and at two stone walls with a husk or a team mate right in front of them. In front of the dirt wall the
     * ground grows by a block while the hammer is still in the air. As soon as a hammer lies still, neither its head nor the middle of its handle may be inside of a block, and the head has to touch one.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_neverEndsUpInsideOfBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, Vec3> targets = new LinkedHashMap<>();
        targets.put("stone ground", arena.at(-18, 0, 4));
        Map.of(-13, Blocks.DIRT, -8, Blocks.STONE, -3, Blocks.OBSIDIAN, 2, Blocks.NETHERITE_BLOCK, 7, Blocks.STONE, 12, Blocks.STONE)
                .forEach((x, block) -> cube(arena, x, 0, 12, block));
        targets.put("dirt wall", arena.at(-13, 1.6, 12));
        targets.put("stone wall", arena.at(-8, 1.6, 12));
        targets.put("obsidian wall", arena.at(-3, 1.6, 12));
        targets.put("wall of netherite blocks", arena.at(2, 1.6, 12));
        targets.put("stone wall behind a husk", arena.at(7, 1.6, 12));
        targets.put("stone wall behind a team mate", arena.at(12, 1.6, 12));
        cube(arena, 18, 8, -2, Blocks.STONE);
        targets.put("stone ceiling", arena.at(18, 8, 0));
        arena.dummy(7, 0, 11.4, 1000);
        TestPlayer mate = arena.player("mate", 12, 0, 11.4);
        List<String> buried = new ArrayList<>();
        Set<String> landed = new HashSet<>();
        targets.forEach((where, target) -> {
            TestPlayer owner = arena.player("owner", arena.relative(target).x, 0, -8);
            if (where.contains("team mate")) {
                Scoreboard scoreboard = arena.level().getScoreboard();
                PlayerTeam team = scoreboard.addPlayerTeam("mates" + arena.time() + owner.getId());
                team.setAllowFriendlyFire(false);
                scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
                scoreboard.addPlayerToTeam(mate.getScoreboardName(), team);
            }
            if (where.equals("dirt wall")) {
                arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> arena.after(6, () -> {
                    for (int x = -15; x <= -11; x++) {
                        for (int z = 6; z < 12; z++) {
                            arena.setBlock(x, 0, z, Blocks.STONE);
                        }
                    }
                }));
            }
            throwAt(arena, owner, target, () -> whenItLies(arena, owner, (hammer, flight) -> {
                Vec3 head = hammer.position();
                Vec3 handle = handleOf(hammer, 0.5D);
                if (isInBlock(arena, head, 0.01D) || isInBlock(arena, handle, 0.01D)) {
                    buried.add("in the " + where);
                } else if (!isInBlock(arena, head, 0.1D)) {
                    buried.add("in the air near the " + where);
                }
                landed.add(where);
            }));
        });
        arena.when(() -> landed.size() == targets.size(), () -> {
            arena.expect(buried.isEmpty(), "The hammer should stand on the ground, but it ended up " + String.join(", ", buried));
            arena.succeed();
        });
    }

    /**
     * WHAT: When the ground under the hammer is gone, it falls down and lies on the next one. It does not float.
     * WHY: MJ-21 (Decision: a hammer that was dug out hung in the air until it was called).
     * HOW: Hammers are thrown at floors of dirt, stone and netherite blocks, three blocks up. When they are at rest, the floors vanish, and one
     * more vanishes while its hammer still bounces. Three seconds later each hammer has to lie on the floor of the arena.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_fallsWhenItsBlockIsGone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<Integer, Block> floors = Map.of(-15, Blocks.DIRT, -5, Blocks.STONE, 5, Blocks.NETHERITE_BLOCK, 15, Blocks.OBSIDIAN);
        List<String> floating = new ArrayList<>();
        Set<Block> done = new HashSet<>();
        floors.forEach((x, block) -> {
            floor(arena, x, block);
            arena.setBlock(x, 2, -8, Blocks.STONE);
            TestPlayer owner = arena.player("owner", x, 3, -8);
            BiConsumer<ThrownMjolnir, Vec3> withoutFloor = (hammer, flight) -> {
                double before = arena.relative(hammer.position()).y;
                arena.expect(before > 2.9, "The hammer should be on or above its floor, so this test proves nothing");
                floor(arena, x, Blocks.AIR);
                arena.after(60, () -> {
                    double height = arena.relative(hammer.position()).y;
                    if (height > 0.2D || !hammer.isStuck()) {
                        floating.add(round(height) + " blocks above the ground where the floor of " + block.getName().getString() + " was");
                    }
                    done.add(block);
                });
            };
            throwAt(arena, owner, arena.at(x, 3, 2), () -> {
                if (block == Blocks.OBSIDIAN) {
                    arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> arena.after(5, () -> withoutFloor.accept(hammerOf(arena, owner), Vec3.ZERO)));
                } else {
                    whenItLies(arena, owner, withoutFloor);
                }
            });
        });
        arena.when(() -> done.size() == floors.size(), () -> {
            arena.expect(floating.isEmpty(), "The hammer should fall down without its floor, but hangs " + String.join(", ", floating));
            arena.succeed();
        });
    }

    /**
     * WHAT: A block does not stop the thrown hammer: after the explosion it bounces off. It leaves in the moment in which it hits, without a
     * pause, gets slower and slower on its way up, tumbles, comes down as fast as the Leviathan Axe and stands on the ground on its head. The owner sees all of that, without
     * jumps, and it is no second blow.
     * WHY: MJ-31 (Decision).
     * HOW: Six hammers are thrown at the ground, at walls of dirt, obsidian and bedrock, up against a ceiling, and through a husk at a wall. The test follows
     * each of them on the server and on three screens until it has landed: one is two ticks behind the server, one level with it and one a tick ahead, as it
     * happens in the game. It looks at how high the hammer gets, whether it stands still before it comes off, whether it is drawn at the end of every tick
     * where the next tick begins, and where it stands. Off the ground it has to land beside its own hole. A husk close to that place must feel the impact and nothing after it.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void mjolnir_bouncesOffTheBlocksItHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, Vec3> targets = new LinkedHashMap<>();
        targets.put("ground", arena.at(-17, 0, 2));
        targets.put("dirt wall", arena.at(-9, 1.6, 12));
        targets.put("obsidian wall", arena.at(-2, 1.6, 12));
        targets.put("bedrock wall", arena.at(5, 1.6, 12));
        targets.put("wall behind a husk", arena.at(11, 1.6, 12));
        targets.put("ceiling", arena.at(17, 6, 1));
        Map.of(-9, Blocks.DIRT, -2, Blocks.OBSIDIAN, 5, Blocks.BEDROCK, 11, Blocks.BEDROCK).forEach((x, block) -> cube(arena, x, 0, 12, block));
        cube(arena, 17, 6, -1, Blocks.STONE);
        target(arena, 11, 0, 5);
        List<Float> blows = new ArrayList<>();
        witness(arena, -14, 4, blows);
        int[] atTheImpact = {0}; // the strike, and the explosion if it reaches that far
        Set<String> landed = new HashSet<>();
        targets.forEach((where, target) -> {
            TestPlayer owner = arena.player("owner", arena.relative(target).x, 0, -8);
            if (where.equals("ground")) {
                arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> arena.after(2, () -> atTheImpact[0] = blows.size()));
            }
            throwAt(arena, owner, target, () -> List.of(2, 0, -1).forEach(behind -> followBounce(arena, owner, behind, bounce -> {
                String who = "On a screen " + behind + " ticks behind, the hammer thrown at the " + where;
                Vec3 end = arena.relative(bounce.weapon.position());
                double rise = bounce.highest - arena.relative(target).y;
                arena.expect(where.equals("ceiling") || rise > 1.4D, who + " should bounce up, but gets only " + round(rise) + " blocks higher");
                arena.expect(bounce.longestPause < 0.5D, who + " should come off at once, but stands still for " + bounce.longestPause + " ticks");
                boolean room = !where.equals("ceiling");
                arena.expect(bounce.ticks > (room ? 11 : 7) && bounce.ticks < 26, who + " should " + (room ? "be in the air for as long as the axe" : "fall at once") + ", but took " + bounce.ticks + " ticks");
                arena.expect(bounce.ticksShown > bounce.ticks - 3, "The whole bounce should be seen on a screen " + behind + " ticks behind, but at the " + where + " only " + bounce.ticksShown + " of " + bounce.ticks + " ticks of it were");
                arena.expect(bounce.farthestJump < 0.4D, who + " should move smoothly on the screen, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
                arena.expect(behind < 0 || bounce.farthestFromServer < 1.2D, "Client and server should agree where it is, but at the " + where + " they are " + bounce.farthestFromServer + " blocks apart");
                arena.expect(end.y > 0.0D && end.y < 0.1D && isInBlock(arena, bounce.weapon.position(), 0.1D), who + " should stand on the ground, not in its hole, but is at " + end);
                arena.expect(end.z < 12.0D, who + " should come back from it, but is at " + end);
                arena.expect(bounce.handle().y > bounce.weapon.getY() + 1.0D, who + " should stand on its head on the screen");
                landed.add(where + behind);
            })));
        });
        arena.when(() -> landed.size() == 3 * targets.size(), () -> {
            arena.expect(atTheImpact[0] > 0, "Set-up: the husk beside the hole should feel the impact");
            arena.expect(blows.size() == atTheImpact[0], "The husk beside the hole should feel the impact and nothing after it, but felt " + blows + ", only " + atTheImpact[0] + " of it at the impact");
            arena.succeed();
        });
    }

    /**
     * WHAT: No two bounces are the same.
     * WHY: MJ-31 (Decision).
     * HOW: Four players throw their hammers at four walls, all in the same way. The hammers must land in different places, seen from the wall.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void mjolnir_everyBounceIsDifferent(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Vec3> places = new ArrayList<>();
        for (int x : new int[]{-12, -4, 4, 12}) {
            cube(arena, x, 0, 10, Blocks.BEDROCK);
            TestPlayer owner = arena.player("owner", x, 0, -8);
            throwAt(arena, owner, arena.at(x, 1.6, 10), () -> arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> {
                Vec3 hit = hammerOf(arena, owner).position();
                whenItLies(arena, owner, (hammer, flight) -> places.add(hammer.position().subtract(hit)));
            }));
        }
        arena.when(() -> places.size() == 4, () -> {
            for (int i = 0; i < 4; i++) {
                for (int k = 0; k < i; k++) {
                    arena.expect(places.get(i).distanceTo(places.get(k)) > 0.02, "The hammers should land in different ways, but land at " + places);
                }
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Close to its owner, too, the hammer finds a way up from the wall.
     * WHY: MJ-31 (Decision).
     * HOW: The ways are only chosen, not flown, so that there can be many of them: 100 each for a player who stands 1, 1.5, 2 and 3 blocks away from a bedrock wall,
     * straight in front of it, at 45 and at 70 degrees. There must always be one, and hardly ever a low one.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_alsoBouncesCloseToItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        ThrownMjolnir hammer = new ThrownMjolnir(arena.level(), owner, new ItemStack(DRItems.MJOLNIR.get()));
        RandomSource random = RandomSource.create(20261228L);
        cube(arena, 0, 0, 10, Blocks.BEDROCK);
        for (double distance : new double[]{1.0D, 1.5D, 2.0D, 3.0D}) {
            for (int degrees : new int[]{0, 45, 70}) {
                Vec3 hit = arena.at(0, 1.4, 9.5);
                Vec3 way = new Vec3(Math.sin(degrees * Mth.DEG_TO_RAD), 0.0D, Math.cos(degrees * Mth.DEG_TO_RAD));
                hammer.setPos(hit);
                owner.setPos(hit.subtract(way.scale(distance)).subtract(0.0D, 1.4D, 0.0D));
                int low = 0;
                for (int i = 0; i < 100; i++) {
                    HammerBounce bounce = HammerBounce.choose(hammer, new WeaponPose(hit, degrees, 0.0F, 90.0F, 0.0F), Direction.NORTH, false, random);
                    arena.expect(bounce != null, "Thrown from " + distance + " blocks away at " + degrees + " degrees, the hammer should bounce, but there is no way for it");
                    low += highest(bounce) < hit.y + 1.5D ? 1 : 0;
                }
                arena.expect(low <= 5, "Thrown from " + distance + " blocks away at " + degrees + " degrees, the hammer should bounce up, but " + low + " of 100 times it hardly does");
            }
        }
        arena.succeed();
    }

    /** How high the heavy point of the hammer gets. */
    private static double highest(HammerBounce bounce) {
        double highest = Double.NEGATIVE_INFINITY;
        for (double age = 0.0D; age < bounce.duration(); age += 0.25D) {
            highest = Math.max(highest, bounce.pose(age).point(0.0D, 0.17D).y);
        }
        return highest;
    }

    /**
     * WHAT: Where there is no room, the bounce is smaller: the hammer does not end up in a wall or on the other side of it.
     * WHY: MJ-31 (Decision).
     * HOW: Four players stand in four tunnels of bedrock, one block wide and two high, and throw at the end. Each hammer must land inside its tunnel, on its head,
     * and come back when it is called.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void mjolnir_bouncesInsideANarrowTunnel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] back = {0};
        for (int x : new int[]{-9, -3, 3, 9}) {
            for (int z = -10; z <= 8; z++) {
                for (int y = 0; y <= 2; y++) {
                    arena.setBlock(x - 1, y, z, Blocks.BEDROCK);
                    arena.setBlock(x + 1, y, z, Blocks.BEDROCK);
                    if (y == 2 || z == 8) {
                        arena.setBlock(x, y, z, Blocks.BEDROCK);
                    }
                }
            }
            TestPlayer owner = arena.player("miner", x, 0, -6);
            Vec3 middle = arena.relative(owner.position());
            throwAt(arena, owner, arena.at(x, 1.2, 8), () -> followBounce(arena, owner, 0, bounce -> {
                Vec3 end = arena.relative(bounce.weapon.position());
                arena.expect(Math.abs(end.x - middle.x) < 0.5D && end.z < 8.0D && end.z > middle.z && end.y > 0.0D && end.y < 0.1D, "It should land inside the tunnel, on its head, but is at " + end);
                arena.expect(bounce.farthestJump < 0.4D, "It should move smoothly on the screen, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
                owner.rightClickWithEmptyHand();
                arena.after(50, () -> {
                    arena.expect(hammersOf(owner) == 1, "Called back through the tunnel, the hammer should be in the hand");
                    if (++back[0] == 4) {
                        arena.succeed();
                    }
                });
            }));
        }
    }

    /**
     * WHAT: The hammer can be called back at any moment of the bounce, and flies off from there without a jump.
     * WHY: MJ-3, MJ-31 (Guide, Decision).
     * HOW: Four players throw at walls and call their hammers 1, 5, 10 and 14 ticks after the hit. The test follows them on their screens.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void mjolnir_canBeCalledInTheMiddleOfABounce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] back = {0};
        int[] moments = {1, 5, 10, 14};
        for (int i = 0; i < moments.length; i++) {
            int x = -12 + 8 * i;
            int moment = moments[i];
            cube(arena, x, 0, 10, Blocks.BEDROCK);
            TestPlayer owner = arena.player("caller", x, 0, -8);
            throwAt(arena, owner, arena.at(x, 1.6, 10), () -> watch(arena, owner, 0, bounce -> arena.when(bounce.weapon::hasHit, () -> {
                arena.after(moment, () -> {
                    arena.expect(!bounce.weapon.isStuck(), "Set-up: " + moment + " ticks after the hit the hammer should still be in the air");
                    owner.rightClickWithEmptyHand();
                });
                arena.after(moment + 50, () -> {
                    arena.expect(hammersOf(owner) == 1, "Called " + moment + " ticks after the hit, the hammer should be back");
                    arena.expect(bounce.farthestJump < 0.4D, "Called " + moment + " ticks after the hit, it should fly off smoothly, but jumps by " + bounce.farthestJump + " blocks: " + bounce.jumps);
                    if (++back[0] == moments.length) {
                        arena.succeed();
                    }
                });
            })));
        }
    }

    /**
     * WHAT: A hammer that is saved and loaded again in the middle of a bounce is not lost: it falls to the ground and can be called.
     * WHY: MJ-15, MJ-31 (Guide, Decision).
     * HOW: A player throws at a high wall. Five ticks after the hit the hammer is saved and loaded, as if the server had been restarted. Two seconds later it must lie on the
     * ground, and it must come when it is called.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_isNotLostInTheMiddleOfABounce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -8);
        cube(arena, 0, 0, 10, Blocks.BEDROCK);
        throwAt(arena, owner, arena.at(0, 4, 10), () -> arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> arena.after(5, () -> {
            arena.expect(!hammerOf(arena, owner).isStuck(), "Set-up: the hammer should still be in the air");
            saveAndLoad(arena, hammerOf(arena, owner));
            arena.after(40, () -> {
                ThrownMjolnir hammer = hammerOf(arena, owner);
                arena.expect(hammer != null && hammer.isStuck() && arena.relative(hammer.position()).y < 0.2D, "The hammer should lie on the ground, but is " + (hammer == null ? "gone" : "at " + arena.relative(hammer.position())));
                owner.rightClickWithEmptyHand();
                arena.after(50, () -> {
                    arena.expect(hammersOf(owner) == 1, "Called back, the hammer should be in the hand");
                    arena.succeed();
                });
            });
        })));
    }

    /**
     * WHAT: The hammer also pulls its owner while it bounces: they catch it and land unhurt.
     * WHY: MJ-28, MJ-31 (Decision).
     * HOW: Two players throw at a high wall and right-click while sneaking, 2 and 9 ticks after the hit. They must have the hammer soon after, and all their health on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = ON_SCREENS, timeoutTicks = 200)
    public static void mjolnir_pullsItsOwnerInTheMiddleOfABounce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = {0};
        for (int moment : new int[]{2, 9}) {
            int x = moment == 2 ? -9 : 9;
            cube(arena, x, 0, 8, Blocks.BEDROCK);
            TestPlayer owner = arena.player("flyer", x, 0, -14);
            throwAt(arena, owner, arena.at(x, 4.5, 8), () -> arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).hasHit(), () -> arena.after(moment, () -> {
                arena.expect(!hammerOf(arena, owner).isStuck(), "Set-up: " + moment + " ticks after the hit the hammer should still be in the air");
                owner.setShiftKeyDown(true);
                owner.rightClickWithEmptyHand();
                owner.setShiftKeyDown(false);
                int from = arena.time();
                arena.when(() -> hammersOf(owner) == 1, () -> {
                    arena.expect(arena.time() - from < 40, "The owner should be with the hammer soon, but it took " + (arena.time() - from) + " ticks");
                    arena.after(5, () -> arena.when(owner::isOnGround, () -> {
                        arena.expect(owner.getHealth() == 20, "The owner should land unhurt, but health is " + owner.getHealth());
                        if (++done[0] == 2) {
                            arena.succeed();
                        }
                    }));
                });
            })));
        }
    }

    /**
     * WHAT: The flying hammer goes through everybody in its way and hits each of them.
     * WHY: MJ-2 (Guide), MJ-10 (Setting: a direct hit does 25 damage).
     * HOW: Three husks stand in a line, 7 blocks apart, so the 5 block strike around one of them cannot explain the damage
     * of the next. Each must lose about 25 health. A husk 17 blocks beside the line, out of reach of the lightning, must stay unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_hitsEverybodyInItsPath(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -15);
        List<Husk> line = List.of(target(arena, 0, 0, -8), target(arena, 0, 0, -1), target(arena, 0, 0, 6));
        Husk beside = target(arena, 17, 0, -1);
        throwAt(arena, owner, arena.at(0, 1.4, 6), () -> arena.after(10, () -> {
            for (int i = 0; i < 3; i++) {
                arena.expectNear(TestPlayer.lost(line.get(i), 200), 25, 2, "Damage of husk number " + (i + 1) + " in the line");
            }
            arena.expect(beside.getHealth() == 200, "The husk 17 blocks beside the line should not be hurt, but lost " + TestPlayer.lost(beside, 200));
            arena.succeed();
        }));
    }

    /**
     * WHAT: Four lightning bolts come down when the hammer hits a single creature.
     * WHY: MJ-11 (Setting).
     * HOW: The hammer is thrown at a lonely husk, and all lightning bolts that appear are counted.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_fourLightningBoltsOnALonelyTarget(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        target(arena, 0, 0, 0);
        Set<Integer> bolts = countLightning(arena);
        throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.after(50, () -> {
            arena.expect(bolts.size() == 4, "Hitting a lonely creature should summon 4 lightning bolts, but there were " + bolts.size());
            arena.succeed();
        }));
    }

    /**
     * WHAT: Four lightning bolts come down when the hammer hits the ground.
     * WHY: MJ-11 (Setting).
     * HOW: The hammer is thrown at the ground of an empty arena, and all lightning bolts that appear are counted.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_fourLightningBoltsOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -8);
        Set<Integer> bolts = countLightning(arena);
        throwAt(arena, owner, arena.at(0, 0, 0), () -> arena.after(50, () -> {
            arena.expect(bolts.size() == 4, "Hitting the ground should summon 4 lightning bolts, but there were " + bolts.size());
            arena.succeed();
        }));
    }

    /**
     * WHAT: The random bolts of a thrown hammer come down up to 12.5 blocks around the impact, and always on the ground: on top of a
     * hill and at its foot, not inside of it or in the air.
     * WHY: MJ-25 (Decision).
     * HOW: A plateau five blocks high covers a part of the arena. The hammer strikes 15 times at its foot and 15 times at its edge, with nobody
     * around, so that all bolts are random. Each must lie within 12.5 blocks and on the ground, and some must be far away.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_randomBoltsStrikeTheGroundFarAround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", -17, 0, -17);
        for (int x = 5; x <= 13; x++) {
            for (int z = -13; z <= 13; z++) {
                for (int y = 0; y < 5; y++) {
                    arena.setBlock(x, y, z, Blocks.STONE);
                }
            }
        }
        arena.after(5, () -> {
            for (BlockPos impact : List.of(new BlockPos(0, -1, 0), new BlockPos(5, 4, 0))) {
                Set<Integer> earlier = arena.find(LightningBolt.class).stream().map(Entity::getId).collect(Collectors.toSet());
                ThrownMjolnir hammer = new ThrownMjolnir(arena.level(), owner, new ItemStack(DRItems.MJOLNIR.get()));
                hammer.setPos(arena.at(impact.getX(), impact.getY() + 1, impact.getZ()));
                for (int i = 0; i < 15; i++) {
                    LightningStrike.strike(arena.level(), hammer, arena.block(impact.getX(), impact.getY(), impact.getZ()), owner,
                            DamageSource.trident(hammer, owner), 10, 1, 5);
                }
                List<Vec3> places = arena.find(LightningBolt.class).stream().filter(bolt -> arena.called(bolt) && !earlier.contains(bolt.getId()))
                        .map(bolt -> arena.relative(bolt.position())).toList();
                arena.expect(places.size() == 60, "There should be 4 random bolts for each of the 15 strikes, but there were " + places.size());
                double farthest = 0;
                for (Vec3 place : places) {
                    double distance = Math.max(Math.abs(place.x - impact.getX()), Math.abs(place.z - impact.getZ()));
                    farthest = Math.max(farthest, distance);
                    boolean plateau = place.x > 4 && place.x < 14 && Math.abs(place.z) < 14;
                    arena.expect(Math.abs(place.y - (plateau ? 4 : -1)) < 0.01, "The bolt at " + place + " should strike the uppermost block of the ground");
                    arena.expect(distance <= 13, "The bolt at " + place + " should come down within 12.5 blocks of " + impact);
                }
                arena.expect(farthest > 10, "Some of the bolts should come down far away, but the farthest was only " + round(farthest) + " blocks away");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The hammer only flies when it was charged for at least 13 ticks. Let go earlier, it stays in the hand.
     * WHY: MJ-8 (Setting).
     * HOW: Two players let go after 12 and after 13 ticks.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_hasToBeChargedForThirteenTicks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hasty = arena.player("hasty", -10, 0, -10);
        TestPlayer patient = arena.player("patient", 10, 0, -10);
        hasty.hold(DRItems.MJOLNIR.get());
        patient.hold(DRItems.MJOLNIR.get());
        hasty.holdRightClickFor(12, () -> arena.after(2, () -> arena.expect(hammersOf(hasty) == 1 && flying(arena).stream().noneMatch(hammer -> arena.relative(hammer.position()).x < 0),
                "12 ticks are too short, the hammer should still be in the hand")));
        patient.holdRightClickFor(13, () -> arena.after(4, () -> {
            arena.expect(hammersOf(patient) == 0 && flying(arena).size() == 1, "After 13 ticks the hammer should fly, but the player still has " + hammersOf(patient) + " and " + flying(arena).size() + " are in the air");
            arena.succeed();
        }));
    }

    /**
     * WHAT: After the thrown hammer has hit somebody, it cannot be thrown again for 141 ticks (7 seconds).
     * WHY: MJ-9 (Setting).
     * HOW: A husk is hit, the hammer is called back at once. 100 ticks after the hit a second throw must not work. The
     * player's cooldown display must end about 141 ticks after the hit, and then the throw must work again.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_cannotBeThrownAgainForSevenSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Item mjolnir = DRItems.MJOLNIR.get();
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        Husk husk = target(arena, 0, 0, 0);
        throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.when(() -> husk.getHealth() < 200, () -> {
            int hit = arena.time();
            husk.discard(); // a second hit on the way back would start the cooldown anew
            arena.after(10, owner::rightClickWithEmptyHand);
            arena.after(100, () -> {
                arena.expect(hammersOf(owner) == 1, "The hammer should be back by now");
                owner.holdRightClickFor(FULL_CHARGE, () -> arena.after(2, () -> arena.expect(hammersOf(owner) == 1, "100 ticks after the hit the hammer could already be thrown again")));
            });
            arena.after(120, () -> arena.when(() -> !owner.getCooldowns().isOnCooldown(mjolnir), () -> {
                arena.expectNear(arena.time() - hit, 141, 3, "Ticks between the hit and the end of the cooldown");
                throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.after(2, () -> {
                    arena.expect(hammersOf(owner) == 0, "After the cooldown the hammer should fly again");
                    arena.succeed();
                }));
            }));
        }));
    }

    /**
     * WHAT: How hard the hammer hits: 25 on top of the bare hand (1) in melee, and 25 when it is thrown at somebody.
     * WHY: MJ-10 (Setting).
     * HOW: One husk without armor is hit in melee, another one with a throw.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_dealsTheDocumentedDamage(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -12);
        Husk melee = target(arena, 0, 0, -14);
        Husk direct = target(arena, 0, 0, 0);
        owner.hold(DRItems.MJOLNIR.get());
        arena.after(5, () -> {
            owner.leftClick(melee);
            arena.expectNear(TestPlayer.lost(melee, 200), 26, 0.5, "Damage of a melee hit");
            throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.after(8, () -> {
                arena.expectNear(TestPlayer.lost(direct, 200), 25, 0.5, "Damage of a direct hit with the thrown hammer");
                arena.succeed();
            }));
        });
    }

    /**
     * WHAT: Who stands right beside the place where the hammer comes down takes 10 damage from the strike.
     * WHY: MJ-10 (Setting).
     * HOW: The owner throws the hammer at the ground before their own feet, so it comes down within arm's reach of a husk.
     * The husk must lose 10 health; it cannot burn, and lightning alone would do only 5.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_strikeDealsTenDamageBesideTheImpact(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk beside = target(arena, 1, 0, 0);
        owner.look(0, 90);
        owner.hold(DRItems.MJOLNIR.get());
        owner.holdRightClickFor(FULL_CHARGE, () -> arena.after(8, () -> {
            arena.expectNear(TestPlayer.lost(beside, 200), 10, 0.5, "Damage of the strike right beside the impact");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The strike gets weaker with distance: four blocks away it does about three quarters of its 10 damage.
     * WHY: MJ-10 (Setting, Decision).
     * HOW: The hammer is thrown at a husk. Two others stand 4 blocks to its left and right and must each lose about 7.5 health. (That it does
     * the full 10 beside the impact is checked by the test above.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir")
    public static void mjolnir_strikeGetsWeakerWithDistance(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -12);
        target(arena, 0, 0, 0);
        Husk left = target(arena, 4, 0, 0);
        Husk right = target(arena, -4, 0, 0);
        throwAt(arena, owner, arena.at(0, 1.4, 0), () -> arena.after(8, () -> {
            arena.expectNear(TestPlayer.lost(left, 200), 7.5, 0.5, "Damage of the strike 4 blocks to the left of the target");
            arena.expectNear(TestPlayer.lost(right, 200), 7.5, 0.5, "Damage of the strike 4 blocks to the right of the target");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The owner is never hurt by their own hammer or its lightning, not even when it lands at their feet.
     * WHY: MJ-14 (Minecraft: your own weapon's magic does not turn on you).
     * HOW: The owner throws the hammer straight down, stands in the lightning, and calls the hammer back. The
     * owner's health must never drop. A husk 2 blocks away shows that the impact was real. (The owner cannot burn here:
     * whether burning ground may hurt is not part of this test.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_neverHurtsItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        Husk beside = target(arena, 2, 0, 0);
        Set<Integer> bolts = countLightning(arena);
        arena.everyTick(() -> arena.expect(owner.getHealth() == 20, "The owner was hurt by their own hammer, health is " + owner.getHealth()));
        owner.look(0, 90);
        owner.hold(DRItems.MJOLNIR.get());
        owner.holdRightClickFor(FULL_CHARGE, () -> arena.after(40, () -> {
            arena.expect(beside.getHealth() < 200 && !bolts.isEmpty(), "The hammer should have landed with a strike and lightning");
            owner.rightClickWithEmptyHand();
            arena.after(60, arena::succeed);
        }));
    }

    // ================================================================ calling it back

    /**
     * WHAT: A right-click with an empty hand brings the thrown hammer back into the owner's inventory.
     * WHY: MJ-3 (Guide).
     * HOW: The hammer is thrown against a wall at the other end of the arena. For two seconds it must stay there by itself; after the
     * right-click it must be back within three seconds.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_comesBackWhenCalled(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -15);
        backstop(arena, 0);
        throwAt(arena, owner, arena.at(0, 1, 17), () -> onceItLies(arena, owner, () -> arena.after(40, () -> {
            arena.expect(hammersOf(owner) == 0 && flying(arena).size() == 1, "The thrown hammer should wait for its owner's call");
            owner.rightClickWithEmptyHand();
            arena.after(60, () -> {
                arena.expect(hammersOf(owner) == 1, "The hammer should be back three seconds after the call");
                arena.expect(flying(arena).isEmpty(), "There should not be a second hammer in the arena");
                arena.succeed();
            });
        })));
    }

    /**
     * WHAT: Where the thrown hammer hits, lightning and smoke burst away from the surface, once per blow.
     * WHY: MJ-23 (Decision).
     * HOW: One hammer is thrown at a bedrock wall, one at a thick stone wall (it smashes the first block and lands at the next, in one blow), one at a
     * husk with a wall far behind it. A player's screen must be told of a burst at each target, back towards the thrower, and of only one at each wall.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_burstsIntoLightningWhereItHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        backstop(arena, -12);
        for (int z = 14; z <= 17; z++) {
            int depth = z;
            forWall((dx, y) -> arena.setBlock(dx, y, depth, Blocks.STONE));
        }
        backstop(arena, 12);
        target(arena, 12, 0, 6);
        Map<Integer, Double> expected = new LinkedHashMap<>(Map.of(-12, 16.5D, 0, 13.5D, 12, 5.5D));
        TestPlayer viewer = arena.player("viewer", 0, 0, -18);
        expected.keySet().forEach(x -> throwAt(arena, arena.player("owner" + x, x, 0, -12), arena.at(x, 1.4, x == 12 ? 6 : 16), () -> { }));
        arena.after(60, () -> {
            expected.forEach((x, z) -> {
                List<Vec3> bursts = new ArrayList<>();
                for (ClientboundLevelParticlesPacket packet : viewer.packets(ClientboundLevelParticlesPacket.class)) {
                    Vec3 place = arena.relative(new Vec3(packet.getX(), packet.getY(), packet.getZ()));
                    if (packet.getParticle() == DRParticles.THUNDER_BURST.get() && Math.abs(place.x - x) < 3 && Math.abs(place.z) < 20) {
                        bursts.add(place);
                        arena.expect(packet.getZDist() < -0.5F, "The lightning should burst back towards the thrower, but its direction is " + packet.getZDist());
                    }
                }
                arena.expect(!bursts.isEmpty() && Math.abs(bursts.get(0).z - z) < 1.0D, "The first burst at x = " + x + " should be at z = " + z + ", but there were " + bursts);
                arena.expect(x == 12 || bursts.size() == 1, "One blow, one burst of lightning, but at x = " + x + " there were " + bursts);
            });
            arena.succeed();
        });
    }

    /**
     * WHAT: The lightning of the relics sets creatures and players on fire for several seconds, but not the ground.
     * WHY: MJ-24 (Decision).
     * HOW: Eight times it strikes beside a husk and a player, who must still burn two seconds after the last strike, and eight times Minecraft's own lightning strikes elsewhere, to show that the ground could
     * burn. A fire that was lit before must keep burning.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void relicLightning_burnsCreaturesButNotTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] fires = new int[2];
        Husk husk = arena.dummy(-10, 0, 0, 200);
        TestPlayer player = arena.player("unlucky", -9, 0, 2);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        player.setHealth(500);
        arena.setBlock(-14, 0, 0, Blocks.NETHERRACK);
        arena.setBlock(-14, 1, 0, Blocks.FIRE);
        for (int i = 0; i < 8; i++) {
            arena.after(5 + i * 8, () -> {
                LightningStrike.bolt(arena.level(), arena.block(-9, 0, 0), null);
                arena.spawn(EntityType.LIGHTNING_BOLT, 10, 0, 0);
            });
        }
        arena.everyTick(() -> {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    for (int y = -1; y <= 1; y++) {
                        fires[0] += arena.level().getBlockState(arena.block(-9 + x, y, z)).is(Blocks.FIRE) ? 1 : 0;
                        fires[1] += arena.level().getBlockState(arena.block(10 + x, y, z)).is(Blocks.FIRE) ? 1 : 0;
                    }
                }
            }
        });
        arena.after(102, () -> {
            arena.expect(fires[1] > 0, "Set-up: not even Minecraft's own lightning has set the ground on fire here");
            arena.expect(fires[0] == 0, "The lightning of the relics should not set the ground on fire");
            arena.expect(husk.isOnFire() && player.isOnFire(), "Whoever is struck should burn for several seconds; the husk: " + husk.isOnFire() + ", the player: " + player.isOnFire());
            arena.expect(arena.level().getBlockState(arena.block(-14, 1, 0)).is(Blocks.FIRE), "A fire that burned before should not go out");
            arena.succeed();
        });
    }

    /**
     * WHAT: The called hammer breaks loose slowly, gets faster and faster, swings out to the right of its owner and comes from there right
     * into the hand. On the owner's screen it moves without a jerk.
     * WHY: MJ-22 (Decision: as in God of War).
     * HOW: The hammer is thrown against a wall 24 blocks away and called. A copy of what the owner's screen shows is recorded in every tick.
     * After its bounce it stands on its head, tilted by 4 to 16 degrees, a little different every time. The straighter it stands, the farther it has to turn: up to 17.2 degrees in the second tick.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_fliesBackInASmoothCurve(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -8);
        backstop(arena, 0);
        throwAt(arena, owner, arena.at(0, 1.6, 17), () -> onceItLies(arena, owner, () -> {
            WayBack<ThrownMjolnir> wayBack = WayBack.watch(arena, owner, hammerOf(arena, owner));
            owner.rightClickWithEmptyHand();
            arena.after(50, () -> {
                arena.expect(hammersOf(owner) == 1, "The hammer should be back");
                wayBack.expectSmoothCurve(0.9D, 18.0F);
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Its owner hears the call at once, and the hammer sets off a fifth of a second later. Calling again in between changes nothing, and the sound
     * is not played a second time.
     * WHY: MJ-22 (Decision: the snap has to be heard before the hammer moves).
     * HOW: The hammer is thrown against a wall and called twice, two ticks apart. The owner must have heard it after the first tick. Until three ticks after the call the
     * hammer must not have moved, and three ticks later it must be on its way. In the end the owner must have heard this hammer's sound exactly once.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_setsOffAfterTheSnap(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -8);
        backstop(arena, 0);
        throwAt(arena, owner, arena.at(0, 1.6, 17), () -> onceItLies(arena, owner, () -> {
            ThrownMjolnir hammer = hammerOf(arena, owner);
            Vec3 place = hammer.position();
            owner.rightClickWithEmptyHand();
            arena.after(1, () -> arena.expect(callsHeard(owner, place) == 1, "The owner should hear the call at once"));
            arena.after(2, owner::rightClickWithEmptyHand);
            for (int tick = 1; tick <= 3; tick++) {
                int now = tick;
                arena.after(tick, () -> arena.expect(!hammer.isReturning() && hammer.position().distanceTo(place) < 0.01D, now + " ticks after the call the hammer should still lie where it was"));
            }
            arena.after(6, () -> arena.expect(hammer.isReturning() && hammer.position().distanceTo(place) > 0.01D, "Six ticks after the call the hammer should be on its way"));
            arena.after(50, () -> {
                arena.expect(hammersOf(owner) == 1, "The hammer should be back");
                arena.expect(callsHeard(owner, place) == 1, "The call should be heard once, not " + callsHeard(owner, place) + " times");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Whoever runs into the hammer right after the call, before it has set off, still gets it into the hand that called it. And a call is not forgotten when the game
     * is saved and loaded in that moment.
     * WHY: MJ-22, MJ-15 (Decision, Guide).
     * HOW: Two players use the sixth slot, all others are empty. Both call their hammer, which lies at a wall. One stands on it a tick later; the hammer of the other one is
     * saved and loaded then, as if the server had been restarted. Both must have it in the sixth slot, without another call.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_keepsTheCallUntilItSetsOff(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer eager = arena.player("eager", -8, 0, -8);
        TestPlayer patient = arena.player("patient", 8, 0, -8);
        int[] back = {0};
        for (TestPlayer owner : List.of(eager, patient)) {
            int x = owner == eager ? -8 : 8;
            owner.getInventory().selected = 5;
            backstop(arena, x);
            throwAt(arena, owner, arena.at(x, 1.6, 17), () -> onceItLies(arena, owner, () -> {
                owner.rightClickWithEmptyHand();
                arena.after(1, () -> {
                    ThrownMjolnir hammer = hammerOf(arena, owner);
                    arena.expect(hammer.isCalled() && !hammer.isReturning(), "Set-up: the hammer should be called, but not on its way yet");
                    if (owner == eager) {
                        owner.setPos(hammer.position());
                        hammer.playerTouch(owner);
                    } else {
                        saveAndLoad(arena, hammer);
                    }
                });
                arena.after(60, () -> {
                    arena.expect(owner.getInventory().getItem(5).is(DRItems.MJOLNIR.get()) && hammersOf(owner) == 1, "The hammer should be in the hand of the "
                            + owner.getGameProfile().getName() + ", but it holds " + owner.getMainHandItem());
                    if (++back[0] == 2) {
                        arena.succeed();
                    }
                });
            }));
        }
    }

    /** How often the owner has heard this hammer being called: from where it lay. The hammers of the other arenas are loud enough to be heard here as well. */
    private static long callsHeard(TestPlayer owner, Vec3 hammer) {
        return owner.packets(ClientboundSoundPacket.class).stream()
                .filter(packet -> packet.getSound() == DRSounds.MJOLNIR_RETURN.get() && new Vec3(packet.getX(), packet.getY(), packet.getZ()).distanceTo(hammer) < 5.0D).count();
    }

    /**
     * WHAT: The hammer comes back into the hand it was called with, not into some other free slot. Called in the middle of a throw, or while
     * its owner runs, it finds the hand as well.
     * WHY: MJ-22 (Decision: as in God of War).
     * HOW: Two players use the sixth slot, all others are empty. One calls the hammer back while it is still flying away, the other one
     * runs to the side after the call. Both must have it in the sixth slot.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_comesBackIntoTheHandThatCalledIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer early = arena.player("early", -8, 0, -15);
        TestPlayer runner = arena.player("runner", 8, 0, -15);
        early.getInventory().selected = 5;
        runner.getInventory().selected = 5;
        backstop(arena, -8);
        backstop(arena, 8);
        throwAt(arena, early, arena.at(-8, 1.6, 17), () -> arena.after(3, early::rightClickWithEmptyHand));
        throwAt(arena, runner, arena.at(8, 1.6, 17), () -> onceItLies(arena, runner, () -> {
            runner.rightClickWithEmptyHand();
            for (int tick = 1; tick <= 15; tick++) {
                arena.after(tick, () -> runner.setPos(runner.position().add(-0.28D, 0.0D, 0.1D)));
            }
            arena.after(50, () -> {
                for (TestPlayer owner : List.of(early, runner)) {
                    arena.expect(owner.getInventory().getItem(5).is(DRItems.MJOLNIR.get()) && hammersOf(owner) == 1, "The hammer should be in the hand of the "
                            + owner.getGameProfile().getName() + ", but it holds " + owner.getMainHandItem());
                }
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: On its way back the hammer breaks normal blocks, but not bedrock, chests and shulker boxes. It still arrives.
     * WHY: MJ-12 (Changes).
     * HOW: The hammer is thrown to the other end of the arena. Then four walls (stone, bedrock, chests, shulker boxes) are
     * built between hammer and owner. After the call the stone wall must have a hole, the other walls must be
     * complete, and the owner must have the hammer.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_smashesBlocksOnItsWayBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -15);
        Map<Integer, Block> walls = new LinkedHashMap<>();
        walls.put(8, Blocks.STONE);
        walls.put(4, Blocks.BEDROCK);
        walls.put(0, Blocks.CHEST);
        walls.put(-4, Blocks.SHULKER_BOX);
        backstop(arena, 0);
        throwAt(arena, owner, arena.at(0, 1, 17), () -> arena.after(30, () -> {
            walls.forEach((z, block) -> forWall((x, y) -> arena.setBlock(x, y, z, block)));
            owner.rightClickWithEmptyHand();
            arena.after(60, () -> {
                walls.forEach((z, block) -> {
                    int[] missing = {0};
                    forWall((x, y) -> missing[0] += arena.level().getBlockState(arena.block(x, y, z)).is(block) ? 0 : 1);
                    if (block == Blocks.STONE) {
                        arena.expect(missing[0] > 0, "The hammer should have smashed its way through the stone wall");
                    } else {
                        arena.expect(missing[0] == 0, "The hammer must leave " + block.getName().getString() + " alone, but " + missing[0] + " are gone");
                    }
                });
                arena.expect(hammersOf(owner) == 1, "The hammer should have come back in spite of the walls");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Somebody standing in the way of the returning hammer is hit once, not again and again.
     * WHY: MJ-12 (Changes), MJ-10 (Setting: 25 damage).
     * HOW: After the throw a husk steps into the way, close to the hammer, where it is still slow and stays inside the husk for
     * several ticks. Every full blow against the husk is counted, also those that its short protection after a hit would swallow.
     * There must be exactly one, and the husk must have lost its 25 health (perhaps a little more by lightning). A husk far
     * beside the way must have lost nothing.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_hitsOnceOnItsWayBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -15);
        backstop(arena, 0);
        List<Float> blows = new ArrayList<>();
        throwAt(arena, owner, arena.at(0, 1, 17), () -> onceItLies(arena, owner, () -> {
            layDown(arena, owner, 0, 16);
            Husk inTheWay = witness(arena, 0, 14, blows);
            Husk beside = target(arena, 10, 0, -6); // out of reach of the lightning around the husk in the way
            arena.after(10, () -> {
                owner.rightClickWithEmptyHand();
                arena.after(60, () -> {
                    arena.expect(hammersOf(owner) == 1, "The hammer should be back");
                    long fullBlows = blows.stream().filter(damage -> damage > 20).count();
                    arena.expect(fullBlows == 1, "The husk in the way should be hit once, but was hit " + fullBlows + " times");
                    float lost = TestPlayer.lost(inTheWay, 200);
                    arena.expect(lost >= 24.5F && lost < 45, "The husk in the way should take one hit of 25 damage, but lost " + lost);
                    arena.expect(beside.getHealth() == 200, "The husk 10 blocks beside the way should not be hurt");
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Many hits in one flight do not strike the same bystander many times: one strike on the way out, one on the way back.
     * WHY: MJ-13 (Changes).
     * HOW: Five husks stand close together in the hammer's path, a sixth one beside them within 5 blocks of all of them.
     * Every blow of the hammer that reaches the sixth one is counted, also those that its short protection after a hit
     * would swallow. The hammer goes out and comes back; it must have struck the sixth husk exactly once each time.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_strikesABystanderOncePerDirection(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -15);
        List<Husk> crowd = new ArrayList<>();
        for (int z = -4; z <= 4; z += 2) {
            Husk husk = target(arena, 0, 0, z);
            husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            crowd.add(husk);
        }
        List<Float> blows = new ArrayList<>();
        witness(arena, 2.5, 0, blows);
        throwAt(arena, owner, arena.at(0, 1.4, 4), () -> onceItLies(arena, owner, () -> {
            long hit = crowd.stream().filter(husk -> husk.getHealth() < 200).count();
            arena.expect(hit == 5, "The hammer should have hit all five husks in its path, but hit " + hit);
            arena.expect(blows.size() == 1, "On the way out the bystander should be struck once, but was struck " + blows.size() + " times");
            layDown(arena, owner, 0, 16);
            owner.rightClickWithEmptyHand();
            arena.after(60, () -> {
                arena.expect(hammersOf(owner) == 1, "The hammer should be back");
                arena.expect(blows.size() == 2, "On the way back the bystander should be struck once more, but was struck " + (blows.size() - 1) + " times");
                arena.succeed();
            });
        }));
    }

    // ================================================================ flying and diving

    /**
     * WHAT: A charged hammer is always thrown, also by somebody who sneaks. It does not carry its owner away any more.
     * WHY: MJ-4 (Decision).
     * HOW: A player sneaks, looks up and lets go of the charged hammer. It must fly, and the player must stay on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void mjolnir_isThrownBySneakingPlayersToo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", 0, 0, 0);
        thrower.hold(DRItems.MJOLNIR.get());
        thrower.look(0, -70);
        thrower.setShiftKeyDown(true);
        thrower.holdRightClickFor(FULL_CHARGE + 10, () -> {
            arena.everyTick(() -> arena.expect(arena.relative(thrower.position()).y < 0.5, "The hammer should fly, not the player"));
            arena.after(3, () -> {
                arena.expect(hammersOf(thrower) == 0 && flying(arena).size() == 1, "The hammer should have been thrown");
                arena.after(20, arena::succeed);
            });
        });
    }

    /**
     * WHAT: Coming down after a pull hurts everybody around the landing spot. In survival mode only.
     * WHY: MJ-5 (Guide).
     * HOW: A survival player and a creative player are pulled straight up, catch the hammer and come down again, both with a hammer in the hand.
     * The husk 2 blocks beside the survival player must be hurt. The husk beside the creative player, and one 12 blocks away, must not.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_diveHurtsEverybodyAroundTheLanding(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer survival = arena.player("survival", -9, 0, 0);
        TestPlayer creative = arena.player("creative", 9, 0, 0);
        creative.setGameMode(GameType.CREATIVE);
        Husk near = target(arena, -7, 0, 0);
        Husk far = target(arena, -9, 0, 12);
        Husk nearCreative = target(arena, 11, 0, 0);
        int[] landed = {0};
        for (TestPlayer player : List.of(survival, creative)) {
            HammerPull.up(arena, player, () -> {
                if (player == creative) {
                    player.hold(DRItems.MJOLNIR.get());
                }
                arena.when(player::isOnGround, () -> landed[0]++);
            });
        }
        arena.when(() -> landed[0] == 2, () -> arena.after(5, () -> {
            arena.expect(near.getHealth() < 200, "The husk 2 blocks beside the landing should be hurt");
            arena.expect(far.getHealth() == 200, "The husk 12 blocks away should not be hurt, but lost " + TestPlayer.lost(far, 200));
            arena.expect(nearCreative.getHealth() == 200, "A creative player's landing should not hurt anybody, but the husk lost " + TestPlayer.lost(nearCreative, 200));
            arena.succeed();
        }));
    }

    /**
     * WHAT: A landing from low down strikes as well: its lightning comes with the smash. It hurts less than one from high above, and never the owner.
     * WHY: MJ-18 (Decision).
     * HOW: Three players are pulled up. When they begin to fall, a floor appears 5, 12 and 40 blocks below them, with a husk on it. At each landing
     * the lightning of its owner must strike and the husk must be hurt, by the deep fall most. No owner may lose any health.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_lowLandingStrikesAsWell(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] depths = {5, 12, 40};
        Map<Integer, Float> damage = new LinkedHashMap<>();
        for (int i = 0; i < depths.length; i++) {
            int depth = depths[i];
            int x = -14 + 14 * i;
            TestPlayer flyer = arena.player("flyer" + depth, x, 0, 0);
            HammerPull.up(arena, flyer, () -> HammerPull.fallOnly(arena, flyer, depth, () -> {
                Husk husk = target(arena, x + 2, (int) Math.floor(arena.relative(flyer.position()).y) - depth, 0);
                arena.when(flyer::isOnGround, () -> {
                    boolean lightning = arena.level().getEntitiesOfClass(LightningBolt.class, flyer.getBoundingBox().inflate(12)).stream().anyMatch(bolt -> bolt.getCause() == flyer);
                    arena.expect(lightning, "Landing after a fall of " + depth + " blocks should call lightning");
                    arena.after(3, () -> {
                        arena.expect(flyer.getHealth() == 20, "The owner should not be hurt by a fall of " + depth + " blocks, health is " + flyer.getHealth());
                        damage.put(depth, TestPlayer.lost(husk, 200));
                    });
                });
            }));
        }
        arena.when(() -> damage.size() == depths.length, () -> {
            arena.expect(damage.values().stream().allMatch(lost -> lost > 0), "Every landing should hurt the husk beside it, but the damage by depth was " + damage);
            arena.expect(damage.get(40) > damage.get(5) + 3 && damage.get(40) > damage.get(12), "The deep fall should hurt most, but the damage by depth was " + damage);
            arena.succeed();
        });
    }

    /**
     * WHAT: The hammer only carries whoever holds it. A player who switches to another item during the flight falls to death.
     * WHY: MJ-19 (Decision).
     * HOW: Two players are pulled up. One keeps the hammer in the hand, the other one takes an apple instead at the highest point. The first must
     * land unhurt, the second must die.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_lettingGoOfItDuringTheFlightIsDeadly(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer careful = arena.player("careful", -9, 0, 0);
        TestPlayer careless = arena.player("careless", 9, 0, 0);
        List.of(careful, careless).forEach(flyer -> flyer.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000)));
        boolean[] back = {false};
        HammerPull.up(arena, careful, () -> arena.when(careful::isOnGround, () -> back[0] = true));
        HammerPull.up(arena, careless, () -> arena.when(() -> careless.getDeltaMovement().y < 0, () -> {
            careless.hold(Items.APPLE);
            arena.when(() -> back[0] && (careless.isOnGround() || careless.isDeadOrDying()), () -> arena.after(2, () -> {
                arena.expect(careful.getHealth() == 20, "Who keeps the hammer should land unhurt, but health is " + careful.getHealth());
                arena.expect(careless.isDeadOrDying(), "Who lets go of the hammer should not survive the fall, but health is " + careless.getHealth());
                arena.succeed();
            }));
        }));
    }

    /**
     * WHAT: The faster the dive, the greater the damage.
     * WHY: MJ-5 (Guide).
     * HOW: Four players are pulled up. One just falls, on a floor that appears 24 blocks below them, so their way down is short and slow. The three
     * others look down, sneak and dive. Their speed on the way down is measured: the three must really be faster, at least by half. Each one lands beside a
     * husk, and the husks of the three fast players must be hurt more than that of the slow one.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_fasterDiveHurtsMore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[][] places = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}};
        List<Float> damage = new ArrayList<>(List.of(-1F, -1F, -1F, -1F));
        double[] speed = new double[4]; // the fastest fall so far, in blocks per tick
        for (int i = 0; i < 4; i++) {
            int number = i;
            int x = places[i][0];
            int z = places[i][1];
            TestPlayer player = arena.player("diver" + i, x, 0, z);
            double[] lastHeight = {player.getY()};
            arena.everyTick(() -> {
                speed[number] = Math.max(speed[number], lastHeight[0] - player.getY());
                lastHeight[0] = player.getY();
            });
            HammerPull.up(arena, player, () -> {
                if (number == 0) {
                    HammerPull.fallOnly(arena, player, 24, () -> {
                        Husk husk = target(arena, x + 2, (int) Math.floor(arena.relative(player.position()).y) - 24, z);
                        arena.when(player::isOnGround, () -> arena.after(3, () -> damage.set(number, TestPlayer.lost(husk, 200))));
                    });
                } else {
                    Husk husk = target(arena, x + 2, 0, z);
                    player.look(0, 90);
                    arena.after(3, () -> player.setShiftKeyDown(true));
                    arena.when(player::isOnGround, () -> arena.after(3, () -> damage.set(number, TestPlayer.lost(husk, 200))));
                }
            });
        }
        arena.when(() -> !damage.contains(-1F), () -> {
            String speeds = Arrays.stream(speed).mapToObj(blocks -> round(blocks * 20)).toList() + " blocks per second";
            arena.expect(damage.get(0) > 0, "Even the slow landing should hurt");
            arena.expect(Arrays.stream(speed).skip(1).allMatch(fast -> fast > speed[0] * 1.5), "Three dives should be much faster than the first fall, but the speeds were " + speeds);
            arena.expect(damage.stream().skip(1).allMatch(fast -> fast > damage.get(0) * 1.1F),
                    "The three dives should each do more damage than the slow fall, but the damage was " + damage + " at " + speeds);
            arena.succeed();
        });
    }

    /**
     * WHAT: A dive goes where the diver looks, and they can change its direction on the way. But it always goes down steeply, by at least 40 degrees:
     * nobody can fly straight on with it.
     * WHY: MJ-26 (Decision).
     * HOW: Three players are pulled up, and sneak. One looks level to the south, one to the west and 60 degrees down, one straight down. While they
     * dive, the direction and the speed of their movement are measured. Then the first one turns around, and must soon be on the way north.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_diveGoesWhereTheOwnerLooks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, float[]> looks = new LinkedHashMap<>(); // yaw and pitch
        looks.put("level", new float[]{0, 0});
        looks.put("west", new float[]{90, 60});
        looks.put("down", new float[]{0, 90});
        int[] done = {0};
        looks.forEach((name, look) -> {
            TestPlayer diver = arena.player(name, name.equals("west") ? 16 : name.equals("level") ? -10 : 0, 0, name.equals("level") ? -16 : 0);
            HammerPull.up(arena, diver, () -> {
                diver.look(look[0], look[1]);
                arena.after(2, () -> diver.setShiftKeyDown(true));
                Vec3[] before = new Vec3[1];
                arena.after(16, () -> before[0] = diver.position());
                arena.after(19, () -> {
                    Vec3 way = diver.position().subtract(before[0]).scale(1 / 3.0);
                    double steepness = Math.toDegrees(Math.atan2(-way.y, way.horizontalDistance()));
                    String measured = "; the diver who looks " + name + " moves by " + way + " per tick, " + round(steepness) + " degrees down";
                    arena.expect(!diver.isOnGround(), "Set-up: all of them should still be in the air" + measured);
                    arena.expectNear(steepness, Math.max(40, look[1]), 4, "Steepness of the dive" + measured);
                    arena.expect(way.length() > 2.4, "It should be fast, whatever its direction" + measured);
                    Vec3 ahead = Vec3.directionFromRotation(0, look[0]);
                    arena.expect(name.equals("down") || way.multiply(1, 0, 1).normalize().dot(ahead) > 0.98, "It should go where the diver looks" + measured);
                    if (!name.equals("level")) {
                        done[0]++;
                        return;
                    }
                    diver.look(180, 0);
                    double[] z = new double[1];
                    arena.after(7, () -> z[0] = diver.getZ());
                    arena.after(8, () -> {
                        arena.expect(!diver.isOnGround() && diver.getZ() < z[0] - 0.8, "Seven ticks after turning around, the diver should be on the way north, but moves by " + (diver.getZ() - z[0]));
                        done[0]++;
                    });
                });
            });
        });
        arena.when(() -> done[0] == 3, arena::succeed);
    }

    /**
     * WHAT: Landing after a pull does not hurt the owner, no matter how deep it goes down.
     * WHY: MJ-6 (Minecraft).
     * HOW: One player is pulled up from the ground, another one from a 25 block high pillar, and both come down to the ground. Both must land
     * unhurt. Then a player without hammer falls from the height the first one reached and must get hurt. (The flyers cannot
     * burn here. The mod protects them from the fire of their own lightning for four seconds after a dive; who stands still in it
     * for longer does burn, like in any fire.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 500)
    public static void mjolnir_landingDoesNotHurtItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer low = arena.player("low", -9, 0, 0);
        arena.setBlock(9, 24, 0, Blocks.STONE);
        TestPlayer high = arena.player("high", 9, 25, 0);
        List.of(low, high).forEach(flyer -> flyer.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000)));
        double[] highest = new double[1];
        arena.everyTick(() -> {
            highest[0] = Math.max(highest[0], arena.relative(low.position()).y);
            arena.expect(low.getHealth() == 20, "The flight from the ground hurt the owner, health is " + low.getHealth());
            arena.expect(high.getHealth() == 20, "The flight from the pillar hurt the owner, health is " + high.getHealth());
        });
        boolean[] back = {false};
        HammerPull.up(arena, low, () -> arena.when(low::isOnGround, () -> back[0] = true));
        HammerPull.up(arena, high, () -> {
            arena.setBlock(9, 24, 0, Blocks.AIR);
            arena.when(() -> high.isOnGround() && back[0], () -> arena.after(5, () -> {
                TestPlayer faller = arena.player("faller", 0, highest[0], 0);
                arena.after(5, () -> arena.when(faller::isOnGround, () -> {
                    arena.expect(faller.getHealth() < 20, "Without hammer, a fall of " + round(highest[0]) + " blocks should hurt; so this test proves nothing");
                    arena.succeed();
                }));
            }));
        });
    }

    /**
     * WHAT: Whoever lets go of the hammer in a dive falls as usual from then on: they cannot steer any more, lose their speed to the side, and the
     * landing is deadly.
     * WHY: MJ-19 (Decision).
     * HOW: Two players dive to the south. Then one of them takes an apple into the hand, and both look west. The one with the hammer must turn to the
     * west and land unhurt. The other one must not, must get slower, and must die.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_diveEndsWithoutTheHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer keeps = arena.player("keeps", 14, 0, -17);
        TestPlayer drops = arena.player("drops", 6, 0, -17);
        int[] done = {0};
        for (TestPlayer diver : List.of(keeps, drops)) {
            diver.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
            HammerPull.up(arena, diver, () -> {
                diver.look(0, 60);
                arena.after(2, () -> diver.setShiftKeyDown(true));
                arena.after(14, () -> {
                    double south = diver.getDeltaMovement().z;
                    arena.expect(south > 0.8, "Set-up: both should dive to the south, but " + diver.getName().getString() + " moves by " + diver.getDeltaMovement());
                    if (diver == drops) {
                        drops.hold(Items.APPLE);
                    }
                    diver.look(90, 60);
                    arena.after(7, () -> {
                        Vec3 movement = diver.getDeltaMovement();
                        arena.expect(!diver.isOnGround(), "Set-up: both should still be in the air");
                        if (diver == keeps) {
                            arena.expect(movement.x < -0.8, "The dive should turn to the west, but moves by " + movement);
                        } else {
                            arena.expect(Math.abs(movement.x) < 0.05, "Without the hammer nobody can steer, but the player moves by " + movement);
                            arena.expect(movement.z < 0.7 * south, "Without the hammer the speed to the side should fade as usual, but it went from " + south + " to " + movement.z);
                        }
                    });
                    arena.when(() -> diver.isOnGround() || diver.isDeadOrDying(), () -> arena.after(2, () -> {
                        arena.expect(diver == keeps ? diver.getHealth() == 20 : diver.isDeadOrDying(), "With the hammer the landing should be harmless, without it deadly, but " + diver.getName().getString()
                                + " has " + diver.getHealth() + " health");
                        done[0]++;
                    }));
                });
            });
        }
        arena.when(() -> done[0] == 2, arena::succeed);
    }

    /**
     * WHAT: Whoever dives and still sneaks when they reach the ground lands at once: the server neither puts them back up into the air nor shows the
     * landing too early. Effects and lightning come together, when they touch the ground.
     * WHY: MJ-29 (Decision).
     * HOW: Four players dive forward. For the last step the test plays their clients, through Minecraft's own network code: they are 0.7 to 2 blocks
     * above the ground, the server ticks, and then the client says that they have landed. Before that message nobody may see a smash. Right after
     * it there must be one, together with the lightning, and the player must be where their client says. (The server used to send them back.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_sneakingDiverIsNotPutBackUp(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        double[] heights = {0.7, 1.1, 1.5, 2.0};
        int[] done = {0};
        for (int i = 0; i < heights.length; i++) {
            double height = heights[i];
            double x = -15 + 10 * i;
            TestPlayer diver = arena.player("diver" + i, x, 0, -10);
            HammerPull.up(arena, diver, () -> {
                diver.look(0, 30);
                arena.after(2, () -> diver.setShiftKeyDown(true));
                arena.after(16, () -> {
                    Vec3 before = arena.at(x, height, -10);
                    diver.moveTo(before.x, before.y, before.z, 0, 30);
                    diver.fallDistance = 40; // deep enough for a strike
                    diver.playByHand();
                    diver.clearMailbox();
                    diver.serverTick();
                    String where = " (" + height + " blocks above the ground)";
                    arena.expect(diver.position().distanceTo(before) < 0.01, "Set-up: only the client should move the player" + where);
                    arena.expect(smashes(diver) == 0, "The landing should not be seen before the player has landed" + where);
                    Vec3 landing = before.add(0, -height, 1.2 * height);
                    diver.sendPosition(landing, true);
                    arena.expect(diver.packets(ClientboundPlayerPositionPacket.class).isEmpty() && diver.position().distanceTo(landing) < 0.01,
                            "The player has landed, but the server puts them back to " + arena.relative(diver.position()) + where);
                    arena.expect(smashes(diver) == 1, "Landing should smash the ground at once, but there were " + smashes(diver) + " smashes" + where);
                    arena.expect(arena.find(LightningBolt.class).stream().anyMatch(bolt -> bolt.getCause() == diver), "The lightning should come together with the smash" + where);
                    diver.serverTick();
                    diver.serverTick();
                    arena.expect(smashes(diver) == 1, "One landing, one smash, but there were " + smashes(diver) + where);
                    done[0]++;
                });
            });
        }
        arena.when(() -> done[0] == heights.length, arena::succeed);
    }

    private static long smashes(TestPlayer viewer) {
        return viewer.packets(ClientboundLevelParticlesPacket.class).stream().filter(packet -> packet.getParticle() == DRParticles.HAMMER_LANDING.get()).count();
    }

    /**
     * WHAT: Whoever comes down after a pull with the hammer smashes the ground like Thor, the faster the harder, in creative mode as well. Without
     * a flight or without the hammer nothing like that happens.
     * WHY: MJ-29 (Decision).
     * HOW: Six players land: one after a deep fall, one in creative mode, one after a fall of only 8 blocks, one who never flew, one who lost the
     * hammer in the air, and one in creative mode with an empty hand (that is where the caught hammer vanishes). Everybody's screen must be told of
     * exactly one smash at the feet of each of the first three, and of none at the others. The deep fall must smash harder than the short one.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_landingSmashesTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("viewer", 0, 0, 0);
        TestPlayer deep = arena.player("deep", -14, 0, -14);
        TestPlayer creative = arena.player("creative", 14, 0, -14);
        creative.setGameMode(GameType.CREATIVE);
        TestPlayer low = arena.player("low", -14, 0, 14);
        TestPlayer empty = arena.player("empty", 0, 0, 14);
        TestPlayer creativeEmpty = arena.player("creativeEmpty", 0, 0, -14);
        creativeEmpty.setGameMode(GameType.CREATIVE);
        TestPlayer faller = arena.player("faller", 14, 10, 14);
        faller.hold(DRItems.MJOLNIR.get());
        Map<TestPlayer, Vec3> landings = new LinkedHashMap<>();
        for (TestPlayer player : List.of(deep, creative, low, empty, creativeEmpty)) {
            HammerPull.up(arena, player, () -> {
                if (player == low) {
                    HammerPull.fallOnly(arena, low, 8, () -> { });
                } else if (player == empty) {
                    empty.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                } else if (player == creative) {
                    creative.hold(DRItems.MJOLNIR.get());
                }
                arena.when(() -> player.isOnGround() || player.isDeadOrDying(), () -> landings.put(player, player.position()));
            });
        }
        arena.when(faller::isOnGround, () -> landings.put(faller, faller.position()));
        arena.when(() -> landings.size() == 6, () -> arena.after(5, () -> {
            Map<String, List<Float>> smashes = new LinkedHashMap<>();
            landings.forEach((player, landing) -> smashes.put(player.getName().getString(), viewer.packets(ClientboundLevelParticlesPacket.class).stream()
                    .filter(packet -> packet.getParticle() == DRParticles.HAMMER_LANDING.get() && new Vec3(packet.getX(), packet.getY(), packet.getZ()).distanceTo(landing) < 2)
                    .map(ClientboundLevelParticlesPacket::getMaxSpeed).toList()));
            String seen = ", but the strengths of the smashes were " + smashes;
            Function<TestPlayer, List<Float>> of = player -> smashes.get(player.getName().getString());
            arena.expect(List.of(deep, creative, low).stream().allMatch(player -> of.apply(player).size() == 1), "Each landing with the hammer should smash the ground once" + seen);
            arena.expect(of.apply(empty).isEmpty() && of.apply(creativeEmpty).isEmpty(), "Without the hammer in the hand there should be no smash" + seen);
            arena.expect(of.apply(faller).isEmpty(), "Without a flight there should be no smash" + seen);
            arena.expect(of.apply(deep).get(0) > of.apply(low).get(0) + 0.1F, "The deeper fall should smash harder" + seen);
            arena.succeed();
        }));
    }

    /**
     * WHAT: A sneaking right-click with the empty hand pulls the owner to the flying hammer: the farther it is, the faster, and a little slower
     * close to it. They catch it in the air, go on by inertia and land unhurt. After the landing they have to rest.
     * WHY: MJ-28 (Decision).
     * HOW: A player throws the hammer far up into the sky and is pulled after it. Distance, speed and height are measured in every tick.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_pullsItsOwnerToTheFlyingHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -14);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        throwAt(arena, owner, owner.getEyePosition().add(0, 20, 9), () -> arena.after(6, () -> {
            arena.expect(hammersOf(owner) == 0 && flying(arena).size() == 1, "Set-up: the hammer should be on its way");
            owner.setShiftKeyDown(true);
            owner.rightClickWithEmptyHand();
            owner.setShiftKeyDown(false);
            List<Double> speeds = new ArrayList<>();
            Vec3[] last = {owner.position()};
            arena.everyTick(() -> {
                speeds.add(owner.position().distanceTo(last[0]) * 20);
                last[0] = owner.position();
            });
            int start = arena.time();
            arena.when(() -> hammersOf(owner) == 1, () -> {
                double height = arena.relative(owner.position()).y;
                int caught = speeds.size();
                double fastest = speeds.stream().mapToDouble(speed -> speed).max().orElse(0);
                double atTheCatch = speeds.get(caught - 1);
                String measured = "; blocks per second in each tick: " + speeds.stream().map(speed -> String.valueOf(Math.round(speed))).toList();
                arena.expect(arena.time() - start < 50, "The pull should take less than two and a half seconds, but took " + (arena.time() - start) + " ticks");
                arena.expect(owner.getMainHandItem().is(DRItems.MJOLNIR.get()), "The hammer should be in the empty hand");
                arena.expect(height > 20, "The owner should catch the hammer high up in the air, but was at " + round(height));
                arena.expect(fastest > 45, "The pull should be strong while the hammer is far away" + measured);
                arena.expect(atTheCatch < 0.8 * fastest && atTheCatch > 0.45 * fastest, "Close to the hammer it should be a little slower" + measured);
                arena.after(4, () -> {
                    arena.expect(arena.relative(owner.position()).y > height + 3, "Inertia should carry the owner on, but they went from " + round(height) + " to " + round(arena.relative(owner.position()).y));
                    arena.when(owner::isOnGround, () -> arena.after(3, () -> {
                        arena.expect(owner.getHealth() == 20, "Who holds the hammer should land unhurt, but health is " + owner.getHealth());
                        arena.expect(owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "After the landing the hammer should need its rest");
                        arena.succeed();
                    }));
                });
            });
        }));
    }

    /**
     * WHAT: Whoever has been pulled to the hammer and caught it in the air can throw it once more and be pulled again before they land. After
     * the second catch it needs its rest.
     * WHY: MJ-28 (Decision).
     * HOW: A player throws the hammer up into the sky, is pulled and catches it, and does the same again right away. The second time they must get much
     * higher. A third throw must not be possible, neither in the air nor right after the landing, and they must land unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 600)
    public static void mjolnir_canBeThrownTwiceBeforeTheLanding(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        double[] highest = new double[1];
        arena.everyTick(() -> highest[0] = Math.max(highest[0], arena.relative(owner.position()).y));
        throwUpAndFollow(arena, owner, () -> {
            double first = arena.relative(owner.position()).y;
            arena.expect(!owner.isOnGround() && first > 20, "Set-up: the first catch should be high up in the air, but was at " + round(first));
            arena.expect(!owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "After the first catch the hammer should be ready for a second throw");
            throwUpAndFollow(arena, owner, () -> {
                double second = arena.relative(owner.position()).y;
                arena.expect(second > first + 20, "The second pull should carry the owner much higher, but the catches were at " + round(first) + " and " + round(second));
                arena.expect(owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "After the second catch the hammer should need its rest");
                arena.when(owner::isOnGround, () -> arena.after(3, () -> {
                    arena.expect(owner.getHealth() == 20, "Who holds the hammer should land unhurt, but health is " + owner.getHealth());
                    arena.expect(owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "Right after the landing the hammer should still need its rest");
                    arena.after(145, () -> {
                        arena.expect(!owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "After seven seconds on the ground the hammer should be ready again");
                        arena.succeed();
                    });
                }));
            });
        });
    }

    /** Throws the hammer straight up, waits a moment and lets it pull the owner until they have caught it. */
    private static void throwUpAndFollow(Arena arena, TestPlayer owner, Runnable afterCatch) {
        throwAt(arena, owner, owner.getEyePosition().add(0, 20, 0.5), () -> arena.after(6, () -> {
            arena.expect(hammersOf(owner) == 0, "Set-up: the hammer should have been thrown");
            owner.setShiftKeyDown(true);
            owner.rightClickWithEmptyHand();
            owner.setShiftKeyDown(false);
            arena.when(() -> hammersOf(owner) == 1, afterCatch);
        }));
    }

    /**
     * WHAT: The hammer can pull its owner from as far away as it can be, almost 100 blocks, and does not turn back while it does so.
     * WHY: MJ-28, MJ-15 (Decision).
     * HOW: A player throws the hammer straight up and waits until it is 98.5 blocks away. Then they are pulled. The hammer flies on beyond
     * 100 blocks, where it would normally come back by itself, but the owner must reach it up there, faster than from close by.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 600)
    public static void mjolnir_pullsItsOwnerFromFarAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        ThrownMjolnir[] hammer = new ThrownMjolnir[1];
        throwAt(arena, owner, owner.getEyePosition().add(0, 20, 0.5), () -> {
            hammer[0] = flying(arena).get(0);
            arena.when(() -> hammer[0].distanceTo(owner) > 90, () -> {
                // Exactly here, still flying on: a throw is never quite the same, and the last blocks up to 100 are what counts.
                hammer[0].setPos(owner.getX(), owner.getY() + 98.5, owner.getZ());
                owner.setShiftKeyDown(true);
                owner.rightClickWithEmptyHand();
                owner.setShiftKeyDown(false);
                double[] farthest = new double[2];
                Vec3[] last = {owner.position()};
                arena.everyTick(() -> {
                    if (hammer[0].isAlive()) {
                        farthest[0] = Math.max(farthest[0], hammer[0].distanceTo(owner));
                        arena.expect(!hammer[0].isReturning(), "The hammer should not turn back while it pulls its owner, " + round(hammer[0].distanceTo(owner)) + " blocks away");
                    }
                    farthest[1] = Math.max(farthest[1], owner.position().distanceTo(last[0]) * 20);
                    last[0] = owner.position();
                });
                arena.when(() -> hammersOf(owner) == 1, () -> {
                    arena.expect(farthest[0] > 100, "Set-up: the hammer should have been more than 100 blocks away, but only was " + round(farthest[0]));
                    arena.expect(arena.relative(owner.position()).y > 90, "The owner should catch the hammer far up, but was at " + round(arena.relative(owner.position()).y));
                    arena.expect(farthest[1] > 65, "The pull should be strongest from far away, but reached only " + round(farthest[1]) + " blocks per second");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Whoever is pulled along can also call the hammer back. That ends the pull, and with the hammer in the hand they still land unhurt.
     * WHY: MJ-28 (Decision), MJ-6 (Minecraft).
     * HOW: A player is pulled up into the sky and calls the hammer back on the way, by a click without sneaking.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_comesBackInTheMiddleOfAPull(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        throwAt(arena, owner, owner.getEyePosition().add(0, 20, 1), () -> arena.after(9, () -> {
            owner.setShiftKeyDown(true);
            owner.rightClickWithEmptyHand();
            owner.setShiftKeyDown(false);
            arena.after(17, () -> {
                arena.expect(hammersOf(owner) == 0 && arena.relative(owner.position()).y > 15, "Set-up: the owner should be on the way to the hammer, high up in the air");
                owner.rightClickWithEmptyHand();
                arena.when(() -> hammersOf(owner) == 1, () -> {
                    arena.expect(!owner.isOnGround(), "Set-up: the hammer should be back before the landing");
                    arena.when(owner::isOnGround, () -> arena.after(3, () -> {
                        arena.expect(owner.getHealth() == 20, "Who holds the hammer should land unhurt, but health is " + owner.getHealth());
                        arena.succeed();
                    }));
                });
            });
        }));
    }

    /**
     * WHAT: Whoever is pulled to the hammer smashes the blocks in their way, but not chests, and nothing where they are not allowed to build. They
     * do not dig up the ground they fly over.
     * WHY: MJ-30 (Decision).
     * HOW: Three hammers lie in front of a bedrock wall. Then five layers of stone are built between the first one and its owner, a wall of chests in front
     * of the second, and stone again in front of the third, whose owner is in adventure mode. The first one must get through without losing much
     * time: as fast as without a wall (30 ticks), and a few more. The hole must be small and the ground in front of it whole. The other two walls
     * must stay complete.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_pullBreaksThroughBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<Integer, Block> walls = new LinkedHashMap<>(Map.of(-12, Blocks.STONE, 0, Blocks.CHEST, 12, Blocks.STONE));
        int[] done = {0};
        walls.forEach((x, block) -> {
            backstop(arena, x);
            TestPlayer owner = arena.player("owner" + x, x, 0, -14);
            throwAt(arena, owner, arena.at(x, 1.4, 17), () -> arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).isStuck(), () -> {
                List<BlockPos> wall = new ArrayList<>();
                for (int dx = -3; dx <= 3; dx++) {
                    for (int y = 0; y <= 7; y++) {
                        for (int z = -5; z <= (block == Blocks.CHEST ? -5 : -1); z++) {
                            arena.setBlock(x + dx, y, z, block);
                            wall.add(arena.block(x + dx, y, z));
                        }
                    }
                }
                if (x == 12) {
                    owner.setGameMode(GameType.ADVENTURE);
                }
                owner.setShiftKeyDown(true);
                owner.rightClickWithEmptyHand();
                owner.setShiftKeyDown(false);
                Supplier<Long> missing = () -> wall.stream().filter(pos -> !arena.level().getBlockState(pos).is(block)).count();
                if (x == -12) {
                    int start = arena.time();
                    arena.when(() -> hammersOf(owner) == 1, () -> {
                        arena.expect(arena.time() - start < 45, "The stone should not hold the player up, but they needed " + (arena.time() - start) + " ticks");
                        arena.expect(missing.get() >= 5 && missing.get() <= 30, "There should be a hole through the stone, not much larger than the player, but " + missing.get() + " blocks are gone");
                        for (int z = -14; z < -5; z++) {
                            arena.expect(!arena.level().getBlockState(arena.block(x, -1, z)).isAir(), "The ground the player flies over should stay whole, but there is a hole at z = " + z);
                        }
                        done[0]++;
                    });
                } else {
                    arena.after(80, () -> {
                        arena.expect(missing.get() == 0, (block == Blocks.CHEST ? "Chests" : "In adventure mode all blocks") + " should stay whole, but " + missing.get() + " are gone");
                        done[0]++;
                    });
                }
            }));
        });
        arena.when(() -> done[0] == 3, arena::succeed);
    }

    /**
     * WHAT: While the hammer pulls its owner, it does not bounce off the wall it hits: it sticks there, and they climb onto the edge above it.
     * WHY: MJ-28 (Decision).
     * HOW: A player throws the hammer at the upper part of a wall nine blocks high and is pulled after it at once. The hammer must stick in the wall, and they must end up on
     * top of the wall with it.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_pullsItsOwnerOntoTheWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -14);
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y < 9; y++) {
                for (int z = 8; z <= 13; z++) {
                    arena.setBlock(x, y, z, Blocks.OBSIDIAN);
                }
            }
        }
        boolean[] stuck = {false};
        arena.everyTick(() -> stuck[0] |= flying(arena).stream().anyMatch(hammer -> hammer.isStuck() && arena.relative(hammer.position()).y > 5));
        throwAt(arena, owner, arena.at(0, 7.5, 8), () -> arena.when(() -> hammerOf(arena, owner) != null, () -> {
            owner.setShiftKeyDown(true);
            owner.rightClickWithEmptyHand();
            owner.setShiftKeyDown(false);
            arena.when(() -> hammersOf(owner) == 1, () -> arena.after(5, () -> arena.when(owner::isOnGround, () -> {
                Vec3 place = arena.relative(owner.position());
                arena.expect(stuck[0], "The hammer should stick in the wall while it pulls its owner");
                arena.expect(place.y > 8.9 && place.y < 9.1 && place.z > 7, "The owner should stand on top of the wall, but is at " + place);
                arena.expect(owner.getHealth() == 20, "The owner should be unhurt, but health is " + owner.getHealth());
                arena.succeed();
            })));
        }));
    }

    // ================================================================ loyalty

    /**
     * WHAT: Nobody but the owner can pick up the hammer from the ground, whether it was thrown or dropped.
     * WHY: MJ-7 (Guide).
     * HOW: One player throws the hammer, another one drops it together with an apple. A thief stands on both for three
     * seconds. The thief must get the apple, but no hammer. Then the owners walk there and get their hammers.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_canOnlyBePickedUpByItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", -8, 0, -8);
        TestPlayer dropper = arena.player("dropper", 8, 0, -8);
        loyaltyTest(arena, thrower, dropper, () -> { }, () -> {
            thrower.setPos(hammerPlace(arena, true));
            dropper.setPos(hammerPlace(arena, false));
            arena.after(20, () -> {
                arena.expect(hammersOf(thrower) == 1, "The thrower should be able to pick up their own hammer");
                arena.expect(hammersOf(dropper) == 1, "The dropper should be able to pick up their own hammer");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The hammer stays loyal while its owner is not on the server.
     * WHY: MJ-7 (Guide).
     * HOW: Like the test before, but both owners leave the server before the thief comes.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_staysLoyalWhileItsOwnerIsOffline(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", -8, 0, -8);
        TestPlayer dropper = arena.player("dropper", 8, 0, -8);
        loyaltyTest(arena, thrower, dropper, () -> {
            thrower.leave();
            dropper.leave();
        }, arena::succeed);
    }

    /**
     * WHAT: The hammer stays loyal while its owner is in another dimension.
     * WHY: MJ-7 (Guide).
     * HOW: Like the test before, but both owners go to the Nether before the thief comes.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_staysLoyalWhileItsOwnerIsInTheNether(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", -8, 0, -8);
        TestPlayer dropper = arena.player("dropper", 8, 0, -8);
        loyaltyTest(arena, thrower, dropper, () -> {
            goToTheNether(arena, thrower);
            goToTheNether(arena, dropper);
        }, arena::succeed);
    }

    /**
     * WHAT: The hammer stays loyal when its owner went to another dimension and the area was unloaded in the meantime.
     * WHY: MJ-7 (Guide).
     * HOW: Like the test before, but the hammers are saved and loaded once before the thief comes. That happens in the game
     * whenever everybody leaves an area and somebody comes back later.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_staysLoyalAfterTheAreaWasUnloaded(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", -8, 0, -8);
        TestPlayer dropper = arena.player("dropper", 8, 0, -8);
        loyaltyTest(arena, thrower, dropper, () -> {
            goToTheNether(arena, thrower);
            goToTheNether(arena, dropper);
            flying(arena).forEach(hammer -> saveAndLoad(arena, hammer));
        }, arena::succeed);
    }

    /**
     * WHAT: When the owner dies with the hammer in the inventory, others can take the rest of the things, but not the hammer.
     * WHY: MJ-7 (Guide), MJ-15 (Guide: "always loyal").
     * HOW: The owner dies with a hammer and an apple. A thief stands on the dropped things and gets only the apple. The
     * owner respawns, walks there, and gets the hammer back.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_droppedAtDeathOnlyItsOwnerCanTakeIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        owner.hold(DRItems.MJOLNIR.get());
        owner.getInventory().add(new ItemStack(Items.APPLE));
        arena.after(20, () -> {
            owner.hurt(DamageSource.OUT_OF_WORLD, 1000);
            arena.expect(owner.isDeadOrDying(), "The owner should be dead");
            arena.after(30, () -> {
                TestPlayer thief = arena.player("thief", 0, 0, 12);
                collect(arena, thief, Items.APPLE);
                arena.after(10, () -> collect(arena, thief, DRItems.MJOLNIR.get()));
                arena.after(70, () -> {
                    arena.expect(thief.getInventory().countItem(Items.APPLE) == 1, "The thief should have got the apple");
                    arena.expect(hammersOf(thief) == 0, "The thief took the hammer of the dead owner");
                    arena.expect(arena.itemsOnGround(DRItems.MJOLNIR.get()) == 1, "The hammer should still lie on the ground");
                    thief.leave();
                    TestPlayer reborn = owner.respawn(hammerPlace(arena, false));
                    arena.after(20, () -> {
                        arena.expect(hammersOf(reborn) == 1, "The respawned owner should be able to take the hammer back");
                        arena.succeed();
                    });
                });
            });
        });
    }

    // ================================================================ never lost

    /**
     * WHAT: A hammer that is out when its owner dies is not lost, however long the owner looks at the death screen.
     * WHY: MJ-15 (Guide, Changes).
     * HOW: Two owners die: the hammer of the first one lies on the ground, that of the second one is just flying back. More
     * than a minute later (thrown weapons normally vanish after one minute) they respawn, call, and must each have one hammer.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirlong", timeoutTicks = 1700)
    public static void mjolnir_isNotLostWhenItsOwnerDies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        twoOwnersWithHammersOut(arena, both -> {
            both.forEach(owner -> owner.hurt(DamageSource.OUT_OF_WORLD, 1000));
            arena.after(1300, () -> {
                TestPlayer first = both.get(0).respawn(arena.at(-8, 0, -15));
                TestPlayer second = both.get(1).respawn(arena.at(8, 0, -15));
                expectHammersComeBack(arena, first, second, "after dying");
            });
        });
    }

    /**
     * WHAT: A hammer that is out when its owner leaves the server is not lost.
     * WHY: MJ-15 (Guide, Changes).
     * HOW: Like the test before, but the owners disconnect and join again more than a minute later. Meanwhile the hammers
     * are saved and loaded once, as when the server is restarted.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirlong", timeoutTicks = 1700)
    public static void mjolnir_isNotLostWhenItsOwnerDisconnects(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        twoOwnersWithHammersOut(arena, both -> {
            both.forEach(TestPlayer::leave);
            arena.after(10, () -> flying(arena).forEach(hammer -> saveAndLoad(arena, hammer)));
            arena.after(1300, () -> expectHammersComeBack(arena, both.get(0).reconnect(), both.get(1).reconnect(), "after reconnecting"));
        });
    }

    /**
     * WHAT: A hammer that is out when its owner goes through a portal is not lost.
     * WHY: MJ-15 (Guide, Changes).
     * HOW: Like the test before, but the owners go to the Nether and come back more than a minute later.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirlong", timeoutTicks = 1700)
    public static void mjolnir_isNotLostWhenItsOwnerIsInTheNether(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        twoOwnersWithHammersOut(arena, both -> {
            both.forEach(owner -> goToTheNether(arena, owner));
            arena.after(1300, () -> {
                both.get(0).travelTo(arena.level(), arena.at(-8, 0, -15));
                both.get(1).travelTo(arena.level(), arena.at(8, 0, -15));
                expectHammersComeBack(arena, both.get(0), both.get(1), "after a trip to the Nether");
            });
        });
    }

    /**
     * WHAT: When the owner goes more than 100 blocks away, the hammer comes back by itself.
     * WHY: MJ-15 (Decision).
     * HOW: The owner stands on a platform high above the hammer: first 90 blocks (it must stay where it is), then 110.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 400)
    public static void mjolnir_returnsByItselfWhenItsOwnerIsFarAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        backstop(arena, 0);
        throwAt(arena, owner, arena.at(0, 0, 10), () -> arena.after(20, () -> {
            standAbove(arena, owner, 90);
            arena.after(60, () -> {
                arena.expect(hammersOf(owner) == 0 && flying(arena).size() == 1, "90 blocks are not too far, the hammer should stay where it is");
                standAbove(arena, owner, 110);
                arena.after(120, () -> {
                    arena.expect(hammersOf(owner) == 1, "The owner is 110 blocks away, the hammer should have come back by itself");
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: A hammer called back to an owner with a full inventory is not lost.
     * WHY: MJ-15 (Guide: "always loyal").
     * HOW: The owner fills every slot with stone, calls the hammer, makes room after three seconds and calls again. Then the
     * hammer must be in the inventory.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 300)
    public static void mjolnir_isNotLostWhenTheInventoryIsFull(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        throwAt(arena, owner, arena.at(0, 0, 8), () -> arena.after(20, () -> {
            for (int slot = 1; slot < owner.getInventory().items.size(); slot++) {
                owner.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
            }
            owner.rightClickWithEmptyHand();
            owner.hold(new ItemStack(Items.STONE, 64)); // the last free slot is filled while the hammer is on its way
            arena.after(60, () -> {
                arena.expect(hammersOf(owner) == 0, "The inventory is full, so this test proves nothing");
                owner.hold(ItemStack.EMPTY);
                owner.rightClickWithEmptyHand();
                arena.after(60, () -> {
                    arena.expect(hammersOf(owner) == 1, "With room in the inventory the hammer should be back, but the owner has " + hammersOf(owner));
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Relics lying on the ground are not destroyed by lava, fire or lightning. (The Yggdrasil Branch has its own test.)
     * WHY: MJ-16 (Text).
     * HOW: The relics and a diamond are dropped into lava, into fire and under a lightning bolt. Four seconds later every
     * diamond must be gone and every relic must still be there.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void relics_surviveLavaFireAndLightning(GameTestHelper helper) {
        itemsSurvive(helper, List.of(DRItems.MJOLNIR.get(), DRItems.LEVIATHAN_AXE.get(), DRItems.DRAUPNIR_SPEAR.get(), DRItems.GUARDIAN_SHIELD.get(),
                DRItems.HEIMDALL_GAUNTLET.get(), DRItems.MOTOSIGNIR.get()));
    }

    /**
     * WHAT: The branch itself is a relic too, and is not destroyed by lava, fire or lightning.
     * WHY: MJ-16 (Text; the guidebook lists the branch with the relics).
     * HOW: The branch and a diamond are dropped into lava, into fire and under a lightning bolt. Four seconds later every
     * diamond must be gone and every branch must still be there.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 200)
    public static void yggdrasilBranch_survivesLavaFireAndLightning(GameTestHelper helper) {
        itemsSurvive(helper, List.of(DRItems.YGGDRASIL_BRANCH.get()));
    }

    /**
     * WHAT: In creative mode throwing does not use up the hammer, and the flying copy cannot be turned into a second one.
     * WHY: MJ-17 (Minecraft: tridents).
     * HOW: A creative player throws, stands on the copy for two seconds, and then calls it back; there must always be exactly
     * one hammer in the inventory. A second player in survival mode also stands on the copy and must not get it.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnir", timeoutTicks = 500)
    public static void mjolnir_creativeCopyCannotBeCollected(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        TestPlayer other = arena.player("other", 10, 0, -10);
        owner.setGameMode(GameType.CREATIVE);
        throwAt(arena, owner, arena.at(0, 0, 5), () -> onceItLies(arena, owner, () -> {
            arena.expect(hammersOf(owner) == 1, "In creative mode the hammer should stay in the hand");
            arena.expect(flying(arena).size() == 1, "The thrown copy should be out there");
            Vec3 copy = hammerPlace(arena, true);
            owner.setPos(copy);
            other.setPos(copy);
            arena.after(40, () -> {
                arena.expect(hammersOf(owner) == 1, "Standing on the copy gave the owner a second hammer");
                arena.expect(hammersOf(other) == 0, "Somebody else could collect the copy");
                owner.setPos(arena.at(0, 0, -10));
                owner.getInventory().selected = 4;
                owner.rightClickWithEmptyHand();
                arena.after(60, () -> {
                    arena.expect(hammersOf(owner) == 1, "Calling the copy back gave the owner a second hammer");
                    arena.succeed();
                });
            });
        }));
    }

    // ================================================================ helpers

    private interface Cell {
        void visit(int x, int y);
    }

    /** All positions of a wall 5 blocks wide and 3 blocks high. */
    private static void forWall(Cell cell) {
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                cell.visit(x, y);
            }
        }
    }

    /** A bedrock wall at the far end (z = 17). A hammer that hits nothing else first would fly through the arena's wall and away. */
    private static void backstop(Arena arena, int x) {
        forWall((dx, y) -> arena.setBlock(x + dx, y, 17, Blocks.BEDROCK));
    }

    /** A husk with 200 health that cannot burn, so that only the hammer and its lightning count. */
    private static Husk target(Arena arena, double x, double y, double z) {
        Husk husk = arena.dummy(x, y, z, 200);
        husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        return husk;
    }

    /**
     * A husk with 200 health that never moves from its place and writes down the damage of every blow of the hammer, also of
     * those that the short protection after a hit swallows.
     */
    private static Husk witness(Arena arena, double x, double z, List<Float> blows) {
        Husk husk = new Husk(EntityType.HUSK, arena.level()) {
            @Override
            public boolean hurt(DamageSource source, float amount) {
                if (source.getDirectEntity() instanceof ThrownMjolnir) {
                    blows.add(amount);
                }
                return super.hurt(source, amount);
            }
        };
        husk.setNoAi(true); // stays where it is, also when it is hit
        husk.setPos(arena.at(x, 0, z));
        husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(200);
        return arena.add(husk);
    }

    /** Takes a new hammer (if the player has none in the hand), charges it, throws it at a world position. */
    private static void throwAt(Arena arena, TestPlayer player, Vec3 target, Runnable afterThrow) {
        if (!player.getMainHandItem().is(DRItems.MJOLNIR.get())) {
            player.hold(DRItems.MJOLNIR.get());
        }
        player.face(target);
        player.holdRightClickFor(FULL_CHARGE, afterThrow);
    }

    private static int hammersOf(TestPlayer player) {
        return player.getInventory().countItem(DRItems.MJOLNIR.get());
    }

    /** A block of 5 x 6 x 6 blocks whose lower front edge is centred at (x, y, z). */
    private static void cube(Arena arena, int x, int y, int z, Block block) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy < 6; dy++) {
                for (int dz = 0; dz < 6; dz++) {
                    arena.setBlock(x + dx, y + dy, z + dz, block);
                }
            }
        }
    }

    /** Calls {@code then} with the hammer and the direction of its flight, as soon as it has not moved for half a second. */
    private static void whenItLies(Arena arena, TestPlayer owner, BiConsumer<ThrownMjolnir, Vec3> then) {
        Vec3 flight = owner.getLookAngle();
        int[] still = {0};
        Vec3[] last = {Vec3.ZERO};
        arena.when(() -> {
            ThrownMjolnir hammer = hammerOf(arena, owner);
            if (hammer == null) {
                return false;
            }
            still[0] = hammer.position().distanceTo(last[0]) < 1.0E-4D ? still[0] + 1 : 0;
            last[0] = hammer.position();
            return still[0] >= 10;
        }, () -> then.accept(hammerOf(arena, owner), flight));
    }

    /** Follows the thrown hammer of this player on the server and on their screen, which is so many ticks behind. */
    private static void watch(Arena arena, TestPlayer owner, int behind, Consumer<BounceWatch<ThrownMjolnir>> asSoonAsItFlies) {
        arena.when(() -> hammerOf(arena, owner) != null, () -> BounceWatch.start(arena, owner, hammerOf(arena, owner), hammer -> hammer.bounce().path() != null, 0, behind, asSoonAsItFlies));
    }

    /** The same until half a second after it has landed. */
    private static void followBounce(Arena arena, TestPlayer owner, int behind, Consumer<BounceWatch<ThrownMjolnir>> afterLanding) {
        watch(arena, owner, behind, bounce -> arena.when(() -> bounce.landed, () -> arena.after(10, () -> afterLanding.accept(bounce))));
    }

    /** As soon as the thrown hammer has come down after its bounce. */
    private static void onceItLies(Arena arena, TestPlayer owner, Runnable then) {
        arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).isStuck(), then);
    }

    /** Every bounce ends somewhere else. For tests about the way back, this puts the hammer where that way leads through the right place. */
    private static void layDown(Arena arena, TestPlayer owner, double x, double z) {
        ThrownMjolnir hammer = hammerOf(arena, owner);
        arena.expect(hammer != null && hammer.isStuck(), "Set-up: the hammer should lie on the ground by now");
        hammer.setPos(arena.at(x, HammerBounce.STANDING, z));
    }

    /** A place on the handle, so many blocks above the head. */
    private static Vec3 handleOf(ThrownMjolnir hammer, double up) {
        return new WeaponPose(hammer.position(), hammer.getYRot(), 0.0F, hammer.restingAngle(1.0F), 0.0F).point(0.0D, up);
    }

    /** A floor of 9 x 13 blocks whose upper side is three blocks up. */
    private static void floor(Arena arena, int x, Block block) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int z = -3; z <= 9; z++) {
                arena.setBlock(x + dx, 2, z, block);
            }
        }
    }

    private static boolean isInBlock(Arena arena, Vec3 place, double margin) {
        return !arena.level().noCollision(new AABB(place, place).inflate(margin));
    }

    private static ThrownMjolnir hammerOf(Arena arena, TestPlayer owner) {
        return flying(arena).stream().filter(hammer -> hammer.getOwner() == owner).findFirst().orElse(null);
    }

    private static List<ThrownMjolnir> flying(Arena arena) {
        // It can dig itself a few blocks into the ground.
        return arena.level().getEntitiesOfClass(ThrownMjolnir.class, arena.bounds().expandTowards(0, -6, 0));
    }

    /** Where the thrown or the dropped hammer lies. */
    private static Vec3 hammerPlace(Arena arena, boolean thrown) {
        List<? extends Entity> found = thrown ? flying(arena) : arena.find(ItemEntity.class).stream().filter(item -> item.getItem().is(DRItems.MJOLNIR.get())).toList();
        arena.expect(!found.isEmpty(), "There should be a " + (thrown ? "thrown" : "dropped") + " hammer on the ground");
        return found.get(0).position();
    }

    /** Writes down every lightning bolt that appears in the arena. */
    private static Set<Integer> countLightning(Arena arena) {
        Set<Integer> bolts = new HashSet<>();
        arena.everyTick(() -> arena.find(LightningBolt.class).stream().filter(arena::called).forEach(bolt -> bolts.add(bolt.getId())));
        return bolts;
    }

    /** Drops the items into lava, into fire and under a lightning bolt, and checks what is left after four seconds. */
    private static void itemsSurvive(GameTestHelper helper, List<Item> relics) {
        Arena arena = Arena.of(helper);
        Map<String, Integer> places = new LinkedHashMap<>();
        places.put("lava", -12);
        places.put("fire", 0);
        places.put("lightning", 12);
        arena.setBlock(-12, -1, 0, Blocks.LAVA);
        arena.setBlock(0, -1, 0, Blocks.NETHERRACK);
        arena.setBlock(0, 0, 0, Blocks.FIRE);
        places.values().forEach(x -> {
            relics.forEach(relic -> dropItem(arena, relic, x));
            dropItem(arena, Items.DIAMOND, x);
        });
        arena.after(20, () -> arena.spawn(EntityType.LIGHTNING_BOLT, 12, 0, 0));
        arena.after(100, () -> {
            List<String> destroyed = new ArrayList<>();
            places.forEach((place, x) -> {
                List<Item> left = arena.find(ItemEntity.class).stream().filter(item -> Math.abs(arena.relative(item.position()).x - x) < 5).map(item -> item.getItem().getItem()).toList();
                arena.expect(!left.contains(Items.DIAMOND), "The diamond should have been destroyed by " + place + ", so this test proves nothing");
                relics.stream().filter(relic -> !left.contains(relic)).forEach(relic -> destroyed.add(relic + " by " + place));
            });
            arena.expect(destroyed.isEmpty(), "Relics were destroyed: " + destroyed);
            arena.succeed();
        });
    }

    private static void dropItem(Arena arena, Item item, int x) {
        Vec3 pos = arena.at(x, 0.5, 0);
        ItemEntity entity = new ItemEntity(arena.level(), pos.x, pos.y, pos.z, new ItemStack(item), 0, 0, 0);
        entity.setPickUpDelay(32767);
        arena.add(entity);
    }

    /** Puts the thief onto a dropped item. */
    private static void collect(Arena arena, TestPlayer thief, Item item) {
        arena.find(ItemEntity.class).stream().filter(entity -> entity.getItem().is(item)).findFirst().ifPresent(entity -> thief.setPos(entity.position()));
    }

    private static void loyaltyTest(Arena arena, TestPlayer thrower, TestPlayer dropper, Runnable ownersGoAway, Runnable afterwards) {
        dropper.hold(DRItems.MJOLNIR.get());
        throwAt(arena, thrower, arena.at(-8, 0, 4), () -> arena.after(20, () -> {
            dropper.drop(true);
            dropper.hold(Items.APPLE);
            dropper.drop(true);
            arena.after(45, () -> { // dropped things can be picked up after 40 ticks
                dropper.setPos(arena.at(14, 0, -14));
                ownersGoAway.run();
                TestPlayer thief = arena.player("thief", 0, 0, 12);
                collect(arena, thief, Items.APPLE);
                arena.after(10, () -> {
                    arena.expect(thief.getInventory().countItem(Items.APPLE) == 1, "The thief should have got the apple");
                    collect(arena, thief, DRItems.MJOLNIR.get());
                    arena.after(60, () -> {
                        arena.expect(hammersOf(thief) == 0 && arena.itemsOnGround(DRItems.MJOLNIR.get()) == 1, "The thief took the dropped hammer");
                        thief.setPos(hammerPlace(arena, true));
                        arena.after(60, () -> {
                            arena.expect(hammersOf(thief) == 0 && flying(arena).size() == 1, "The thief took the thrown hammer");
                            thief.leave();
                            afterwards.run();
                        });
                    });
                });
            });
        }));
    }

    /** Two players throw; the first hammer lies on the ground, the second one has just been called back. */
    private static void twoOwnersWithHammersOut(Arena arena, Consumer<List<TestPlayer>> then) {
        TestPlayer first = arena.player("lying", -8, 0, -15);
        TestPlayer second = arena.player("returning", 8, 0, -15);
        backstop(arena, -8);
        backstop(arena, 8);
        throwAt(arena, first, arena.at(-8, 0, 12), () -> { });
        throwAt(arena, second, arena.at(8, 0, 12), () -> onceItLies(arena, first, () -> {
            second.rightClickWithEmptyHand();
            arena.after(2, () -> {
                arena.expect(hammersOf(first) + hammersOf(second) == 0 && flying(arena).size() == 2, "Both hammers should be out at this moment");
                then.accept(List.of(first, second));
            });
        }));
    }

    private static void expectHammersComeBack(Arena arena, TestPlayer first, TestPlayer second, String when) {
        arena.after(20, () -> {
            first.rightClickWithEmptyHand();
            second.rightClickWithEmptyHand();
            arena.after(80, () -> {
                arena.expect(hammersOf(first) == 1, "The hammer that was lying on the ground should be back " + when + ", but the owner has " + hammersOf(first));
                arena.expect(hammersOf(second) == 1, "The hammer that was flying back should be back " + when + ", but the owner has " + hammersOf(second));
                arena.succeed();
            });
        });
    }

    /** Removes the entity and puts it back from its saved data, as when the world is closed and opened again. */
    private static void saveAndLoad(Arena arena, Entity entity) {
        CompoundTag saved = new CompoundTag();
        arena.expect(entity.save(saved), "The hammer cannot be saved, it would be gone after a restart");
        entity.discard();
        arena.add(EntityType.loadEntityRecursive(saved, arena.level(), loaded -> loaded));
    }

    /** Sends the player onto a small platform above the Nether's roof, where nothing can happen. */
    private static void goToTheNether(Arena arena, TestPlayer player) {
        ServerLevel nether = arena.level().getServer().getLevel(Level.NETHER);
        BlockPos floor = new BlockPos(player.getX(), 200, player.getZ());
        BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 0, 1)).forEach(pos -> nether.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        player.travelTo(nether, Vec3.atBottomCenterOf(floor.above()));
    }

    /** Puts the player onto one block of stone this high above the middle of the arena. */
    private static void standAbove(Arena arena, TestPlayer player, int height) {
        arena.setBlock(0, height - 1, 0, Blocks.STONE);
        player.setPos(arena.at(0, height, 0));
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static String round(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }
}
