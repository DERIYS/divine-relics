package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossFightGoal;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.PlantedSword;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** The Traveller's attacks and his armour. What he shares with the other mini bosses is in {@link MiniBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class TravellerTests {
    /** He looks south, so his right is west, and he stands here. */
    private static final double HERE = -8.0D;

    private static Traveller traveller(Arena arena) {
        return MiniBossTests.still(arena, DREntityTypes.TRAVELLER.get(), 0, HERE);
    }

    private static double lost(LivingEntity husk) {
        return husk.getMaxHealth() - husk.getHealth();
    }

    /** Lets him do something at a husk so many blocks ahead, and looks at it a second after the blow. */
    private static void attack(GameTestHelper helper, String name, double distance, BiConsumer<Arena, Husk> then) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk husk = arena.dummy(0, 0, HERE + distance, 200);
        BossMove move = traveller.findMove(name);
        arena.after(1, () -> traveller.begin(move, husk));
        arena.after(move.getHit(0) - 1, () -> arena.expectNear(husk.getHealth(), 200.0D, 0.01D, "health of the husk just before the blow"));
        arena.after(move.getHit(0) + 25, () -> then.accept(arena, husk));
    }

    /**
     * WHAT: The wide sweep hurts when the blade comes round, and throws to his right.
     * WHY: TR-2, MB-3, MB-5.
     * HOW: A husk stands 2.5 blocks in front of him. It must be unhurt until the blow, then 19.2 damage and thrown west.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSweep_throwsToHisRight(GameTestHelper helper) {
        attack(helper, "sweep_attack", 2.5D, (arena, husk) -> {
            arena.expectNear(lost(husk), 19.2D, 0.5D, "damage of the wide sweep");
            arena.expect(arena.relative(husk.position()).x < -1.5D, "the wide sweep threw to x " + arena.relative(husk.position()).x + " instead of to his right");
            arena.succeed();
        });
    }

    /**
     * WHAT: The spin goes the other way round and throws to his left.
     * WHY: TR-3, MB-5.
     * HOW: The same with the spin: 14.4 damage, and the husk in front of him must fly east. Whoever stands behind him must fly to his other side, because there the blade goes the other way.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSpin_throwsToHisLeft(GameTestHelper helper) {
        attack(helper, "spin_attack", 2.5D, (arena, husk) -> {
            arena.expectNear(lost(husk), 14.4D, 0.5D, "damage of the spin");
            arena.expect(arena.relative(husk.position()).x > 1.0D, "the spin threw to x " + arena.relative(husk.position()).x + " instead of to his left");
            Traveller traveller = arena.find(Traveller.class).get(0);
            traveller.setYRot(0.0F);
            Husk behind = arena.dummy(0, 0, arena.relative(traveller.position()).z - 2, 200);
            traveller.begin(TravellerMoves.SPIN, null);
            arena.after(TravellerMoves.SPIN.getHit(0) + 25, () -> {
                Vec3 thrown = arena.relative(behind.position()).subtract(arena.relative(traveller.position()));
                arena.expect(thrown.x < -1.0D && thrown.z < -3.5D, "the spin threw whoever stood behind him to " + thrown + " instead of outwards and along the blade");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Right behind him one is safe from the sweep, but not from the spin.
     * WHY: TR-2, TR-3.
     * HOW: A husk stands 2 blocks behind him. The sweep must not hurt it, the spin must.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSpin_reachesBehindHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk behind = arena.dummy(0, 0, HERE - 2, 200);
        traveller.begin(TravellerMoves.SWEEP, null);
        arena.after(TravellerMoves.SWEEP.getDuration() + 2, () -> {
            arena.expectNear(lost(behind), 0.0D, 0.01D, "damage of the sweep right behind him");
            traveller.begin(TravellerMoves.SPIN, null);
            arena.after(TravellerMoves.SPIN.getDuration(), () -> {
                arena.expectNear(lost(behind), 14.4D, 0.5D, "damage of the spin right behind him");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: No shield helps against the sweep, the charge and the planted sword.
     * WHY: TR-2, TR-5, TR-6, MB-6.
     * HOW: He does one after the other at a player who holds up a shield towards him. Each time the player must lose health.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 500)
    public static void travellerRedAttacks_goThroughAShield(GameTestHelper helper) {
        againstAShield(Arena.of(helper), List.of(TravellerMoves.SWEEP, TravellerMoves.CHARGE, TravellerMoves.PLANTED), 0);
    }

    private static void againstAShield(Arena arena, List<BossMove> moves, int number) {
        if (number >= moves.size()) {
            arena.succeed();
            return;
        }
        BossMove move = moves.get(number);
        Traveller traveller = traveller(arena);
        TestPlayer player = arena.player("Shielded" + number, 0, 0, HERE + (move == TravellerMoves.CHARGE ? 6 : 2.5D));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        player.setHealth(200.0F);
        player.face(traveller.getEyePosition());
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        arena.after(8, () -> {
            arena.expect(player.isBlocking(), "the player does not hold up the shield");
            traveller.begin(move, player);
        });
        arena.after(8 + 65, () -> {
            arena.expect(TestPlayer.lost(player, 200.0F) > 10.0F, "behind a shield " + move + " took only " + TestPlayer.lost(player, 200.0F));
            traveller.discard();
            player.leave();
            againstAShield(arena, moves, number + 1);
        });
    }

    /**
     * WHAT: The leaping slam carries him just so far that the sword comes down on his enemy, and throws straight back, never aside.
     * WHY: TR-4, MB-5.
     * HOW: The husk stands 5.3 blocks away, out of reach of the sword without the leap. The sword strikes 2.8 blocks ahead of him, so he must land there.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerSlam_leapsAndThrowsStraightBack(GameTestHelper helper) {
        attack(helper, "slam_attack", 5.3D, (arena, husk) -> {
            Vec3 now = arena.relative(husk.position());
            arena.expectNear(lost(husk), 21.6D, 0.5D, "damage of the leaping slam");
            arena.expect(now.z > HERE + 5.3D + 1.5D, "the slam threw only to z " + now.z);
            arena.expectNear(now.x, 0.0D, 0.4D, "how far aside the slam throws");
            arena.expectNear(arena.relative(arena.find(Traveller.class).get(0).position()).z, HERE + 2.5D, 0.1D, "where he lands");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever stands beside the sword when it splits the ground is hurt by the splinters, and less.
     * WHY: TR-4.
     * HOW: One husk stands where the sword comes down, one 1.8 blocks beside it, one 4 blocks beside it: 21.6, 9.6 and no damage.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void travellerSlam_splintersHurtLess(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk below = arena.dummy(0, 0, HERE + 5, 200);
        Husk beside = arena.dummy(1.8, 0, HERE + 5, 200);
        Husk away = arena.dummy(4, 0, HERE + 5, 200);
        traveller.begin(TravellerMoves.SLAM, below);
        arena.after(TravellerMoves.SLAM.getHit(0) + 5, () -> {
            arena.expectNear(lost(below), 21.6D, 0.5D, "damage below the sword");
            arena.expectNear(lost(beside), 9.6D, 0.5D, "damage of the splinters");
            arena.expectNear(lost(away), 0.0D, 0.01D, "damage 4 blocks beside the sword");
            arena.succeed();
        });
    }

    /**
     * WHAT: A shield stops the leaping slam and its splinters, but cannot be used for a while afterwards.
     * WHY: TR-4, MB-6.
     * HOW: Two players hold up a shield, one where the sword comes down, one beside it. Both must lose nothing, and the first shield must be on its cooldown.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void travellerSlam_forcesAShieldDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        TestPlayer player = arena.player("Shielded", 0, 0, HERE + 4);
        player.face(traveller.getEyePosition());
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        TestPlayer beside = arena.player("Beside", 1.8, 0, HERE + 4);
        beside.face(traveller.getEyePosition());
        beside.hold(Items.SHIELD);
        beside.rightClick(InteractionHand.MAIN_HAND);
        float before = player.getHealth();
        traveller.begin(TravellerMoves.SLAM, player);
        arena.after(TravellerMoves.SLAM.getHit(0) - 2, () -> arena.expect(player.isBlocking(), "the player does not hold up the shield"));
        arena.after(TravellerMoves.SLAM.getHit(0) + 3, () -> {
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost behind the shield");
            arena.expectNear(TestPlayer.lost(beside, before), 0.0D, 0.01D, "health lost to the splinters behind a shield");
            arena.expect(player.getCooldowns().isOnCooldown(Items.SHIELD) && !player.isBlocking(), "the shield can still be used after the slam");
            arena.succeed();
        });
    }

    /**
     * WHAT: Below half his health he follows a slam with up to two more, as long as his enemy is within reach. Above it he slams once.
     * WHY: TR-4.
     * HOW: He slams at a husk that is put back in front of him all the time, first with full health, then with 120 of 260. The slams are counted. The third
     * time the husk is taken far away after the first slam.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 700)
    public static void travellerSlam_threeInARowBelowHalfHealth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        slams(arena, 260.0F, 3.0D, 100, once -> {
            arena.expect(once == 1, "with full health he slammed " + once + " times");
            slams(arena, 120.0F, 3.0D, 240, row -> {
                arena.expect(row == 3, "below half his health he slammed " + row + " times in a row instead of 3");
                slams(arena, 120.0F, 14.0D, 100, away -> {
                    arena.expect(away == 1, "he slammed " + away + " times although his enemy was far away after the first");
                    arena.succeed();
                });
            });
        });
    }

    /** @param ahead so far in front of him the husk is put before he could slam again */
    private static void slams(Arena arena, float health, double ahead, int ticks, java.util.function.IntConsumer then) {
        Traveller traveller = traveller(arena);
        traveller.setHealth(health);
        Husk husk = arena.dummy(0, 0, HERE + 4, 1000);
        List<Integer> starts = new ArrayList<>();
        traveller.begin(TravellerMoves.SLAM, husk);
        for (int i = 1; i < ticks; i++) {
            arena.after(i, () -> {
                if (traveller.getMove() == TravellerMoves.SLAM && !starts.contains(traveller.getMoveStart())) {
                    starts.add(traveller.getMoveStart());
                }
                if (traveller.getMoveTick() == TravellerMoves.SLAM.getFreeFrom() - 5) {
                    husk.moveTo(traveller.place(ahead, 0.0D, 0.0D));
                }
            });
        }
        arena.after(ticks, () -> {
            traveller.discard();
            husk.discard();
            then.accept(starts.size());
        });
    }

    /**
     * WHAT: The charge runs 9.5 blocks straight ahead, strikes everybody on its way once and throws them straight ahead of him. Beside it one is safe.
     * WHY: TR-5, MB-5.
     * HOW: One husk stands 5 blocks ahead, one 9, one 5 blocks ahead but 3 aside. The first two lose 20 health each and fly south, the third loses nothing.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerCharge_strikesOnceOnItsWay(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk near = arena.dummy(0, 0, HERE + 5, 200);
        Husk far = arena.dummy(0.4, 0, HERE + 9, 200);
        Husk aside = arena.dummy(3, 0, HERE + 5, 200);
        traveller.begin(TravellerMoves.CHARGE, far);
        arena.after(14, () -> arena.expectNear(lost(near), 0.0D, 0.01D, "damage before he shoots off"));
        arena.after(17, () -> arena.expectNear(lost(far), 0.0D, 0.01D, "damage to the farther one before he is there"));
        arena.after(60, () -> {
            Vec3 now = arena.relative(traveller.position());
            arena.expectNear(now.z, HERE + 9.5D, 0.1D, "how far south the charge has carried him");
            for (Husk struck : List.of(near, far)) {
                Vec3 place = arena.relative(struck.position());
                arena.expectNear(lost(struck), 24.0D, 0.5D, "damage of the charge");
                arena.expect(place.z > now.z, "he ran through a victim instead of carrying it along: it is at z " + place.z + ", he at " + now.z);
                arena.expectNear(place.x, 0.2D, 0.8D, "how far aside the charge throws");
            }
            arena.expectNear(lost(aside), 0.0D, 0.01D, "damage 3 blocks beside the charge");
            arena.succeed();
        });
    }

    /**
     * WHAT: A wall stops the charge. It breaks nothing and hurts nobody behind it.
     * WHY: TR-5, MB-7.
     * HOW: A wall of dirt, which breaks easily, stands 5 blocks ahead of him, and a husk behind it.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void travellerCharge_isStoppedByAWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, -3, Blocks.DIRT);
            }
        }
        Traveller traveller = traveller(arena);
        Husk behind = arena.dummy(0, 0, -1, 200);
        traveller.begin(TravellerMoves.CHARGE, null);
        arena.after(50, () -> {
            arena.expect(arena.relative(traveller.position()).z < -3.5D, "he ran into the wall as far as z " + arena.relative(traveller.position()).z);
            arena.expect(arena.relative(traveller.position()).z > -5.0D, "he did not even come to the wall, only to z " + arena.relative(traveller.position()).z);
            arena.expectNear(lost(behind), 0.0D, 0.01D, "damage behind the wall");
            for (int x = -3; x <= 3; x++) {
                for (int y = 0; y < 4; y++) {
                    arena.expect(arena.level().getBlockState(arena.block(x, y, -3)).is(Blocks.DIRT), "the charge broke the wall");
                }
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: A small ring creeps out of the ground around the planted sword and hurts a little, then the burst runs out to 7 blocks and hurts a lot. Both
     * strike when they arrive, and the burst throws away from the sword.
     * WHY: TR-6, MB-5.
     * HOW: Husks stand 3, 6 and 9 blocks east of the sword. The first must be hurt by the ring (5) when it gets there, not when it begins, and by the burst
     * (20). The second only by the burst, a little later than that began, and must fly east. The third by nothing.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerPlantedSword_ringAndBurst(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        double sword = HERE + PlantedSword.AHEAD;
        Husk near = arena.dummy(3, 0, sword, 200);
        Husk middle = arena.dummy(6, 0, sword, 200);
        Husk away = arena.dummy(9, 0, sword, 200);
        traveller.begin(TravellerMoves.PLANTED, null);
        int ring = PlantedSword.CREEPING.get(0).start();
        int burst = PlantedSword.BURST.start();
        arena.after(ring + 10, () -> arena.expectNear(lost(near), 0.0D, 0.01D, "damage before the ring has crept to the husk"));
        arena.after(burst - 1, () -> {
            arena.expectNear(lost(near), 6.0D, 0.3D, "damage of the small rings");
            arena.expectNear(lost(middle), 0.0D, 0.01D, "damage of the small rings 6 blocks away");
        });
        arena.after(burst + 3, () -> arena.expectNear(lost(middle), 0.0D, 0.01D, "damage before the burst has reached the husk 6 blocks away"));
        arena.after(burst + 40, () -> {
            arena.expectNear(lost(near), 30.0D, 0.5D, "damage of ring and burst together");
            arena.expectNear(lost(middle), 24.0D, 0.5D, "damage of the burst");
            arena.expect(arena.relative(middle.position()).x > 8.0D, "the burst threw only to x " + arena.relative(middle.position()).x);
            arena.expectNear(lost(away), 0.0D, 0.01D, "damage 9 blocks away");
            arena.succeed();
        });
    }

    /**
     * WHAT: Every one of the three small rings pushes, but only the first hurts.
     * WHY: TR-6.
     * HOW: A husk stands 1.5 blocks from the sword, so that all three get to it before the burst. It must lose 5 health and be pushed farther than one of
     * them pushes.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void travellerPlantedSword_everyRingPushes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk husk = arena.dummy(1.5, 0, HERE + PlantedSword.AHEAD, 200);
        traveller.begin(TravellerMoves.PLANTED, null);
        arena.after(PlantedSword.BURST.start() - 1, () -> {
            arena.expectNear(lost(husk), 6.0D, 0.3D, "damage of the three small rings");
            arena.expect(arena.relative(husk.position()).x > 1.5D + 1.2D, "the rings pushed the husk only to x " + arena.relative(husk.position()).x);
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever jumps over the rings and the burst is not hurt, and neither is anybody high above them.
     * WHY: TR-6, MB-7.
     * HOW: One husk stands on the ground 3 blocks from the sword, another one hangs in the air as high as in the middle of a jump, a third one stands on a
     * pillar 2 blocks high. Only the first is hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerPlantedSword_canBeJumpedOver(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk stands = arena.dummy(3, 0, HERE + PlantedSword.AHEAD, 200);
        Husk jumps = arena.dummy(-3, 0.7, HERE + PlantedSword.AHEAD, 200);
        jumps.setNoGravity(true);
        arena.setBlock(0, 0, -4, Blocks.STONE);
        arena.setBlock(0, 1, -4, Blocks.STONE);
        Husk above = arena.dummy(0, 2, -4, 200);
        traveller.begin(TravellerMoves.PLANTED, null);
        arena.after(PlantedSword.BURST.start() + 20, () -> {
            arena.expect(lost(stands) > 20.0D, "who stood on the ground lost only " + lost(stands));
            arena.expectNear(lost(jumps), 0.0D, 0.01D, "damage to the one in the air");
            arena.expectNear(lost(above), 0.0D, 0.01D, "damage to the one on the pillar");
            arena.succeed();
        });
    }

    /**
     * WHAT: As long as his sword is in the ground nothing moves him, and he takes exactly twice the damage.
     * WHY: TR-7.
     * HOW: A husk strikes him with 10 before he plants the sword, soon after, and just before he pulls it out again. Each time he hangs on to it he is pushed
     * hard as well. The armor may not make more than twice of it: it holds off less of a larger blow.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 200)
    public static void travellerPlantedSword_makesHimWeakButUnmovable(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk husk = arena.dummy(0, 0, HERE + 12, 200);
        float once = strike(traveller, husk);
        arena.expectNear(once, CombatRules.getDamageAfterAbsorb(10.0F, 24.0F, 0.0F), 0.01D, "damage before he plants his sword");
        arena.after(12, () -> {
            traveller.begin(TravellerMoves.PLANTED, null);
            Vec3 place = traveller.position();
            for (int tick : new int[]{25, 66}) {
                arena.after(tick, () -> {
                    arena.expectNear(strike(traveller, husk), 2.0D * once, 0.01D, "damage while his sword is in the ground, " + tick + " ticks into the movement");
                    traveller.push(3.0D, 0.2D, 0.0D);
                });
            }
            arena.after(67, () -> {
                arena.expect(traveller.getMove() == TravellerMoves.PLANTED, "he is no longer planting his sword");
                arena.expectNear(traveller.position().subtract(place).horizontalDistance(), 0.0D, 0.01D, "how far he was pushed away from his sword");
                arena.succeed();
            });
        });
    }

    private static float strike(Traveller traveller, Husk husk) {
        float before = traveller.getHealth();
        traveller.hurt(DamageSource.mobAttack(husk), 10.0F);
        return before - traveller.getHealth();
    }

    /**
     * WHAT: He has 260 health, and neither a blow nor somebody who runs into him pushes him back.
     * WHY: TR-1.
     * HOW: He gets a push that throws a husk several blocks, right against him.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void traveller_standsLikeARock(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk husk = arena.dummy(6, 0, HERE, 100);
        arena.expectNear(traveller.getMaxHealth(), 260.0D, 0.01D, "his health");
        Vec3 his = traveller.position();
        Vec3 its = husk.position();
        traveller.knockback(2.0D, 1.0D, 0.0D);
        husk.knockback(2.0D, 1.0D, 0.0D);
        arena.after(20, () -> {
            arena.expect(husk.position().distanceTo(its) > 2.0D, "the push does not even move a husk");
            arena.expectNear(traveller.position().subtract(his).horizontalDistance(), 0.0D, 0.01D, "how far he was pushed back");
            arena.succeed();
        });
    }

    /**
     * WHAT: At two thirds and at one third of his health a part of his armour breaks off. He staggers each time and is easier to hurt afterwards. Everybody
     * who looks at him sees it, also after his part of the world was loaded again.
     * WHY: TR-1, TR-8, MB-9.
     * HOW: He loses health in two big blows. After each the armor, the stagger and the copy on a player's screen are looked at. Then he is saved and loaded.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 300)
    public static void travellerArmor_breaksOffInTwoSteps(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        TestPlayer viewer = arena.player("Viewer", 8, 0, 0);
        arena.expect(traveller.getArmorValue() == 24 && traveller.getBroken() == 0, "his armor is " + traveller.getArmorValue() + " at first instead of 24");
        arena.when(() -> ClientCopy.of(viewer, traveller) != null, () -> {
            ClientCopy<Traveller> screen = ClientCopy.of(viewer, traveller);
            traveller.hurt(DamageSource.GENERIC, 100.0F);
            broken(arena, traveller, 1, 18);
            arena.after(TravellerMoves.STAGGER.getDuration() + 5, () -> {
                arena.expect(!traveller.isDoing(BossMove.STAGGER), "he still staggers");
                screen.tick();
                arena.expect(screen.entity().getBroken() == 1, "a player sees " + screen.entity().getBroken() + " broken pieces instead of 1");
                traveller.hurt(DamageSource.GENERIC, 80.0F);
                broken(arena, traveller, 2, 12);
                arena.after(5, () -> {
                    screen.tick();
                    arena.expect(screen.entity().getBroken() == 2, "a player sees " + screen.entity().getBroken() + " broken pieces instead of 2");
                    CompoundTag saved = traveller.saveWithoutId(new CompoundTag());
                    Traveller loaded = DREntityTypes.TRAVELLER.get().create(arena.level());
                    loaded.load(saved);
                    arena.expect(loaded.getBroken() == 2 && loaded.getArmorValue() == 12, "after loading " + loaded.getBroken() + " pieces are broken and his armor is " + loaded.getArmorValue());
                    arena.succeed();
                });
            });
        });
    }

    private static void broken(Arena arena, Traveller traveller, int pieces, int armor) {
        arena.expect(traveller.isDoing(BossMove.STAGGER), "he does not stagger when his armour breaks");
        arena.expect(traveller.getBroken() == pieces, traveller.getBroken() + " pieces are broken instead of " + pieces);
        arena.expect(traveller.getArmorValue() == armor, "his armor is " + traveller.getArmorValue() + " instead of " + armor);
    }

    /**
     * WHAT: From behind his armor counts only 12.
     * WHY: TR-1.
     * HOW: The same blow from a husk in front of him and from one behind him.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 100)
    public static void travellerArmor_isWeakFromBehind(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = traveller(arena);
        Husk front = arena.dummy(0, 0, HERE + 2, 100);
        Husk behind = arena.dummy(0, 0, HERE - 2, 100);
        float full = traveller.getHealth();
        traveller.hurt(DamageSource.mobAttack(front), 20.0F);
        arena.expectNear(full - traveller.getHealth(), CombatRules.getDamageAfterAbsorb(20.0F, 24.0F, 0.0F), 0.01D, "damage from the front");
        arena.after(25, () -> {
            float before = traveller.getHealth();
            traveller.hurt(DamageSource.mobAttack(behind), 20.0F);
            arena.expectNear(before - traveller.getHealth(), CombatRules.getDamageAfterAbsorb(20.0F, 12.0F, 0.0F), 0.01D, "damage from behind");
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody is safe behind him for long.
     * WHY: TR-3.
     * HOW: He fights a husk that is put right behind his back again in every tick, better than any player could do it. In ten seconds he must strike it at least
     * twice.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 300)
    public static void traveller_strikesWhoeverStaysBehindHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = arena.spawn(DREntityTypes.TRAVELLER.get(), 0, 0, 0);
        MiniBossTests.introduced(traveller);
        traveller.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, -1.8, 1000);
        traveller.setTarget(husk);
        for (int i = 1; i < 200; i++) {
            arena.after(i, () -> husk.moveTo(traveller.position().subtract(Vec3.directionFromRotation(0.0F, traveller.yBodyRot).scale(1.8D))));
        }
        arena.after(200, () -> {
            arena.expect(lost(husk) >= 28.0D, "in ten seconds right behind him the husk lost only " + lost(husk));
            arena.succeed();
        });
    }

    /**
     * WHAT: After a row of slams there are two seconds in which one can strike back.
     * WHY: TR-4.
     * HOW: With 120 of 260 health he slams three times at a husk that is put back in front of him, and goes on fighting it. From the blow of the last slam
     * until he begins anything else, at least 40 ticks must pass.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 500)
    public static void travellerSlam_leavesTimeToStrikeBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Traveller traveller = arena.spawn(DREntityTypes.TRAVELLER.get(), 0, 0, HERE);
        MiniBossTests.introduced(traveller);
        traveller.targetSelector.removeAllGoals();
        traveller.setHealth(120.0F);
        Husk husk = arena.dummy(0, 0, HERE + 3, 1000);
        traveller.setTarget(husk);
        traveller.begin(TravellerMoves.SLAM, husk);
        List<Integer> starts = new ArrayList<>();
        arena.everyTick(() -> {
            husk.moveTo(traveller.place(3.0D, 0.0D, 0.0D));
            if (traveller.getMove() == null || starts.contains(traveller.getMoveStart())) {
                return;
            }
            starts.add(traveller.getMoveStart());
            if (starts.size() == 4) {
                int pause = starts.get(3) - starts.get(2) - TravellerMoves.SLAM.getHit(0);
                arena.expect(pause >= 40, "only " + pause + " ticks after the last slam he began " + traveller.getMove());
                arena.succeed();
            }
        });
    }

    /**
     * WHAT: By itself he spins only against somebody beside or behind him, and uses everything else only against somebody in front of him. The charge is for those far
     * away.
     * WHY: TR-3, TR-5.
     * HOW: He is ready for one attack only, all others are on a long pause. A husk stands where this attack is meant for, then where it is not: the first time
     * he must begin it at once, the second time not within a second and a half.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 500)
    public static void traveller_choosesByWhereHisEnemyIs(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        choices(arena, List.of(new Choice(TravellerMoves.SPIN, -1.6D, true), new Choice(TravellerMoves.SPIN, 1.6D, false), new Choice(TravellerMoves.SWEEP, 1.6D, true),
                new Choice(TravellerMoves.SWEEP, -1.6D, false), new Choice(TravellerMoves.CHARGE, 9.0D, true), new Choice(TravellerMoves.CHARGE, 4.0D, false)), 0);
    }

    private record Choice(BossMove move, double ahead, boolean fits) {
    }

    private static void choices(Arena arena, List<Choice> all, int number) {
        if (number >= all.size()) {
            arena.succeed();
            return;
        }
        Choice choice = all.get(number);
        Traveller traveller = arena.spawn(DREntityTypes.TRAVELLER.get(), 0, 0, HERE);
        CompoundTag tag = traveller.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putIntArray("Pauses", TravellerMoves.ALL.stream().mapToInt(move -> move == choice.move ? 0 : 400).toArray());
        traveller.load(tag);
        traveller.goalSelector.getAvailableGoals().removeIf(goal -> !(goal.getGoal() instanceof BossFightGoal));
        traveller.targetSelector.removeAllGoals();
        traveller.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        traveller.setYRot(0.0F);
        traveller.yBodyRot = 0.0F;
        Husk husk = arena.dummy(0, 0, HERE + choice.ahead, 200);
        traveller.setTarget(husk);
        boolean[] began = new boolean[1];
        for (int i = 1; i < 30; i++) {
            arena.after(i, () -> {
                began[0] |= traveller.getMove() == choice.move;
                traveller.yHeadRot = 0.0F; // he does not turn after it
                traveller.yBodyRot = 0.0F;
            });
        }
        arena.after(30, () -> {
            arena.expect(began[0] == choice.fits, "against somebody " + choice.ahead + " blocks ahead of him he " + (began[0] ? "began " : "did not begin ") + choice.move);
            traveller.discard();
            husk.discard();
            choices(arena, all, number + 1);
        });
    }

    /**
     * WHAT: His streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown.
     * WHY: TR-9, MB-16.
     * HOW: See {@link MiniBossTests#streaks}.
     */
    @GameTest(template = Arena.LARGE, batch = "traveller", timeoutTicks = 2400)
    public static void traveller_doesHisStreaks(GameTestHelper helper) {
        MiniBossTests.streaks(helper, DREntityTypes.TRAVELLER.get());
    }
}
