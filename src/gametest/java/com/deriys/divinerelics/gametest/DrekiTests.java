package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.dreki.DrekiBody.Place;
import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import com.deriys.divinerelics.miniboss.dreki.DrekiPart;
import com.deriys.divinerelics.miniboss.dreki.DrekiSpark;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

/** The Dreki's attacks, its soft throat and the way it hunts. What it shares with the other mini bosses is in {@link MiniBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class DrekiTests {
    /** It stands here and looks south, so its right is west. */
    private static final double Z = -10.0D;

    private static Dreki still(Arena arena) {
        return MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 0, Z);
    }

    private static DrekiPart part(Dreki dreki, Place place) {
        return Arrays.stream(dreki.getParts()).map(DrekiPart.class::cast).filter(part -> part.getPlace() == place).findFirst().orElseThrow();
    }

    /** Brings it to less than half of its health and past the discharge with which it shows that. */
    private static void charged(Arena arena, Dreki dreki, Runnable then) {
        dreki.setHealth(dreki.getMaxHealth() * 0.45F);
        arena.after(3, () -> {
            arena.expect(dreki.isCharged(), "the Dreki is not charged with less than half of its health");
            then.run();
        });
    }

    // ---------------------------------------------------------------- bites

    /**
     * WHAT: The side bite costs 7 health when its jaws pass in front, and throws to its right.
     * WHY: DK-3, MB-3, MB-5.
     * HOW: A husk stands where the jaws pass. It must be unhurt until the bite, then lose 7 and fly west.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiSnap_throwsToItsRight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk husk = arena.dummy(0, 0, Z + 3.6, 200);
        arena.after(1, () -> dreki.begin(DrekiMoves.SNAP, null));
        arena.after(DrekiMoves.SNAP.getHit(0) - 1, () -> arena.expectNear(husk.getHealth(), 200.0D, 0.01D, "health of the husk just before the bite"));
        arena.after(DrekiMoves.SNAP.getHit(0) + 20, () -> {
            arena.expectNear(200.0D - husk.getHealth(), 7.0D, 0.1D, "damage of the side bite");
            arena.expect(arena.relative(husk.position()).x < -0.7D, "the side bite threw to x " + arena.relative(husk.position()).x + " instead of to its right");
            arena.succeed();
        });
    }

    /**
     * WHAT: The big bite costs 15 health and throws straight back. A raised shield stops it, but is forced down and can be raised again at once.
     * WHY: DK-4, MB-5, MB-6.
     * HOW: A husk is bitten first. Then a player with a raised shield stands in its place.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiBite_forcesShieldDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk husk = arena.dummy(0, 0, Z + 3.8, 200);
        arena.after(1, () -> dreki.begin(DrekiMoves.BITE, null));
        arena.after(DrekiMoves.BITE.getHit(0) + 20, () -> {
            arena.expectNear(200.0D - husk.getHealth(), 15.0D, 0.1D, "damage of the big bite");
            arena.expect(arena.relative(husk.position()).z > Z + 5.0D, "the big bite threw only to z " + arena.relative(husk.position()).z);
            arena.expectNear(arena.relative(husk.position()).x, 0.0D, 0.3D, "how far aside the big bite throws");
            husk.discard();
            TestPlayer player = arena.player("Shielded", 0, 0, Z + 3.8);
            player.face(dreki.getEyePosition());
            player.hold(Items.SHIELD);
            player.rightClick(InteractionHand.MAIN_HAND);
            float before = player.getHealth();
            arena.after(10, () -> dreki.begin(DrekiMoves.BITE, null));
            arena.after(9 + DrekiMoves.BITE.getHit(0), () -> arena.expect(player.isBlocking(), "the player does not hold up the shield"));
            arena.after(13 + DrekiMoves.BITE.getHit(0), () -> {
                arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost to the big bite behind a shield");
                arena.expect(!player.isUsingItem(), "the shield was not forced down");
                player.rightClick(InteractionHand.MAIN_HAND);
                arena.expect(player.isUsingItem(), "the shield cannot be raised again");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever parries the big bite with the Guardian Shield staggers the Dreki.
     * WHY: DK-4.
     * HOW: A player raises the Guardian Shield just before the bite.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiBite_staggersWhenParried(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        TestPlayer player = arena.player("Parries", 0, 0, Z + 3.8);
        player.face(dreki.getEyePosition());
        player.hold(DRItems.GUARDIAN_SHIELD.get());
        arena.after(5, () -> dreki.begin(DrekiMoves.BITE, null));
        arena.after(DrekiMoves.BITE.getHit(0), () -> player.rightClick(InteractionHand.MAIN_HAND));
        arena.after(8 + DrekiMoves.BITE.getHit(0), () -> {
            arena.expect(dreki.isDoing(BossMove.STAGGER), "a parried bite did not stagger it");
            arena.expectNear(player.getHealth(), player.getMaxHealth(), 0.01D, "health of the player who parried");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- tail

    /**
     * WHAT: The tail strikes everybody when it gets to them: first at its left, then in front, then at its right, each along its way. Whoever is in the air above it is not hit.
     * WHY: DK-5, MB-5.
     * HOW: Husks stand 4 blocks away on three sides, and one hangs in the air in front, as high as somebody who jumps.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiTail_strikesOneAfterTheOther(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 0, 0);
        Husk left = arena.dummy(3.8, 0, 0.6, 200);
        Husk front = arena.dummy(-0.8, 0, 4, 200);
        Husk right = arena.dummy(-4, 0, 0.6, 200);
        Husk jumps = arena.dummy(1.2, 1.2, 3.8, 200);
        jumps.setNoGravity(true);
        int[] struck = new int[3];
        Husk[] all = {left, front, right};
        arena.everyTick(() -> {
            for (int i = 0; i < all.length; i++) {
                if (struck[i] == 0 && all[i].getHealth() < 200.0F) {
                    struck[i] = arena.time();
                }
            }
        });
        arena.after(1, () -> dreki.begin(DrekiMoves.TAIL, null));
        arena.after(45, () -> {
            String when = "struck at " + Arrays.toString(struck);
            arena.expect(struck[0] > 0 && struck[0] <= struck[1] && struck[1] < struck[2], "the tail did not get to its left, its front and its right one after the other: " + when);
            for (Husk husk : all) {
                arena.expectNear(200.0D - husk.getHealth(), 12.0D, 0.1D, "damage of the tail");
            }
            arena.expect(arena.relative(front.position()).x < -2.5D, "in front it threw to x " + arena.relative(front.position()).x + " instead of to its right");
            arena.expect(arena.relative(left.position()).z > 2.0D, "at its left it threw to z " + arena.relative(left.position()).z + " instead of ahead");
            arena.expect(arena.relative(right.position()).z < -1.0D, "at its right it threw to z " + arena.relative(right.position()).z + " instead of behind it");
            arena.expectNear(jumps.getHealth(), 200.0D, 0.01D, "health of the husk above the tail");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever stands pressed against its body is swept along by the tail blow as well.
     * WHY: DK-5.
     * HOW: One husk stands inside its body in front, another one touches its side. Both have to lose 12.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 60)
    public static void drekiTail_strikesWhoeverStandsAgainstIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 0, 0);
        double touches = (dreki.getBbWidth() + 0.6D) / 2.0D;
        Husk[] husks = {arena.dummy(0, 0, touches - 0.3D, 200), arena.dummy(touches, 0, 0, 200)};
        arena.after(1, () -> dreki.begin(DrekiMoves.TAIL, null));
        arena.after(DrekiMoves.TAIL.getDuration() + 2, () -> {
            for (Husk husk : husks) {
                arena.expectNear(200.0D - husk.getHealth(), 12.0D, 0.1D, "damage of the tail to somebody who stands against its body");
            }
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- leap and grab

    /**
     * WHAT: Whoever runs under its leap is not caught, but it lands on them.
     * WHY: DK-6.
     * HOW: It leaps at a husk that is moved right in front of its feet when it has taken off, and at another one that is moved aside. The first one has to lose 14, the other one nothing.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiLeap_landsOnWhoeverRunsUnderIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki[] drekis = {MiniBossTests.still(arena, DREntityTypes.DREKI.get(), -8, Z), MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 8, Z)};
        Husk[] husks = {arena.dummy(-8, 0, Z + 7, 200), arena.dummy(8, 0, Z + 7, 200)};
        for (int i = 0; i < 2; i++) {
            int number = i;
            arena.after(1, () -> drekis[number].begin(DrekiMoves.GRAB, husks[number]));
        }
        arena.after(DrekiMoves.GRAB.getHit(0) - 1, () -> {
            Vec3 ahead = drekis[0].position().add(0.0D, 0.0D, (drekis[0].getBbWidth() + 0.6D) / 2.0D + 1.0D);
            husks[0].setPos(ahead.x, husks[0].getY(), ahead.z);
            husks[1].setPos(husks[1].position().add(5.0D, 0.0D, 0.0D));
        });
        arena.after(DrekiMoves.GRAB.getHit(0) + 6, () -> {
            arena.expectNear(200.0D - husks[0].getHealth(), 14.0D, 0.1D, "damage to the husk under its leap");
            arena.expectNear(husks[1].getHealth(), 200.0D, 0.01D, "health of the husk that has stepped aside");
            arena.expect(drekis[0].getPassengers().isEmpty(), "it holds the husk under its leap in its jaws");
            arena.succeed();
        });
    }

    /**
     * WHAT: It leaps to its enemy, seizes them, slams them into the ground, shakes them and flings them away, ahead and to its right.
     * WHY: DK-6, MB-5.
     * HOW: A husk stands 8 blocks away. It must hang in the jaws, lose 3 + 14 + 3 + 3 health one after the other, and then fly west and be free.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_seizesSlamsAndFlings(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk husk = arena.dummy(0, 0, Z + 8, 200);
        BossMove grab = DrekiMoves.GRAB;
        arena.after(1, () -> dreki.begin(grab, husk));
        arena.after(grab.getHit(0) + 3, () -> {
            arena.expect(husk.getVehicle() == dreki, "the husk does not hang in its jaws");
            arena.expectNear(200.0D - husk.getHealth(), 3.0D, 0.1D, "damage when it seizes");
        });
        arena.after(grab.getHit(1) + 3, () -> arena.expectNear(200.0D - husk.getHealth(), 17.0D, 0.1D, "damage after it has slammed the husk down"));
        arena.after(grab.getHit(3) + 2, () -> arena.expectNear(200.0D - husk.getHealth(), 23.0D, 0.1D, "damage after it has shaken the husk"));
        Vec3[] from = new Vec3[1];
        arena.after(grab.getHit(4) - 1, () -> from[0] = husk.position());
        arena.after(grab.getHit(4) + 35, () -> {
            arena.expect(husk.getVehicle() == null, "the husk still hangs in its jaws");
            Vec3 flown = husk.position().subtract(from[0]);
            arena.expect(flown.x < -3.0D && flown.z > 0.3D, "it flung the husk by " + flown + " instead of ahead and to its right, which is west");
            arena.expectNear(200.0D - husk.getHealth(), 23.0D, 0.1D, "damage of the whole grab");
            arena.succeed();
        });
    }

    /**
     * WHAT: It leaps to where its enemy stood when it took off. Whoever steps aside then is not caught, and has a moment before it attacks again.
     * WHY: DK-6.
     * HOW: A husk is moved 3 blocks aside right after it has taken off.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_missesWhoeverStepsAside(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk husk = arena.dummy(0, 0, Z + 8, 200);
        BossMove grab = DrekiMoves.GRAB;
        arena.after(1, () -> dreki.begin(grab, husk));
        arena.after(17, () -> husk.moveTo(arena.at(3, 0, Z + 8)));
        arena.after(grab.getHit(0) + 3, () -> {
            arena.expect(!dreki.isVehicle(), "it caught somebody who was not there any more");
            arena.expect(arena.relative(dreki.position()).z > Z + 3.5D, "it has not leapt: it is at z " + arena.relative(dreki.position()).z);
        });
        arena.after(grab.getHit(0) + 14, () -> {
            arena.expect(!dreki.isDoing(grab.getName()), "it goes on shaking although its jaws are empty");
            arena.expectNear(husk.getHealth(), 200.0D, 0.01D, "health of the husk that stepped aside");
            arena.succeed();
        });
    }

    /**
     * WHAT: It does not leap through a wall.
     * WHY: DK-6, MB-7.
     * HOW: A wall of glass stands between it and a husk 8 blocks away. It must land in front of the wall, and the husk stays unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_stopsAtAWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        int wall = (int) Z + 5;
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y < 5; y++) {
                arena.setBlock(x, y, wall, Blocks.GLASS);
            }
        }
        Husk husk = arena.dummy(0, 0, Z + 8, 200);
        arena.after(2, () -> dreki.begin(DrekiMoves.GRAB, husk));
        arena.after(DrekiMoves.GRAB.getHit(0) + 10, () -> {
            double z = arena.relative(dreki.position()).z;
            arena.expect(z > Z + 1.0D && z < wall - 1.4D, "it has leapt to z " + z + ", the wall is at " + wall);
            arena.expect(!dreki.isVehicle(), "it seized the husk through a wall");
            arena.expectNear(husk.getHealth(), 200.0D, 0.01D, "health of the husk behind the wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever is too large for its jaws is only bitten.
     * WHY: DK-6.
     * HOW: It leaps at an iron golem.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_onlyBitesWhoeverIsTooLarge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        IronGolem golem = arena.passive(EntityType.IRON_GOLEM, 0, 0, Z + 8);
        float before = golem.getHealth();
        arena.after(2, () -> dreki.begin(DrekiMoves.GRAB, golem));
        arena.after(DrekiMoves.GRAB.getHit(4) + 6, () -> {
            arena.expectNear(before - golem.getHealth(), 3.0D, 0.1D, "damage of its bite");
            arena.expect(golem.getVehicle() == null, "the golem hangs in its jaws");
            arena.succeed();
        });
    }

    /**
     * WHAT: A player who stands one block higher is seized like anybody else, loses as much health, and never gets into the ground.
     * WHY: DK-6, DK-8.
     * HOW: The player stands on a platform one block high.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_keepsItsVictimOutOfTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -4; x <= 4; x++) {
            for (int z = (int) Z + 6; z <= Z + 14; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        Dreki dreki = still(arena);
        TestPlayer player = arena.player("Higher", 0, 1, Z + 7.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0D);
        player.setHealth(100.0F);
        arena.after(2, () -> dreki.begin(DrekiMoves.GRAB, player));
        boolean[] seized = new boolean[1];
        float[] health = {100.0F, 0.0F}; // the last one, and what has been lost: a player heals a little meanwhile
        arena.everyTick(() -> {
            seized[0] |= player.getVehicle() == dreki;
            health[1] += Math.max(0.0F, health[0] - player.getHealth());
            health[0] = player.getHealth();
            arena.expect(!player.isInWall(), "the player is inside of a block at " + arena.relative(player.position()));
        });
        arena.after(DrekiMoves.GRAB.getHit(4) + 1, () -> {
            arena.expect(seized[0], "the player was not seized");
            arena.expectNear(health[1], 23.0D, 1.1D, "damage of the whole grab");
            arena.succeed();
        });
    }

    /**
     * WHAT: A hit into its throat frees whoever hangs in its jaws, and staggers it. A hit on its hide does not.
     * WHY: DK-7.
     * HOW: While it holds a husk, a player strikes first its tail and then its throat.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_endsWithAHitIntoItsThroat(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk husk = arena.dummy(0, 0, Z + 7, 200);
        TestPlayer player = arena.player("Friend", 3, 0, Z + 4);
        player.hold(Items.IRON_SWORD);
        BossMove grab = DrekiMoves.GRAB;
        arena.after(2, () -> dreki.begin(grab, husk));
        arena.after(grab.getHit(0) + 4, () -> {
            arena.expect(dreki.isVehicle(), "the husk does not hang in its jaws");
            player.leftClick(part(dreki, Place.TAIL_MIDDLE));
            arena.expect(dreki.isVehicle(), "a hit on its tail has freed the husk");
            dreki.invulnerableTime = 0;
            player.leftClick(part(dreki, Place.THROAT));
            arena.expect(!dreki.isVehicle() && husk.getVehicle() == null, "a hit into its throat has not freed the husk");
            arena.expect(dreki.isDoing(BossMove.STAGGER), "a hit into its throat has not staggered it");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever hangs in its jaws is freed by a hit into its throat every time, but it staggers only once in a while. Otherwise it gets up with empty jaws and fights on.
     * WHY: DK-7, MB-23.
     * HOW: It was brought down like that not long ago when it seizes a husk and a player strikes its throat.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_endsWithoutAStaggerTooSoon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        CompoundTag tag = dreki.saveWithoutId(new CompoundTag());
        tag.putIntArray("StaggerPauses", new int[]{0, 0, 0, 1000});
        dreki.load(tag);
        Husk husk = arena.dummy(0, 0, Z + 7, 200);
        TestPlayer player = arena.player("Friend", 3, 0, Z + 4);
        player.hold(Items.IRON_SWORD);
        BossMove grab = DrekiMoves.GRAB;
        arena.after(2, () -> dreki.begin(grab, husk));
        arena.after(grab.getHit(0) + 4, () -> {
            arena.expect(dreki.isVehicle(), "the husk does not hang in its jaws");
            player.leftClick(part(dreki, Place.THROAT));
            arena.expect(!dreki.isVehicle() && husk.getVehicle() == null, "a hit into its throat has not freed the husk");
            arena.expect(dreki.getMove() == grab, "it does " + dreki.getMove() + " although it was brought down not long ago");
            float health = husk.getHealth();
            arena.after(3, () -> arena.expect(dreki.getMoveTick() > grab.getHit(4), "it goes on shaking its empty jaws, at tick " + dreki.getMoveTick()));
            arena.when(() -> dreki.getMove() == null, () -> {
                arena.expectNear(husk.getHealth(), health, 0.01D, "health of the husk after it was freed");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Sneaking does not get a player out of its jaws, but a blow does. They stand on the ground then, in their full height.
     * WHY: DK-7, DK-8.
     * HOW: A player is seized, sneaks for a while and then strikes its head.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_letsAPlayerFightFree(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        TestPlayer player = arena.player("Seized", 0, 0, Z + 8);
        player.hold(Items.IRON_SWORD);
        BossMove grab = DrekiMoves.GRAB;
        arena.after(2, () -> dreki.begin(grab, player));
        arena.after(grab.getHit(0) + 4, () -> {
            arena.expect(player.getVehicle() == dreki, "the player does not hang in its jaws");
            player.setShiftKeyDown(true);
        });
        arena.after(grab.getHit(0) + 5, () -> player.setShiftKeyDown(true));
        arena.after(grab.getHit(0) + 7, () -> {
            arena.expect(player.getVehicle() == dreki, "the player got out of its jaws by sneaking");
            player.setShiftKeyDown(false);
            player.leftClick(part(dreki, Place.HEAD));
            arena.expect(player.getVehicle() == null, "a blow out of its jaws has not freed the player");
        });
        arena.after(grab.getHit(0) + 25, () -> {
            arena.expect(player.getForcedPose() == null && player.getBbHeight() > 1.5F, "the player stays small");
            arena.expect(player.isAlive() && !player.isInWall() && arena.relative(player.position()).y > -0.1D, "the player is stuck at " + arena.relative(player.position()));
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody stays stuck in its jaws when it dies or vanishes, and it stays when a player leaves the game in its jaws.
     * WHY: DK-8.
     * HOW: Three of them seize somebody at the same time. One dies, one vanishes, and the third one's victim leaves the game.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void drekiGrab_leavesNobodyStuck(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove grab = DrekiMoves.GRAB;
        Dreki[] drekis = new Dreki[3];
        LivingEntity[] victims = new LivingEntity[3];
        for (int i = 0; i < 3; i++) {
            int x = -13 + 13 * i;
            drekis[i] = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), x, Z);
            victims[i] = i == 2 ? arena.player("Leaves", x, 0, Z + 7) : arena.dummy(x, 0, Z + 7, 200);
        }
        arena.after(2, () -> {
            for (int i = 0; i < 3; i++) {
                drekis[i].begin(grab, victims[i]);
            }
        });
        arena.after(grab.getHit(1) + 6, () -> {
            for (int i = 0; i < 3; i++) {
                arena.expect(victims[i].getVehicle() == drekis[i], "victim " + i + " does not hang in its jaws");
            }
            drekis[0].hurt(DamageSource.GENERIC, 100000.0F);
            arena.expect(drekis[0].isDeadOrDying(), "it survived");
            arena.expect(victims[0].getVehicle() == null, "a dead one still holds its victim");
            drekis[1].discard();
            arena.expect(victims[1].getVehicle() == null, "one that is gone still holds its victim");
            ((TestPlayer) victims[2]).leave();
        });
        arena.after(grab.getHit(1) + 12, () -> {
            arena.expect(!drekis[2].isRemoved(), "it went out of the world together with the player who left");
            arena.expect(!drekis[2].isVehicle(), "it still holds a player who has left");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- its body

    /**
     * WHAT: One can hit it where one sees it: at its head three blocks ahead of its middle, and at its tail four blocks behind.
     * WHY: DK-2.
     * HOW: A player strikes head and tail. Both must cost it health, and both must be where they belong. On the player's screen the parts must have the same
     * numbers as on the server, or the blow would not get to them.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiBody_canBeHitFromHeadToTail(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        TestPlayer player = arena.player("Hunter", 2, 0, Z + 4);
        player.hold(Items.IRON_SWORD);
        arena.after(3, () -> {
            Vec3 head = arena.relative(part(dreki, Place.SNOUT).position());
            Vec3 tail = arena.relative(part(dreki, Place.FAN).position());
            arena.expect(head.z > Z + 2.7D && head.z < Z + 3.5D && Math.abs(head.x) < 0.6D, "its snout is at " + head);
            arena.expect(tail.z < Z - 3.3D && tail.z > Z - 4.8D, "the end of its tail is at " + tail);
            for (Place place : new Place[]{Place.SNOUT, Place.FAN}) {
                float before = dreki.getHealth();
                dreki.invulnerableTime = 0;
                player.leftClick(part(dreki, place));
                arena.expect(dreki.getHealth() < before, "a blow at " + place + " did not hurt it");
            }
            for (PartEntity<?> part : dreki.getParts()) {
                arena.expect(arena.level().getEntityOrPart(part.getId()) == part, "the game does not find the part with the number " + part.getId());
            }
            ClientCopy<Dreki> screen = ClientCopy.of(player, dreki);
            arena.expect(screen != null, "the player does not see it");
            for (int i = 0; i < dreki.getParts().length; i++) {
                arena.expect(screen.entity().getParts()[i].getId() == dreki.getParts()[i].getId(), "part " + i + " has another number on the player's screen");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Before it breaks out of the ground nobody can aim at it, afterwards everybody can.
     * WHY: DK-13.
     * HOW: A new one introduces itself. Neither its trunk nor any of its parts may be found by whoever looks at it, until it breaks out after 28 ticks.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiIntro_cannotBeAimedAtInTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.passive(DREntityTypes.DREKI.get(), 0, 0, 0);
        arena.everyTick(() -> {
            if (dreki.isDoing(BossMove.INTRO) && dreki.getMoveTick() < Dreki.BREAKS_OUT) {
                arena.expect(!dreki.isPickable() && Arrays.stream(dreki.getParts()).noneMatch(PartEntity::isPickable), "one can aim at it although it is still in the ground");
            }
        });
        arena.when(() -> dreki.isDoing(BossMove.INTRO) && dreki.getMoveTick() > Dreki.BREAKS_OUT, () -> {
            arena.expect(dreki.isPickable() && Arrays.stream(dreki.getParts()).allMatch(PartEntity::isPickable), "nobody can aim at it although it has broken out");
            arena.succeed();
        });
    }

    /**
     * WHAT: Throat and belly are soft: a blow there does more than twice as much as on its hide. While it lies staggered it is soft everywhere.
     * WHY: DK-1.
     * HOW: The same blow of 10 goes to its head, throat and belly, and to its head once more while it is staggered.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiThroat_isSoft(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk attacker = arena.dummy(3, 0, Z + 3, 20);
        arena.after(3, () -> {
            double hide = blow(dreki, attacker, Place.HEAD);
            double throat = blow(dreki, attacker, Place.THROAT);
            double belly = blow(dreki, attacker, Place.BELLY);
            arena.expectNear(hide, 2.0D, 0.1D, "damage of a blow of 10 on its hide");
            arena.expectNear(throat, 4.8D, 0.1D, "damage of a blow of 10 into its throat");
            arena.expectNear(belly, throat, 0.01D, "damage of a blow into its belly");
            dreki.stagger();
            arena.expectNear(blow(dreki, attacker, Place.HEAD), throat, 0.01D, "damage of a blow on its head while it lies there");
            arena.succeed();
        });
    }

    private static double blow(Dreki dreki, LivingEntity attacker, Place place) {
        float before = dreki.getHealth();
        dreki.invulnerableTime = 0;
        part(dreki, place).hurt(DamageSource.mobAttack(attacker), 10.0F);
        return before - dreki.getHealth();
    }

    // ---------------------------------------------------------------- lightning

    /**
     * WHAT: From half of its health on it is charged, and shows that at once with a discharge. Then its tail does 3 more damage and paralyses for a moment.
     * WHY: DK-5, DK-10.
     * HOW: It loses more than half of its health while it has an enemy far away. It must discharge without being told to. Then a husk is struck by its tail.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiCharged_fromHalfOfItsHealth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        dreki.setTarget(arena.dummy(0, 0, 14, 200));
        arena.after(5, () -> {
            arena.expect(!dreki.isCharged() && dreki.getMove() == null, "it is charged from the beginning");
            charged(arena, dreki, () -> arena.expect(dreki.isDoing(DrekiMoves.DISCHARGE.getName()), "its storm does not break loose"));
        });
        arena.after(50, () -> {
            Husk husk = arena.dummy(-0.8, 0, Z + 4, 200);
            dreki.begin(DrekiMoves.TAIL, null);
            arena.after(DrekiMoves.TAIL.getHit(8) + 3, () -> {
                arena.expectNear(200.0D - husk.getHealth(), 15.0D, 0.1D, "damage of its charged tail");
                arena.expect(Zapped.holds(husk), "its charged tail does not paralyse");
            });
            arena.after(DrekiMoves.TAIL.getHit(8) + 20, () -> {
                arena.expect(!Zapped.holds(husk), "its charged tail paralyses for too long");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The discharge costs 20 health within 4.5 blocks all round and throws away from it. No shield helps. In the water it strikes everybody in the water twice as far away.
     * WHY: DK-10, MB-5, MB-6.
     * HOW: One husk stands 4 blocks behind it, one 7 blocks ahead, and a player with a raised shield beside it. Then the same in a pool.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiDischarge_strikesAllRound(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 0, 0);
        Husk near = arena.dummy(0, 0, -3.6, 200);
        Husk far = arena.dummy(0, 0, 7.5, 200);
        TestPlayer player = arena.player("Shielded", 3.5, 0, 0.5);
        player.setHealth(20.0F);
        player.face(dreki.getEyePosition());
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        arena.after(8, () -> dreki.begin(DrekiMoves.DISCHARGE, null));
        arena.after(8 + DrekiMoves.DISCHARGE.getHit(3) + 12, () -> {
            arena.expectNear(200.0D - near.getHealth(), 20.0D, 0.1D, "damage of the discharge");
            arena.expect(arena.relative(near.position()).z < -5.0D, "it threw only to z " + arena.relative(near.position()).z);
            arena.expectNear(far.getHealth(), 200.0D, 0.01D, "health of the husk 7 blocks away");
            arena.expect(player.getHealth() < 5.0F, "a shield helped against the discharge: the player has " + player.getHealth() + " health left");
            near.discard();
            player.leave();
            for (int x = -2; x <= 2; x++) {
                for (int z = -4; z <= 9; z++) {
                    arena.setBlock(x, 0, z, Math.abs(x) == 2 || z == -4 || z == 9 ? Blocks.GLASS : Blocks.WATER);
                }
            }
            dreki.moveTo(arena.at(0, 0, 0));
            far.moveTo(arena.at(0, 0, 7.5));
        });
        arena.after(60, () -> {
            arena.expect(far.isInWater() && dreki.isInWater(), "they are not in the water");
            dreki.begin(DrekiMoves.DISCHARGE, null);
        });
        arena.after(60 + DrekiMoves.DISCHARGE.getHit(3) + 5, () -> {
            arena.expectNear(200.0D - far.getHealth(), 20.0D, 0.1D, "damage of the discharge in the water, 7 blocks away");
            arena.succeed();
        });
    }

    /**
     * WHAT: The ball of lightning flies to where its enemy stood, bursts and costs 9 health. Whoever has stepped aside by then is safe. Nothing of it stays.
     * WHY: DK-9.
     * HOW: One Dreki spits at a husk 10 blocks away. Another one's husk is moved 4 blocks aside as soon as the ball has left.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 100)
    public static void drekiSpit_burstsWhereItsEnemyStood(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki first = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), -9, Z);
        Dreki second = MiniBossTests.still(arena, DREntityTypes.DREKI.get(), 9, Z);
        Husk stays = arena.dummy(-9, 0, Z + 10, 200);
        Husk steps = arena.dummy(9, 0, Z + 10, 200);
        arena.after(1, () -> {
            first.begin(DrekiMoves.SPIT, stays);
            second.begin(DrekiMoves.SPIT, steps);
        });
        arena.after(DrekiMoves.SPIT.getHit(0) + 2, () -> {
            arena.expect(arena.find(DrekiSpark.class).size() == 2, "there are " + arena.find(DrekiSpark.class).size() + " balls of lightning instead of 2");
            steps.moveTo(arena.at(5, 0, Z + 10));
        });
        arena.after(DrekiMoves.SPIT.getHit(0) + 30, () -> {
            arena.expectNear(200.0D - stays.getHealth(), 9.0D, 0.1D, "damage of the ball of lightning");
            arena.expectNear(steps.getHealth(), 200.0D, 0.01D, "health of the husk that stepped aside");
            arena.expect(arena.find(DrekiSpark.class).isEmpty(), "something of the balls is left");
            arena.succeed();
        });
    }

    /**
     * WHAT: From a charged Dreki the ball leaves a net of lightning on the ground: 2 damage every half second within 2.5 blocks, for 3 seconds. One can walk out of it.
     * WHY: DK-9.
     * HOW: A husk stays where the ball has burst, another one comes near only when the net lies there, and a third one stands 4 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiSpit_leavesANetWhenCharged(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        Husk stays = arena.dummy(0, 0, Z + 9, 200);
        Husk away = arena.dummy(4.5, 0, Z + 9, 200);
        charged(arena, dreki, () -> dreki.begin(DrekiMoves.SPIT, stays));
        int burst = 3 + DrekiMoves.SPIT.getHit(0) + 10;
        arena.after(burst + 8, () -> {
            arena.expect(arena.find(DrekiSpark.class).size() == 1 && arena.find(DrekiSpark.class).get(0).getNet() > 2.0F, "there is no net on the ground");
            Vec3 net = arena.relative(arena.find(DrekiSpark.class).get(0).position());
            arena.expectNear(net.y, 0.0D, 0.1D, "how high above the ground the net lies");
            stays.moveTo(arena.at(net.x + 1.5D, 0, net.z));
        });
        arena.after(burst + 75, () -> {
            double lost = 200.0D - stays.getHealth();
            arena.expect(lost >= 9.0D + 8.0D && lost <= 9.0D + 12.0D, "ball and net cost " + lost + " health, promised are 9 and up to 2 every half second");
            arena.expectNear(away.getHealth(), 200.0D, 0.01D, "health of the husk beside the net");
            arena.expect(arena.find(DrekiSpark.class).isEmpty(), "the net still lies there");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- how it hunts

    /**
     * WHAT: It runs when its enemy is far away and walks when it is near, turns no faster than 130 degrees a second, and stops where its jaws reach them.
     * WHY: DK-11, MB-11.
     * HOW: Its enemy stands 24 blocks away, behind it. It may not attack, so that only its way counts.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 400)
    public static void drekiHunt_runsAndThenWalks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 0, -13);
        MiniBossTests.introduced(dreki);
        dreki.setYRot(180.0F);
        dreki.yBodyRot = 180.0F;
        dreki.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 11, 1000);
        dreki.setTarget(husk);
        double[] fastest = new double[2];
        float[] yaw = {180.0F};
        Vec3[] before = {dreki.position()};
        boolean[] ran = new boolean[1];
        arena.everyTick(() -> {
            if (dreki.getMove() == null) {
                fastest[0] = Math.max(fastest[0], dreki.position().distanceTo(before[0]) * 20.0D);
                fastest[1] = Math.max(fastest[1], Math.abs(net.minecraft.util.Mth.wrapDegrees(dreki.getYRot() - yaw[0])));
                ran[0] |= dreki.isRunning();
            }
            before[0] = dreki.position();
            yaw[0] = dreki.getYRot();
        });
        arena.when(() -> dreki.getMove() != null, () -> {
            arena.expect(ran[0], "it did not run although its enemy was far away");
            arena.expectNear(fastest[0], 5.6D, 0.6D, "how fast it runs, in blocks a second");
            arena.expect(fastest[1] <= 6.6D, "it turned by " + fastest[1] + " degrees in a tick");
            arena.succeed();
        });
    }

    /**
     * WHAT: On open ground it goes straight at its enemy, without weaving from block to block: its feet would slide.
     * WHY: DK-11, MB-11.
     * HOW: It already faces its enemy 20 blocks away. Until its first attack it may neither turn by more than three degrees nor leave the line by a tenth of a block.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiHunt_goesStraight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0.3, 0, -12);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        dreki.setYRot(0.0F);
        dreki.setTarget(arena.dummy(0.3, 0, 8, 1000));
        arena.everyTick(() -> {
            if (dreki.getMove() == null) {
                arena.expectNear(arena.relative(dreki.position()).x, 0.3D, 0.1D, "how far it gets off the straight line");
                arena.expectNear(net.minecraft.util.Mth.wrapDegrees(dreki.getYRot()), 0.0D, 3.0D, "how far it turns aside");
            }
        });
        arena.when(() -> dreki.getMove() != null, () -> {
            arena.expect(arena.relative(dreki.position()).z > -9.0D, "it has not moved");
            arena.succeed();
        });
    }

    /**
     * WHAT: Now and then it leaves its enemy alone for a moment and circles round them, then it attacks again.
     * WHY: DK-11.
     * HOW: It fights a husk that endures everything. After at most ten attacks it must keep at least three blocks away for three quarters of a second without attacking, and then go on.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 1400)
    public static void drekiHunt_circlesNowAndThen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 0, -8);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 0, 1000);
        dreki.setTarget(husk);
        int[] quiet = new int[1];
        boolean[] circled = new boolean[1];
        arena.everyTick(() -> {
            boolean keepsAway = dreki.isCircling() && dreki.getMove() == null && dreki.distanceBetweenBodies(husk) > 3.0D && dreki.isRunning();
            quiet[0] = keepsAway ? quiet[0] + 1 : 0;
            circled[0] |= quiet[0] >= 15;
        });
        arena.when(() -> circled[0] && dreki.getMove() != null, arena::succeed);
    }

    /**
     * WHAT: It does not let its enemy alone: also whoever stays close to it and walks round it is attacked again and again.
     * WHY: DK-11.
     * HOW: A husk that endures everything stays about two blocks away from its body, where a sword reaches, and goes round it as fast as a player walks. In 40 seconds it has to begin at
     * least 17 attacks, and may never let three seconds pass without one.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 900)
    public static void dreki_attacksAgainAndAgain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 0, -6);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 0, 100000);
        dreki.setTarget(husk);
        int[] begun = {dreki.getMoveStart()};
        int[] attacks = new int[1];
        int[] pause = new int[2];
        arena.everyTick(() -> {
            if (!husk.isPassenger()) {
                Vec3 out = husk.position().subtract(dreki.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
                double gap = dreki.distanceBetweenBodies(husk);
                Vec3 way = new Vec3(-out.z, 0.0D, out.x).add(out.scale(gap > 2.5D ? -1.5D : gap < 1.5D ? 1.0D : 0.0D));
                Vec3 next = arena.relative(husk.position().add(way.normalize().scale(0.216D)));
                husk.setPos(arena.at(next.x, 0, next.z));
            }
            if (dreki.getMoveStart() != begun[0]) {
                begun[0] = dreki.getMoveStart();
                attacks[0] += dreki.getMoveTick() <= 1 ? 1 : 0; // when it gets up after a leap that missed, it goes on in the middle of the same attack
            }
            pause[0] = dreki.getMove() == null ? pause[0] + 1 : 0;
            pause[1] = Math.max(pause[1], pause[0]);
        });
        arena.after(800, () -> {
            arena.expect(attacks[0] >= 17, "in 40 seconds it attacked only " + attacks[0] + " times, with a pause of " + pause[1] + " ticks");
            arena.expect(pause[1] <= 60, "it let its enemy alone for " + pause[1] + " ticks");
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody can stay behind it for ever, where nothing of it gets to them: after a while it runs off.
     * WHY: DK-5, DK-11.
     * HOW: A husk is put right behind it in every tick, however it turns.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 200)
    public static void drekiHunt_runsFromWhoeverStaysBehindIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 0, 0);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, -3, 1000);
        dreki.setTarget(husk);
        int[] behind = new int[1];
        arena.everyTick(() -> {
            if (!dreki.isRunning()) {
                behind[0]++;
                husk.setPos(dreki.place(-3.0D, 0.0D, 0.0D));
            } else {
                arena.expect(behind[0] >= 20, "it ran off after only " + behind[0] + " ticks");
                arena.succeed();
            }
        });
        arena.after(120, () -> arena.expect(false, "it lets somebody stay behind it for six seconds"));
    }

    /**
     * WHAT: Whoever stands on something it cannot climb is not safe there: it keeps some distance and spits at them.
     * WHY: DK-11.
     * HOW: A husk stands on a pillar four blocks high, right in front of it.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 500)
    public static void drekiHunt_spitsAtWhoeverIsTooHigh(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int y = 0; y < 4; y++) {
            arena.setBlock(0, y, 0, Blocks.STONE);
        }
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 0, -4);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 4, 0, 1000);
        dreki.setTarget(husk);
        arena.everyTick(() -> arena.expect(dreki.getMove() == null || dreki.isDoing(DrekiMoves.SPIT.getName()), "it does " + dreki.getMove() + " although it cannot reach the husk"));
        arena.when(() -> husk.getHealth() < 1000.0F, () -> {
            arena.expectNear(1000.0D - husk.getHealth(), 9.0D, 0.1D, "damage of the ball of lightning");
            arena.succeed();
        });
    }

    /** A Dreki that goes for a husk by itself, both where the test wants them. */
    private static Dreki hunts(Arena arena, double x, double y, double z, Husk husk) {
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), x, y, z);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        dreki.setTarget(husk);
        return dreki;
    }

    private static void fill(Arena arena, int x0, int x1, int y0, int y1, int z0, int z1, Block block) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    arena.setBlock(x, y, z, block);
                }
            }
        }
    }

    /**
     * WHAT: It climbs a slope to its enemy and does not only spit at them because they stand higher.
     * WHY: DK-11.
     * HOW: Broad steps lead up to a husk that stands five blocks higher.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 500)
    public static void drekiHunt_climbsToItsEnemy(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int i = 0; i < 5; i++) {
            fill(arena, -5, 5, i, i, -4 + 2 * i, 16, Blocks.STONE);
        }
        Husk husk = arena.dummy(0, 5, 9, 1000);
        Dreki dreki = hunts(arena, 0, 0, -9, husk);
        arena.when(() -> dreki.distanceBetweenBodies(husk) < 2.5D && arena.relative(dreki.position()).y > 3.5D, arena::succeed);
    }

    /**
     * WHAT: In its own bay there is no safe place: it follows its enemy into the pool, comes ashore again after them, and spits at them when they stand on the rocks.
     * WHY: WP-7, DK-12.
     * HOW: The bay as it stands in the world is put into the arena. Its enemy waits in the deep pool first, then on the shore, then on a rock four blocks high.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 1800)
    public static void drekiDen_isNoRefuge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        // Layer 1 of the bay on the floor, and only as much of it as fits: x and z of the file are 18 larger here, y one larger.
        BlockPos corner = arena.block(-18, -1, -18);
        StructureTemplate bay = arena.level().getStructureManager().getOrCreate(new ResourceLocation("divinerelics", "dreki_den"));
        bay.placeInWorld(arena.level(), corner, corner, new StructurePlaceSettings().setKnownShape(true).setBoundingBox(BoundingBox.fromCorners(arena.block(-18, 0, -18), arena.block(17, 11, 17))),
                arena.level().random, Block.UPDATE_CLIENTS);
        arena.level().removeBlock(arena.block(1, 6, 4), false);
        Vec3 inThePool = arena.at(0, 3.5, 10);
        Vec3 onTheShore = arena.at(-4, 6, -5);
        Vec3 onTheRock = arena.at(-12, 10, -12);
        Husk husk = arena.dummy(0, 3.5, 10, 2000);
        husk.setNoGravity(true);
        Vec3[] place = {inThePool};
        arena.everyTick(() -> husk.setPos(place[0]));
        Dreki dreki = hunts(arena, 1, 6, -2, husk);
        arena.when(() -> dreki.isInWater() && dreki.distanceBetweenBodies(husk) < 2.5D, () -> {
            place[0] = onTheShore;
            arena.when(() -> !dreki.isInWater() && dreki.distanceBetweenBodies(husk) < 3.0D, () -> {
                place[0] = onTheRock;
                float health = husk.getHealth();
                arena.after(100, () -> {
                    float before = husk.getHealth();
                    arena.when(() -> husk.getHealth() < before && before <= health, arena::succeed);
                });
            });
        });
    }

    /**
     * WHAT: Whoever jumps into the water before it is not safe there: it goes in after them.
     * WHY: DK-12.
     * HOW: It stands on the shore, four blocks above the bottom of a pool, and its enemy is down there.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 500)
    public static void drekiHunt_goesIntoTheWater(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        fill(arena, -6, 6, 0, 3, -16, 13, Blocks.STONE);
        fill(arena, -5, 5, 0, 3, -4, 12, Blocks.WATER);
        Husk husk = arena.dummy(0, 0, 6, 1000);
        husk.setNoGravity(true);
        Dreki dreki = hunts(arena, 0, 4, -10, husk);
        arena.everyTick(() -> husk.setPos(arena.at(0, 0, 6)));
        arena.when(() -> arena.relative(dreki.position()).y < 1.8D && dreki.distanceBetweenBodies(husk) < 2.5D, arena::succeed);
    }

    /**
     * WHAT: A hole in the ground is no safe place either: it bites into it.
     * WHY: DK-11.
     * HOW: A husk stands in a hole two blocks deep and one block wide.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 700)
    public static void drekiHunt_bitesIntoAHole(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        fill(arena, -12, 12, 0, 1, -12, 12, Blocks.STONE);
        fill(arena, 0, 0, 0, 1, 0, 0, Blocks.AIR);
        Husk husk = arena.dummy(0, 0, 0, 1000);
        hunts(arena, 0, 2, -7, husk);
        arena.when(() -> husk.getHealth() < 1000.0F, arena::succeed);
    }

    /**
     * WHAT: Also in a small room, where it cannot get away far, it spits at whoever stands too high.
     * WHY: DK-11.
     * HOW: A husk stands on a pillar three blocks high in the middle of a room of nine by nine blocks.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 700)
    public static void drekiHunt_spitsInASmallRoom(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        fill(arena, -5, 5, 0, 5, -5, 5, Blocks.GLASS);
        fill(arena, -4, 4, 0, 5, -4, 4, Blocks.AIR);
        fill(arena, 0, 0, 0, 2, 0, 0, Blocks.STONE);
        Husk husk = arena.dummy(0, 3, 0, 1000);
        hunts(arena, -2.5, 0, -2.5, husk);
        arena.when(() -> husk.getHealth() < 1000.0F, arena::succeed);
    }

    /**
     * WHAT: Whoever stands on a pier above it while it swims is spat at as well.
     * WHY: DK-11, DK-12.
     * HOW: A husk stands on a pillar three blocks above the surface of a pool.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 700)
    public static void drekiHunt_spitsOutOfTheWater(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        fill(arena, -11, 11, 0, 3, -11, 11, Blocks.GLASS);
        fill(arena, -10, 10, 0, 3, -10, 10, Blocks.WATER);
        fill(arena, 0, 0, 0, 6, 0, 0, Blocks.STONE);
        Husk husk = arena.dummy(0, 7, 0, 1000);
        hunts(arena, 0, 2, -6, husk);
        arena.when(() -> husk.getHealth() < 1000.0F, arena::succeed);
    }

    /**
     * WHAT: It swims about as fast as it runs, and follows its enemy under water.
     * WHY: DK-12.
     * HOW: In a pool 5 blocks deep and 30 long its enemy stays at the bottom of the other end.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 300)
    public static void drekiSwims_andDives(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -5; x <= 5; x++) {
            for (int z = -16; z <= 16; z++) {
                for (int y = 0; y < 5; y++) {
                    arena.setBlock(x, y, z, Math.abs(x) == 5 || Math.abs(z) == 16 ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
        Dreki dreki = arena.spawn(DREntityTypes.DREKI.get(), 0, 3, -12);
        MiniBossTests.introduced(dreki);
        dreki.targetSelector.removeAllGoals();
        dreki.setYRot(0.0F);
        Husk husk = arena.dummy(0, 0, 12, 1000);
        husk.setNoGravity(true);
        husk.setAirSupply(100000);
        dreki.setTarget(husk);
        double[] fastest = new double[1];
        Vec3[] before = {dreki.position()};
        arena.everyTick(() -> {
            if (dreki.getMove() == null) {
                fastest[0] = Math.max(fastest[0], dreki.position().subtract(before[0]).horizontalDistance() * 20.0D);
            }
            before[0] = dreki.position();
            husk.setPos(arena.at(0, 0, 12));
        });
        arena.when(() -> husk.getHealth() < 1000.0F || arena.time() > 280, () -> {
            arena.expect(husk.getHealth() < 1000.0F, "it did not get to its enemy: it is at " + arena.relative(dreki.position()));
            arena.expect(fastest[0] > 4.5D && fastest[0] < 6.5D, "it swims " + fastest[0] + " blocks a second");
            arena.expect(arena.relative(dreki.position()).y < 2.5D, "it did not dive: it is at " + arena.relative(dreki.position()));
            arena.succeed();
        });
    }

    /**
     * WHAT: A thrown Leviathan Axe freezes it, wherever it hits.
     * WHY: LA-3, DK-2.
     * HOW: The Dreki looks at a player, who throws the axe at its head, which is a part of its own. The cold belongs to the whole Dreki.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 150)
    public static void dreki_isFrozenByAThrownAxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Dreki dreki = still(arena);
        TestPlayer player = arena.player("Thrower", 0, 0, Z + 14);
        player.hold(DRItems.LEVIATHAN_AXE.get());
        arena.after(5, () -> {
            player.face(part(dreki, Place.HEAD).getBoundingBox().getCenter());
            player.holdRightClickFor(25, () -> arena.when(() -> dreki.getHealth() < dreki.getMaxHealth(), () -> {
                arena.expect(dreki.getTicksFrozen() > 0, "the axe hurt the Dreki at its head but did not freeze it");
                arena.succeed();
            }));
        });
    }

    /**
     * WHAT: Its streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown.
     * WHY: DK-14, MB-16.
     * HOW: See {@link MiniBossTests#streaks}.
     */
    @GameTest(template = Arena.LARGE, batch = "dreki", timeoutTicks = 2400)
    public static void dreki_doesItsStreaks(GameTestHelper helper) {
        MiniBossTests.streaks(helper, DREntityTypes.DREKI.get());
    }
}
