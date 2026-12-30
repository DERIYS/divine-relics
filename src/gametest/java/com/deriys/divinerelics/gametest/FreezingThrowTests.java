package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.capabilities.teammates.TeammatesProvider;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.leviathan.IcedLegs;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.RunicServer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

/**
 * The charged throw of the Leviathan Axe: it freezes whom it hits solid and stays in them until it is called (promises LA-15 to LA-21).
 * <p>
 * What the ice looks like is no matter for the server these tests run on. It was looked at in the game.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class FreezingThrowTests {
    private static final String BATCH = "freezingThrow";
    /** The axe is charged after 40 ticks; two more make sure that this never fails in tests about something else. */
    private static final int CHARGED = 42;

    /**
     * WHAT: Held ready for two seconds the axe is charged. Let go a moment earlier, it is thrown as before and freezes nobody solid.
     * WHY: LA-15 (Decision, Setting).
     * HOW: Two players throw at a husk each, one after 36 ticks and the other one after 42.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 120)
    public static void freezingThrow_isChargedAfterTwoSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer hasty = arena.player("hasty", -3, 0, -4);
        TestPlayer patient = arena.player("patient", 3, 0, -4);
        Husk left = arena.dummy(-3, 0, 4, 100);
        Husk right = arena.dummy(3, 0, 4, 100);
        throwAt(arena, hasty, left, 36, axe -> arena.expect(!axe.isCharged(), "After 36 ticks the axe should not be charged"));
        throwAt(arena, patient, right, CHARGED, axe -> arena.expect(axe.isCharged(), "After 42 ticks the axe should be charged"));
        arena.after(75, () -> {
            arena.expect(left.getHealth() < 100 && right.getHealth() < 100, "Set-up: both axes should have hit");
            arena.expect(!Frozen.isFrozen(left), "An axe that was let go too early should freeze nobody solid");
            arena.expect(Frozen.isFrozen(right), "The charged axe should freeze the husk solid");
            arena.succeed();
        });
    }

    /**
     * WHAT: The charged axe deals 18 damage and stays in the creature, which does nothing at all any more: it neither walks nor shoots, and nothing pushes it.
     * WHY: LA-16 (Decision).
     * HOW: A skeleton that shoots at the player is hit. For two seconds afterwards it is pushed and struck, and the test watches where it is, where it looks and whether an arrow flies.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 260)
    public static void freezingThrow_frozenCreaturesDoNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = sturdy(arena, "kratos", 0, -6);
        TestPlayer friend = arena.player("friend", 5, 0, 5);
        Skeleton skeleton = arena.spawn(EntityType.SKELETON, 0, 0, 5);
        skeleton.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        skeleton.setHealth(100);
        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(Items.BOW));
        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Items.STONE_BUTTON)); // or it burns
        skeleton.setTarget(owner);
        throwAt(arena, owner, skeleton, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(skeleton), () -> {
            arena.expectNear(100 - skeleton.getHealth(), 18, 0.5, "Damage of the charged axe");
            arena.after(12, () -> { // the blow has pushed it back a little until then
                arena.find(Arrow.class).forEach(Entity::discard);
                arena.expect(!skeleton.isUsingItem() && skeleton.goalSelector.getRunningGoals().findAny().isEmpty(), "It should have stopped whatever it was doing");
                Vec3 place = skeleton.position();
                float looks = skeleton.getYHeadRot();
                for (int i = 0; i < 4; i++) {
                    arena.after(1 + 10 * i, () -> {
                        skeleton.knockback(2, 0, 1);
                        skeleton.push(0.5, 0.5, 0.5);
                        friend.leftClick(skeleton);
                    });
                }
                arena.after(42, () -> {
                    arena.expect(skeleton.position().distanceTo(place) < 0.01, "Nothing should move the skeleton in the ice, but it moved " + skeleton.position().subtract(place));
                    arena.expect(skeleton.getYHeadRot() == looks, "It should not turn its head");
                    arena.expect(arena.find(Arrow.class).isEmpty(), "It should not shoot");
                    arena.expect(axe.isAlive() && axe.position().distanceTo(skeleton.position().add(0, 1, 0)) < 1.6, "The axe should stay in it, but is at " + arena.relative(axe.position()));
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Whoever is too weak for the blow keeps half a heart, so that they can be frozen.
     * WHY: LA-16 (Decision).
     * HOW: A husk with 5 hearts is hit.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void freezingThrow_leavesHalfAHeart(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk weak = arena.dummy(0, 0, 4, 10);
        throwAt(arena, owner, weak, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(weak), () -> arena.after(60, () -> {
            arena.expect(weak.isAlive() && weak.getHealth() == 1, "The husk should have half a heart left, but has " + weak.getHealth());
            arena.expect(Frozen.isFrozen(weak), "It should still be in the ice");
            arena.succeed();
        })));
    }

    /**
     * WHAT: What flies drops like a stone, and takes no harm from the fall. Not even a vex, which usually goes through walls, falls through the ground.
     * WHY: LA-16 (Decision).
     * HOW: A blaze and a vex, six blocks above the ground, are hit.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void freezingThrow_whatFliesDropsToTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] fallen = {0};
        for (int x : new int[]{-5, 5}) {
            TestPlayer owner = arena.player("kratos", x, 0, -6);
            EntityType<? extends Mob> type = x < 0 ? EntityType.BLAZE : EntityType.VEX;
            Mob flies = arena.passive(type, x, 6, 4);
            flies.setNoGravity(true);
            flies.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            flies.setHealth(100);
            throwAt(arena, owner, flies, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(flies), () -> {
                float health = flies.getHealth();
                arena.after(30, () -> {
                    String who = flies.getType().toShortString();
                    double height = arena.relative(flies.position()).y;
                    arena.expect(height > -0.05 && height < 0.05, "The " + who + " should lie on the ground, but is at " + arena.relative(flies.position()));
                    arena.expect(flies.getHealth() == health, "The fall should not hurt the " + who + ", but it lost " + (health - flies.getHealth()));
                    arena.expect(Frozen.isFrozen(flies), "The ice should not break in the fall");
                    fallen[0]++;
                });
            }));
        }
        arena.when(() -> fallen[0] == 2, arena::succeed);
    }

    /**
     * WHAT: A creeper that has already begun to hiss does not explode in the ice, not even if somebody has lit it with flint and steel.
     * WHY: LA-16 (Decision).
     * HOW: Two of them are hit a moment after their fuses have begun to burn. One was lit, and is lit again in the ice. The test waits for twice the time that a fuse needs.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void freezingThrow_creepersDoNotExplodeInTheIce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] quiet = {0};
        for (int x : new int[]{-9, 9}) {
            boolean lit = x > 0;
            TestPlayer owner = arena.player("kratos", x, 0, -4);
            Creeper creeper = arena.passive(EntityType.CREEPER, x, 0, 4);
            throwAt(arena, owner, creeper, CHARGED, axe -> {
                if (lit) {
                    creeper.ignite();
                } else {
                    creeper.setSwellDir(1);
                }
                arena.when(() -> Frozen.isFrozen(creeper), () -> {
                    if (lit) {
                        arena.after(10, creeper::ignite);
                    }
                    arena.after(60, () -> {
                        arena.expect(creeper.isAlive() && Frozen.isFrozen(creeper), "The creeper that " + (lit ? "was lit" : "hissed") + " should still be in the ice");
                        quiet[0]++;
                    });
                });
            });
        }
        arena.when(() -> quiet[0] == 2, arena::succeed);
    }

    /**
     * WHAT: In water the ice floats up to the surface and stays there.
     * WHY: LA-16 (Decision).
     * HOW: A husk is hit at the edge of a pool, three blocks deep, and put onto the bottom of it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 260)
    public static void freezingThrow_iceFloats(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = 4; x <= 10; x++) {
            for (int z = 1; z <= 7; z++) {
                for (int y = 0; y < 5; y++) {
                    boolean edge = x == 4 || x == 10 || z == 1 || z == 7;
                    arena.setBlock(x, y, z, edge ? Blocks.STONE : y < 4 ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> {
            Vec3 bottom = arena.at(7, 0, 4);
            husk.setPos(bottom.x, bottom.y, bottom.z);
            arena.after(90, () -> {
                double feet = arena.relative(husk.position()).y;
                arena.expect(feet > 1.8 && feet < 3.6, "The ice should float at the surface, four blocks above the ground, with most of it below. Its lower end is at " + feet);
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Called back, the axe breaks the ice open: 28 damage in one blow, and the creature is free. The axe comes back into the hand.
     * WHY: LA-17 (Decision, Setting).
     * HOW: The test writes down every loss of health of a husk with 100 of it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 260)
    public static void freezingThrow_callingBreaksTheIce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> arena.after(30, () -> {
            float health = husk.getHealth();
            int[] blows = {0};
            float[] last = {health};
            arena.everyTick(() -> {
                blows[0] += husk.getHealth() < last[0] ? 1 : 0;
                last[0] = husk.getHealth();
            });
            owner.rightClickWithEmptyHand();
            arena.after(5, () -> {
                arena.expect(!Frozen.isFrozen(husk), "The husk should be free soon after the call");
                arena.expectNear(health - husk.getHealth(), 28, 0.5, "Damage of axe and ice together");
            });
            arena.after(40, () -> {
                arena.expect(blows[0] == 1, "It should be one blow, but there were " + blows[0]);
                arena.expect(owner.getInventory().countItem(axe()) == 1 && axes(arena).isEmpty(), "The axe should be back in the hand");
                husk.getNavigation().moveTo(husk.getX() + 6, husk.getY(), husk.getZ(), 1);
                Vec3 place = husk.position();
                arena.after(40, () -> {
                    arena.expect(husk.position().distanceTo(place) > 1, "The husk should be able to walk again");
                    arena.succeed();
                });
            });
        })));
    }

    /**
     * WHAT: Whoever dies of the breaking ice is gone at once, in as many pieces as the ice, and leaves behind what they usually do.
     * WHY: LA-17 (Decision).
     * HOW: The axe is called out of a husk that has only half a heart left. It wears a diamond that it always drops.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void freezingThrow_theWeakGoToPieces(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 15);
        husk.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(Items.DIAMOND));
        husk.setGuaranteedDrop(net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> arena.after(20, () -> {
            owner.rightClickWithEmptyHand();
            arena.after(5, () -> {
                arena.expect(husk.isRemoved(), "The husk should be gone together with the ice, and not fall over");
                arena.expect(axe.ice().end() == IceGrip.End.SHATTERS, "The players should be told that it goes to pieces, but they hear " + axe.ice().end());
                arena.expect(arena.itemsOnGround(Items.DIAMOND) == 1, "It should leave its diamond behind");
                arena.succeed();
            });
        })));
    }

    /**
     * WHAT: When the axe comes back by itself because its owner is too far away, that breaks the ice as well.
     * WHY: LA-17, LA-8 (Decision).
     * HOW: The owner is suddenly 110 blocks away.
     */
    @GameTest(template = Arena.SMALL, batch = "freezingThrowFar", timeoutTicks = 260)
    public static void freezingThrow_comingBackByItselfBreaksTheIce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> {
            float health = husk.getHealth();
            Vec3 place = husk.position();
            owner.setNoGravity(true);
            arena.loadWay(place, place.add(0, 30, -108));
            owner.standAt(place.add(0, 30, -108));
            arena.when(() -> !Frozen.isFrozen(husk), () -> {
                arena.expectNear(health - husk.getHealth(), 28, 0.5, "Damage of axe and ice together");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: If nobody calls the axe, the ice falls off after 200 ticks without more damage. The axe drops to the ground beside the creature and can be called.
     * WHY: LA-18 (Decision, Setting).
     * HOW: Counts the ticks, looks at the husk's health and at the axe two seconds later, and calls it then.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 500)
    public static void freezingThrow_theIceFallsOffAfterTenSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> {
            float health = husk.getHealth();
            int start = arena.time();
            arena.when(() -> !Frozen.isFrozen(husk), () -> {
                arena.expectNear(arena.time() - start, 200, 3, "Ticks in the ice");
                arena.after(40, () -> {
                    arena.expect(husk.getHealth() == health, "The ice should fall off without more damage, but the husk lost " + (health - husk.getHealth()));
                    waitsOnTheGround(arena, axe, husk.position());
                    owner.rightClickWithEmptyHand();
                    arena.when(() -> owner.getInventory().countItem(axe()) == 1, arena::succeed);
                });
            });
        }));
    }

    /**
     * WHAT: When the owner dies, leaves the game or goes to another world, the ice falls off without more damage, and the axe drops and waits.
     * WHY: LA-18, LA-8 (Decision).
     * HOW: Three players freeze a husk each. One dies, one leaves, one goes to the Nether. Two seconds later all of them come back and call their axes.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void freezingThrow_theIceNeedsItsOwner(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer dies = arena.player("dies", -8, 0, -4);
        TestPlayer leaves = arena.player("leaves", 0, 0, -4);
        TestPlayer travels = arena.player("travels", 8, 0, -4);
        List<TestPlayer> owners = List.of(dies, leaves, travels);
        List<Husk> husks = List.of(arena.dummy(-8, 0, 4, 100), arena.dummy(0, 0, 4, 100), arena.dummy(8, 0, 4, 100));
        for (int i = 0; i < owners.size(); i++) {
            throwAt(arena, owners.get(i), husks.get(i), CHARGED, axe -> { });
        }
        arena.when(() -> husks.stream().allMatch(Frozen::isFrozen), () -> arena.after(10, () -> {
            List<Float> health = husks.stream().map(LivingEntity::getHealth).toList();
            ServerLevel nether = arena.level().getServer().getLevel(Level.NETHER);
            dies.hurt(DamageSource.OUT_OF_WORLD, 1000);
            leaves.leave();
            travels.setNoGravity(true);
            travels.travelTo(nether, new Vec3(travels.getX(), 200, travels.getZ() - 1000)); // in the empty space above its roof
            arena.after(5, () -> {
                for (Husk husk : husks) {
                    arena.expect(!Frozen.isFrozen(husk), "Without its owner the axe should not keep anybody in the ice, but husk number " + (husks.indexOf(husk) + 1) + " is still frozen");
                }
            });
            arena.after(40, () -> {
                arena.expect(husks.stream().map(LivingEntity::getHealth).toList().equals(health), "That should not hurt them");
                TestPlayer reborn = dies.respawn(arena.at(-8, 0, -4));
                TestPlayer back = leaves.rejoin();
                travels.setNoGravity(false);
                travels.travelTo(arena.level(), arena.at(8, 0, -4));
                List<TestPlayer> again = List.of(reborn, back, travels);
                arena.after(5, () -> again.forEach(TestPlayer::rightClickWithEmptyHand));
                arena.after(80, () -> {
                    for (TestPlayer owner : again) {
                        arena.expect(owner.getInventory().countItem(axe()) == 1, owner.getGameProfile().getName() + " should have their axe back");
                    }
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Others can kill a creature in the ice; their blows do not break it. When it dies it goes to pieces, and the axe drops to the ground and waits.
     * WHY: LA-18, LA-19 (Decision).
     * HOW: Another player hits a frozen husk with a sword, first once and then until it is dead.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void freezingThrow_blowsDoNotBreakTheIce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        TestPlayer friend = arena.player("friend", 2, 0, 4);
        friend.hold(Items.DIAMOND_SWORD);
        Husk husk = arena.dummy(0, 0, 4, 32);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> arena.after(20, () -> {
            float health = husk.getHealth();
            friend.leftClick(husk);
            arena.expect(husk.getHealth() < health, "A sword should hurt a frozen husk");
            arena.after(20, () -> {
                arena.expect(Frozen.isFrozen(husk), "The blow should not break the ice");
                Vec3 place = husk.position();
                for (int i = 0; i < 4; i++) {
                    arena.after(1 + 15 * i, () -> friend.leftClick(husk));
                }
                arena.when(husk::isRemoved, () -> {
                    arena.expect(axe.ice().end() == IceGrip.End.SHATTERS, "It should go to pieces with the ice");
                    arena.after(40, () -> {
                        waitsOnTheGround(arena, axe, place);
                        owner.rightClickWithEmptyHand();
                        arena.when(() -> owner.getInventory().countItem(axe()) == 1, arena::succeed);
                    });
                });
            });
        })));
    }

    /**
     * WHAT: Whoever is too large and heavy is hurt but not frozen, and the axe bounces off. The same for whoever blocks it.
     * WHY: LA-20 (Decision).
     * HOW: One player throws at an iron golem, another one at a player with a raised shield.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void freezingThrow_theHeavyAreNotFrozen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", -6, 0, -4);
        TestPlayer other = arena.player("other", 6, 0, -4);
        IronGolem golem = arena.passive(EntityType.IRON_GOLEM, -6, 0, 4);
        TestPlayer blocks = sturdy(arena, "blocks", 6, 4);
        blocks.hold(Items.SHIELD);
        blocks.look(180, 0);
        arena.after(30, blocks::rightClick);
        float health = golem.getHealth();
        ThrownLeviathanAxe[] thrown = new ThrownLeviathanAxe[2];
        throwAt(arena, owner, golem, CHARGED, axe -> thrown[0] = axe);
        throwAt(arena, other, blocks, CHARGED, axe -> thrown[1] = axe);
        // Right when it is hit: afterwards the cold hurts it a little more, as after an ordinary throw.
        arena.when(() -> golem.getHealth() < health, () -> arena.expectNear(health - golem.getHealth(), 18, 0.5, "Damage of the axe on a golem"));
        arena.after(100, () -> {
            arena.expect(!Frozen.isFrozen(golem), "An iron golem should not be frozen solid");
            arena.expect(blocks.getHealth() == 200 && !IcedLegs.hold(blocks), "Who blocks the axe should neither be hurt nor frozen");
            for (ThrownLeviathanAxe axe : thrown) {
                arena.expect(axe != null && axe.isStuck(), "The axe should have bounced into the ground");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Other players are hurt as usual, and their legs freeze to the ground for 70 ticks: they neither walk nor jump, and nothing pushes them, but they can strike. Then they are free, and for 100 ticks their legs cannot be frozen again.
     * WHY: LA-21 (Decision, Setting).
     * HOW: The victim holds the key to walk all the time. Two more charged axes hit them: one right after they are free, one much later. In the end they are carried five blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void freezingThrow_freezesTheLegsOfPlayers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victim = sturdy(arena, "victim", 0, 4);
        TestPlayer owner = sturdy(arena, "kratos", 0, -8);
        Husk near = arena.dummy(1.5, 0, 4, 100);
        victim.look(90, 0);
        throwAt(arena, owner, victim, CHARGED, axe -> arena.when(() -> IcedLegs.hold(victim), () -> {
            int start = arena.time();
            arena.expectNear(200 - victim.getHealth(), 18, 0.5, "Damage of the charged axe on a player");
            arena.expect(!Frozen.isFrozen(victim), "Only the legs should be frozen");
            arena.after(3, () -> {
                Vec3 place = victim.position();
                arena.everyTick(() -> victim.zza = 1);
                arena.after(20, () -> {
                    victim.jumpFromGround();
                    victim.knockback(2, 0, 1);
                    victim.leftClick(near);
                    arena.expect(near.getHealth() < 100, "They should be able to strike");
                    arena.expect(!RunicServer.canUse(victim), "They should not be able to begin a runic attack, many of which carry them away");
                });
                arena.after(60, () -> arena.expect(victim.position().distanceTo(place) < 0.3, "They should stay where they are, but moved " + victim.position().subtract(place)));
                arena.when(() -> !IcedLegs.hold(victim), () -> {
                    arena.expectNear(arena.time() - start, 70, 3, "Ticks with frozen legs");
                    arena.after(30, () -> arena.expect(victim.position().distanceTo(place) > 1, "They should be able to walk again"));
                    arena.after(40, () -> {
                        hitWithChargedAxe(arena, owner, victim);
                        arena.after(5, () -> arena.expect(!IcedLegs.hold(victim), "Their legs should not be frozen again so soon"));
                    });
                    arena.after(120, () -> {
                        hitWithChargedAxe(arena, owner, victim);
                        arena.after(5, () -> {
                            arena.expect(IcedLegs.hold(victim), "Later their legs can be frozen again");
                            victim.standAt(victim.position().add(5, 0, 0)); // as with an ender pearl
                            arena.after(2, () -> {
                                arena.expect(!IcedLegs.hold(victim) && victim.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "Whoever is carried away should be free");
                                arena.succeed();
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * WHAT: The charged axe leaves teammates alone.
     * WHY: LA-21 (Decision).
     * HOW: A teammate stands between the player and a husk.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 160)
    public static void freezingThrow_leavesTeammatesAlone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -5);
        TestPlayer friend = arena.player("friend", 0, 0, 0);
        owner.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> team.addTeammate(friend.getUUID().toString()));
        Husk husk = arena.dummy(0, 0, 5, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.after(20, () -> {
            arena.expect(friend.getHealth() == friend.getMaxHealth() && !IcedLegs.hold(friend), "The teammate should not notice anything");
            arena.succeed();
        }));
    }

    /**
     * WHAT: A frozen creature is free again when the world is closed or the axe is gone for any other reason, and the axe is not lost.
     * WHY: LA-18, LA-8 (Decision).
     * HOW: The axe is saved and loaded again while it sticks in a husk.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 260)
    public static void freezingThrow_survivesClosingTheWorld(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> Frozen.isFrozen(husk), () -> arena.after(20, () -> {
            CompoundTag saved = new CompoundTag();
            axe.save(saved);
            axe.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            arena.expect(axe.bounce().path() == null, "An axe that is put away must not look for the ground any more: that would load its part of the world again in the middle of being put away, and crash the server");
            arena.after(2, () -> {
                arena.expect(!Frozen.isFrozen(husk), "Without the axe the husk should be free");
                arena.add(EntityType.loadEntityRecursive(saved, arena.level(), loaded -> loaded));
                arena.after(40, owner::rightClickWithEmptyHand);
                arena.when(() -> owner.getInventory().countItem(axe()) == 1, arena::succeed);
            });
        })));
    }

    /**
     * WHAT: On the players' screens the axe sticks in the same creature at the same place, and they hear how the ice ends.
     * WHY: LA-16, LA-17 (Decision).
     * HOW: The test follows the axe on the owner's screen from the throw until it is called.
     */
    @GameTest(template = Arena.SMALL, batch = "freezingThrowOnScreens", timeoutTicks = 200)
    public static void freezingThrow_everybodySeesTheSame(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("kratos", 0, 0, -4);
        Husk husk = arena.dummy(0, 0, 4, 100);
        throwAt(arena, owner, husk, CHARGED, axe -> arena.when(() -> ClientCopy.of(owner, axe) != null, () -> {
            ClientCopy<ThrownLeviathanAxe> screen = ClientCopy.of(owner, axe);
            arena.everyTick(screen::tick);
            arena.when(() -> Frozen.isFrozen(husk), () -> arena.after(20, () -> {
                ThrownLeviathanAxe seen = screen.entity();
                arena.expect(seen.isCharged(), "The screens should know that the axe is charged");
                arena.expect(seen.ice().isHolding() && seen.ice().victim() == husk, "The screens should know in whom it sticks");
                arena.expect(seen.position().distanceTo(axe.position()) < 0.05, "It should be where it is on the server, but is " + seen.position().distanceTo(axe.position()) + " blocks away");
                owner.rightClickWithEmptyHand();
                arena.after(5, () -> {
                    arena.expect(seen.ice().end() == IceGrip.End.BREAKS, "The screens should hear that the ice breaks, but hear " + seen.ice().end());
                    arena.succeed();
                });
            }));
        }));
    }

    // ---------------------------------------------------------------- helpers

    private static Item axe() {
        return DRItems.LEVIATHAN_AXE.get();
    }

    private static List<ThrownLeviathanAxe> axes(Arena arena) {
        return arena.find(ThrownLeviathanAxe.class);
    }

    /** A player with 200 health, who survives several hits. */
    private static TestPlayer sturdy(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        return player;
    }

    /** The player holds the axe ready for so long and throws it at somebody. Then the thrown axe is there. */
    private static void throwAt(Arena arena, TestPlayer thrower, LivingEntity target, int ticks, Consumer<ThrownLeviathanAxe> thrown) {
        thrower.hold(axe());
        arena.after(3, () -> {
            List<ThrownLeviathanAxe> before = axes(arena);
            thrower.holdRightClickFor(ticks, () -> {
                ThrownLeviathanAxe axe = axes(arena).stream().filter(found -> found.getOwner() == thrower && !before.contains(found)).findFirst().orElse(null);
                arena.expect(axe != null, "Set-up: the axe should have been thrown");
                thrown.accept(axe);
            });
            arena.after(ticks - 2, () -> thrower.face(target.position().add(0, target.getBbHeight() * 0.6, 0)));
            thrower.face(target.position().add(0, target.getBbHeight() * 0.6, 0));
        });
    }

    /** A charged axe hits somebody right now, without anybody having to wait for it. */
    private static void hitWithChargedAxe(Arena arena, TestPlayer owner, LivingEntity target) {
        ThrownLeviathanAxe axe = new ThrownLeviathanAxe(arena.level(), owner, axe().getDefaultInstance());
        axe.setCharged(true);
        Vec3 middle = target.position().add(0, 1, 0);
        axe.setPos(middle.x, middle.y, middle.z - 2);
        axe.setDeltaMovement(0, 0, 3);
        arena.add(axe);
    }

    private static void waitsOnTheGround(Arena arena, ThrownLeviathanAxe axe, Vec3 near) {
        arena.expect(axe.isAlive() && axe.isStuck(), "The axe should stick in the ground, but is at " + arena.relative(axe.position()));
        arena.expect(axe.position().distanceTo(near) < 2.5, "It should have dropped right there, but is at " + arena.relative(axe.position()));
    }
}
