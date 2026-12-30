package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.core.networking.packets.SpearStrikeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.StuckSpearsS2CPacket;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The Draupnir Spear: throwing copies of it, at most five at a time, blowing them up with shift + right-click, spears that
 * stick in creatures and blocks, the lunge of its melee strikes, its speed, and that nobody can steal it (promises DS-1 to
 * DS-10), and that everybody sees the blow on the ground (DS-13).
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class DraupnirSpearTests {
    private static final String BATCH = "draupnirSpear";
    /**
     * The spear needs 8 ticks of charging. With 12, a throw never fails in tests about something else, and two spears in a row
     * are far enough apart for both to hurt the same target (Minecraft protects it for 10 ticks after a hit).
     */
    private static final int CHARGED = 12;

    // ---------------------------------------------------------------- throwing

    /**
     * WHAT: Throwing the spear does not use it up; one spear after another can be thrown.
     * WHY: DS-1 (Guide).
     * HOW: A player throws three times at the floor. After each throw one more spear must be out there, and the player must still
     * hold exactly one.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_replicatesWhenThrown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        for (int i = 1; i <= 3; i++) {
            int expected = i;
            arena.after(20 * i, () -> {
                wielder.face(arena.at(0, 0, 3));
                wielder.holdRightClickFor(CHARGED, () -> arena.after(3, () -> {
                    arena.expect(thrownSpears(arena).size() == expected, "After " + expected + " throws there should be " + expected + " thrown spears, but there are " + thrownSpears(arena).size());
                    arena.expect(spearsOwnedBy(wielder) == 1 && wielder.getMainHandItem().is(spear()), "The spear should still be in the hand, exactly once, but the player has " + spearsOwnedBy(wielder));
                    if (expected == 3) {
                        arena.succeed();
                    }
                }));
            });
        }
    }

    /**
     * WHAT: There are never more than 5 thrown spears of one player at a time.
     * WHY: DS-2 (Guide, Setting).
     * HOW: A player tries to throw 8 spears into the floor. The largest number seen at any moment must be exactly 5.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void draupnirSpear_neverMoreThanFiveInTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        int[] most = new int[1];
        arena.everyTick(() -> most[0] = Math.max(most[0], thrownSpears(arena).size()));
        throwSpears(arena, wielder, arena.at(0, 0, 3), 8, () -> arena.after(10, () -> {
            arena.expect(most[0] == 5, "Of 8 throws at most 5 spears should be out at the same time (and 5 should be possible), but there were " + most[0]);
            arena.succeed();
        }));
    }

    /**
     * WHAT: Spears that stick in a creature count towards the 5 as well.
     * WHY: DS-2, DS-9 (Guide, Changes).
     * HOW: A player tries to throw 8 spears at a husk with a lot of health. The spears in the husk (as told to the player's client)
     * plus those lying around must never be more than 5, and must reach 5.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void draupnirSpear_neverMoreThanFiveInACreature(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        Husk husk = steadyDummy(arena, 0, 3, 1000);
        int[] most = new int[1];
        arena.everyTick(() -> most[0] = Math.max(most[0], Math.max(0, stuckSpears(wielder, husk)) + thrownSpears(arena).size()));
        throwSpears(arena, wielder, husk.position().add(0, 1, 0), 8, () -> arena.after(10, () -> {
            arena.expect(most[0] == 5, "Of 8 throws at most 5 spears should be out at the same time (and 5 should be possible), but there were " + most[0]);
            arena.succeed();
        }));
    }

    /**
     * WHAT: The spear can only be thrown after charging it for 8 ticks.
     * WHY: DS-8 (Setting).
     * HOW: One player lets go after 7 ticks: nothing may be thrown. Another one lets go after 8 ticks: a spear must fly.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_needsEightTicksOfCharging(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hasty = wielder(arena, -3, -4);
        TestPlayer patient = wielder(arena, 3, -4);
        arena.after(5, () -> {
            hasty.holdRightClickFor(7, () -> { });
            patient.holdRightClickFor(8, () -> { });
        });
        arena.after(16, () -> {
            List<ThrownDraupnirSpear> spears = thrownSpears(arena);
            arena.expect(spears.stream().noneMatch(spear -> arena.relative(spear.position()).x < 0), "After only 7 ticks of charging nothing should be thrown");
            arena.expect(spears.stream().anyMatch(spear -> arena.relative(spear.position()).x > 0), "After 8 ticks of charging a spear should be thrown");
            arena.succeed();
        });
    }

    /**
     * WHAT: A thrown spear deals 8 damage.
     * WHY: DS-8 (Setting).
     * HOW: A player throws one spear at a husk without armor 8 blocks away. A second husk three blocks beside it must not be hurt.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_thrownDeals8Damage(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        Husk victim = arena.dummy(0, 0, 3, 100);
        Husk bystander = arena.dummy(3, 0, 3, 100);
        throwSpears(arena, wielder, victim.position().add(0, 1, 0), 1, () -> arena.after(20, () -> {
            arena.expectNear(100 - victim.getHealth(), 8, 0.5, "Damage of the thrown spear");
            arena.expect(bystander.getHealth() == 100, "The husk beside the target should not be hurt");
            arena.succeed();
        }));
    }

    // ---------------------------------------------------------------- detonating

    /**
     * WHAT: Shift + right-click blows up a spear in the ground. The blast deals 9 damage and hurts every enemy within 4 blocks, mobs
     * and players alike. Before, the spear does nothing.
     * WHY: DS-3 (Guide, Setting).
     * HOW: One spear is thrown into the floor. Husks are put right beside it, 2 blocks, 3.5 blocks and 5 blocks away, another player 2
     * blocks away. The one beside it must lose 9 health (give or take half a point), the one 5 blocks away none. Nobody tells the
     * player whether the damage gets smaller with the distance, so the others only have to be hurt, but not by more than 9.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void draupnirSpear_blastHurtsEverybodyWithinFourBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        throwSpears(arena, wielder, arena.at(0, 0, 2), 1, () -> arena.after(10, () -> {
            Vec3 spear = placeOfTheOnlySpear(arena);
            Husk beside = arena.dummy(spear.x + 0.6, 0, spear.z, 100);
            Husk near = arena.dummy(spear.x - 2, 0, spear.z, 100);
            Husk edge = arena.dummy(spear.x + 3.5, 0, spear.z, 100);
            Husk far = arena.dummy(spear.x - 5, 0, spear.z, 100);
            TestPlayer enemy = arena.player("enemy", spear.x, 0, spear.z + 2);
            arena.after(20, () -> {
                arena.expect(beside.getHealth() == 100 && near.getHealth() == 100 && edge.getHealth() == 100 && enemy.getHealth() == 20, "A spear in the ground should not hurt anybody before it is detonated");
                detonate(arena, wielder);
            });
            arena.after(50, () -> {
                arena.expect(thrownSpears(arena).isEmpty(), "The spear should be gone after the detonation");
                arena.expectNear(100 - beside.getHealth(), 9, 0.5, "Blast damage right beside the spear");
                expectBlastDamage(arena, 100 - near.getHealth(), "the husk 2 blocks away");
                expectBlastDamage(arena, 100 - edge.getHealth(), "the husk 3.5 blocks away");
                expectBlastDamage(arena, 20 - enemy.getHealth(), "the player 2 blocks away");
                arena.expect(far.getHealth() == 100, "5 blocks away the blast should not hurt, but it did: " + (100 - far.getHealth()));
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: The blast does not reach further than 4 blocks, in no direction.
     * WHY: DS-3 (Setting: "Radius of the explosion", 4 blocks).
     * HOW: One spear is thrown into the floor. One husk is put 5 blocks to the east, one 5 blocks to the south-west (3.6 west and 3.6
     * south), one 2 blocks away. Only the last one may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void draupnirSpear_blastDoesNotReachFiveBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        throwSpears(arena, wielder, arena.at(0, 0, 2), 1, () -> arena.after(10, () -> {
            Vec3 spear = placeOfTheOnlySpear(arena);
            Husk straight = arena.dummy(spear.x + 5, 0, spear.z, 100);
            Husk diagonal = arena.dummy(spear.x - 3.6, 0, spear.z + 3.6, 100);
            Husk near = arena.dummy(spear.x, 0, spear.z + 2, 100);
            arena.after(5, () -> detonate(arena, wielder));
            arena.after(35, () -> {
                arena.expect(near.getHealth() < 100, "Set-up: the husk 2 blocks away should be hurt");
                arena.expect(straight.getHealth() == 100, "The husk 5 blocks to the east should not be hurt, but lost " + (100 - straight.getHealth()));
                arena.expect(diagonal.getHealth() == 100, "The husk 5 blocks to the south-west should not be hurt, but lost " + (100 - diagonal.getHealth()));
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Every spear has its own blast: three spears beside an enemy hurt it three times.
     * WHY: DS-3 (Guide: "each spear can be detonated").
     * HOW: Three spears are thrown into the floor next to a husk that cannot be pushed, and are detonated together. The test counts how
     * often the husk loses health; three equal blows are expected.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void draupnirSpear_everyBlastCounts(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        Husk victim = steadyDummy(arena, 1.5, 3, 100);
        List<Float> blows = new ArrayList<>();
        float[] health = {100};
        arena.everyTick(() -> {
            if (victim.getHealth() < health[0]) {
                blows.add(health[0] - victim.getHealth());
                health[0] = victim.getHealth();
            }
        });
        throwSpears(arena, wielder, arena.at(0, 0, 3), 3, () -> arena.after(10, () -> {
            arena.expect(thrownSpears(arena).size() == 3 && blows.isEmpty(), "Set-up: three spears should stick in the floor and nobody should be hurt yet");
            detonate(arena, wielder);
            arena.after(60, () -> {
                arena.expect(blows.size() == 3, "Three spears should hurt the husk three times, but the blows were " + blows);
                arena.expectNear(blows.get(1), blows.get(0), 0.5, "Damage of the second blast compared with the first one");
                arena.expectNear(blows.get(2), blows.get(0), 0.5, "Damage of the third blast compared with the first one");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: The blasts hurt neither the wielder nor any blocks.
     * WHY: DS-10 (Guide: a blast of wind).
     * HOW: Glass, dirt and a flower stand around the spear; the wielder and a husk are 2 blocks from it. After the blast only the husk
     * may be hurt, and all blocks must be there.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_blastSparesWielderAndBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, 0);
        Husk victim = arena.dummy(2, 0, 2, 100);
        arena.setBlock(-1, 0, 2, Blocks.GLASS);
        arena.setBlock(0, 0, 3, Blocks.DIRT);
        arena.setBlock(0, 1, 3, Blocks.POPPY);
        BlockState floor = arena.level().getBlockState(arena.block(0, -1, 2));
        throwSpears(arena, wielder, arena.at(0, 0, 2), 1, () -> arena.after(10, () -> {
            arena.expect(thrownSpears(arena).size() == 1, "Set-up: the spear should stick in the floor");
            detonate(arena, wielder);
            arena.after(40, () -> {
                arena.expect(victim.getHealth() < 100, "The husk 2 blocks from the spear should be hurt");
                arena.expect(wielder.getHealth() == 20, "The blast should not hurt the wielder, but health is " + wielder.getHealth());
                arena.expect(arena.level().getBlockState(arena.block(-1, 0, 2)).is(Blocks.GLASS) && arena.level().getBlockState(arena.block(0, 0, 3)).is(Blocks.DIRT)
                        && arena.level().getBlockState(arena.block(0, 1, 3)).is(Blocks.POPPY) && arena.level().getBlockState(arena.block(0, -1, 2)) == floor, "The blast should not break any blocks");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: After detonating, five new spears can be thrown.
     * WHY: DS-4 (Guide).
     * HOW: A player throws five spears, detonates them, waits until the item is not shown as "cooling down" any more and throws five
     * again.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 800)
    public static void draupnirSpear_canBeThrownAgainAfterDetonating(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        fiveThenDetonateThenFive(arena, wielder, arena.at(0, 0, 3), () -> { });
    }

    /**
     * WHAT: Detonating wears the spear out for a while: two seconds for every spear, and two more. After five spears that is twelve seconds.
     * WHY: DS-11 (Decision).
     * HOW: A player throws five spears and detonates them, another one throws one. The time until each may use the spear again is measured.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 800)
    public static void draupnirSpear_needsARestAfterDetonating(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] rested = {0};
        for (int spears : new int[]{1, 5}) {
            int side = spears == 1 ? -10 : 10;
            TestPlayer wielder = wielder(arena, side, -5);
            throwSpears(arena, wielder, arena.at(side, 0, 3), spears, () -> arena.after(5, () -> {
                detonate(arena, wielder);
                arena.after(1, () -> arena.when(() -> wielder.getCooldowns().isOnCooldown(spear()), () -> {
                    int start = arena.time();
                    arena.when(() -> !wielder.getCooldowns().isOnCooldown(spear()), () -> {
                        arena.expectNear(arena.time() - start, 40 * (spears + 1), 3, "Ticks of rest after " + spears + " spear(s)");
                        if (++rested[0] == 2) {
                            arena.succeed();
                        }
                    });
                }));
            }));
        }
    }

    /**
     * WHAT: Everybody nearby sees how the wielder strikes the ground to detonate, and the first spear explodes 10 ticks after the click.
     * WHY: DS-13 (Decision).
     * HOW: A player throws a spear, hits the air and detonates. The test reads what the clients of the wielder, of an onlooker and of somebody
     * 200 blocks away were told: the onlooker about exactly one blow, by the wielder and at the moment of the click, the others about none.
     * The wielder's own game does it by itself. Then it measures when the spear explodes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void draupnirSpear_everybodySeesTheBlowOnTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        TestPlayer onlooker = arena.player("onlooker", 6, 0, -6);
        TestPlayer traveller = arena.player("traveller", 0, 30, -200);
        traveller.setNoGravity(true); // hovers far away
        throwSpears(arena, wielder, arena.at(0, 0, 3), 1, () -> arena.after(10, () -> {
            wielder.swing(InteractionHand.MAIN_HAND);
            arena.expect(strikesOf(wielder, onlooker).isEmpty(), "Neither a throw nor a hit is a blow on the ground");
            wielder.setShiftKeyDown(true);
            arena.after(2, () -> {
                wielder.rightClick();
                int click = arena.time();
                wielder.release();
                wielder.setShiftKeyDown(false);
                List<SpearStrikeS2CPacket> seen = strikesOf(wielder, onlooker);
                arena.expect(seen.size() == 1 && seen.get(0).playerId() == wielder.getId(), "The onlooker should see one blow by the wielder at the moment of the click, but was told about " + seen.size());
                arena.expect(strikesOf(wielder, wielder).isEmpty(), "The wielder's own game strikes by itself and should not be told, or it would do it twice");
                arena.expect(strikesOf(wielder, traveller).isEmpty(), "Nobody 200 blocks away needs to know");
                arena.when(() -> thrownSpears(arena).isEmpty(), () -> {
                    arena.expectNear(arena.time() - click, 10, 0, "Ticks from the click to the first explosion");
                    arena.succeed();
                });
            });
        }));
    }

    /** What {@code viewer} was told of this player's blows on the ground. One also hears of those in the arena next door. */
    private static List<SpearStrikeS2CPacket> strikesOf(TestPlayer wielder, TestPlayer viewer) {
        return viewer.messages(SpearStrikeS2CPacket.class).stream().filter(strike -> strike.playerId() == wielder.getId()).toList();
    }

    /**
     * WHAT: The spear also works again when the creature with the spears in it has died.
     * WHY: DS-4 (Guide).
     * HOW: Five spears are thrown into a husk, which then dies. The player detonates, waits for the cooldown and must be able to throw
     * five new spears.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 800)
    public static void draupnirSpear_canBeThrownAgainAfterItsVictimDied(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        Husk victim = steadyDummy(arena, 0, 3, 1000);
        fiveThenDetonateThenFive(arena, wielder, victim.position().add(0, 1, 0), () -> {
            arena.expect(stuckSpears(wielder, victim) == 5, "Set-up: five spears should stick in the husk, but there are " + stuckSpears(wielder, victim));
            victim.kill();
        });
    }

    private static void fiveThenDetonateThenFive(Arena arena, TestPlayer wielder, Vec3 target, Runnable beforeDetonating) {
        throwSpears(arena, wielder, target, 5, () -> arena.after(5, () -> {
            beforeDetonating.run();
            arena.after(30, () -> {
                detonate(arena, wielder);
                arena.after(40, () -> arena.when(() -> !wielder.getCooldowns().isOnCooldown(spear()), () -> {
                    arena.expect(thrownSpears(arena).isEmpty(), "All spears should be gone after the detonation, but " + thrownSpears(arena).size() + " are left");
                    throwSpears(arena, wielder, arena.at(0, 0, 3), 5, () -> arena.after(5, () -> {
                        arena.expect(thrownSpears(arena).size() == 5, "Five new spears should be possible after the detonation, but there are " + thrownSpears(arena).size());
                        arena.succeed();
                    }));
                }));
            });
        }));
    }

    // ---------------------------------------------------------------- stuck spears

    /**
     * WHAT: A spear sticks in the creature it hits, goes along with it and explodes wherever the creature is then.
     * WHY: DS-9, DS-3 (Changes, Guide).
     * HOW: A spear is thrown into a husk, then the husk is moved 10 blocks away. One husk waits at the old place, another one at the
     * new place. After the detonation the carrier and the husk at the new place must be hurt, the one at the old place must not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void draupnirSpear_explodesInTheCreatureThatCarriesIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -6);
        Husk carrier = arena.dummy(0, 0, 2, 100);
        Husk oldPlace = arena.dummy(-2, 0, 2, 100);
        Husk newPlace = arena.dummy(12, 0, 2, 100);
        throwSpears(arena, wielder, carrier.position().add(0, 1, 0), 1, () -> arena.after(10, () -> {
            float before = carrier.getHealth();
            arena.expect(before < 100, "Set-up: the spear should have hit the husk");
            Vec3 there = arena.at(10, 0, 2);
            carrier.teleportTo(there.x, there.y, there.z);
            arena.after(15, () -> {
                detonate(arena, wielder);
                arena.after(30, () -> {
                    arena.expectNear(before - carrier.getHealth(), 9, 0.5, "Blast damage for the creature with the spear in it");
                    expectBlastDamage(arena, 100 - newPlace.getHealth(), "the husk beside it");
                    arena.expect(oldPlace.getHealth() == 100, "Nothing should explode where the creature was hit, but the husk there lost " + (100 - oldPlace.getHealth()));
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Everybody nearby sees the spears that stick in a creature, also players who join or arrive later. After the detonation
     * nobody sees them any more.
     * WHY: DS-9 (Changes).
     * HOW: Two spears are thrown into a husk. The wielder and an onlooker are there from the start, a third player joins the game later,
     * a fourth one comes from 200 blocks away. The test reads what the game told each player's client about the husk: two
     * spears, and none after the detonation. About an unhurt husk nobody may be told anything like that.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void draupnirSpear_everybodySeesSpearsInACreature(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -6);
        TestPlayer onlooker = arena.player("onlooker", 8, 0, -6);
        TestPlayer traveller = arena.player("traveller", 0, 30, -200);
        traveller.setNoGravity(true); // hovers far away
        Husk victim = steadyDummy(arena, 0, 2, 200);
        Husk unhurt = arena.dummy(6, 0, 2, 200);
        throwSpears(arena, wielder, victim.position().add(0, 1, 0), 2, () -> arena.after(10, () -> {
            arena.expect(stuckSpears(wielder, victim) == 2, "The wielder should see 2 spears in the husk, but was told " + told(wielder, victim));
            arena.expect(stuckSpears(onlooker, victim) == 2, "The onlooker should see 2 spears in the husk, but was told " + told(onlooker, victim));
            arena.expect(stuckSpears(traveller, victim) <= 0, "Set-up: the traveller should be too far away to know");
            TestPlayer newcomer = arena.player("newcomer", -8, 0, -6);
            traveller.setNoGravity(false);
            traveller.standAt(arena.at(-4, 0, -6));
            arena.after(40, () -> {
                List<TestPlayer> all = List.of(wielder, onlooker, newcomer, traveller);
                for (TestPlayer player : all) {
                    String name = player.getName().getString();
                    arena.expect(stuckSpears(player, victim) == 2, "The " + name + " should see 2 spears in the husk, but was told " + told(player, victim));
                    arena.expect(stuckSpears(player, unhurt) <= 0, "The " + name + " should not see spears in the unhurt husk");
                }
                detonate(arena, wielder);
                arena.after(40, () -> {
                    for (TestPlayer player : all) {
                        arena.expect(stuckSpears(player, victim) == 0, "After the detonation the " + player.getName().getString() + " should see no spears in the husk, but was told " + told(player, victim));
                    }
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Spears stick in players just as well: everybody sees it, the hit player included, and they explode there.
     * WHY: DS-9 (Changes).
     * HOW: A spear is thrown at another player. The test reads what the victim's and an onlooker's client were told, then detonates it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void draupnirSpear_sticksInPlayers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -5);
        TestPlayer onlooker = arena.player("onlooker", 5, 0, -5);
        TestPlayer victim = arena.player("victim", 0, 0, 3);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        victim.setHealth(100);
        victim.getFoodData().setFoodLevel(10); // a hungry player does not heal
        throwSpears(arena, wielder, victim.position().add(0, 1, 0), 1, () -> arena.after(15, () -> {
            float before = victim.getHealth();
            arena.expect(before < 100, "Set-up: the spear should have hit the player");
            arena.expect(stuckSpears(onlooker, victim) == 1, "The onlooker should see a spear in the player, but was told " + told(onlooker, victim));
            arena.expect(stuckSpears(victim, victim) == 1, "The hit player should see the spear, but was told " + told(victim, victim));
            detonate(arena, wielder);
            arena.after(30, () -> {
                arena.expectNear(before - victim.getHealth(), 9, 0.5, "Blast damage for the player with the spear");
                arena.expect(stuckSpears(onlooker, victim) == 0 && stuckSpears(victim, victim) == 0, "After the detonation the spear should be gone for everybody");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: A spear that a Guardian Shield has stopped lies on the ground there, and whoever has thrown it sees it too.
     * WHY: DS-15 (Decision).
     * HOW: A spear is thrown at a player behind a raised Guardian Shield, and one at a husk that nothing hurts, but of which every client believes that it is hurt, as every client does of all other players. Both
     * spears have to end up in the ground, and the one before the husk has to do so on the screen of its thrower as well.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void draupnirSpear_isSeenWhenAShieldHasStoppedIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, -5, -5);
        TestPlayer blocks = arena.player("blocks", -5, 0, 3);
        blocks.look(180.0F, 0.0F);
        blocks.hold(DRItems.GUARDIAN_SHIELD.get());
        arena.after(1, blocks::rightClick);
        TestPlayer other = wielder(arena, 5, -5);
        Husk seemsHurt = new Husk(EntityType.HUSK, arena.level()) {
            @Override
            public boolean hurt(DamageSource source, float amount) {
                return this.level.isClientSide;
            }
        };
        seemsHurt.setNoAi(true);
        seemsHurt.setPos(arena.at(5, 0, 3));
        arena.add(seemsHurt);
        throwSpears(arena, wielder, blocks.position().add(0, 1, 0), 1, () -> { });
        throwSpears(arena, other, seemsHurt.position().add(0, 1, 0), 1, () -> { });
        List<ClientCopy<ThrownDraupnirSpear>> screen = new ArrayList<>();
        arena.everyTick(() -> {
            if (screen.isEmpty()) {
                thrownSpears(arena).stream().filter(spear -> spear.getOwner() == other).map(spear -> ClientCopy.of(other, spear)).filter(Objects::nonNull).forEach(screen::add);
            } else {
                screen.get(0).tick();
            }
        });
        arena.after(3 + CHARGED + 40, () -> {
            arena.expectNear(blocks.getHealth(), 20.0D, 0.01D, "health of the player behind the shield");
            arena.expect(thrownSpears(arena).size() == 2, "two spears should lie there, but there are " + thrownSpears(arena).size());
            for (ThrownDraupnirSpear spear : thrownSpears(arena)) {
                arena.expectNear(arena.relative(spear.position()).z, 2.4D, 0.8D, "where a stopped spear lies");
                arena.expectNear(arena.relative(spear.position()).y, 0.0D, 0.3D, "how high a stopped spear lies");
            }
            arena.expect(!screen.isEmpty(), "Set-up: whoever has thrown the spear was never told about it");
            arena.expect(!screen.get(0).entity().isRemoved(), "the spear has vanished on the screen of whoever has thrown it");
            arena.succeed();
        });
    }

    /**
     * WHAT: Spears in the ground and in creatures are still there after the world was closed and opened again, and still explode.
     * WHY: DS-9 (Changes), DS-3 (Guide).
     * HOW: One spear is thrown into a husk, one into the floor beside a second husk. The player reconnects while the spears and husks are
     * saved and loaded, as the game does it. The new detonation must hurt both husks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void draupnirSpear_stillExplodesAfterReloadingTheWorld(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, 0, -6);
        Husk carrier = steadyDummy(arena, -7, 2, 100);
        Husk beside = steadyDummy(arena, 9, 2, 100);
        for (Husk husk : List.of(carrier, beside)) {
            husk.setNoAi(true); // stays harmless after loading as well
        }
        throwSpears(arena, wielder, carrier.position().add(0, 1, 0), 1, () -> throwSpears(arena, wielder, arena.at(7, 0, 2), 1, () -> arena.after(10, () -> {
            arena.expect(carrier.getHealth() < 100 && thrownSpears(arena).size() == 1, "Set-up: one spear should stick in the husk, one in the floor");
            TestPlayer again = wielder.reconnect();
            LivingEntity carrierAgain = (LivingEntity) saveAndLoad(arena, carrier);
            LivingEntity besideAgain = (LivingEntity) saveAndLoad(arena, beside);
            thrownSpears(arena).forEach(spear -> saveAndLoad(arena, spear));
            float before = carrierAgain.getHealth();
            arena.after(15, () -> {
                arena.expect(thrownSpears(arena).size() == 1, "The spear in the floor should still be there");
                detonate(arena, again);
                arena.after(40, () -> {
                    expectBlastDamage(arena, 100 - besideAgain.getHealth(), "the husk beside the spear in the floor");
                    arena.expectNear(before - carrierAgain.getHealth(), 9, 0.5, "Blast damage for the husk with the spear in it");
                    arena.succeed();
                });
            });
        })));
    }

    // ---------------------------------------------------------------- melee

    /**
     * WHAT: Every melee strike moves the wielder closer to the target.
     * WHY: DS-5 (Guide).
     * HOW: A player strikes a husk that cannot be pushed, from three blocks away, twice, each time from the same place. Each time he must
     * end up closer. Another player does the same with a diamond sword and must stay where he is.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_strikeMovesWielderCloser(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wielder = wielder(arena, -4, -2);
        Husk target = steadyDummy(arena, -2, 0, 500);
        TestPlayer fencer = arena.player("fencer", 2, 0, -2);
        fencer.hold(Items.DIAMOND_SWORD);
        Husk other = steadyDummy(arena, 4, 0, 500);
        double distance = wielder.distanceTo(target);
        for (int strike = 1; strike <= 2; strike++) {
            int number = strike;
            arena.after(25 * strike - 2, () -> wielder.standAt(arena.at(-4, 0, -2)));
            arena.after(25 * strike, () -> {
                wielder.face(target.getEyePosition());
                fencer.face(other.getEyePosition());
                wielder.leftClick(target);
                fencer.leftClick(other);
                arena.after(15, () -> {
                    arena.expect(target.getHealth() < 500 && other.getHealth() < 500, "Set-up: both strikes should hit");
                    arena.expect(wielder.distanceTo(target) < distance - 0.3, "Strike " + number + " should move the wielder closer, but the distance went from " + distance + " to " + wielder.distanceTo(target));
                    arena.expectNear(fencer.distanceTo(other), distance, 0.1, "Distance after a strike with an ordinary sword");
                    if (number == 2) {
                        arena.succeed();
                    }
                });
            });
        }
    }

    /**
     * WHAT: The spear can strike again sooner than Mjolnir and the Leviathan Axe.
     * WHY: DS-6 (Guide, Setting).
     * HOW: Three players strike with one weapon each at the same moment. The test counts the ticks until the attack indicator under the
     * crosshair is full again.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_strikesFasterThanHammerAndAxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Item> weapons = List.of(spear(), DRItems.MJOLNIR.get(), DRItems.LEVIATHAN_AXE.get());
        int[] ticks = new int[3];
        for (int i = 0; i < 3; i++) {
            int index = i;
            TestPlayer player = arena.player("fighter" + i, 4 * i - 4, 0, -2);
            Husk target = steadyDummy(arena, 4 * i - 4, 0, 500);
            player.hold(weapons.get(i));
            arena.after(5, () -> {
                int start = arena.time();
                player.leftClick(target);
                arena.expect(player.getAttackStrengthScale(0) < 0.5F, "Set-up: the attack indicator should be empty right after a strike");
                arena.when(() -> player.getAttackStrengthScale(0) >= 1, () -> ticks[index] = arena.time() - start);
            });
        }
        arena.when(() -> ticks[0] > 0 && ticks[1] > 0 && ticks[2] > 0, () -> {
            arena.expect(ticks[0] < ticks[1] && ticks[0] < ticks[2], "The spear should be ready again first, but it took " + ticks[0] + " ticks, Mjolnir " + ticks[1] + " and the axe " + ticks[2]);
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- loyalty

    /**
     * WHAT: Nobody can collect thrown copies, not even the owner. They stay in the ground, ready to explode.
     * WHY: DS-7 (Guide).
     * HOW: A spear is thrown into the floor. The owner and a stranger stand on it for two seconds.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void draupnirSpear_thrownCopyCannotBeCollected(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = wielder(arena, 0, -5);
        TestPlayer thief = arena.player("thief", 5, 0, -5);
        throwSpears(arena, owner, arena.at(0, 0, 3), 1, () -> arena.after(10, () -> {
            arena.expect(thrownSpears(arena).size() == 1, "Set-up: the spear should stick in the floor");
            Vec3 place = thrownSpears(arena).get(0).position();
            owner.standAt(place);
            thief.standAt(place);
            arena.after(40, () -> {
                arena.expect(spearsOwnedBy(owner) == 1, "The owner should still have exactly one spear, not " + spearsOwnedBy(owner));
                arena.expect(spearsOwnedBy(thief) == 0, "A stranger should not get a spear");
                arena.expect(thrownSpears(arena).size() == 1, "The thrown spear should still stick in the floor");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Nobody but the owner can pick up a spear that was dropped as an item.
     * WHY: DS-7 (Guide: "no other warrior can lift it from the ground").
     * HOW: The owner drops the spear and an apple. A thief stands there until everybody may pick things up: he gets the apple, but not the
     * spear. Then the owner comes back and gets it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void draupnirSpear_droppedSpearCannotBeStolen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = wielder(arena, 0, 0);
        TestPlayer thief = arena.player("thief", 5, 0, -5);
        owner.look(0, 80);
        arena.after(10, () -> {
            owner.drop(true);
            owner.hold(Items.APPLE);
            owner.drop(true);
        });
        arena.after(20, () -> {
            Vec3 place = owner.position().add(0, 0, 0.5);
            owner.standAt(arena.at(-5, 0, -5));
            thief.standAt(place);
            // 60 ticks: more than the two seconds a dropped item cannot be picked up by anybody.
            arena.after(60, () -> {
                arena.expect(thief.getInventory().countItem(Items.APPLE) == 1, "Set-up: the thief should have picked up the apple");
                arena.expect(spearsOwnedBy(thief) == 0 && arena.itemsOnGround(spear()) == 1, "Another player should not be able to take the dropped spear");
                thief.standAt(arena.at(5, 0, -5));
                owner.standAt(place);
                arena.after(10, () -> {
                    arena.expect(spearsOwnedBy(owner) == 1, "The owner should be able to pick up the spear");
                    arena.succeed();
                });
            });
        });
    }

    // ---------------------------------------------------------------- helpers

    private static Item spear() {
        return DRItems.DRAUPNIR_SPEAR.get();
    }

    private static TestPlayer wielder(Arena arena, double x, double z) {
        TestPlayer player = arena.player("wielder", x, 0, z);
        player.hold(spear());
        return player;
    }

    /** A dummy that cannot be knocked back, so that it stays a good target. */
    private static Husk steadyDummy(Arena arena, double x, double z, double health) {
        Husk husk = arena.dummy(x, 0, z, health);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return husk;
    }

    private static List<ThrownDraupnirSpear> thrownSpears(Arena arena) {
        return arena.find(ThrownDraupnirSpear.class);
    }

    private static int spearsOwnedBy(TestPlayer player) {
        return player.getInventory().countItem(spear());
    }

    /** Throws (or at least tries to throw) this many spears, one after another, at a world position. */
    private static void throwSpears(Arena arena, TestPlayer thrower, Vec3 target, int count, Runnable afterwards) {
        if (count == 0) {
            afterwards.run();
            return;
        }
        arena.after(3, () -> {
            thrower.face(target);
            thrower.holdRightClickFor(CHARGED, () -> throwSpears(arena, thrower, target, count - 1, afterwards));
        });
    }

    /** Holds shift and clicks the right mouse button once. */
    private static void detonate(Arena arena, TestPlayer wielder) {
        wielder.setShiftKeyDown(true);
        arena.after(2, () -> {
            wielder.rightClick();
            arena.after(2, () -> {
                wielder.release();
                wielder.setShiftKeyDown(false);
            });
        });
    }

    /** The place of the one spear that sticks in the floor, in arena coordinates. */
    private static Vec3 placeOfTheOnlySpear(Arena arena) {
        List<ThrownDraupnirSpear> spears = thrownSpears(arena);
        arena.expect(spears.size() == 1, "Set-up: one spear should stick in the floor, but there are " + spears.size());
        return arena.relative(spears.get(0).position());
    }

    /** Within the reach of a blast: hurt, but not by more than the 9 damage a blast has. */
    private static void expectBlastDamage(Arena arena, double damage, String who) {
        arena.expect(damage > 0 && damage <= 9.01, "The blast should hurt " + who + " with up to 9 damage, but it did " + damage);
    }

    /** What happens to an entity when the world is closed and opened again. */
    private static Entity saveAndLoad(Arena arena, Entity entity) {
        CompoundTag saved = new CompoundTag();
        entity.save(saved);
        entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        return arena.add(EntityType.loadEntityRecursive(saved, arena.level(), loaded -> loaded));
    }

    /**
     * How many spears this player sees in that creature: the number in the last message about it that the player's client received,
     * or -1 if there was none.
     */
    private static int stuckSpears(TestPlayer viewer, Entity creature) {
        int count = -1;
        for (StuckSpearsS2CPacket message : viewer.messages(StuckSpearsS2CPacket.class)) {
            FriendlyByteBuf content = new FriendlyByteBuf(Unpooled.buffer());
            message.toBytes(content); // starts with the creature and the number of spears
            if (content.readInt() == creature.getId()) {
                count = content.readInt();
            }
        }
        return count;
    }

    private static String told(TestPlayer viewer, Entity creature) {
        int count = stuckSpears(viewer, creature);
        return count < 0 ? "nothing about it" : count + " spears";
    }
}
