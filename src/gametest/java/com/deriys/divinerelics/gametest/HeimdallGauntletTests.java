package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntitiyTypes;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.function.BooleanSupplier;

/**
 * Heimdall's Gauntlet: 15 seconds in which the wearer dodges every attack, and where a dodge may end.
 * <p>
 * "Wearer" is a player who has just used the gauntlet. The tests about safe spots let the wearer dodge many times from the
 * same place and look at every single result, because a dodge may end somewhere else each time.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HeimdallGauntletTests {
    private static final String BATCH = "heimdallGauntlet";

    /**
     * WHAT: Right-clicking with the gauntlet gives Bifrost Protection and Speed for 15 seconds, and the wearer really is faster.
     * WHY: HG-1 (Guide, Setting).
     * HOW: Uses it once. Both effects must still be there after 14.75 seconds (295 ticks) and gone after 15.25 (305 ticks).
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_gives15SecondsOfProtectionAndSpeed(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("wearer", 0, 0, 0);
        player.hold(DRItems.HEIMDALL_GAUNTLET.get());
        double walking = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        BooleanSupplier isProtected = () -> player.hasEffect(DREffects.BIFROST_PROTECTION.get());
        BooleanSupplier isFast = () -> player.hasEffect(MobEffects.MOVEMENT_SPEED) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > walking * 1.1;
        arena.expect(!isProtected.getAsBoolean() && !isFast.getAsBoolean(), "Set-up: there should be no effects before");
        player.rightClick();
        arena.after(1, () -> arena.expect(isProtected.getAsBoolean() && isFast.getAsBoolean(), "After the right-click the player should be protected and faster, effects: " + player.getActiveEffects()));
        arena.after(295, () -> arena.expect(isProtected.getAsBoolean() && isFast.getAsBoolean(), "After 295 ticks both effects should still be there, effects: " + player.getActiveEffects()));
        arena.after(305, () -> {
            arena.expect(!isProtected.getAsBoolean() && !isFast.getAsBoolean(), "After 305 ticks both effects should be over, effects: " + player.getActiveEffects());
            arena.succeed();
        });
    }

    /**
     * WHAT: After using it, the gauntlet cannot be used again for one minute (1200 ticks).
     * WHY: HG-2 (Guide, Setting).
     * HOW: Uses it, then right-clicks again after 1190 and after 1205 ticks. Only the last click may bring the protection back.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 1400)
    public static void heimdallGauntlet_hasACooldownOfOneMinute(GameTestHelper helper) {
        cooldown(helper, InteractionHand.MAIN_HAND, 1200);
    }

    /**
     * WHAT: Used from the off hand, the gauntlet needs ten seconds longer until it works again. A hidden rule against overusing it.
     * WHY: HG-7 (Decision). Deliberately not mentioned anywhere in the game.
     * HOW: The same as in the test above, with the gauntlet in the off hand and 1400 ticks instead of 1200.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 1600)
    public static void heimdallGauntlet_needsLongerInTheOffHand(GameTestHelper helper) {
        cooldown(helper, InteractionHand.OFF_HAND, 1400);
    }

    private static void cooldown(GameTestHelper helper, InteractionHand hand, int ticks) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("wearer", 0, 0, 0);
        player.setItemInHand(hand, new ItemStack(DRItems.HEIMDALL_GAUNTLET.get()));
        player.rightClick(hand);
        arena.expect(player.hasEffect(DREffects.BIFROST_PROTECTION.get()), "Set-up: the first use should work");
        arena.after(ticks - 10, () -> {
            player.rightClick(hand);
            arena.expect(!player.hasEffect(DREffects.BIFROST_PROTECTION.get()), "After " + (ticks - 10) + " ticks the gauntlet should still be on cooldown, but it worked");
        });
        arena.after(ticks + 5, () -> {
            player.rightClick(hand);
            arena.expect(player.hasEffect(DREffects.BIFROST_PROTECTION.get()), "After " + (ticks + 5) + " ticks the gauntlet should work again, but it did not");
            arena.succeed();
        });
    }

    /**
     * WHAT: A hunting zombie cannot hurt the wearer; every hit is dodged by jumping aside. Without the protection it does hurt.
     * WHY: HG-3 (Guide). "Virtually invulnerable".
     * HOW: A real husk hunts the standing wearer for ten seconds. The wearer must have been moved aside at least twice and must
     * have lost nothing. Then the protection is taken away and the same husk has to hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void heimdallGauntlet_dodgesAHuntingZombie(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wearer = wearer(arena, "wearer", 0, 0, 0);
        Husk husk = arena.spawn(EntityType.HUSK, 0, 0, 3);
        husk.setBaby(false);
        husk.setTarget(wearer);
        int[] jumps = {0};
        Vec3[] last = {wearer.position()};
        boolean[] over = {false};
        arena.everyTick(() -> {
            if (wearer.position().distanceTo(last[0]) > 0.5) {
                jumps[0]++;
            }
            last[0] = wearer.position();
            arena.expect(over[0] || wearer.getHealth() == 20, "The wearer should not lose health, but has " + wearer.getHealth());
        });
        arena.after(200, () -> {
            arena.expect(jumps[0] >= 2, "The wearer should have been moved out of the way of several hits, but that happened only " + jumps[0] + " times");
            over[0] = true;
            wearer.removeAllEffects();
            arena.when(() -> wearer.getHealth() < 20, arena::succeed);
        });
    }

    /**
     * WHAT: Sword hits of another player are dodged as well: no damage, and the wearer stands somewhere else.
     * WHY: HG-3 (Guide). Attacks of mobs and players are dodged.
     * HOW: An attacker with a netherite sword hits the wearer 20 times, always from the front; after every hit the wearer goes
     * back. The same hit on a player without the gauntlet must hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void heimdallGauntlet_dodgesSwordHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wearer = wearer(arena, "wearer", 0, 0, 0);
        TestPlayer bare = arena.player("bare", 10, 0, 10);
        TestPlayer attacker = arena.player("attacker", 0, 0, 2);
        attacker.hold(Items.NETHERITE_SWORD);
        attacker.face(wearer.getEyePosition());
        repeat(arena, 20, 2, i -> attacker.leftClick(wearer), i -> {
            double moved = arena.relative(wearer.position()).length();
            arena.expect(wearer.getHealth() == 20, "Hit " + i + " should be dodged, but the wearer has only " + wearer.getHealth() + " health");
            arena.expect(moved > 0.5, "Hit " + i + ": the wearer should be moved out of the way, but moved only " + moved + " blocks");
            putBack(arena, wearer, 0, 0, 0);
        }, () -> {
            attacker.moveTo(arena.at(10, 0, 12));
            attacker.leftClick(bare);
            arena.expect(bare.getHealth() < 20, "Set-up: the sword should hurt a player without the gauntlet");
            arena.succeed();
        });
    }

    /**
     * WHAT: The magic of an evoker and the explosion of a creeper do not hurt the wearer either.
     * WHY: HG-3 (Guide). "Virtually invulnerable".
     * HOW: Fangs under the feet of a wearer and of a player without gauntlet, and a creeper exploding next to another pair.
     * Only the players without the gauntlet may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void heimdallGauntlet_dodgesMagicAndExplosions(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer[] wearers = {wearer(arena, "wearer1", -12, 0, -12), wearer(arena, "wearer2", -12, 0, 12)};
        TestPlayer[] bare = {arena.player("bare1", 12, 0, -12), arena.player("bare2", 12, 0, 12)};
        for (int x = -12; x <= 12; x += 24) {
            Vec3 feet = arena.at(x, 0, -12);
            arena.add(new EvokerFangs(arena.level(), feet.x, feet.y, feet.z, 0, 0, arena.passive(EntityType.EVOKER, x, 0, -17)));
            Creeper creeper = arena.passive(EntityType.CREEPER, x, 0, 14);
            creeper.ignite();
        }
        arena.after(50, () -> {
            arena.expect(bare[0].getHealth() < 20 && bare[1].getHealth() < 20, "Set-up: fangs and explosion should hurt players without the gauntlet, health " + bare[0].getHealth() + " and " + bare[1].getHealth());
            arena.expect(wearers[0].getHealth() == 20, "The wearer lost " + (20 - wearers[0].getHealth()) + " health to evoker fangs");
            arena.expect(wearers[1].getHealth() == 20, "The wearer lost " + (20 - wearers[1].getHealth()) + " health to a creeper explosion");
            arena.succeed();
        });
    }

    /**
     * WHAT: Another player's thrown Mjölnir (with its lightning) and Leviathan Axe do not hurt the wearer.
     * WHY: HG-3 (Guide). Attacks of mobs and players are dodged.
     * HOW: Each weapon is thrown at a wearer from eight blocks away. To be sure that the throws hit at all, each is also thrown at
     * a player without the gauntlet.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void heimdallGauntlet_dodgesThrownHammerAndAxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        throwAtWearer(arena, DRItems.MJOLNIR.get(), -12, true);
        throwAtWearer(arena, DRItems.LEVIATHAN_AXE.get(), 12, true);
        arena.after(100, arena::succeed);
    }

    /**
     * WHAT: The lightning that another player's Mjölnir calls down does not hurt the wearer and does not set them on fire. Lightning that nobody
     * called, and Thor's, still does.
     * WHY: HG-3 (Guide), HG-8 (Decision). The dodge only jumps up to two blocks, and the lightning reaches further: it used to hit now and then.
     * HOW: The same lightning strikes right at a wearer, at a player without the gauntlet, and, called by nobody, at another wearer.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void heimdallGauntlet_dodgesMjolnirsLightning(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer thrower = arena.player("thrower", 0, 0, -14);
        TestPlayer wearer = wearer(arena, "wearer", -12, 0, 0);
        TestPlayer bare = arena.player("bare", 0, 0, 0);
        TestPlayer struckByNobody = wearer(arena, "unlucky", 12, 0, 0);
        float[] lowest = {20, 20, 20};
        boolean[] burned = {false};
        arena.everyTick(() -> {
            TestPlayer[] all = {wearer, bare, struckByNobody};
            for (int i = 0; i < all.length; i++) {
                lowest[i] = Math.min(lowest[i], all[i].getHealth());
            }
            burned[0] |= wearer.getRemainingFireTicks() > 0;
        });
        arena.after(5, () -> {
            ThrownMjolnir.spawnLightning(arena.level(), wearer.getOnPos(), thrower);
            ThrownMjolnir.spawnLightning(arena.level(), bare.getOnPos(), thrower);
            ThrownMjolnir.spawnLightning(arena.level(), struckByNobody.getOnPos(), null);
        });
        arena.after(40, () -> {
            arena.expect(lowest[1] < 20, "Set-up: the lightning should hurt a player without the gauntlet");
            arena.expect(lowest[0] == 20 && !burned[0], "The wearer should dodge the lightning of a thrown Mjölnir, but lost " + (20 - lowest[0]) + " health" + (burned[0] ? " and burned" : ""));
            arena.expect(lowest[2] < 20, "Lightning that no player called, like Thor's, should still hurt the wearer");
            arena.succeed();
        });
    }

    /**
     * WHAT: The Draupnir Spear gets through: it hurts the wearer when thrown and in the hand. It was made to beat Heimdall.
     * WHY: HG-8 (Decision).
     * HOW: A spear is thrown at a wearer from eight blocks away, and another wearer is stabbed. Both must be hurt, as players without the
     * gauntlet are. (That other weapons are dodged is checked by the tests above.)
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void heimdallGauntlet_doesNotStopDraupnirSpears(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        throwAtWearer(arena, DRItems.DRAUPNIR_SPEAR.get(), -12, false);
        TestPlayer wearer = wearer(arena, "wearer", 12, 0, -9);
        TestPlayer bare = arena.player("bare", 12, 0, 9);
        TestPlayer attacker = arena.player("attacker", 12, 0, 0);
        attacker.hold(DRItems.DRAUPNIR_SPEAR.get());
        arena.after(5, () -> {
            for (TestPlayer victim : new TestPlayer[]{bare, wearer}) {
                attacker.moveTo(victim.position().add(0, 0, 2));
                attacker.leftClick(victim);
            }
            arena.expect(bare.getHealth() < 20, "Set-up: the stab should hurt a player without the gauntlet");
            arena.expect(wearer.getHealth() < 20, "A stab with the Draupnir Spear should hurt the wearer");
        });
        arena.after(100, arena::succeed);
    }

    /** Throws a relic at a player with and one without the gauntlet, and checks after 90 ticks who was hurt. */
    private static void throwAtWearer(Arena arena, Item relic, double x, boolean dodged) {
        float[] lowest = {20, 20};
        for (int i = 0; i < 2; i++) {
            int bare = i;
            double z = bare == 1 ? 9 : -9;
            TestPlayer target = bare == 1 ? arena.player("bare", x, 0, z) : wearer(arena, "wearer", x, 0, z);
            arena.everyTick(() -> lowest[bare] = Math.min(lowest[bare], target.getHealth()));
            TestPlayer thrower = arena.player("thrower", x, 0, bare == 1 ? z + 8 : z - 8);
            thrower.hold(relic);
            thrower.face(target.getEyePosition().subtract(0, 0.4, 0));
            arena.after(3, () -> thrower.holdRightClickFor(20, () -> {
            }));
        }
        arena.after(90, () -> {
            arena.expect(lowest[1] < 20, "Set-up: the thrown " + relic + " should hurt a player without the gauntlet");
            arena.expect(dodged == (lowest[0] == 20), "The wearer should " + (dodged ? "dodge" : "be hurt by") + " a thrown " + relic + ", and lost " + (20 - lowest[0]) + " health");
        });
    }

    /**
     * WHAT: Thor cannot be dodged: his hammer strike hurts the wearer.
     * WHY: HG-8 (Decision).
     * HOW: Thor strikes at a wearer in front of him, and then at a player without the gauntlet in the same place. Both must be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH + "Thor", timeoutTicks = 300)
    public static void heimdallGauntlet_doesNotStopThor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = new ThorEntity(DREntitiyTypes.THOR.get(), arena.level());
        thor.setSummoningComplete(true); // before he enters the world: a Thor who is still arriving starts a thunderstorm, which disturbs other tests
        thor.goalSelector.removeAllGoals();
        thor.targetSelector.removeAllGoals();
        thor.moveTo(arena.at(0, 0, 0));
        arena.add(thor);
        TestPlayer wearer = wearer(arena, "wearer", 0, 0, 2.5);
        float[] lowest = {20, 20};
        arena.everyTick(() -> lowest[0] = Math.min(lowest[0], wearer.getHealth()));
        arena.after(3, () -> thor.startAttack(ThorAttackState.MELEE_ATTACK, wearer));
        arena.after(50, () -> {
            wearer.leave();
            TestPlayer bare = arena.player("bare", 0, 0, 2.5);
            arena.everyTick(() -> lowest[1] = Math.min(lowest[1], bare.getHealth()));
            thor.moveTo(arena.at(0, 0, 0));
            thor.startAttack(ThorAttackState.MELEE_ATTACK, bare);
        });
        arena.after(100, () -> {
            arena.expect(lowest[1] < 20, "Set-up: Thor's strike should hurt a player without the gauntlet");
            arena.expect(lowest[0] < 20, "Thor's hammer strike should hurt the wearer");
            arena.succeed();
        });
    }

    /**
     * WHAT: Projectiles the wearer dodges fly on and hit whoever stands behind.
     * WHY: HG-4 (Changes).
     * HOW: An arrow, a trident and a blaze's fireball fly at three wearers with a dummy four blocks behind each. The wearers must
     * stay unhurt and the dummies must be hit. An arrow at a player without the gauntlet must stop there and not reach the dummy.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void heimdallGauntlet_letsProjectilesFlyOn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        String[] names = {"arrow", "trident", "fireball", "arrow (no gauntlet)"};
        TestPlayer[] targets = new TestPlayer[4];
        Husk[] behind = new Husk[4];
        for (int i = 0; i < 4; i++) {
            double x = -15 + 10 * i;
            targets[i] = i < 3 ? wearer(arena, "wearer" + i, x, 0, 4) : arena.player("bare", x, 0, 4);
            behind[i] = arena.dummy(x, 0, 0, 100);
            Husk shooter = arena.dummy(x, 0, 13, 100);
            int kind = i;
            arena.after(5, () -> {
                Projectile projectile = switch (kind) {
                    case 1 -> new ThrownTrident(arena.level(), shooter, new ItemStack(Items.TRIDENT));
                    case 2 -> new SmallFireball(arena.level(), shooter, 0, 0, -1);
                    default -> new Arrow(arena.level(), shooter);
                };
                projectile.setPos(arena.at(x, 1.3, 11));
                if (kind != 2) {
                    projectile.shoot(0, 0.03, -1, 2.5F, 0);
                }
                arena.add(projectile);
            });
        }
        arena.after(50, () -> {
            arena.expect(targets[3].getHealth() < 20 && behind[3].getHealth() == 100, "Set-up: without the gauntlet the arrow should hit the player and stop there");
            for (int i = 0; i < 3; i++) {
                arena.expect(targets[i].getHealth() == 20, "The wearer should dodge the " + names[i] + ", but lost " + (20 - targets[i].getHealth()) + " health");
                arena.expect(behind[i].getHealth() < 100, "The dodged " + names[i] + " should fly on and hit the dummy behind the wearer");
            }
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- where a dodge may end

    /**
     * WHAT: A dodge between walls and pillars or below a low ceiling never ends inside a block.
     * WHY: HG-5 (Minecraft: a protection must not kill you).
     * HOW: One wearer stands in a forest of stone pillars of different heights, another one in a tunnel one block wide and two
     * high. Both dodge 90 hits from all sides. After every dodge no part of the wearer may be inside a block.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_neverDodgesIntoWalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if ((x + z) % 2 != 0) {
                    for (int y = 0; y < 1 + Math.floorMod(x * 5 + z * 3, 4); y++) {
                        arena.setBlock(x - 10, y, z, Blocks.STONE);
                    }
                }
                for (int y = 0; y < 4; y++) {
                    if (x != 0 || y >= 2) {
                        arena.setBlock(x + 10, y, z, Blocks.STONE);
                    }
                }
            }
        }
        TestPlayer[] wearers = {wearer(arena, "forest", -10, 0, 0), wearer(arena, "tunnel", 10, 0, 0)};
        Husk attacker = attacker(arena);
        int[] stuck = {0, 0};
        int[] moved = {0};
        String[] example = {""};
        repeat(arena, 90, 2, i -> {
            for (TestPlayer wearer : wearers) {
                hitFromSide(arena, attacker, wearer, i);
            }
        }, i -> {
            for (TestPlayer wearer : wearers) {
                String where = wearer.getName().getString() + ", dodge " + i + ": ";
                Vec3 spot = arena.relative(wearer.position());
                moved[0] += spot.distanceTo(new Vec3(wearer == wearers[0] ? -10 : 10, 0, 0)) > 0.01 ? 1 : 0;
                if (!arena.level().noCollision(wearer)) {
                    stuck[0]++;
                    stuck[1] += wearer.isInWall() ? 1 : 0;
                    example[0] = where + spot;
                }
                wearer.setHealth(20);
                putBack(arena, wearer, wearer == wearers[0] ? -10 : 10, 0, 0);
            }
        }, () -> {
            arena.expect(moved[0] >= 90, "Set-up: most hits should make the wearer dodge, but only " + moved[0] + " of 180 did");
            arena.expect(stuck[0] == 0, stuck[0] + " of 180 dodges ended with the wearer stuck in a wall, " + stuck[1] + " of them with the head, which suffocates; for example " + example[0]);
            arena.succeed();
        });
    }

    /**
     * WHAT: Dodging on a one block wide pillar or on a small platform high above the ground never makes the wearer fall.
     * WHY: HG-5 (Minecraft: a protection must not kill you).
     * HOW: One wearer stands on a pillar top, one on a platform of 3 x 3 blocks, both 30 blocks above the ground (a fall from
     * there is deadly). Both dodge 55 hits from all sides; a moment after each dodge they must still be up there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_neverDodgesIntoAnAbyss(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.setBlock(-10, 29, 0, Blocks.STONE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                arena.setBlock(10 + x, 29, z, Blocks.STONE);
            }
        }
        TestPlayer[] wearers = {wearer(arena, "pillar", -10, 30, 0), wearer(arena, "platform", 10, 30, 0)};
        Husk attacker = attacker(arena);
        repeat(arena, 55, 4, i -> {
            for (TestPlayer wearer : wearers) {
                hitFromSide(arena, attacker, wearer, i);
            }
        }, i -> {
            for (TestPlayer wearer : wearers) {
                String where = wearer.getName().getString() + ", dodge " + i + ": ";
                Vec3 spot = arena.relative(wearer.position());
                arena.expect(wearer.getHealth() == 20, where + "the hit should be dodged, health is " + wearer.getHealth());
                arena.expect(wearer.isOnGround() && spot.y > 29.9, where + "the wearer fell off and is now at " + spot);
                putBack(arena, wearer, wearer == wearers[0] ? -10 : 10, 30, 0);
            }
        }, arena::succeed);
    }

    /**
     * WHAT: Dodging next to a deep lake of lava never ends in the lava.
     * WHY: HG-3, HG-5 ("to a safe spot"; a protection must not kill you).
     * HOW: The wearer stands on an island of 3 x 3 blocks in lava two blocks deep and dodges 55 hits from all sides. A moment after
     * each dodge the wearer must not be in lava or burning.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_neverDodgesIntoDeepLava(GameTestHelper helper) {
        dodgeNextToLava(helper, Blocks.LAVA);
    }

    /**
     * WHAT: Dodging next to a shallow puddle of lava never ends in the lava either.
     * WHY: HG-3, HG-5 ("to a safe spot"; a protection must not kill you).
     * HOW: The same as above, but the lava is only one block deep with solid stone below, as usual for lava on the surface.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_neverDodgesIntoShallowLava(GameTestHelper helper) {
        dodgeNextToLava(helper, Blocks.STONE);
    }

    private static void dodgeNextToLava(GameTestHelper helper, Block belowTheLava) {
        Arena arena = Arena.of(helper);
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean island = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                arena.setBlock(x, -2, z, island ? Blocks.STONE : belowTheLava);
                arena.setBlock(x, -1, z, island ? Blocks.STONE : Blocks.LAVA);
            }
        }
        TestPlayer wearer = wearer(arena, "wearer", 0, 0, 0);
        Husk attacker = attacker(arena);
        int[] burnt = {0};
        repeat(arena, 55, 4, i -> hitFromSide(arena, attacker, wearer, i), i -> {
            if (wearer.isInLava() || wearer.isOnFire() || wearer.getHealth() < 20) {
                burnt[0]++;
            }
            wearer.clearFire();
            wearer.setHealth(20);
            putBack(arena, wearer, 0, 0, 0);
        }, () -> {
            arena.expect(burnt[0] == 0, burnt[0] + " of 55 dodges put the wearer into the lava");
            arena.succeed();
        });
    }

    /**
     * WHAT: Once the 15 seconds are over, attacks hurt again.
     * WHY: HG-6 (Guide).
     * HOW: The same mob hits the wearer after 290 ticks (dodged) and after 305 ticks (must hurt).
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void heimdallGauntlet_stopsProtectingAfter15Seconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer wearer = wearer(arena, "wearer", 0, 0, 0);
        Husk attacker = arena.dummy(0, 0, 1.5, 100);
        arena.after(290, () -> {
            attacker.doHurtTarget(wearer);
            arena.expect(wearer.getHealth() == 20, "After 290 ticks the hit should still be dodged, health is " + wearer.getHealth());
        });
        arena.after(305, () -> {
            attacker.doHurtTarget(wearer);
            arena.expect(wearer.getHealth() < 20, "After 305 ticks the hit should hurt again");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- helpers

    /** A player who has just used the gauntlet. */
    private static TestPlayer wearer(Arena arena, String name, double x, double y, double z) {
        TestPlayer player = arena.player(name, x, y, z);
        player.hold(DRItems.HEIMDALL_GAUNTLET.get());
        player.rightClick();
        arena.expect(player.hasEffect(DREffects.BIFROST_PROTECTION.get()), "Set-up: using the gauntlet should give Bifrost Protection");
        return player;
    }

    /** Waits in the corner of a large arena and comes over only for its hits, so that it does not push anyone around. */
    private static Husk attacker(Arena arena) {
        return arena.dummy(18, 0, 18, 1000);
    }

    /** One hit from one block away; the number decides from which of the four sides. */
    private static void hitFromSide(Arena arena, Husk attacker, TestPlayer victim, int number) {
        double[][] sides = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        double[] side = sides[number % 4];
        attacker.moveTo(victim.position().add(side[0], 0, side[1]));
        attacker.doHurtTarget(victim);
        attacker.moveTo(arena.at(18, 0, 18));
    }

    private static void putBack(Arena arena, TestPlayer player, double x, double y, double z) {
        player.moveTo(arena.at(x, y, z));
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    private interface Step {
        void run(int number);
    }

    /** Does {@code attack} and, {@code pause} ticks later, {@code check}; so many times one after the other, then {@code end}. */
    private static void repeat(Arena arena, int times, int pause, Step attack, Step check, Runnable end) {
        repeat(arena, 1, times, pause, attack, check, end);
    }

    private static void repeat(Arena arena, int number, int times, int pause, Step attack, Step check, Runnable end) {
        attack.run(number);
        arena.after(pause, () -> {
            check.run(number);
            if (number == times) {
                end.run();
            } else {
                arena.after(1, () -> repeat(arena, number + 1, times, pause, attack, check, end));
            }
        });
    }
}
