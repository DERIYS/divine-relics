package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.HammerPull;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.GameRules;

/**
 * The Yggdrasil Branch: making allies, and which attacks of whom spare them. In every test a stranger gets the same attack
 * as the ally. Only if the stranger is hurt, the ally's good health means something.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class YggdrasilBranchTests {
    private static final float HEALTH = 200;

    // ================================================================ making allies

    /**
     * WHAT: A right-click with the branch makes a creature an ally, the next one ends that. The chat tells the player both
     * times, with the creature's name.
     * WHY: YB-1 (Guide, Text).
     * HOW: The player clicks a husk named "Fenrir" twice. After each click there must be exactly one new chat line with its
     * name, saying "Added" or "Removed". After each click a Motosignir wave shows whether the husk is really an ally.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 500)
    public static void yggdrasilBranch_makesAndRemovesAllies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk husk = victim(arena, 0, 0, 4);
        husk.setCustomName(net.minecraft.network.chat.Component.literal("Fenrir"));
        owner.clearMailbox();
        useBranchOn(owner, husk);
        expectOneChatLine(arena, owner, "Added");
        motosignir(owner);
        arena.after(20, () -> {
            arena.expect(husk.getHealth() == HEALTH, "The husk was just made an ally, but the wave did " + lost(husk) + " damage");
            useBranchOn(owner, husk);
            expectOneChatLine(arena, owner, "Removed");
            arena.when(() -> !owner.getCooldowns().isOnCooldown(DRItems.MOTOSIGNIR.get()), () -> {
                motosignir(owner);
                arena.after(20, () -> {
                    arena.expect(husk.getHealth() < HEALTH, "The husk is no ally any more, so the wave should hurt it");
                    arena.succeed();
                });
            });
        });
    }

    // ================================================================ what allies are safe from

    /**
     * WHAT: Mjölnir flies through an ally without hurting it, on the way out and on the way back.
     * WHY: YB-2 (Guide).
     * HOW: The owner throws the hammer first at the ally and then at a stranger, and calls it back each time. Five seconds
     * after each throw the ally must have full health, the stranger not.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 600)
    public static void yggdrasilBranch_alliesAreSafeFromMjolnir(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", -10, 0, -14);
        Husk ally = victim(arena, -10, 0, 0);
        Husk stranger = victim(arena, 10, 0, 0);
        useBranchOn(owner, ally);
        for (int x = -12; x <= -8; x++) { // the hammer flies on after the ally; without this wall it would leave the arena
            for (int y = 0; y <= 3; y++) {
                arena.setBlock(x, y, 12, Blocks.BEDROCK);
            }
        }
        throwAndCallBack(arena, owner, DRItems.MJOLNIR.get(), ally.position().add(0, 1.4, 0), () -> {
            arena.expect(ally.getHealth() == HEALTH, "The hammer hurt the ally: " + lost(ally) + " damage");
            owner.setPos(arena.at(10, 0, -14));
            throwAndCallBack(arena, owner, DRItems.MJOLNIR.get(), stranger.position().add(0, 1.4, 0), () -> onlyTheStrangerIsHurt(arena, ally, stranger, "The hammer"));
        });
    }

    /**
     * WHAT: The strike and the lightning around the place where Mjölnir lands do not hurt an ally.
     * WHY: YB-2 (Guide).
     * HOW: Three allies and three strangers stand in a circle, 2.5 blocks around the place where the hammer lands. Every
     * stranger must be hurt, no ally may lose any health. (Nobody can burn here; the next test looks at the fire.)
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_alliesAreSafeFromMjolnirsStrike(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -5);
        List<Husk> allies = new ArrayList<>();
        List<Husk> strangers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double angle = Math.toRadians(60 * i);
            Husk husk = victim(arena, 2.5 * Math.cos(angle), 0, 2.5 * Math.sin(angle));
            if (i % 2 == 0) {
                allies.add(husk);
                useBranchOn(owner, husk);
            } else {
                strangers.add(husk);
            }
        }
        throwAt(arena, owner, DRItems.MJOLNIR.get(), arena.at(0, 0, 0), () -> arena.after(80, () -> {
            strangers.forEach(stranger -> arena.expect(stranger.getHealth() < HEALTH, "The strike should hurt every stranger, so this test proves nothing"));
            allies.forEach(ally -> arena.expect(ally.getHealth() == HEALTH, "The strike hurt an ally: " + lost(ally) + " damage"));
            arena.succeed();
        }));
    }

    /**
     * WHAT: The owner's hammer and its lightning do not set allies on fire. A fire that burns on the ground is a different matter: whoever
     * steps into it burns, allies as well.
     * WHY: YB-6 (Decision).
     * HOW: The game rule that lets fire appear and spread is switched off, so the lightning leaves no flames on the ground. The hammer strikes a
     * group of allies and strangers: the strangers must be on fire, no ally may be. Then a flame is lit under one ally, who must burn.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasilFire", timeoutTicks = 300)
    public static void yggdrasilBranch_weaponsDoNotSetAlliesOnFire(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        GameRules.BooleanValue fireRule = arena.level().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean before = fireRule.get();
        fireRule.set(false, arena.level().getServer());
        TestPlayer owner = arena.player("owner", 0, 0, -6);
        List<Husk> allies = new ArrayList<>();
        List<Husk> strangers = new ArrayList<>();
        for (int x : new int[]{-2, -1, 1, 2}) { // the middle row stays free for the hammer
            for (int z = -2; z <= 2; z++) {
                Husk husk = victim(arena, x, 0, z);
                husk.removeAllEffects(); // these ones can burn
                if (z % 2 != 0) {
                    strangers.add(husk);
                } else {
                    allies.add(husk);
                    useBranchOn(owner, husk);
                }
            }
        }
        throwAt(arena, owner, DRItems.MJOLNIR.get(), arena.at(0, 0, 0), () -> arena.after(10, () -> {
            fireRule.set(before, arena.level().getServer());
            arena.expect(strangers.stream().allMatch(LivingEntity::isOnFire), "Set-up: the lightning should set the strangers on fire");
            arena.expect(allies.stream().noneMatch(LivingEntity::isOnFire), allies.stream().filter(LivingEntity::isOnFire).count() + " of " + allies.size() + " allies were set on fire");
            Husk unlucky = allies.get(0);
            arena.level().setBlockAndUpdate(unlucky.blockPosition(), Blocks.FIRE.defaultBlockState());
            arena.after(5, () -> {
                arena.expect(unlucky.isOnFire(), "An ally who stands in a fire on the ground should burn like everybody else");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Diving down with Mjölnir does not hurt an ally beside the landing spot.
     * WHY: YB-2 (Guide).
     * HOW: The owner is pulled straight up by the hammer and lands between an ally and a stranger. Only the stranger may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 300)
    public static void yggdrasilBranch_alliesAreSafeFromTheDive(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk ally = victim(arena, 2, 0, 0);
        Husk stranger = victim(arena, -2, 0, 0);
        useBranchOn(owner, ally);
        HammerPull.up(arena, owner, () -> arena.after(5, () -> arena.when(owner::isOnGround, () -> arena.after(10, () -> onlyTheStrangerIsHurt(arena, ally, stranger, "The dive")))));
    }

    /**
     * WHAT: The thrown Leviathan Axe does not hurt an ally, neither by the hit nor by the frost afterwards.
     * WHY: YB-2 (Guide).
     * HOW: The owner throws the axe first through the ally, then through a stranger, and calls it back each time. The health
     * is checked five seconds after the throw, when freezing would long have done damage.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 600)
    public static void yggdrasilBranch_alliesAreSafeFromTheThrownAxe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", -8, 0, -12);
        Husk ally = victim(arena, -8, 0, 0);
        Husk stranger = victim(arena, 8, 0, 0);
        useBranchOn(owner, ally);
        throwAndCallBack(arena, owner, DRItems.LEVIATHAN_AXE.get(), ally.position().add(0, 1.2, 0), () -> {
            arena.expect(ally.getHealth() == HEALTH, "The axe hurt the ally: " + lost(ally) + " damage");
            owner.setPos(arena.at(8, 0, -12));
            throwAndCallBack(arena, owner, DRItems.LEVIATHAN_AXE.get(), stranger.position().add(0, 1.2, 0), () -> onlyTheStrangerIsHurt(arena, ally, stranger, "The axe"));
        });
    }

    /**
     * WHAT: Neither a thrown Draupnir spear nor its explosion hurts an ally.
     * WHY: YB-2 (Guide).
     * HOW: The owner throws one spear at the ally and one at a stranger standing 12 blocks away, waits, and then detonates
     * both. After the throws and again after the explosions only the stranger may have lost health.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 300)
    public static void yggdrasilBranch_alliesAreSafeFromDraupnirSpears(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -10);
        Husk ally = victim(arena, -6, 0, 0);
        Husk stranger = victim(arena, 6, 0, 0);
        useBranchOn(owner, ally);
        Item spear = DRItems.DRAUPNIR_SPEAR.get();
        throwAt(arena, owner, spear, ally.position().add(0, 1.2, 0), () -> arena.after(15, () -> throwAt(arena, owner, spear, stranger.position().add(0, 1.2, 0), () -> arena.after(20, () -> {
            arena.expect(ally.getHealth() == HEALTH, "The thrown spear hurt the ally: " + lost(ally) + " damage");
            arena.expect(stranger.getHealth() < HEALTH, "The thrown spear should hurt the stranger");
            float afterTheThrow = stranger.getHealth();
            // The spear flies past the ally or falls down beside it, so the ally is put next to the stranger for the explosion.
            ally.setPos(stranger.position().add(1, 0, 0));
            owner.setShiftKeyDown(true);
            owner.rightClick();
            arena.after(30, () -> {
                arena.expect(stranger.getHealth() < afterTheThrow, "The explosion should hurt the stranger");
                onlyTheStrangerIsHurt(arena, ally, stranger, "The spear's explosion");
            });
        }))));
    }

    /**
     * WHAT: The wave of Motosignir does not hurt an ally.
     * WHY: YB-2 (Guide).
     * HOW: Ally and stranger stand equally close, 4 blocks from the owner. Only the stranger may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil")
    public static void yggdrasilBranch_alliesAreSafeFromMotosignir(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk ally = victim(arena, 4, 0, 0);
        Husk stranger = victim(arena, -4, 0, 0);
        useBranchOn(owner, ally);
        motosignir(owner);
        arena.after(20, () -> onlyTheStrangerIsHurt(arena, ally, stranger, "The wave"));
    }

    /**
     * WHAT: Another player can be an ally too.
     * WHY: YB-1, YB-2 (Guide: "allies").
     * HOW: The owner uses the branch on one of two players and throws Mjölnir at the ground between them. Only the other
     * one may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_playersCanBeAllies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, -5);
        TestPlayer ally = arena.player("ally", 3, 0, 0);
        TestPlayer stranger = arena.player("stranger", -3, 0, 0);
        ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000)); // burning ground is not the question here
        useBranchOn(owner, ally);
        arena.everyTick(() -> arena.expect(ally.getHealth() == 20, "Mjölnir hurt the allied player, health is " + ally.getHealth()));
        throwAt(arena, owner, DRItems.MJOLNIR.get(), arena.at(0, 0, 0), () -> arena.after(10, () -> {
            arena.expect(stranger.getHealth() < 20, "The strike should hurt the player who is no ally");
            arena.after(60, arena::succeed);
        }));
    }

    // ================================================================ what still hurts them

    /**
     * WHAT: Hitting an ally with the left mouse button hurts as always.
     * WHY: YB-3 (Guide).
     * HOW: Ally and stranger are each hit once with Mjölnir, the Leviathan Axe and the Draupnir Spear. Both must lose the
     * same health with each of them.
     */
    @GameTest(template = Arena.SMALL, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_meleeStillHurtsAllies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        List<Item> weapons = List.of(DRItems.MJOLNIR.get(), DRItems.LEVIATHAN_AXE.get(), DRItems.DRAUPNIR_SPEAR.get());
        for (int i = 0; i < weapons.size(); i++) {
            ItemStack weapon = new ItemStack(weapons.get(i));
            arena.after(1 + 20 * i, () -> {
                Husk ally = victim(arena, 2, 0, 0);
                Husk stranger = victim(arena, -2, 0, 0);
                useBranchOn(owner, ally);
                owner.hold(weapon);
                arena.after(5, () -> {
                    owner.leftClick(ally);
                    owner.leftClick(stranger);
                    String name = weapon.getHoverName().getString();
                    arena.expect(lost(stranger) > 5, name + " should hurt a stranger in melee");
                    arena.expectNear(lost(ally), lost(stranger), 0.5, "Melee damage of " + name + " to an ally");
                    ally.discard();
                    stranger.discard();
                });
            });
        }
        arena.after(80, arena::succeed);
    }

    /**
     * WHAT: Hitting an ally with Mjölnir hurts as always, also right after a flight that ended in water.
     * WHY: YB-3 (Guide).
     * HOW: The owner is pulled up by the hammer and comes down in a small pool. Two seconds later the owner hits an ally and a
     * stranger, who stand beside the pool, once each. Both must lose the same health.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 300)
    public static void yggdrasilBranch_meleeStillHurtsAlliesAfterAFlight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk ally = victim(arena, 3.5, 0, 0);
        Husk stranger = victim(arena, -3.5, 0, 0);
        useBranchOn(owner, ally);
        HammerPull.up(arena, owner, () -> arena.after(5, () -> {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    for (int y = 0; y <= 2; y++) {
                        arena.setBlock(x, y, z, Math.abs(x) == 2 || Math.abs(z) == 2 ? Blocks.GLASS : Blocks.WATER);
                    }
                }
            }
            arena.when(owner::isInWater, () -> arena.after(40, () -> {
                arena.expect(!owner.isDeadOrDying(), "Falling into water should not hurt the owner");
                owner.leftClick(ally);
                owner.leftClick(stranger);
                arena.expect(lost(stranger) > 20, "The hammer should hurt a stranger in melee, but did " + lost(stranger) + " damage");
                arena.expectNear(lost(ally), lost(stranger), 0.5, "Melee damage to an ally after the flight");
                arena.succeed();
            }));
        }));
    }

    /**
     * WHAT: Only the owner's own relics spare the ally. Mjölnir thrown by somebody else hurts it.
     * WHY: YB-5 (Guide: "your divine relics").
     * HOW: A husk is the owner's ally. Another player throws Mjölnir at it.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_doesNotStopOtherPlayersRelics(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 10, 0, -12);
        TestPlayer other = arena.player("other", 0, 0, -12);
        Husk ally = victim(arena, 0, 0, 0);
        useBranchOn(owner, ally);
        throwAt(arena, other, DRItems.MJOLNIR.get(), ally.position().add(0, 1.4, 0), () -> arena.after(10, () -> {
            arena.expect(lost(ally) > 20, "The husk is not the thrower's ally and should take the full hit, but lost " + lost(ally));
            arena.succeed();
        }));
    }

    // ================================================================ how long the bond lasts

    /**
     * WHAT: The owner's death does not end the bond.
     * WHY: YB-4 (Changes).
     * HOW: The owner makes an ally, dies and respawns. Then a Motosignir wave may hurt only the stranger.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_bondSurvivesDeath(GameTestHelper helper) {
        bondSurvives(helper, owner -> {
            owner.hurt(DamageSource.OUT_OF_WORLD, 1000);
            return owner.respawn(owner.position());
        });
    }

    /**
     * WHAT: Coming back from the End does not end the bond.
     * WHY: YB-4 (Minecraft: what you own stays).
     * HOW: Like the test before, but the owner leaves the End through its exit portal instead of dying.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_bondSurvivesTheEnd(GameTestHelper helper) {
        bondSurvives(helper, owner -> owner.returnFromTheEnd(owner.position()));
    }

    /**
     * WHAT: Leaving and joining the server again does not end the bond.
     * WHY: YB-4 (Minecraft: what you own stays).
     * HOW: Like the test before, but the owner disconnects and comes back with the saved player data.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_bondSurvivesReconnecting(GameTestHelper helper) {
        bondSurvives(helper, TestPlayer::reconnect);
    }

    /**
     * WHAT: An allied player who dies or reconnects is still an ally afterwards.
     * WHY: YB-4 (Minecraft: what you own stays).
     * HOW: The owner makes a player an ally. That player dies, respawns, disconnects and joins again. Then a Motosignir
     * wave may hurt only the stranger.
     */
    @GameTest(template = Arena.LARGE, batch = "yggdrasil", timeoutTicks = 200)
    public static void yggdrasilBranch_alliedPlayerStaysAnAlly(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        TestPlayer friend = arena.player("friend", 4, 0, 0);
        Husk stranger = victim(arena, -4, 0, 0);
        useBranchOn(owner, friend);
        friend.hurt(DamageSource.OUT_OF_WORLD, 1000);
        TestPlayer sameFriend = friend.respawn(arena.at(4, 0, 0)).reconnect();
        arena.after(20, () -> {
            float before = sameFriend.getHealth();
            motosignir(owner);
            arena.after(20, () -> {
                arena.expect(stranger.getHealth() < HEALTH, "The wave should hurt the stranger");
                arena.expect(sameFriend.getHealth() == before, "The wave hurt the allied player: " + TestPlayer.lost(sameFriend, before) + " damage");
                arena.succeed();
            });
        });
    }

    // ================================================================ helpers

    private static void bondSurvives(GameTestHelper helper, UnaryOperator<TestPlayer> whatHappensToTheOwner) {
        Arena arena = Arena.of(helper);
        TestPlayer owner = arena.player("owner", 0, 0, 0);
        Husk ally = victim(arena, 4, 0, 0);
        Husk stranger = victim(arena, -4, 0, 0);
        useBranchOn(owner, ally);
        TestPlayer sameOwner = whatHappensToTheOwner.apply(owner);
        arena.after(20, () -> {
            motosignir(sameOwner);
            arena.after(20, () -> onlyTheStrangerIsHurt(arena, ally, stranger, "The wave"));
        });
    }

    /** A husk with a lot of health that stays where it is and cannot burn. */
    private static Husk victim(Arena arena, double x, double y, double z) {
        Husk husk = arena.dummy(x, y, z, HEALTH);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        return husk;
    }

    private static float lost(LivingEntity victim) {
        return HEALTH - victim.getHealth();
    }

    private static void onlyTheStrangerIsHurt(Arena arena, Husk ally, Husk stranger, String what) {
        arena.expect(stranger.getHealth() < HEALTH, what + " should hurt the stranger, so this test proves nothing");
        arena.expect(ally.getHealth() == HEALTH, what + " hurt the ally: " + lost(ally) + " damage");
        arena.succeed();
    }

    /** Right-clicks with the branch and puts it away again. */
    private static void useBranchOn(TestPlayer owner, LivingEntity target) {
        ItemStack before = owner.getMainHandItem();
        owner.hold(DRItems.YGGDRASIL_BRANCH.get());
        owner.rightClickEntity(target);
        owner.hold(before);
    }

    private static void motosignir(TestPlayer owner) {
        owner.hold(DRItems.MOTOSIGNIR.get());
        owner.rightClick();
    }

    private static void throwAt(Arena arena, TestPlayer owner, Item relic, Vec3 target, Runnable afterThrow) {
        if (!owner.getMainHandItem().is(relic)) {
            owner.hold(relic);
        }
        owner.face(target);
        owner.holdRightClickFor(15, afterThrow);
    }

    /** Throws, calls the relic back after one second, and goes on when it is back and can be thrown again (at least five seconds). */
    private static void throwAndCallBack(Arena arena, TestPlayer owner, Item relic, Vec3 target, Runnable then) {
        throwAt(arena, owner, relic, target, () -> {
            arena.after(20, owner::rightClickWithEmptyHand);
            arena.after(100, () -> arena.when(() -> owner.getInventory().countItem(relic) == 1 && !owner.getCooldowns().isOnCooldown(relic), () -> {
                ItemStack back = owner.getInventory().items.stream().filter(stack -> stack.is(relic)).findFirst().orElseThrow();
                owner.getInventory().removeItem(back);
                owner.hold(back);
                then.run();
            }));
        });
    }

    private static void expectOneChatLine(Arena arena, TestPlayer owner, String word) {
        // Other tests run at the same time, so the chat also has lines about other things.
        List<String> lines = owner.chat().stream().filter(line -> line.contains("Fenrir")).toList();
        arena.expect(lines.size() == 1 && lines.get(0).toLowerCase(Locale.ROOT).contains(word.toLowerCase(Locale.ROOT)),
                "The chat should have one line saying \"" + word + "\" with the creature's name, but shows " + lines);
        owner.clearMailbox();
    }
}
