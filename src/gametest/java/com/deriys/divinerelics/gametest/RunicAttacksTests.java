package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.capabilities.teammates.TeammatesProvider;
import com.deriys.divinerelics.core.networking.packets.RunicRestS2CPacket;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.BladesPlayer;
import com.deriys.divinerelics.gametest.support.HammerPull;
import com.deriys.divinerelics.gametest.support.RunicPlayer;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.DraupnirSpear;
import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceField;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicServer;
import com.deriys.divinerelics.runic.Runes;
import com.deriys.divinerelics.runic.Whirlwind;
import com.deriys.divinerelics.runic.strikes.ArtilleryOfTheAncients;
import com.deriys.divinerelics.runic.strikes.WrathOfTheFrostAncient;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.deriys.divinerelics.gametest.support.TestPlayer.lost;
import static com.deriys.divinerelics.runic.RunicAttack.*;

/**
 * The runic attacks of the Leviathan Axe, the Draupnir Spear, the Blades of Chaos and Mjölnir (promises RU-1 to RU-31). The tests play with the keys of a real client, see
 * {@link RunicPlayer}.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class RunicAttacksTests {
    private static final String BATCH = "runicAttacks";
    private static final int READY = 5;
    /** Whoever has 200 or more counts as too heavy to be lifted or frozen. */
    private static final double MUCH = 199.0D;

    /** What is left of a damage from the settings, because the strength of all runic attacks is set to 0.6. */
    private static double really(double damage) {
        return 0.6D * damage;
    }

    private static String about(double number) {
        return String.format(Locale.ROOT, "%.1f", number);
    }

    /** How far in front of the player an enemy stands so that the attack hits fully. */
    private static double inFront(RunicAttack attack) {
        return switch (attack) {
            case THRUST_OF_A_THOUSAND_SOLDIERS -> 2.6D;
            case HULDRA_CHARGE, FINGER_OF_RUIN, HELIOS_FLARE, ARTILLERY_OF_THE_ANCIENTS, HUNT_OF_MJOLNIR, FALLEN_STAR -> 5.5D;
            case METEORIC_SLAM -> 4.8D;
            default -> 3.3D;
        };
    }

    /** Lets a player use all light or all heavy attacks one after the other, each against somebody new, and tells how much health each of them took. */
    private static void tryAll(Arena arena, boolean heavy, Function<RunicAttack, LivingEntity> victim, Consumer<Map<RunicAttack, Double>> result) {
        List<RunicAttack> attacks = Arrays.stream(RunicAttack.values()).filter(attack -> attack.heavy == heavy).toList();
        tryNext(arena, attacks, 0, victim, new EnumMap<>(RunicAttack.class), result);
    }

    private static void tryNext(Arena arena, List<RunicAttack> attacks, int number, Function<RunicAttack, LivingEntity> victim, Map<RunicAttack, Double> damage, Consumer<Map<RunicAttack, Double>> result) {
        if (number >= attacks.size()) {
            result.accept(damage);
            return;
        }
        RunicAttack attack = attacks.get(number);
        LivingEntity target = victim.apply(attack);
        arena.watch(attack.name(), target);
        TestPlayer player = arena.player("kratos" + number, 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, attack);
        arena.after(READY, () -> runes.perform(attack, () -> arena.after(attack == FINGER_OF_RUIN ? 80 : 40, () -> { // meteors and the whirlwind go on by themselves
            damage.put(attack, lost(target));
            target.discard();
            player.leave(); // and with them everything that they have left behind
            arena.after(3, () -> tryNext(arena, attacks, number + 1, victim, damage, result));
        })));
    }

    private static void expectDamage(Arena arena, Map<RunicAttack, Double> damage, double least, double most) {
        damage.forEach((attack, lost) -> arena.expect(lost >= least && lost <= most, attack + " should do " + about(least) + " to " + about(most) + " damage, but did " + about(lost) + ": " + arena.whoHurt(attack.name()) + ". All of them: " + damage));
        arena.succeed();
    }

    /** Somebody with the health and armor of Thor, because Thor himself would fight back. */
    private static LivingEntity armored(Arena arena, RunicAttack attack) {
        Mob golem = arena.passive(EntityType.IRON_GOLEM, 0, 0, inFront(attack));
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
        golem.getAttribute(Attributes.ARMOR).setBaseValue(20);
        golem.setHealth(600);
        return golem;
    }

    // ---------------------------------------------------------------- damage

    /**
     * WHAT: Every light runic attack does between 26 and 40 damage to one enemy without armor. All heavy ones do more, see the next test.
     * WHY: RU-3 (Decision: "make sure that the heavy ones are more powerful than the light ones").
     * HOW: All light attacks, one after the other, each against a husk with a lot of health right in front.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 3000)
    public static void runicAttacks_damageOfTheLightOnes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        tryAll(arena, false, attack -> arena.dummy(0, 0, inFront(attack), MUCH), damage -> expectDamage(arena, damage, 26, 42));
    }

    /**
     * WHAT: Every heavy runic attack does between 50 and 85 damage to one enemy without armor.
     * WHY: RU-3 (Decision).
     * HOW: The same with all heavy attacks. Fire on the victim may add a little.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 3000)
    public static void runicAttacks_damageOfTheHeavyOnes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        tryAll(arena, true, attack -> arena.dummy(0, 0, inFront(attack), MUCH), damage -> expectDamage(arena, damage, 50, 90));
    }

    /**
     * WHAT: Behind Thor's armor no light runic attack does more than 25 damage. All heavy ones do more, see the next test.
     * WHY: RU-3 (Decision).
     * HOW: All light attacks against an iron golem with the health and armor of Thor.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 3000)
    public static void runicAttacks_lightOnesAgainstArmor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        tryAll(arena, false, attack -> armored(arena, attack), damage -> expectDamage(arena, damage, 8, 25));
    }

    /**
     * WHAT: Behind Thor's armor every heavy runic attack still does more than 25 damage.
     * WHY: RU-3 (Decision).
     * HOW: The same with all heavy attacks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 3000)
    public static void runicAttacks_heavyOnesAgainstArmor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        tryAll(arena, true, attack -> armored(arena, attack), damage -> expectDamage(arena, damage, 25.01, 70));
    }

    /**
     * WHAT: Another player takes half the damage, a teammate and the owner none.
     * WHY: RU-7 (Decision, Setting).
     * HOW: Strike of the Utgard against a husk, a player and a teammate side by side.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_sparePlayersAndTeammates(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 3.5, MUCH);
        TestPlayer other = arena.player("other", 1.6, 0, 3.5);
        TestPlayer friend = arena.player("friend", -1.6, 0, 3.5);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        for (TestPlayer target : List.of(other, friend)) {
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            target.setHealth(400);
            target.getFoodData().setFoodLevel(10); // or they would heal
        }
        player.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> team.addTeammate(friend.getUUID().toString()));
        RunicPlayer runes = RunicPlayer.of(arena, player, STRIKE_OF_THE_UTGARD);
        arena.after(READY, () -> runes.perform(STRIKE_OF_THE_UTGARD, () -> {
            arena.expectNear(lost(husk), really(64), 0.5, "Damage to the husk");
            arena.expectNear(lost(other), really(32), 0.5, "Damage to another player");
            arena.expectNear(lost(friend), 0, 0.01, "Damage to a teammate");
            arena.expectNear(lost(player), 0, 0.01, "Damage to the owner");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Runic attacks do not go through walls.
     * WHY: RU-7 (Decision).
     * HOW: The beam, a shockwave and an explosion against husks behind a wall.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1500)
    public static void runicAttacks_wallsStopThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -12; x <= 12; x++) {
            for (int y = 0; y <= 5; y++) {
                arena.setBlock(x, y, 2, Blocks.STONE);
            }
        }
        Husk husk = arena.dummy(0, 0, 4, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, WRATH_OF_THE_FROST_ANCIENT);
        arena.after(READY, () -> runes.perform(WRATH_OF_THE_FROST_ANCIENT, () -> {
            runes.take(IVALDIS_ANVIL);
            runes.perform(IVALDIS_ANVIL, () -> {
                runes.take(NEMEAN_CRUSH);
                runes.perform(NEMEAN_CRUSH, () -> arena.after(40, () -> {
                    arena.expectNear(lost(husk), 0, 0.01, "Damage behind the wall");
                    arena.succeed();
                }));
            });
        }));
    }

    /**
     * WHAT: A wall that is only two blocks high stops them as well: nothing begins on top of it.
     * WHY: RU-7 (Decision).
     * HOW: Ivaldi's Anvil and the Nemean Crush of two players right in front of such a wall, in two directions, with a husk behind it each.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_lowWallsStopThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int i = -19; i <= 19; i++) {
            for (int y = 0; y <= 1; y++) {
                arena.setBlock(i, y, 1, Blocks.STONE);
                arena.setBlock(i, y, -9, Blocks.STONE);
            }
        }
        Husk south = arena.dummy(-10, 0, 3, MUCH);
        Husk north = arena.dummy(10, 0, -11, MUCH);
        TestPlayer anvil = arena.player("anvil", -10, 0, 0);
        TestPlayer crush = arena.player("crush", 10, 0, -8);
        crush.look(180, 0);
        RunicPlayer first = RunicPlayer.of(arena, anvil, IVALDIS_ANVIL);
        RunicPlayer second = RunicPlayer.of(arena, crush, NEMEAN_CRUSH);
        arena.after(READY, () -> {
            second.begin(NEMEAN_CRUSH);
            first.perform(IVALDIS_ANVIL, () -> arena.after(20, () -> {
                arena.expectNear(lost(south), 0, 0.01, "Damage of the anvil behind the wall");
                arena.expectNear(lost(north), 0, 0.01, "Damage of the crush behind the wall");
                arena.expect(arena.relative(first.told(RunicEvent.Kind.ICE_GROWS).get(0).place()).y < 0.1, "The ice should not grow on top of the wall");
                arena.succeed();
            }));
        });
    }

    // ---------------------------------------------------------------- waiting, freedom, choice

    /**
     * WHAT: A light and a heavy attack rest separately, and the server does not believe a client that ignores that.
     * WHY: RU-4 (Setting, Decision).
     * HOW: The light attack, then the heavy one right away. After that a cheating client asks for both again, and for the other ones of the same kind. The blades are ready all the time.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 800)
    public static void runicAttacks_restEachForItself(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, STRIKE_OF_THE_UTGARD);
        runes.choose(IVALDIS_ANVIL);
        arena.after(READY, () -> runes.perform(STRIKE_OF_THE_UTGARD, () -> {
            arena.expectNear(runes.onServer().wait(STRIKE_OF_THE_UTGARD), 240 - (60 - 36), 8, "Ticks the light attack still has to rest");
            arena.expect(runes.onServer().wait(IVALDIS_ANVIL) == 0, "The heavy attack should be ready");
            runes.perform(IVALDIS_ANVIL, () -> {
                arena.expect(runes.onServer().wait(IVALDIS_ANVIL) > 500, "The heavy attack should rest now, but only for " + runes.onServer().wait(IVALDIS_ANVIL) + " ticks");
                runes.cheat(STRIKE_OF_THE_UTGARD);
                runes.cheat(IVALDIS_ANVIL);
                runes.choose(BREATH_OF_THAMUR);
                runes.cheat(BREATH_OF_THAMUR);
                arena.after(3, () -> {
                    arena.expect(runes.onServer().act() == null, "The server should refuse an attack that has to rest");
                    runes.take(METEORIC_SLAM);
                    runes.begin(METEORIC_SLAM);
                    arena.after(5, () -> {
                        arena.expect(runes.onServer().act() != null, "Another weapon should not have to wait");
                        arena.succeed();
                    });
                });
            });
        }));
    }

    /**
     * WHAT: The weapon remembers which attacks were put into it, and only takes its own.
     * WHY: RU-1, RU-2 (Decision).
     * HOW: Looks at a new axe, changes both attacks, and tries to put one of the spear into it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 100)
    public static void runicAttacks_theWeaponRemembersThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        ItemStack axe = player.hold(DRItems.LEVIATHAN_AXE.get());
        RunicPlayer runes = RunicPlayer.of(arena, player, WRATH_OF_THE_FROST_ANCIENT);
        arena.expect(Runes.in(axe, false) == WRATH_OF_THE_FROST_ANCIENT && Runes.in(axe, true) == IVALDIS_ANVIL, "A new axe should carry the first two attacks");
        runes.choose(STRIKE_OF_THE_UTGARD);
        runes.choose(BREATH_OF_THAMUR);
        runes.choose(HULDRA_CHARGE);
        arena.after(3, () -> {
            ItemStack copy = ItemStack.of(player.getMainHandItem().save(new CompoundTag()));
            arena.expect(Runes.in(copy, false) == STRIKE_OF_THE_UTGARD, "The light attack should be the Strike of the Utgard, but is " + Runes.in(copy, false));
            arena.expect(Runes.in(copy, true) == BREATH_OF_THAMUR, "The heavy attack should be the Breath of Thamur, but is " + Runes.in(copy, true));
            arena.expect(Runes.in(new ItemStack(Items.IRON_AXE), false) == null, "An ordinary axe has no runic attack");
            arena.succeed();
        });
    }

    /**
     * WHAT: Taking another item into the hand ends the attack at once.
     * WHY: RU-9 (Decision).
     * HOW: Ivaldi's Anvil next to a husk. The player takes a stick just before the second wave.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_switchingTheItemEndsThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 3, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        arena.after(READY, () -> {
            runes.begin(IVALDIS_ANVIL);
            arena.when(() -> runes.time() == 40, () -> {
                player.hold(Items.STICK);
                arena.after(30, () -> {
                    arena.expect(runes.onServer().act() == null, "The attack should be over");
                    arena.expect(lost(husk) < really(40), "The second wave should not come any more, but the husk lost " + about(lost(husk)));
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Whoever goes on as soon as they are free does not lose the last blow, even if the server is a moment behind.
     * WHY: RU-5 (Decision: "player moves as soon as the whirlwind is spawned").
     * HOW: The next attack arrives on the server four ticks before the whirlwind breaks out.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void runicAttacks_goingOnAtOnceLosesNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), FINGER_OF_RUIN);
        arena.after(READY, () -> {
            runes.begin(FINGER_OF_RUIN);
            arena.when(() -> runes.time() == 42, () -> {
                runes.cheat(HULDRA_CHARGE);
                arena.after(2, () -> {
                    arena.expect(runes.told(RunicEvent.Kind.WHIRLWIND).size() == 1, "The whirlwind should be there all the same");
                    arena.expect(runes.onServer().act() != null && runes.onServer().act().attack() == HULDRA_CHARGE, "The next attack should have begun");
                    arena.expect(runes.onServer().wait(FINGER_OF_RUIN) > 1000, "The Finger of Ruin should rest");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Neither leaving the server nor dying shortens the rest of an attack, and the player's game learns how long it still is.
     * WHY: RU-4 (Setting, Decision).
     * HOW: After Ivaldi's Anvil the player leaves and comes back two seconds later, then dies.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_restGoesOnWithoutThePlayer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        arena.after(READY, () -> runes.perform(IVALDIS_ANVIL, () -> {
            int before = runes.onServer().wait(IVALDIS_ANVIL);
            TestPlayer back = player.reconnect();
            arena.after(40, () -> {
                int left = RunicServer.of(back).wait(IVALDIS_ANVIL);
                arena.expect(before > 500 && Math.abs(before - left - 40) <= 3, "After two seconds the rest should be 40 ticks shorter, but it went from " + before + " to " + left);
                arena.expect(!back.messages(RunicRestS2CPacket.class).isEmpty(), "The player's game should be told about it");
                back.hurt(DamageSource.OUT_OF_WORLD, 1000);
                TestPlayer again = back.respawn(arena.at(0, 0, 0));
                arena.after(3, () -> {
                    arena.expect(RunicServer.of(again).wait(IVALDIS_ANVIL) > 400, "Dying should not shorten the rest");
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Nobody can raise a shield in the middle of a runic attack.
     * WHY: RU-5 (Decision: until the work of the attack is done the player is held).
     * HOW: The player tries it in the blizzard, and once more afterwards.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_noShieldInBetween(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, BREATH_OF_THAMUR);
        player.holdOffhand(DRItems.GUARDIAN_SHIELD.get());
        arena.after(READY, () -> {
            runes.begin(BREATH_OF_THAMUR);
            arena.when(() -> runes.time() == 50, () -> {
                player.rightClick(InteractionHand.OFF_HAND);
                arena.expect(!player.isUsingItem(), "The shield should stay down during the attack");
            });
            arena.when(() -> runes.time() == 105, () -> {
                player.rightClick(InteractionHand.OFF_HAND);
                arena.expect(player.isUsingItem(), "Afterwards the shield should go up again");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Another player who is frozen solid can neither jump nor hit nor begin a runic attack.
     * WHY: RU-8 (Decision).
     * HOW: Ivaldi's Anvil next to another player with an axe.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void runicAttacks_frozenPlayersCanDoNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer other = arena.player("other", 0, 0, 4);
        other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(190);
        other.setHealth(190);
        other.hold(DRItems.LEVIATHAN_AXE.get());
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        arena.after(READY, () -> {
            runes.begin(IVALDIS_ANVIL);
            arena.when(() -> runes.time() == 44, () -> {
                arena.expect(Frozen.isFrozen(other), "The other player should be frozen solid");
                arena.expect(!RunicServer.canUse(other), "They should not be able to begin a runic attack");
                other.jumpFromGround();
                arena.expect(other.getDeltaMovement().y <= 0.0, "They should not be able to jump");
                float health = player.getHealth();
                other.leftClick(player);
                arena.expect(player.getHealth() == health, "They should not be able to hit anybody");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- Leviathan Axe

    /**
     * WHAT: The beam lasts as long as the button is held; let go early, it ends with the blast right away.
     * WHY: RU-10 (Decision).
     * HOW: A husk each for two players. One of them holds the button, the other one lets go after half a second of the beam.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_theBeamLastsAsLongAsTheButton(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk whole = arena.dummy(-8, 0, 3, MUCH);
        Husk brief = arena.dummy(8, 0, 3, MUCH);
        RunicPlayer holds = RunicPlayer.of(arena, arena.player("holds", -8, 0, 0), WRATH_OF_THE_FROST_ANCIENT);
        RunicPlayer letsGo = RunicPlayer.of(arena, arena.player("letsGo", 8, 0, 0), WRATH_OF_THE_FROST_ANCIENT);
        arena.after(READY, () -> {
            letsGo.begin(WRATH_OF_THE_FROST_ANCIENT);
            arena.when(() -> letsGo.time() == 32, letsGo::letGo);
            holds.perform(WRATH_OF_THE_FROST_ANCIENT, () -> {
                arena.expectNear(lost(whole), really(64), 0.5, "Damage of the whole beam");
                arena.expectNear(lost(brief), really(28), really(4.1), "Damage of a beam that ends early");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The beam stops at the first enemy it meets, also for the eye. Whoever stands behind is only hit once that one is dead.
     * WHY: RU-10 (Decision: "the ice beam should stop going further if it hits someone").
     * HOW: Two husks one behind the other, for two players each. The first husk of the second player has so little health that it dies in the beam.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_theBeamStopsAtWhomItHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk strong = arena.dummy(-8, 0, 3, MUCH);
        Husk behindStrong = arena.dummy(-8, 0, 7, MUCH);
        Husk weak = arena.dummy(8, 0, 3, 10);
        Husk behindWeak = arena.dummy(8, 0, 7, MUCH);
        TestPlayer first = arena.player("first", -8, 0, 0);
        RunicPlayer one = RunicPlayer.of(arena, first, WRATH_OF_THE_FROST_ANCIENT);
        TestPlayer second = arena.player("second", 8, 0, 0);
        RunicPlayer two = RunicPlayer.of(arena, second, WRATH_OF_THE_FROST_ANCIENT);
        arena.after(READY, () -> {
            two.begin(WRATH_OF_THE_FROST_ANCIENT);
            arena.when(() -> one.time() == 40, () -> {
                double far = WrathOfTheFrostAncient.reach(first, last(arena, beamMeets(one, first)));
                arena.expect(far > 2.0 && far < 4.0, "The beam should be drawn as far as the first husk, but it is " + about(far) + " blocks long");
            });
            one.perform(WRATH_OF_THE_FROST_ANCIENT, () -> {
                arena.expectNear(lost(strong), really(64), 0.5, "Damage to the first husk");
                arena.expectNear(lost(behindStrong), 0, 0.01, "Damage to the one behind it");
                arena.expect(!weak.isAlive(), "The weak husk should die in the beam");
                arena.expect(lost(behindWeak) >= really(40) && lost(behindWeak) < really(60), "After that the beam should reach the one behind it, but that one lost " + about(lost(behindWeak)));
                arena.expect(beamMeets(two, second).equals(List.of(weak.getId(), behindWeak.getId())), "The player's game should be told whom the beam meets");
                arena.succeed();
            });
        });
    }

    /** Whom the player's own beam met, one after the other, as their game was told. It hears about the beams of others as well. */
    private static List<Integer> beamMeets(RunicPlayer runes, TestPlayer player) {
        return runes.told(RunicEvent.Kind.BEAM_MEETS).stream().filter(event -> event.place().distanceTo(player.position()) < 1.0D).map(RunicEvent::target).toList();
    }

    private static LivingEntity last(Arena arena, List<Integer> met) {
        return met.isEmpty() ? null : (LivingEntity) arena.level().getEntity(met.get(met.size() - 1));
    }

    /**
     * WHAT: Neither a teammate in the way nor an enemy who presses against the player's back stops the beam.
     * WHY: RU-7, RU-10 (Decision).
     * HOW: A teammate stands between a player and a husk, and another husk right behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_onlyEnemiesAheadStopTheBeam(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        TestPlayer friend = arena.player("friend", 0, 0, 3);
        Husk ahead = arena.dummy(0, 0, 7, MUCH);
        Husk behind = arena.dummy(0, 0, -0.65, MUCH);
        player.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> team.addTeammate(friend.getUUID().toString()));
        RunicPlayer runes = RunicPlayer.of(arena, player, WRATH_OF_THE_FROST_ANCIENT);
        arena.everyTick(() -> behind.setPos(player.getX(), player.getY(), player.getZ() - 0.65D)); // it keeps pressing
        arena.after(READY, () -> {
            arena.when(() -> runes.time() == 40, () -> {
                double far = WrathOfTheFrostAncient.reach(player, last(arena, beamMeets(runes, player)));
                arena.expect(far > 5.5 && far < 8, "The beam should be drawn as far as the husk ahead, but it is " + about(far) + " blocks long");
            });
            runes.perform(WRATH_OF_THE_FROST_ANCIENT, () -> {
                arena.expectNear(lost(ahead), really(64), 0.5, "Damage to the husk ahead");
                arena.expectNear(lost(friend) + lost(behind), 0, 0.01, "Damage to the teammate and to the husk behind");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The crescents of the Strike of the Utgard reach everybody in front of the player and nobody behind.
     * WHY: RU-11 (Decision).
     * HOW: Husks 8 blocks ahead, aslant ahead, and behind.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_crescentsOnlyGoAhead(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk ahead = arena.dummy(0, 0, 8, MUCH);
        Husk aslant = arena.dummy(3.5, 0, 4.5, MUCH);
        Husk behind = arena.dummy(0, 0, -3, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), STRIKE_OF_THE_UTGARD);
        arena.after(READY, () -> runes.perform(STRIKE_OF_THE_UTGARD, () -> {
            arena.expect(lost(ahead) >= really(38), "The husk far ahead should be hit by the second crescent, but lost " + about(lost(ahead)));
            arena.expectNear(lost(aslant), really(64), 0.5, "Damage aslant ahead");
            arena.expectNear(lost(behind), 0, 0.01, "Damage behind the player");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The first wave of Ivaldi's Anvil freezes a Draugr in the air, so that he neither walks nor hits; the second one throws him away from the player, also from right in front of them. An iron golem is too heavy to be frozen.
     * WHY: RU-8, RU-12 (Decision).
     * HOW: A living Draugr and a golem stand next to the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theAnvilFreezesAndThrows(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob draugr = arena.spawn(DREntityTypes.DRAUGR.get(), 0, 0, 3);
        draugr.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MUCH);
        draugr.setHealth((float) MUCH);
        Mob golem = arena.passive(EntityType.IRON_GOLEM, -3, 0, 0);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        double[] highest = {0};
        double[] frozenAt = {0, 0};
        double[] before = {0};
        arena.after(READY, () -> {
            runes.begin(IVALDIS_ANVIL);
            arena.when(() -> runes.time() == 34, () -> {
                arena.expect(Frozen.isFrozen(draugr), "The Draugr should be frozen solid");
                arena.expect(!Frozen.isFrozen(golem) && golem.getTicksFrozen() > 0, "The golem should only be slowed down");
                frozenAt[0] = draugr.getX();
                frozenAt[1] = draugr.getZ();
                float health = player.getHealth();
                player.hurt(DamageSource.mobAttack(draugr), 5);
                arena.expect(player.getHealth() == health, "Somebody who is frozen solid should not hurt anybody");
            });
            arena.everyTick(() -> highest[0] = Math.max(highest[0], runes.time() > 25 && runes.time() < 47 ? arena.relative(draugr.position()).y : 0));
            arena.when(() -> runes.time() == 46, () -> {
                before[0] = draugr.distanceTo(player);
                arena.expect(highest[0] > 0.8, "The wave should lift the Draugr, but he was only " + about(highest[0]) + " blocks high");
                double walked = Math.hypot(draugr.getX() - frozenAt[0], draugr.getZ() - frozenAt[1]);
                arena.expect(walked < 0.5, "Frozen solid he should stay where he is, but he moved " + about(walked) + " blocks");
                arena.expect(lost(draugr) > 0 && lost(draugr) < really(26), "Only the first wave should have hurt him, but he lost " + about(lost(draugr)));
            });
            arena.when(() -> runes.time() == 70, () -> {
                double farther = draugr.distanceTo(player) - before[0];
                arena.expect(farther > 3.5, "The second wave should throw him away from the player, but he is only " + about(farther) + " blocks farther away");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The ice grows from where the axe hits the ground. Whoever walks into its spikes makes one explode: a heart of damage and three seconds frozen solid. Never more than five seconds at once. They are gone after about eight seconds.
     * WHY: RU-12, RU-13 (Decision: "let the center of the ice area be the place the axe hits, not the player's position"; "they must explode make small damage and add 3 seconds of freezing (stacks to max 5s)").
     * HOW: After the attack a husk is put onto five spikes, one after the other, and another husk stands there after ten seconds.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 700)
    public static void runicAttacks_spikesOfIceExplode(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        arena.after(READY, () -> runes.perform(IVALDIS_ANVIL, () -> {
            for (RunicEvent.Kind kind : new RunicEvent.Kind[]{RunicEvent.Kind.ICE_GROWS, RunicEvent.Kind.MORE_ICE_GROWS}) {
                Vec3 way = runes.told(kind).get(0).place().subtract(player.position());
                arena.expect(Math.abs(way.x) < 0.1 && Math.abs(way.z - 1.35) < 0.15, "The ice should grow from where the axe hits, 1.35 blocks ahead, but began " + way + " from the player");
            }
            player.teleportTo(arena.at(-14, 0, -14).x, arena.at(0, 0, 0).y, arena.at(-14, 0, -14).z);
            Husk husk = arena.dummy(12, 0, 0, MUCH);
            int[] longest = {0};
            double[] first = {0};
            int[] turn = {0};
            RunicEvent grown = runes.told(RunicEvent.Kind.MORE_ICE_GROWS).get(0);
            List<IceField.Spike> spikes = IceField.spikes(arena.level(), grown.place(), (float) grown.way().x, grown.number(), true);
            arena.everyTick(() -> {
                if (arena.time() % 12 == 0 && turn[0] < 5) {
                    Vec3 next = spikes.get(spikes.size() - 1 - 3 * turn[0]++).place();
                    husk.teleportTo(next.x, next.y, next.z);
                }
                longest[0] = Math.max(longest[0], Frozen.ticksLeft(husk));
                if (first[0] == 0 && lost(husk) > 0) {
                    first[0] = lost(husk);
                    arena.expect(Frozen.ticksLeft(husk) >= 55 && Frozen.ticksLeft(husk) <= 60, "The first spike should freeze the husk for three seconds, but it is " + Frozen.ticksLeft(husk) + " ticks");
                }
            });
            arena.after(110, () -> {
                int burst = runes.told(RunicEvent.Kind.SPIKE_BURSTS).size();
                arena.expectNear(first[0], really(4), 0.01, "Damage of the first spike");
                arena.expect(burst >= 5, "At least five spikes should have exploded, but there were " + burst);
                arena.expectNear(lost(husk), really(4) * burst, 0.01, "Damage of " + burst + " spikes");
                arena.expect(longest[0] > 60 && longest[0] <= 100, "Nobody should be frozen for more than 100 ticks, but it were " + longest[0]);
            });
            arena.after(200, () -> {
                Husk late = arena.dummy(-4, 0, 0, MUCH);
                arena.after(30, () -> {
                    arena.expectNear(lost(late), 0, 0.01, "Damage after the spikes are gone");
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: The ice breaks grass, ferns and flowers where it grows, but neither crops nor saplings, and nothing beyond it. Whoever may not break blocks does not break them with ice either.
     * WHY: RU-24 (Decision: "ice effects (icy ground, etc.) break grass").
     * HOW: Ivaldi's Anvil and the Strike of the Utgard in the middle of plants, and the anvil of a player who may not build.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_iceBreaksGrass(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<String, BlockPos> broken = new LinkedHashMap<>();
        Map<String, BlockPos> stays = new LinkedHashMap<>();
        broken.put("grass in front of the anvil", plant(arena, -8, 7, Blocks.GRASS));
        broken.put("a fern beside the anvil", plant(arena, -13, 5, Blocks.FERN));
        broken.put("tall grass at the edge of the ice", plant(arena, -10, 11, Blocks.TALL_GRASS));
        broken.put("a flower behind the player", plant(arena, -10, 1, Blocks.DANDELION));
        stays.put("wheat", plant(arena, -12, 8, Blocks.WHEAT));
        stays.put("a sapling", plant(arena, -7, 4, Blocks.OAK_SAPLING));
        stays.put("grass beyond the ice", plant(arena, -10, 15, Blocks.GRASS));
        broken.put("grass in front of the crescents", plant(arena, 10, 10, Blocks.GRASS));
        stays.put("grass behind the crescents", plant(arena, 10, 1, Blocks.GRASS));
        stays.put("grass of somebody who may not build", plant(arena, 0, -11, Blocks.GRASS));
        TestPlayer anvil = arena.player("anvil", -10, 0, 4);
        TestPlayer crescents = arena.player("crescents", 10, 0, 4);
        TestPlayer guest = arena.player("guest", 0, 0, -14);
        guest.getAbilities().mayBuild = false;
        RunicPlayer first = RunicPlayer.of(arena, anvil, IVALDIS_ANVIL);
        RunicPlayer second = RunicPlayer.of(arena, crescents, STRIKE_OF_THE_UTGARD);
        RunicPlayer third = RunicPlayer.of(arena, guest, IVALDIS_ANVIL);
        arena.after(READY, () -> {
            second.begin(STRIKE_OF_THE_UTGARD);
            third.begin(IVALDIS_ANVIL);
            first.perform(IVALDIS_ANVIL, () -> {
                broken.forEach((what, pos) -> arena.expect(arena.level().getBlockState(pos).isAir() && arena.level().getBlockState(pos.above()).isAir(), "The ice should have broken " + what));
                stays.forEach((what, pos) -> arena.expect(!arena.level().getBlockState(pos).isAir(), "The ice should not have broken " + what));
                arena.succeed();
            });
        });
    }

    /** Puts a plant into the arena, on the ground that it needs. */
    private static BlockPos plant(Arena arena, int x, int z, Block plant) {
        arena.setBlock(x, -1, z, plant == Blocks.WHEAT ? Blocks.FARMLAND : Blocks.GRASS_BLOCK);
        BlockPos pos = arena.block(x, 0, z);
        if (plant instanceof DoublePlantBlock) {
            DoublePlantBlock.placeAt(arena.level(), plant.defaultBlockState(), pos, Block.UPDATE_ALL);
        } else {
            arena.setBlock(x, 0, z, plant);
        }
        return pos;
    }

    /**
     * WHAT: If the blocks under the ice are broken, it falls onto the ones below and breaks the grass there, and its spikes explode there under whoever steps on them.
     * WHY: RU-24 (Decision: "make them fall on block under if the block they were on is broken").
     * HOW: Ivaldi's Anvil on a layer of stone. Then some of it is taken away under the spikes, there is grass below, and a husk walks into the hole.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_iceFallsWithItsGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        TestPlayer player = arena.player("kratos", 0, 1, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, IVALDIS_ANVIL);
        arena.after(READY, () -> runes.perform(IVALDIS_ANVIL, () -> {
            RunicEvent grown = runes.told(RunicEvent.Kind.MORE_ICE_GROWS).get(0);
            List<IceField.Spike> spikes = IceField.spikes(arena.level(), grown.place(), (float) grown.way().x, grown.number(), true);
            Vec3 spike = arena.relative(spikes.get(spikes.size() - 1).place());
            arena.expectNear(spike.y, 1, 0.01, "Height of the ice on the stone");
            int middleX = (int) Math.round(spike.x);
            int middleZ = (int) Math.round(spike.z);
            List<BlockPos> grass = new ArrayList<>();
            for (int x = middleX - 1; x <= middleX + 1; x++) {
                for (int z = middleZ - 1; z <= middleZ + 1; z++) {
                    grass.add(plant(arena, x, z, Blocks.GRASS)); // in the place of the stone
                }
            }
            arena.after(12, () -> {
                BlockPos below = arena.block(middleX, 0, middleZ);
                arena.expect(arena.level().getBlockState(below).isAir(), "The ice should have fallen into the hole and broken the grass there");
                Husk husk = arena.dummy(spike.x, 0, spike.z, MUCH);
                arena.after(12, () -> {
                    List<RunicEvent> bursts = runes.told(RunicEvent.Kind.SPIKE_BURSTS);
                    arena.expect(!bursts.isEmpty() && lost(husk) > 0, "The spike should explode under the husk in the hole");
                    bursts.forEach(burst -> arena.expectNear(arena.relative(burst.place()).y, 0, 0.01, "Height of the spike that exploded"));
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: The Breath of Thamur hurts everybody around, also behind the player, and its last gust throws them back.
     * WHY: RU-14 (Decision).
     * HOW: A husk behind the player and one beyond the reach of the storm.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theBlizzardRagesAllAround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk behind = arena.dummy(0, 0, -4, MUCH);
        Husk outside = arena.dummy(0, 0, 12, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, BREATH_OF_THAMUR);
        arena.after(READY, () -> runes.perform(BREATH_OF_THAMUR, () -> {
            arena.expectNear(lost(behind), really(136), 0.5, "Damage behind the player");
            arena.expect(behind.distanceTo(player) > 5, "The last gust should throw the husk back, but it is " + about(behind.distanceTo(player)) + " blocks away");
            arena.expectNear(lost(outside), 0, 0.01, "Damage 12 blocks away");
            arena.succeed();
        }));
    }

    // ---------------------------------------------------------------- Draupnir Spear

    private static int spearsOf(ItemStack spear) {
        return ((DraupnirSpear) spear.getItem()).getThrownSpears(spear).size();
    }

    /** How many spears the player has heard exploding. */
    private static long bursts(TestPlayer player) {
        List<SoundEvent> explosions = List.of(DRSounds.DRAUPNIR_SPEAR_EXPLOSION.get(), RelicSound.DRAUPNIR_SPEAR_EXPLODE_ENEMY.get(), RelicSound.DRAUPNIR_SPEAR_EXPLODE_LAST.get());
        return player.packets(ClientboundSoundPacket.class).stream().filter(packet -> explosions.contains(packet.getSound())).count();
    }

    private static int stuckIn(LivingEntity target) {
        return target.getCapability(StuckSpearsProvider.STUCK_SPEARS).map(spears -> spears.getSpears().size()).orElse(0);
    }

    /**
     * WHAT: The Huldra Charge takes the player to the first enemy in the way. The spear stays in them, short from the first moment, and the player is free at once.
     * WHY: RU-5, RU-15, RU-17 (Decision).
     * HOW: A husk six blocks ahead. Afterwards the blow on the ground makes the spear explode.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_theChargeRunsSomebodyThrough(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 6, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, HULDRA_CHARGE);
        double[] way = {0};
        int[] freeAt = {0};
        arena.everyTick(() -> {
            if (freeAt[0] == 0 && runes.fight().act() != null && runes.fight().act().isFree()) {
                freeAt[0] = runes.time();
                way[0] = arena.relative(player.position()).z;
            }
        });
        arena.after(READY, () -> runes.perform(HULDRA_CHARGE, () -> {
            arena.expectNear(lost(husk), really(44), 0.5, "Damage of the charge");
            arena.expect(way[0] > 3 && way[0] < 5, "The player should stop right in front of the husk, but went " + about(way[0]) + " blocks");
            arena.expect(freeAt[0] >= 15 && freeAt[0] <= 20, "The player should be free as soon as the charge ends, but it was after " + freeAt[0] + " ticks");
            arena.expect(stuckIn(husk) == 1 && spearsOf(player.getMainHandItem()) == 1, "One spear should stick in the husk, but there are " + stuckIn(husk));
            husk.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(stuck -> arena.expect(stuck.getSpears().get(0).form == StuckSpear.Form.FOLDED, "It should be short from the first moment"));
            arena.expect(((DraupnirSpear) player.getMainHandItem().getItem()).getThrownCount(player.getMainHandItem()) == 0, "It should not count as thrown");
            player.setShiftKeyDown(true);
            player.rightClick();
            arena.after(40, () -> {
                arena.expect(stuckIn(husk) == 0 && lost(husk) > really(44) + 4, "The spear should explode, but " + stuckIn(husk) + " still stick in the husk, which lost " + about(lost(husk)));
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: If a runic attack kills somebody, its spear stays in the body until that vanishes. Then it stands in the ground there and can still explode.
     * WHY: RU-17 (Decision: "after the enemy dies the stuck spears instantly drop on the floor for some reason").
     * HOW: Huldra Charge against a wounded Draugr, who does not survive it. The blow on the ground comes after the body has vanished.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theDeadDropTheirSpears(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob draugr = arena.passive(DREntityTypes.DRAUGR.get(), 0, 0, 5);
        draugr.setHealth(20);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, HULDRA_CHARGE);
        arena.after(READY, () -> runes.begin(HULDRA_CHARGE));
        arena.when(() -> draugr.deathTime == 10, () -> {
            arena.expect(stuckIn(draugr) == 1 && arena.find(ThrownDraupnirSpear.class).isEmpty(), "The spear should still be in the body");
            arena.when(draugr::isRemoved, () -> arena.after(3, () -> {
                int standing = arena.find(ThrownDraupnirSpear.class).size();
                arena.expect(standing == 1 && spearsOf(player.getMainHandItem()) == 1, "One spear should stand in the ground, but there are " + standing);
                player.setShiftKeyDown(true);
                player.rightClick();
                arena.after(30, () -> {
                    arena.expect(bursts(player) == 1 && arena.find(ThrownDraupnirSpear.class).isEmpty(), "It should explode there, but " + bursts(player) + " did");
                    arena.succeed();
                });
            }));
        });
    }

    /**
     * WHAT: If the first of several spears kills their victim, all the others explode in the dying body as well. None of them is left over.
     * WHY: RU-17 (Decision, the same report).
     * HOW: A husk that survives the Thrust of a Thousand Soldiers with a little health left, and then the blow on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_allSpearsExplodeInTheDying(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2.6, really(66) + 6);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, THRUST_OF_A_THOUSAND_SOLDIERS);
        boolean[] early = {false};
        arena.after(READY, () -> runes.perform(THRUST_OF_A_THOUSAND_SOLDIERS, () -> {
            arena.expect(husk.isAlive() && stuckIn(husk) == 4, "The husk should be alive with four spears in it");
            player.setShiftKeyDown(true);
            player.rightClick();
            arena.everyTick(() -> early[0] |= !arena.find(ThrownDraupnirSpear.class).isEmpty());
            arena.after(60, () -> {
                arena.expect(!husk.isAlive(), "The explosions should kill the husk");
                arena.expect(bursts(player) == 4, "All four spears should explode, but " + bursts(player) + " did");
                arena.expect(!early[0] && spearsOf(player.getMainHandItem()) == 0, "No spear should be left over");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: A raised shield stops the charge, and the spear with it.
     * WHY: RU-15 (Minecraft: shields block).
     * HOW: Another player with the Guardian Shield up looks at the one who charges.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void runicAttacks_aShieldStopsTheCharge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer other = arena.player("other", 0, 0, 6);
        other.look(180, 0);
        other.hold(DRItems.GUARDIAN_SHIELD.get());
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, HULDRA_CHARGE);
        other.rightClick();
        arena.after(READY + 5, () -> runes.perform(HULDRA_CHARGE, () -> {
            arena.expect(runes.told(RunicEvent.Kind.LUNGE_HITS).size() == 1, "The charge should reach the other player");
            arena.expect(stuckIn(other) == 0 && spearsOf(player.getMainHandItem()) == 0, "No spear should stick in somebody who has blocked it");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Runic attacks leave eight spears at most. The oldest one makes room, but never one that was thrown.
     * WHY: RU-17 (Setting).
     * HOW: The player throws one spear, then come the Artillery with its eight and the Huldra Charge with one more.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 600)
    public static void runicAttacks_leaveEightSpearsAtMost(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, ARTILLERY_OF_THE_ANCIENTS);
        runes.choose(HULDRA_CHARGE);
        player.look(90, 20);
        arena.after(READY, () -> player.holdRightClickFor(12, () -> arena.after(20, () -> {
            ThrownDraupnirSpear thrown = arena.find(ThrownDraupnirSpear.class).get(0);
            player.look(0, 12);
            runes.perform(ARTILLERY_OF_THE_ANCIENTS, () -> arena.after(50, () -> {
                arena.expect(arena.find(ThrownDraupnirSpear.class).size() == 9, "There should be eight spears and the thrown one, but there are " + arena.find(ThrownDraupnirSpear.class).size());
                player.look(180, 0);
                Husk husk = arena.dummy(0, 0, -6, MUCH);
                runes.perform(HULDRA_CHARGE, () -> {
                    int standing = arena.find(ThrownDraupnirSpear.class).size();
                    arena.expect(stuckIn(husk) == 1 && standing == 8 && spearsOf(player.getMainHandItem()) == 9, "One of the eight should have made room, but " + standing + " stand and " + stuckIn(husk) + " stick");
                    arena.expect(thrown.isAlive(), "The thrown one should stay");
                    arena.succeed();
                });
            }));
        })));
    }

    /**
     * WHAT: The Thrust of a Thousand Soldiers leaves four spears in its victim, and throws them back with the last thrust. The spears do not fold when they appear.
     * WHY: RU-16 (Decision: "because otherwise it looks like they are thrown").
     * HOW: A husk right in front of the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_thrustsLeaveFourSpears(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2.6, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, THRUST_OF_A_THOUSAND_SOLDIERS);
        arena.after(READY, () -> runes.perform(THRUST_OF_A_THOUSAND_SOLDIERS, () -> {
            arena.expectNear(lost(husk), really(66), 0.5, "Damage of eight stabs and the last thrust");
            arena.expect(stuckIn(husk) == 4, "Four spears should stick in the husk, but there are " + stuckIn(husk));
            husk.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(stuck -> arena.expect(stuck.getSpears().stream().allMatch(spear -> spear.form == StuckSpear.Form.FOLDED), "They should be short from the first moment"));
            arena.expect(husk.distanceTo(player) > 4, "The last thrust should throw the husk back, but it is " + about(husk.distanceTo(player)) + " blocks away");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The area of the Artillery locks on somebody in front, follows them until the first spear falls, and then stays. Eight spears stay standing and explode later; the
     * player can still throw five.
     * WHY: RU-17, RU-18 (Decision: "the area locks on the enemy in front of the player within the 12 blocks, and follows the target up until the spears start falling").
     * HOW: A husk is moved sideways all the time. Somebody else stands closer, but behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 700)
    public static void runicAttacks_theAreaFollowsItsTarget(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(-3, 0, 9, MUCH);
        arena.dummy(0, 0, -4, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, ARTILLERY_OF_THE_ANCIENTS);
        double[] stays = {0, 0};
        arena.after(READY, () -> {
            runes.begin(ARTILLERY_OF_THE_ANCIENTS);
            arena.everyTick(() -> {
                if (runes.time() >= 0 && runes.time() < 50) {
                    Vec3 next = husk.position().add(0.1, 0, 0);
                    husk.teleportTo(next.x, next.y, next.z);
                }
                if (runes.time() == ArtilleryOfTheAncients.STAYS) {
                    stays[0] = husk.getX();
                }
            });
            arena.after(130, () -> {
                List<RunicEvent> areas = runes.told(RunicEvent.Kind.AREA);
                List<RunicEvent> stopped = runes.told(RunicEvent.Kind.AREA_STAYS);
                List<RunicEvent> falling = runes.told(RunicEvent.Kind.SPEAR_FALLS);
                arena.expect(!areas.isEmpty() && areas.get(0).target() == husk.getId(), "The area should lock on the husk in front");
                arena.expect(stopped.size() == 1 && Math.abs(stopped.get(0).place().x - stays[0]) < 0.6, "The area should be at the husk when the first spear falls: " + stopped + ", husk at " + stays[0]);
                arena.expect(falling.size() == 44, "44 spears should fall, but there were " + falling.size());
                arena.expect(falling.stream().allMatch(spear -> spear.place().subtract(stopped.get(0).place()).horizontalDistance() < ArtilleryOfTheAncients.WIDE + 1.2), "All spears should fall into the area");
                arena.expect(lost(husk) >= really(20) && lost(husk) <= really(100), "The husk should be hit by one to five spears, but lost " + about(lost(husk)));
                int standing = arena.find(ThrownDraupnirSpear.class).size();
                arena.expect(standing == 8 && spearsOf(player.getMainHandItem()) == 8, "Eight spears should stay standing, but there are " + standing);
                player.holdRightClickFor(12, () -> arena.after(20, () -> {
                    arena.expect(((DraupnirSpear) player.getMainHandItem().getItem()).getThrownCount(player.getMainHandItem()) == 1, "The player should still be able to throw a spear");
                    player.setShiftKeyDown(true);
                    player.rightClick();
                    arena.after(100, () -> {
                        arena.expect(arena.find(ThrownDraupnirSpear.class).isEmpty(), "All spears should have exploded, but " + arena.find(ThrownDraupnirSpear.class).size() + " are left");
                        arena.succeed();
                    });
                }));
            });
        });
    }

    /**
     * WHAT: Without anybody in reach the area is where the player looks, and nobody more than 12 blocks away is locked on.
     * WHY: RU-18 (Decision).
     * HOW: A husk stands 15 blocks ahead.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_nobodyFarAwayIsLockedOn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 15, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        player.look(0, 12);
        RunicPlayer runes = RunicPlayer.of(arena, player, ARTILLERY_OF_THE_ANCIENTS);
        arena.after(READY, () -> {
            runes.begin(ARTILLERY_OF_THE_ANCIENTS);
            arena.after(110, () -> {
                arena.expect(runes.told(RunicEvent.Kind.AREA).stream().allMatch(area -> area.target() == -1), "Nobody should be locked on");
                double far = runes.told(RunicEvent.Kind.AREA_STAYS).get(0).place().subtract(player.position()).horizontalDistance();
                arena.expect(far > 5 && far < 12.1, "The area should be where the player looks, but is " + about(far) + " blocks away");
                arena.expectNear(lost(husk), 0, 0.01, "Damage to the husk far away");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever stands right in front of a wall does not get the area behind it.
     * WHY: RU-7, RU-18 (Decision).
     * HOW: The Artillery of the Ancients in front of a high wall, with a husk behind it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theAreaStaysBeforeWalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -12; x <= 12; x++) {
            for (int y = 0; y <= 5; y++) {
                arena.setBlock(x, y, 2, Blocks.STONE);
            }
        }
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), ARTILLERY_OF_THE_ANCIENTS);
        arena.dummy(0, 0, 5, MUCH);
        arena.after(READY, () -> {
            runes.begin(ARTILLERY_OF_THE_ANCIENTS);
            arena.after(60, () -> {
                double z = arena.relative(runes.told(RunicEvent.Kind.AREA_STAYS).get(0).place()).z;
                arena.expect(z < 2, "The area should be in front of the wall, but is " + about(z) + " blocks ahead");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The whirlwind lifts a husk, carries it along and throws it out. An ordinary hit hurts it but does not free it.
     * WHY: RU-19 (Decision: "make sure ... that the whirled mobs and players compatible with hits from mjolnir and other weapons").
     * HOW: A second player hits the husk while it is in the air.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void runicAttacks_theWhirlwindCarriesAndCanBeHitInto(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 4, MUCH);
        TestPlayer other = arena.player("other", 3, 0, 4);
        other.hold(DRItems.MJOLNIR.get());
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, -2), FINGER_OF_RUIN);
        double[] highest = {0};
        double[] thrownOut = {-1};
        Vec3[] thrownFrom = {Vec3.ZERO};
        arena.after(READY, () -> {
            runes.begin(FINGER_OF_RUIN);
            arena.everyTick(() -> highest[0] = Math.max(highest[0], arena.relative(husk.position()).y));
            arena.when(() -> Whirlwind.holds(husk), () -> arena.when(() -> !Whirlwind.holds(husk), () -> {
                thrownFrom[0] = husk.position();
                arena.after(4, () -> thrownOut[0] = lost(husk)); // on its way out the whirlwind can hit it once more
            }));
            arena.when(() -> Whirlwind.holds(husk) && arena.relative(husk.position()).y > 1.2, () -> {
                double before = lost(husk);
                husk.invulnerableTime = 0;
                other.leftClick(husk);
                arena.expect(lost(husk) > before + 5, "The hit with Mjölnir should hurt, but the husk only lost " + about(lost(husk) - before));
                arena.after(5, () -> arena.expect(Whirlwind.holds(husk), "An ordinary hit should not free the husk"));
            });
            arena.after(48 + 118, () -> {
                arena.expect(!Whirlwind.holds(husk), "The whirlwind should be over");
                arena.expect(highest[0] > 1.5, "The husk should be lifted, but was only " + about(highest[0]) + " blocks high");
                arena.after(40, () -> {
                    arena.expect(arena.relative(husk.position()).y < 0.1, "The husk should be back on the ground");
                    arena.expectNear(lost(husk) - thrownOut[0], really(12), 0.5, "Damage of the landing");
                    arena.expect(husk.position().subtract(thrownFrom[0]).horizontalDistance() > 2, "The husk should be thrown out, but only got " + about(husk.position().subtract(thrownFrom[0]).horizontalDistance()) + " blocks far");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: The whirlwind carries another player along as well, close to its middle, and throws them out in the end.
     * WHY: RU-19 (Decision: "whirled mobs and players").
     * HOW: Compares every place that the server tells about the whirlwind with where the other player is.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void runicAttacks_theWhirlwindCarriesPlayers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer other = arena.player("other", 0, 0, 4);
        other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(190);
        other.setHealth(190);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, -2), FINGER_OF_RUIN);
        double[] farthest = {0};
        double[] highest = {0};
        int[] held = {0};
        arena.after(READY, () -> {
            runes.begin(FINGER_OF_RUIN);
            arena.everyTick(() -> {
                List<RunicEvent> places = runes.told(RunicEvent.Kind.WHIRLWIND_IS_AT);
                if (Whirlwind.holds(other) && !places.isEmpty() && ++held[0] > 15) {
                    farthest[0] = Math.max(farthest[0], other.position().subtract(places.get(places.size() - 1).place()).horizontalDistance());
                    highest[0] = Math.max(highest[0], arena.relative(other.position()).y);
                }
            });
            arena.after(48 + 150, () -> {
                arena.expect(held[0] > 40, "The whirlwind should hold the other player for a while, but it were " + held[0] + " ticks");
                arena.expect(highest[0] > 1.2, "They should be lifted, but were only " + about(highest[0]) + " blocks high");
                arena.expect(farthest[0] < 3.5, "They should stay close to the middle, but were " + about(farthest[0]) + " blocks away");
                arena.expect(arena.relative(other.position()).y < 0.1, "They should be back on the ground");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The chain of the Blades of Chaos pulls somebody out of the whirlwind.
     * WHY: RU-19 (Decision: "like pulling with the blades").
     * HOW: A second player hooks the husk while it is in the air.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void runicAttacks_theChainPullsOutOfTheWhirlwind(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 4, MUCH);
        TestPlayer other = arena.player("other", 8, 0, 5);
        BladesPlayer blades = BladesPlayer.of(arena, other);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, -2), FINGER_OF_RUIN);
        double[] nearest = {99};
        boolean[] hooked = {false};
        arena.after(READY, () -> {
            runes.begin(FINGER_OF_RUIN);
            arena.everyTick(() -> {
                other.face(husk.getBoundingBox().getCenter());
                if (hooked[0]) {
                    nearest[0] = Math.min(nearest[0], other.distanceTo(husk));
                }
            });
            arena.when(() -> Whirlwind.holds(husk) && arena.relative(husk.position()).y > 1.2, () -> {
                hooked[0] = true;
                blades.hook(() -> {
                    arena.expect(nearest[0] < 3.5, "The chain should pull the husk to the other player, but it never came closer than " + about(nearest[0]) + " blocks");
                    arena.succeed();
                });
            });
        });
    }

    // ---------------------------------------------------------------- Blades of Chaos

    /**
     * WHAT: The Cyclone hits everybody around three times at most and once more with the last turn.
     * WHY: RU-20 (Decision, Setting).
     * HOW: An iron golem, who can not be thrown out of the circle.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theCycloneHitsThreeTimes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob golem = arena.passive(EntityType.IRON_GOLEM, 0, 0, -3);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), CYCLONE_OF_CHAOS);
        arena.after(READY, () -> runes.perform(CYCLONE_OF_CHAOS, () -> {
            arena.expect(runes.told(RunicEvent.Kind.CYCLONE_HITS).size() == 3, "The blades should hit three times, but did " + runes.told(RunicEvent.Kind.CYCLONE_HITS).size());
            arena.expect(lost(golem) >= really(3 * 18 + 14), "Damage should be at least " + about(really(3 * 18 + 14)) + ", but was " + about(lost(golem)));
            arena.succeed();
        }));
    }

    /**
     * WHAT: The Helios Flare flies far, hits only the first one in its way, and explodes a moment later around it.
     * WHY: RU-21 (Decision).
     * HOW: Two husks 14 and 15.5 blocks away, and one far beyond.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theFlareBitesAndBursts(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk first = arena.dummy(0, 0, 4, MUCH);
        Husk next = arena.dummy(1.5, 0, 5, MUCH);
        Husk beyond = arena.dummy(0, 0, 12, MUCH);
        TestPlayer player = arena.player("kratos", 0, 0, -10);
        player.face(arena.at(0, 1.2, 4));
        RunicPlayer runes = RunicPlayer.of(arena, player, HELIOS_FLARE);
        arena.after(READY, () -> runes.perform(HELIOS_FLARE, () -> arena.after(10, () -> {
            arena.expect(lost(first) >= really(48), "The first husk should take the flare and the explosion, but lost " + about(lost(first)));
            arena.expect(lost(next) >= really(30) && lost(next) < really(48), "The one next to it should only take the explosion, but lost " + about(lost(next)));
            arena.expectNear(lost(beyond), 0, 0.01, "Damage far behind them");
            arena.succeed();
        })));
    }

    /**
     * WHAT: The meteors fall on whoever stands in front of the player, not behind. Behind, the blades hit twice: where they come down, and when they are torn out again. That
     * also hits whoever is between them and the player, and throws all of them back.
     * WHY: RU-23 (Decision: "make the pulling back hit and knockback the entity as well").
     * HOW: One husk in front, one right where a blade comes down behind the player, one between the blades and the player, one farther behind.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void runicAttacks_meteorsOnlyFallAhead(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk ahead = arena.dummy(0, 0, 6, MUCH);
        Husk behind = arena.dummy(1.3, 0, -3.5, MUCH);
        Husk between = arena.dummy(-0.6, 0, -1.6, MUCH);
        Husk farBehind = arena.dummy(-1, 0, -9.5, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), METEORIC_SLAM);
        double[] before = {0, 0};
        arena.after(READY, () -> {
            arena.when(() -> runes.time() == 36, () -> {
                arena.expect(lost(behind) >= really(18) && lost(behind) < really(24), "The blade should hit the husk behind the player where it comes down, but that lost " + about(lost(behind)));
                arena.expectNear(lost(between), 0, 0.01, "Damage in between so far");
                before[0] = arena.relative(behind.position()).z;
                before[1] = arena.relative(between.position()).z;
            });
            runes.perform(METEORIC_SLAM, () -> arena.after(20, () -> {
                arena.expect(lost(ahead) >= really(90) && lost(ahead) < really(100), "Three meteors should hit the husk ahead, but it lost " + about(lost(ahead)));
                arena.expect(lost(behind) >= really(36) && lost(behind) < really(46), "The blades should hit the husk behind the player twice, but it lost " + about(lost(behind)));
                arena.expect(lost(between) >= really(18) && lost(between) < really(24), "And the one in between once, but it lost " + about(lost(between)));
                arena.expect(arena.relative(behind.position()).z < before[0] - 2 && arena.relative(between.position()).z < before[1] - 2, "Both should be thrown back");
                arena.expectNear(lost(farBehind), 0, 0.01, "Damage farther behind the player");
                arena.succeed();
            }));
        });
    }

    /**
     * WHAT: The Nemean Crush hurts everybody in front of the player, and its burning pieces come down around it.
     * WHY: RU-22 (Decision).
     * HOW: Two husks side by side ahead, one behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theCrushHitsAhead(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk left = arena.dummy(1.5, 0, 3.5, MUCH);
        Husk right = arena.dummy(-1.5, 0, 3.5, MUCH);
        Husk behind = arena.dummy(0, 0, -4.5, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("kratos", 0, 0, 0), NEMEAN_CRUSH);
        arena.after(READY, () -> runes.perform(NEMEAN_CRUSH, () -> {
            arena.expect(lost(left) > really(84) - 0.1 && lost(right) > really(84) - 0.1, "Both husks should be crushed, but lost " + about(lost(left)) + " and " + about(lost(right)));
            arena.expectNear(lost(behind), 0, 0.01, "Damage behind the player");
            arena.expect(runes.told(RunicEvent.Kind.PIECE_FLIES).size() == 8, "Eight burning pieces should fly, but there were " + runes.told(RunicEvent.Kind.PIECE_FLIES).size());
            arena.succeed();
        }));
    }

    // ---------------------------------------------------------------- Mjölnir

    /**
     * WHAT: No runic attack of Mjölnir goes through walls.
     * WHY: RU-7 (Decision).
     * HOW: All six, one after the other, each with a husk right behind a high wall.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1500)
    public static void runicAttacks_wallsStopTheThunder(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -12; x <= 12; x++) {
            for (int y = 0; y <= 5; y++) {
                arena.setBlock(x, y, 2, Blocks.STONE);
            }
        }
        List<RunicAttack> attacks = Arrays.stream(RunicAttack.values()).filter(attack -> attack.weapon == RunicAttack.Weapon.MJOLNIR).toList();
        tryNext(arena, attacks, 0, attack -> arena.dummy(0, 0, 4, MUCH), new EnumMap<>(RunicAttack.class), damage -> {
            arena.expect(damage.size() == 6, "Set-up: there should be six attacks, but there are " + damage.size());
            expectDamage(arena, damage, 0, 0.01);
        });
    }

    /**
     * WHAT: Whoever looks at a low wall some blocks away gets the area in front of it, not on top of it, from where it would reach those behind.
     * WHY: RU-7, RU-28 (Decision).
     * HOW: Fallen Star, with a wall two blocks high six blocks ahead and a husk right behind it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theStarFallsBeforeLowWalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -12; x <= 12; x++) {
            for (int y = 0; y <= 1; y++) {
                arena.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        Husk husk = arena.dummy(0, 0, 7.5, MUCH);
        TestPlayer player = arena.player("thor", 0, 0, 0);
        player.look(0, 4);
        RunicPlayer runes = RunicPlayer.of(arena, player, FALLEN_STAR);
        arena.after(READY, () -> runes.perform(FALLEN_STAR, () -> {
            Vec3 place = arena.relative(runes.told(RunicEvent.Kind.STAR_FALLS).get(0).place());
            arena.expect(place.z < 6 && place.y < 0.5, "The hammer should fall in front of the wall, but did at " + place);
            arena.expectNear(lost(husk), 0, 0.01, "Damage behind the wall");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Every blow of Thunder's Drum strikes up to four enemies in front of the player, the nearest ones, and nobody behind.
     * WHY: RU-25 (Decision: "the Drum strikes up to four").
     * HOW: Five husks ahead, the last one farther away, and one behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theDrumStrikesFour(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Husk> near = List.of(arena.dummy(0, 0, 3.5, MUCH), arena.dummy(2, 0, 4.5, MUCH), arena.dummy(-2, 0, 4.5, MUCH), arena.dummy(0, 0, 6.5, MUCH));
        Husk fifth = arena.dummy(0, 0, 9.5, MUCH);
        Husk behind = arena.dummy(0, 0, -3, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("thor", 0, 0, 0), THUNDERS_DRUM);
        arena.after(READY, () -> runes.perform(THUNDERS_DRUM, () -> {
            for (Husk husk : near) {
                arena.expect(lost(husk) > really(60) - 0.1 && lost(husk) < really(60) + 8, "Each of the four nearest should be struck three times, but one lost " + about(lost(husk)));
            }
            arena.expectNear(lost(fifth), 0, 0.01, "Damage to the fifth one");
            arena.expectNear(lost(behind), 0, 0.01, "Damage behind the player");
            arena.expect(runes.told(RunicEvent.Kind.BOLT_HITS).size() == 12, "Twelve bolts should hit, but there were " + runes.told(RunicEvent.Kind.BOLT_HITS).size());
            arena.succeed();
        }));
    }

    /**
     * WHAT: The Rift of Thrúdheim strikes everybody in its way once, up to 22 blocks far, nobody beside it or farther away, and leaves the ground as it was.
     * WHY: RU-26 (Decision: only the shockwave, without a crack).
     * HOW: Husks at the beginning, in the middle and near the end of its way, one beside it and one behind its reach, on a floor of glass.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theRiftRunsFarAndLeavesNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -2; x <= 2; x++) {
            for (int z = -14; z <= 14; z++) {
                arena.setBlock(x, -1, z, Blocks.GLASS);
            }
        }
        List<Husk> struck = List.of(arena.dummy(0, 0, -10.5, MUCH), arena.dummy(0.8, 0, -3, MUCH), arena.dummy(0, 0, 7.5, MUCH));
        Husk beside = arena.dummy(3.2, 0, -3, MUCH);
        Husk farAway = arena.dummy(0, 0, 11.5, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("thor", 0, 0, -14), RIFT_OF_THRUDHEIM);
        arena.after(READY, () -> runes.perform(RIFT_OF_THRUDHEIM, () -> {
            for (Husk husk : struck) {
                arena.expect(lost(husk) > really(98) - 0.1 && lost(husk) < really(98) + 8, "The wave should strike everybody in its way once, but one lost " + about(lost(husk)));
            }
            arena.expectNear(lost(beside), 0, 0.01, "Damage beside the wave");
            arena.expectNear(lost(farAway), 0, 0.01, "Damage farther away than 22 blocks");
            arena.expect(runes.told(RunicEvent.Kind.RIFT_HITS).size() == 3, "There should be three hits, but there were " + runes.told(RunicEvent.Kind.RIFT_HITS).size());
            for (int x = -2; x <= 2; x++) {
                for (int z = -14; z <= 14; z++) {
                    arena.expect(arena.level().getBlockState(arena.block(x, -1, z)).is(Blocks.GLASS), "The ground should stay as it was, also at " + x + " " + z);
                }
            }
            arena.succeed();
        }));
    }

    /**
     * WHAT: In the middle of a runic attack a shockwave and an ordinary blow hardly move the player. Without one, after it and in the Hunt of Mjölnir they fly as far as always.
     * WHY: RU-32 (Decision, Setting).
     * HOW: Teammates, who do not strike each other, are thrown as by Thor's shockwave: one without a runic attack, one in the middle of Thunder's Drum, one right after it and one in the Hunt. They all lose
     * the same health. Others are pushed as Minecraft does it, by an explosion and as by the runic attack of somebody else, each time one of them in the middle of Thunder's Drum and one not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void runicAttacks_whoeverUsesOneStandsFirm(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk source = arena.dummy(0, 0, -16, MUCH);
        Consumer<TestPlayer> shockwave = player -> ThorShieldKnockback.hurtWithKnockback(player, source, player.position().subtract(0.0D, 0.0D, 2.0D), ThorAttackState.SHOCKWAVE, 0.0D,
                () -> player.hurt(DamageSource.mobAttack(source), 5.0F));
        Consumer<TestPlayer> push = player -> {
            player.knockback(1.0D, 0.0D, -1.0D);
            player.hurtMarked = true; // tells their own client
        };
        Consumer<TestPlayer> explosion = player -> arena.level().explode(null, player.getX(), player.getY() + 0.5D, player.getZ() - 1.0D, 1.5F, Explosion.BlockInteraction.NONE);
        Consumer<TestPlayer> runes = player -> BladesTargets.hurt(player, DamageSource.mobAttack(source), 5.0D, new Vec3(0.0D, 0.4D, 1.0D));
        Map<String, Double> flown = new LinkedHashMap<>();
        thrown(arena, "nothing", -15, null, 10, shockwave, flown);
        thrown(arena, "drum", -12, THUNDERS_DRUM, 10, shockwave, flown);
        thrown(arena, "after the drum", -9, THUNDERS_DRUM, THUNDERS_DRUM.free + 2, shockwave, flown);
        thrown(arena, "hunt", -6, HUNT_OF_MJOLNIR, 10, shockwave, flown);
        thrown(arena, "nothing, pushed", -3, null, 10, push, flown);
        thrown(arena, "drum, pushed", 0, THUNDERS_DRUM, 10, push, flown);
        thrown(arena, "nothing, runes", 3, null, 10, runes, flown);
        thrown(arena, "drum, runes", 6, THUNDERS_DRUM, 10, runes, flown);
        thrown(arena, "nothing, explosion", 10, null, 10, explosion, flown);
        thrown(arena, "drum, explosion", 15, THUNDERS_DRUM, 10, explosion, flown);
        List<TestPlayer> all = arena.find(TestPlayer.class);
        all.forEach(player -> player.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> all.forEach(other -> team.addTeammate(other.getUUID().toString()))));
        arena.after(READY + THUNDERS_DRUM.free + 50, () -> {
            double free = flown.get("nothing");
            arena.expect(free > 8.0D, "Set-up: the shockwave should throw somebody far, but it was " + about(free) + " blocks");
            arena.expect(flown.get("drum") > 0.3D && flown.get("drum") < free * 0.3D, "In the middle of Thunder's Drum the shockwave threw the player " + about(flown.get("drum")) + " of " + about(free) + " blocks");
            arena.expectNear(flown.get("after the drum"), free, 1.0D, "how far the shockwave throws somebody who is done with Thunder's Drum");
            arena.expectNear(flown.get("hunt"), free, 1.0D, "how far the shockwave throws somebody in the Hunt of Mjölnir");
            for (String way : List.of("pushed", "runes", "explosion")) {
                double usual = flown.get("nothing, " + way);
                double firm = flown.get("drum, " + way);
                arena.expect(usual > 1.0D && firm < usual * 0.35D, "In the middle of Thunder's Drum the player was moved " + about(firm) + " of " + about(usual) + " blocks (" + way + ")");
            }
            arena.succeed();
        });
    }

    /** Does something to a player so many ticks after they have begun an attack, or simply so late, and writes down how far they are from there 40 ticks later. */
    private static void thrown(Arena arena, String name, double x, RunicAttack attack, int after, Consumer<TestPlayer> blow, Map<String, Double> flown) {
        TestPlayer player = arena.player("thrown " + (int) x, x, 0, -13);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MUCH);
        player.setHealth((float) MUCH);
        if (attack != null) {
            RunicPlayer runes = RunicPlayer.of(arena, player, attack);
            arena.after(READY, () -> runes.begin(attack));
        }
        arena.after(READY + after, () -> {
            Vec3 stood = player.position();
            float health = player.getHealth();
            blow.accept(player);
            if (!name.endsWith("pushed") && !name.endsWith("explosion")) {
                arena.expectNear(health - player.getHealth(), 5.0D, 0.01D, "health lost to the shockwave with " + name);
            }
            arena.after(40, () -> flown.put(name, player.position().subtract(stood).horizontalDistance()));
        });
    }

    /**
     * WHAT: The Hunt of Mjölnir jumps between all enemies, five blows in all, and never strikes the same one twice in a row. The hammer itself stays in its slot.
     * WHY: RU-27, RU-31 (Decision).
     * HOW: Three husks ahead, a teammate among them, and a husk too far away from all of them.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theHuntJumpsBetweenEnemies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Husk> husks = List.of(arena.dummy(0, 0, 3, MUCH), arena.dummy(4, 0, 5, MUCH), arena.dummy(-4, 0, 5, MUCH));
        Husk farAway = arena.dummy(0, 0, 18, MUCH);
        TestPlayer friend = arena.player("friend", 0, 0, 6);
        TestPlayer player = arena.player("thor", 0, 0, -3);
        player.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> team.addTeammate(friend.getUUID().toString()));
        RunicPlayer runes = RunicPlayer.of(arena, player, HUNT_OF_MJOLNIR);
        boolean[] gone = {false};
        arena.after(READY, () -> {
            arena.everyTick(() -> gone[0] |= !player.getMainHandItem().is(DRItems.MJOLNIR.get()) || !arena.find(ThrownMjolnir.class).isEmpty());
            runes.perform(HUNT_OF_MJOLNIR, () -> {
                List<Integer> victims = runes.told(RunicEvent.Kind.HUNT_HITS).stream().map(RunicEvent::target).toList();
                arena.expect(victims.size() == 5, "There should be five blows, but there were " + victims.size());
                for (int i = 1; i < victims.size(); i++) {
                    arena.expect(!victims.get(i).equals(victims.get(i - 1)), "Nobody should be struck twice in a row: " + victims);
                }
                for (Husk husk : husks) {
                    long blows = victims.stream().filter(id -> id == husk.getId()).count();
                    arena.expect(blows == 1 || blows == 2, "Everybody should have their share of the blows, but one had " + blows);
                    arena.expect(lost(husk) > really(19 * blows) - 0.1 && lost(husk) < really(19 * blows) + 6, blows + " blows should not do " + about(lost(husk)) + " damage");
                }
                arena.expectNear(lost(farAway), 0, 0.01, "Damage to the husk far away");
                arena.expectNear(lost(friend), 0, 0.01, "Damage to a teammate");
                arena.expect(!gone[0], "The hammer should stay in its slot");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Somebody who is alone is struck by three of the five blows of the Hunt.
     * WHY: RU-27 (Decision, Setting).
     * HOW: One husk ahead of the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theHuntStrikesThreeTimesAtMost(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 5, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("thor", 0, 0, 0), HUNT_OF_MJOLNIR);
        arena.after(READY, () -> runes.perform(HUNT_OF_MJOLNIR, () -> {
            arena.expect(runes.told(RunicEvent.Kind.HUNT_FLIES).size() == 5, "The hammer should set out five times, but did " + runes.told(RunicEvent.Kind.HUNT_FLIES).size() + " times");
            arena.expect(runes.told(RunicEvent.Kind.HUNT_HITS).size() == 3, "Three blows should hit, but there were " + runes.told(RunicEvent.Kind.HUNT_HITS).size());
            arena.expect(lost(husk) > really(57) - 0.1 && lost(husk) < really(57) + 6, "Three blows should not do " + about(lost(husk)) + " damage");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The area of the Fallen Star follows somebody in front of the player until the hammer is on its way down. It falls there, and hurts those farther from the middle less.
     * WHY: RU-28 (Decision).
     * HOW: A husk is moved sideways all the time, and at last taken back to where the area should end up. Another one stands beside that place, somebody else behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theStarFallsOnItsTarget(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(-3, 0, 8, MUCH);
        Husk behind = arena.dummy(0, 0, -5, MUCH);
        Husk[] beside = {null};
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("thor", 0, 0, 0), FALLEN_STAR);
        arena.after(READY, () -> {
            arena.everyTick(() -> {
                if (runes.time() >= 0 && runes.told(RunicEvent.Kind.STAR_FALLS).isEmpty()) {
                    Vec3 next = husk.position().add(0.1, 0, 0);
                    husk.teleportTo(next.x, next.y, next.z);
                } else if (runes.time() > 0 && beside[0] == null) {
                    Vec3 place = arena.relative(runes.told(RunicEvent.Kind.STAR_FALLS).get(0).place());
                    beside[0] = arena.dummy(place.x + 4.5, 0, place.z, MUCH);
                }
            });
            runes.perform(FALLEN_STAR, () -> {
                List<RunicEvent> areas = runes.told(RunicEvent.Kind.STAR_AREA);
                List<RunicEvent> falls = runes.told(RunicEvent.Kind.STAR_FALLS);
                arena.expect(!areas.isEmpty() && areas.get(0).target() == husk.getId(), "The area should lock on the husk in front");
                arena.expect(falls.size() == 1, "The hammer should fall once, but did " + falls.size() + " times");
                arena.expect(arena.relative(falls.get(0).place()).x > -0.5, "The area should have followed the husk, but was at " + arena.relative(falls.get(0).place()));
                arena.expect(lost(husk) > really(104) - 0.1 && lost(husk) < really(104) + 8, "The hammer should fall right on the husk, but that lost " + about(lost(husk)));
                arena.expect(lost(beside[0]) > really(44) - 0.1 && lost(beside[0]) < really(44) + 8, "The husk beside it should be hit less, but lost " + about(lost(beside[0])));
                arena.expectNear(lost(behind), 0, 0.01, "Damage behind the player");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Thunderclap holds everybody in front of the player for two and a half seconds and hurts them twice. Whoever is heavy is not held, and nobody behind the player is hit.
     * WHY: RU-8, RU-29 (Decision).
     * HOW: A husk and an iron golem ahead, a husk behind the player.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theClapHoldsAndEchoes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(-1.5, 0, 4, MUCH);
        LivingEntity heavy = armored(arena, THUNDERCLAP);
        heavy.teleportTo(heavy.getX() + 2, heavy.getY(), heavy.getZ());
        Husk behind = arena.dummy(0, 0, -3, MUCH);
        RunicPlayer runes = RunicPlayer.of(arena, arena.player("thor", 0, 0, 0), THUNDERCLAP);
        int[] held = {0};
        boolean[] heavyHeld = {false};
        arena.after(READY, () -> {
            arena.everyTick(() -> {
                held[0] += Zapped.holds(husk) ? 1 : 0;
                heavyHeld[0] |= Zapped.holds(heavy);
            });
            arena.when(() -> runes.time() == 28, () -> arena.expectNear(lost(husk), really(36), 0.5, "Damage of the clap alone"));
            runes.perform(THUNDERCLAP, () -> arena.after(40, () -> {
                arena.expect(lost(husk) > really(58) - 0.1 && lost(husk) < really(58) + 6, "Clap and echo should not do " + about(lost(husk)) + " damage");
                arena.expect(held[0] >= 47 && held[0] <= 53, "The husk should be held for 50 ticks, but was for " + held[0]);
                arena.expect(!heavyHeld[0] && lost(heavy) > 0, "The golem should be hurt but not held");
                arena.expectNear(lost(behind), 0, 0.01, "Damage behind the player");
                arena.succeed();
            }));
        });
    }

    /**
     * WHAT: The Eye of the Storm strikes everybody around the player four times, and once more with the last blow, which throws them back.
     * WHY: RU-30 (Decision).
     * HOW: Four husks on all sides and one farther away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void runicAttacks_theStormRagesAllAround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Husk> around = List.of(arena.dummy(0, 0, 5, MUCH), arena.dummy(5, 0, 0, MUCH), arena.dummy(0, 0, -5, MUCH), arena.dummy(-5, 0, 0, MUCH));
        Husk farAway = arena.dummy(0, 0, 12, MUCH);
        TestPlayer player = arena.player("thor", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, EYE_OF_THE_STORM);
        arena.after(READY, () -> runes.perform(EYE_OF_THE_STORM, () -> {
            for (Husk husk : around) {
                arena.expect(lost(husk) > really(112) - 0.1 && lost(husk) < really(112) + 8, "Four bolts and the last blow should not do " + about(lost(husk)) + " damage");
                arena.expect(husk.distanceTo(player) > 7, "The last blow should throw everybody back, but one is only " + about(husk.distanceTo(player)) + " blocks away");
            }
            arena.expectNear(lost(farAway), 0, 0.01, "Damage farther away");
            arena.succeed();
        }));
    }

    /**
     * WHAT: While Mjölnir carries its owner through the air there is no runic attack, but right after the landing.
     * WHY: RU-31 (Decision).
     * HOW: A player is pulled up. High above the ground, and again after the landing, their client asks for Thunder's Drum.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void runicAttacks_notWhileTheHammerCarriesThePlayer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("thor", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, THUNDERS_DRUM);
        HammerPull.up(arena, player, () -> {
            arena.expect(player.getMainHandItem().is(DRItems.MJOLNIR.get()) && !player.isOnGround(), "Set-up: the player should be in the air with the hammer");
            runes.cheat(THUNDERS_DRUM);
            arena.after(3, () -> {
                arena.expect(runes.onServer().act() == null, "The server should refuse a runic attack in the air");
                arena.when(player::isOnGround, () -> arena.after(5, () -> {
                    runes.choose(THUNDERS_DRUM);
                    runes.begin(THUNDERS_DRUM);
                    arena.after(5, () -> {
                        arena.expect(runes.onServer().act() != null, "After the landing the runes should work again");
                        arena.succeed();
                    });
                }));
            });
        });
    }

    /**
     * WHAT: Thor can be hit by runic attacks but neither lifted nor frozen.
     * WHY: RU-8, RU-19 (Decision).
     * HOW: The Finger of Ruin and Ivaldi's Anvil against Thor.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void runicAttacks_thorStandsFirm(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = arena.calmThor(0, 0, 5);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        RunicPlayer runes = RunicPlayer.of(arena, player, FINGER_OF_RUIN);
        double[] highest = {0};
        boolean[] frozen = {false};
        arena.everyTick(() -> {
            highest[0] = Math.max(highest[0], arena.relative(thor.position()).y);
            frozen[0] |= Frozen.isFrozen(thor) || Whirlwind.holds(thor);
        });
        arena.after(READY, () -> runes.perform(FINGER_OF_RUIN, () -> arena.after(100, () -> {
            double lost = lost(thor);
            arena.expect(lost > 40, "The whirlwind should hurt Thor, but he only lost " + about(lost));
            Vec3 front = thor.position().add(0, 0, -3);
            player.teleportTo(front.x, front.y, front.z);
            runes.take(IVALDIS_ANVIL);
            runes.perform(IVALDIS_ANVIL, () -> {
                arena.expect(lost(thor) > lost + 30, "The anvil should hurt Thor, but he only lost " + about(lost(thor) - lost));
                arena.expect(!frozen[0], "Thor should neither be frozen solid nor carried away");
                arena.expect(highest[0] < 1.0, "Thor should stay on the ground, but was " + about(highest[0]) + " blocks high");
                arena.succeed();
            });
        })));
    }
}
