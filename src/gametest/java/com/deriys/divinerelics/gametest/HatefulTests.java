package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The Hateful's attacks. What she shares with the other mini bosses is in {@link MiniBossTests}. She looks south (+z), so her right is west (-x). */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HatefulTests {
    private static final String BATCH = "hateful";

    private static Hateful still(Arena arena, double x, double z) {
        return MiniBossTests.still(arena, DREntityTypes.HATEFUL.get(), x, z);
    }

    /** A player in front of her who looks at her and raises a shield. */
    private static TestPlayer shielded(Arena arena, String name, double x, double z, Item shield) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.look(180.0F, 0.0F);
        player.hold(shield);
        return player;
    }

    private static double lost(Husk husk) {
        return husk.getMaxHealth() - husk.getHealth();
    }

    /**
     * WHAT: The three blows of the flurry land when the axes do, 8 damage each, and set their victim on fire. The first two throw to her left. She follows two blocks.
     * WHY: HA-2, MB-3, MB-5.
     * HOW: A husk stands 1.9 blocks in front of her. Its health is looked at right before and after each blow, its place before the third one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulFlurry_strikesThreeTimes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, -8);
        Husk husk = arena.dummy(0, 0, -6.1, 200);
        BossMove flurry = hateful.findMove("flurry");
        arena.after(1, () -> hateful.begin(flurry, husk));
        for (int i = 0; i < 3; i++) {
            int blow = i;
            arena.after(flurry.getHit(i) - 1, () -> arena.expectNear(lost(husk), 8.0D * blow, 1.1D, "health lost before blow " + (blow + 1)));
            arena.after(flurry.getHit(i) + 3, () -> {
                arena.expectNear(lost(husk), 8.0D * (blow + 1), 1.1D, "health lost after blow " + (blow + 1));
                arena.expect(husk.isOnFire(), "blow " + (blow + 1) + " did not set the husk on fire");
            });
        }
        arena.after(flurry.getHit(2) - 1, () -> arena.expect(arena.relative(husk.position()).x > 0.6D, "the first two blows threw to x " + arena.relative(husk.position()).x + " instead of to her left"));
        arena.after(flurry.getDuration() + 2, () -> {
            arena.expectNear(arena.relative(hateful.position()).distanceTo(new Vec3(0, 0, -8)), 2.02D, 0.2D, "how far she stepped with the flurry");
            arena.succeed();
        });
    }

    /**
     * WHAT: A parry breaks off the flurry and staggers her. A shield that only blocks stops all three blows, and she goes on.
     * WHY: HA-2, HA-3.
     * HOW: One player raises the Guardian Shield 8 ticks before the first blow, another one holds up an ordinary shield all the time. Neither may lose health. The first Hateful must
     * stagger and be done with that before she does anything else, the second one must not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulFlurry_isBrokenOffByAParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful parried = still(arena, -8, 0);
        Hateful blocked = still(arena, 8, 0);
        TestPlayer parrying = shielded(arena, "Parrying", -8, 2.0, DRItems.GUARDIAN_SHIELD.get());
        TestPlayer blocking = shielded(arena, "Blocking", 8, 2.0, Items.SHIELD);
        BossMove flurry = parried.findMove("flurry");
        blocking.rightClick();
        arena.after(1, () -> parried.begin(flurry, parrying));
        arena.after(flurry.getHit(0) - 8, parrying::rightClick);
        arena.after(20, () -> blocked.begin(flurry, blocking));
        arena.after(flurry.getHit(0) + 3, () -> {
            arena.expect(parried.isDoing(BossMove.STAGGER), "a parry did not stagger her, she is doing " + parried.getMove());
            arena.expect(parried.getHealth() < parried.getMaxHealth(), "a parry did not strike back");
        });
        arena.after(flurry.getHit(2) + 5, () -> arena.expect(!parried.isDoing("flurry"), "she went on with the flurry after a parry"));
        arena.after(20 + flurry.getHit(2) + 5, () -> {
            arena.expect(blocked.isDoing("flurry"), "a shield that only blocks broke off the flurry");
            arena.expectNear(TestPlayer.lost(parrying, 20.0F), 0.0D, 0.01D, "health lost by the player who parried");
            arena.expectNear(TestPlayer.lost(blocking, 20.0F), 0.0D, 0.01D, "health lost by the player who blocked");
            arena.succeed();
        });
    }

    /**
     * WHAT: The first cleave throws to her right, both together do 24 damage, and she covers two blocks. A shield is pushed down by the first one.
     * WHY: HA-4, MB-5.
     * HOW: A husk stands 2.6 blocks in front of one Hateful, a player with a raised shield in front of another.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulCleave_throwsToHerRightAndLowersShields(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -8, -8);
        Hateful other = still(arena, 8, -8);
        Husk husk = arena.dummy(-8, 0, -5.4, 200);
        TestPlayer player = shielded(arena, "Shielded", 8, -5.6, Items.SHIELD);
        player.rightClick();
        BossMove cleave = hateful.findMove("cleave");
        arena.after(8, () -> {
            arena.expect(player.isBlocking(), "Set-up: the shield is not up");
            hateful.begin(cleave, husk);
            other.begin(cleave, player);
        });
        arena.after(8 + cleave.getHit(0) + 2, () -> {
            arena.expectNear(lost(husk), 12.0D, 0.5D, "damage of the first cleave");
            arena.expect(!player.isUsingItem(), "the first cleave did not push the shield down");
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost behind the shield");
        });
        arena.after(8 + cleave.getHit(1) - 1, () -> arena.expect(arena.relative(husk.position()).x < -8.5D, "the first cleave threw to x " + arena.relative(husk.position()).x + " instead of to her right"));
        arena.after(8 + cleave.getHit(1) + 3, () -> arena.expectNear(lost(husk), 24.0D, 0.5D, "damage of both cleaves"));
        arena.after(8 + cleave.getDuration() + 2, () -> {
            arena.expectNear(arena.relative(hateful.position()).z, -6.03D, 0.2D, "where the cleaves have carried her");
            arena.succeed();
        });
    }

    /**
     * WHAT: The slam strikes whoever stands right in front of her, and a line of fire runs 9 blocks away from there. It strikes everybody once, goes through shields, and leaves
     * alone whoever is behind its end or has stepped aside.
     * WHY: HA-5, HA-7, MB-6.
     * HOW: Husks stand 1.8, 6 and 10 blocks ahead of her, one 13 blocks ahead, one 2 blocks beside the line, and a player with a raised shield in front of another Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulSlam_sendsALineOfFire(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -8, -10);
        Hateful other = still(arena, 8, -10);
        Husk close = arena.dummy(-8, 0, -8.2, 200);
        Husk near = arena.dummy(-8, 0, -4, 200);
        Husk far = arena.dummy(-8, 0, 0, 200);
        Husk beyond = arena.dummy(-8, 0, 3, 200);
        Husk aside = arena.dummy(-6, 0, -4, 200);
        TestPlayer player = shielded(arena, "Shielded", 8, -4, Items.SHIELD);
        player.rightClick();
        BossMove slam = hateful.findMove("slam");
        arena.after(8, () -> {
            hateful.begin(slam, far);
            other.begin(slam, player);
        });
        arena.after(8 + slam.getHit(0) - 1, () -> arena.expectNear(lost(close) + lost(near), 0.0D, 0.01D, "health lost before the slam"));
        arena.after(8 + slam.getHit(0) + 9, () -> {
            arena.expectNear(lost(close), 18.0D, 0.5D, "damage of the slam itself");
            arena.expectNear(lost(near), 14.0D, 0.5D, "damage of the line of fire after 6 blocks");
            arena.expectNear(lost(far), 14.0D, 0.5D, "damage of the line of fire after 10 blocks");
            arena.expect(near.isOnFire(), "the line of fire did not set its victim on fire");
            arena.expectNear(TestPlayer.lost(player, 20.0F), 14.0D, 0.5D, "health lost to the line of fire behind a shield");
        });
        arena.after(8 + slam.getHit(0) + 60, () -> {
            arena.expectNear(lost(beyond), 0.0D, 0.01D, "health lost behind the end of the line");
            arena.expectNear(lost(aside), 0.0D, 0.01D, "health lost two blocks beside the line");
            arena.expect(arena.find(HatefulFire.class).isEmpty(), "the fire should be out by now");
            arena.succeed();
        });
    }

    /**
     * WHAT: Behind the line the ground burns on for two seconds and hurts whoever steps in. Fire resistance helps against that.
     * WHY: HA-6.
     * HOW: One second after the slam two husks are put onto the burning strip, one of them with fire resistance, and one more second and a half later a third one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulSlam_leavesBurningGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, -10);
        Husk burnt = arena.dummy(8, 0, 0, 200);
        Husk resistant = arena.dummy(10, 0, 0, 200);
        Husk late = arena.dummy(12, 0, 0, 200);
        resistant.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400));
        BossMove slam = hateful.findMove("slam");
        arena.after(1, () -> hateful.begin(slam, null));
        arena.after(1 + slam.getHit(0) + 20, () -> {
            burnt.setPos(arena.at(0, 0, -5));
            resistant.setPos(arena.at(0, 0, -3));
        });
        arena.after(1 + slam.getHit(0) + 40, () -> {
            arena.expect(lost(burnt) >= 2.0D && burnt.isOnFire(), "the burning ground did not hurt whoever stood in it");
            arena.expectNear(lost(resistant), 0.0D, 0.01D, "health lost on the burning ground with fire resistance");
        });
        arena.after(1 + slam.getHit(0) + 55, () -> late.setPos(arena.at(0, 0, -1)));
        arena.after(1 + slam.getHit(0) + 80, () -> {
            arena.expectNear(lost(late), 0.0D, 0.01D, "health lost on the ground after the fire has gone out");
            arena.succeed();
        });
    }

    /**
     * WHAT: Her fire runs up and down over the ground. It stops at a wall and at water, reaches nobody behind a wall beside it, and sets no block on fire.
     * WHY: HA-7, MB-7.
     * HOW: Four slams next to each other: over a hill of wood, two steps high; against a wall; along a wall with a husk right behind it; and into water. Whoever stands on the hill must
     * be hurt, everybody else not. Afterwards nothing may be burning.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulFire_followsTheGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -16; x <= -14; x++) {
            hill(arena, x, Blocks.OAK_PLANKS);
        }
        for (int x = -7; x <= -3; x++) {
            wall(arena, x, -4);
        }
        for (int z = -8; z <= 2; z++) {
            wall(arena, 6, z);
        }
        for (int x = 13; x <= 17; x++) {
            for (int z = -5; z <= -3; z++) {
                arena.setBlock(x, -1, z, Blocks.WATER);
            }
        }
        Husk uphill = arena.dummy(-15, 2, -4, 200);
        Husk downhill = arena.dummy(-15, 0, 0, 200);
        Husk behindWall = arena.dummy(-5, 0, -2, 200);
        Husk besideWall = arena.dummy(6.9, 0, -3, 200);
        Husk acrossWater = arena.dummy(15, 0, -1, 200);
        BossMove slam = still(arena, -15, -10).findMove("slam");
        Hateful[] all = {arena.find(Hateful.class).get(0), still(arena, -5, -10), still(arena, 5, -10), still(arena, 15, -10)};
        arena.after(5, () -> {
            for (Hateful hateful : all) {
                hateful.begin(slam, null);
            }
        });
        arena.after(5 + slam.getHit(0) + 12, () -> {
            arena.expect(lost(uphill) >= 14.0D, "the fire did not run up the hill");
            arena.expect(lost(downhill) >= 14.0D, "the fire did not run down the other side of the hill");
        });
        arena.after(5 + slam.getHit(0) + 60, () -> {
            arena.expectNear(lost(behindWall), 0.0D, 0.01D, "health lost behind the wall in its way");
            arena.expectNear(lost(besideWall), 0.0D, 0.01D, "health lost behind the wall beside its way");
            arena.expectNear(lost(acrossWater), 0.0D, 0.01D, "health lost on the other side of the water");
            for (int x = -18; x <= 18; x++) {
                for (int y = 0; y < 4; y++) {
                    for (int z = -12; z <= 6; z++) {
                        arena.expect(!arena.level().getBlockState(arena.block(x, y, z)).is(Blocks.FIRE), "a block was set on fire at " + x + " " + y + " " + z);
                    }
                }
            }
            arena.succeed();
        });
    }

    /** Two steps up, two blocks on top, two steps down. */
    private static void hill(Arena arena, int x, Block block) {
        for (int z = -6; z <= -1; z++) {
            arena.setBlock(x, 0, z, block);
        }
        for (int z = -5; z <= -2; z++) {
            arena.setBlock(x, 1, z, block);
        }
    }

    private static void wall(Arena arena, int x, int z) {
        for (int y = 0; y < 3; y++) {
            arena.setBlock(x, y, z, Blocks.STONE);
        }
    }

    /**
     * WHAT: The fire spin reaches everybody around her once and throws ahead and to her right.
     * WHY: HA-8, MB-5.
     * HOW: One husk stands in front of her, one behind her and one on each side, 2.2 blocks away, a fifth one 5 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulSpin_strikesAllAroundOnce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, 0);
        Husk[] around = {arena.dummy(0, 0, 2.2, 200), arena.dummy(0, 0, -2.2, 200), arena.dummy(2.2, 0, 0, 200), arena.dummy(-2.2, 0, 0, 200)};
        Husk away = arena.dummy(0, 0, -5, 200);
        BossMove spin = hateful.findMove("spin");
        arena.after(1, () -> hateful.begin(spin, null));
        arena.after(1 + spin.getHit(0) - 1, () -> arena.expectNear(lost(around[0]), 0.0D, 0.01D, "health lost before the axes pass"));
        arena.after(1 + spin.getHit(0) + 25, () -> {
            for (Husk husk : around) {
                arena.expectNear(lost(husk), 13.0D, 0.5D, "damage of the spin at " + arena.relative(husk.position()));
            }
            arena.expectNear(lost(away), 0.0D, 0.01D, "health lost 5 blocks away");
            Vec3 now = arena.relative(around[0].position());
            arena.expect(now.x < -1.2D && now.z > 3.4D, "the spin threw the husk in front of her to " + now + " instead of ahead and to her right");
            arena.succeed();
        });
    }

    /**
     * WHAT: The fan of flames strikes everybody once, also where its tongues still run side by side. Far enough away one can stand between them. A shield stops it.
     * WHY: HA-9.
     * HOW: Husks stand 2.5 and 6 blocks ahead of her, 7.5 blocks away between two tongues, 7.5 blocks away in the left one, 12 blocks ahead and behind her. In front of another Hateful
     * stands a player with a raised shield.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulWave_runsInThreeTongues(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -6, -10);
        Hateful other = still(arena, 12, -10);
        Husk close = arena.dummy(-6, 0, -7.5, 200);
        Husk middle = arena.dummy(-6, 0, -4, 200);
        Husk left = arena.dummy(-6 + 7.5 * Math.sin(Math.toRadians(24)), 0, -9.4 + 7.5 * Math.cos(Math.toRadians(24)), 200);
        Husk between = arena.dummy(-6 - 7.5 * Math.sin(Math.toRadians(12)), 0, -9.4 + 7.5 * Math.cos(Math.toRadians(12)), 200);
        Husk beyond = arena.dummy(-6, 0, 2.5, 200);
        Husk behind = arena.dummy(-6, 0, -12, 200);
        TestPlayer player = shielded(arena, "Shielded", 12, -5, Items.SHIELD);
        player.rightClick();
        BossMove wave = hateful.findMove("wave");
        arena.after(8, () -> {
            hateful.begin(wave, middle);
            other.begin(wave, player);
        });
        arena.after(8 + wave.getHit(0) + 9, () -> {
            arena.expectNear(lost(close), 10.0D, 0.5D, "damage of the fan right in front of her");
            arena.expectNear(lost(middle), 10.0D, 0.5D, "damage of the middle tongue");
            arena.expectNear(lost(left), 10.0D, 0.5D, "damage of the left tongue");
            arena.expect(middle.isOnFire(), "the fan did not set its victim on fire");
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost to the fan behind a shield");
        });
        arena.after(8 + wave.getHit(0) + 40, () -> {
            arena.expectNear(lost(between), 0.0D, 0.01D, "health lost between two tongues");
            arena.expectNear(lost(beyond), 0.0D, 0.01D, "health lost beyond the end of the fan");
            arena.expectNear(lost(behind), 0.0D, 0.01D, "health lost behind her");
            arena.succeed();
        });
    }

    /**
     * WHAT: She roars at 60 and at 30 percent of her health, not before, and each roar ends in a burst that throws away from her. She remembers it when she is loaded again.
     * WHY: HA-10, HA-11, MB-9.
     * HOW: She fights a husk that is held in place. For five seconds she must not roar. Then her health is set to 59 percent, later to 29 percent: each time the roar has to come next, and
     * must hurt the husk 3 blocks away and not the one 6 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 700)
    public static void hateful_roarsAt60And30Percent(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), 0, 0, 0);
        MiniBossTests.introduced(hateful);
        hateful.targetSelector.removeAllGoals();
        Husk enemy = arena.dummy(0, 0, 2, 100000);
        hateful.setTarget(enemy);
        boolean[] free = {false};
        arena.everyTick(() -> {
            if (!free[0]) {
                enemy.setPos(arena.at(0, 0, 2));
                hateful.setPos(arena.at(0, 0, 0));
            }
        });
        arena.after(100, () -> {
            arena.expect(hateful.getRoars() == 0 && !hateful.isDoing("roar"), "she roared although she was not hurt");
            hateful.setHealth(hateful.getMaxHealth() * 0.59F);
        });
        arena.when(() -> hateful.getRoars() == 1, () -> {
            arena.expect(hateful.isDoing("roar"), "she counted a roar without roaring");
            arena.expect(arena.time() > 100, "she roared too early");
            BossMove roar = hateful.findMove("roar");
            Husk near = arena.dummy(-3.4, 0, 0, 200);
            Husk far = arena.dummy(6, 0, 0, 200);
            arena.after(roar.getHit(0) - 2, () -> arena.expectNear(lost(near), 0.0D, 0.01D, "health lost before the burst"));
            arena.after(roar.getHit(0) + 22, () -> {
                arena.expectNear(lost(near), 16.0D, 0.5D, "damage of the burst");
                arena.expectNear(lost(far), 0.0D, 0.01D, "health lost 6 blocks away from the burst");
                arena.expect(arena.relative(near.position()).x < -6.0D, "the burst threw only to x " + arena.relative(near.position()).x);
                near.discard();
                far.discard();
                hateful.setHealth(hateful.getMaxHealth() * 0.29F);
            });
        });
        arena.when(() -> hateful.getRoars() == 2, () -> {
            CompoundTag saved = hateful.saveWithoutId(new CompoundTag());
            Hateful again = DREntityTypes.HATEFUL.get().create(arena.level());
            again.load(saved);
            arena.expect(again.getRoars() == 2, "she forgot her roars when she was loaded again");
            free[0] = true;
            arena.succeed();
        });
    }

    /**
     * WHAT: After her roars she waits less between two attacks.
     * WHY: HA-11.
     * HOW: Two of them fight a husk that is held in place for 40 seconds, one calm, one that has roared twice. On average the pauses of the second one must be less than two thirds as long.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1000)
    public static void hateful_waitsLessWhenEnraged(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        double[] waited = new double[2];
        int[] attacks = new int[2];
        for (int i = 0; i < 2; i++) {
            int number = i;
            int x = i == 0 ? -10 : 10;
            Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), x, 0, 0);
            CompoundTag tag = hateful.saveWithoutId(new CompoundTag());
            tag.putBoolean("Introduced", true);
            tag.putByte("Roars", (byte) (2 * i));
            hateful.load(tag);
            hateful.targetSelector.removeAllGoals();
            Husk enemy = arena.dummy(x, 0, 2, 100000);
            hateful.setTarget(enemy);
            int[] begun = {hateful.getMoveStart()};
            arena.everyTick(() -> {
                enemy.setPos(arena.at(x, 0, 2));
                enemy.clearFire();
                hateful.setPos(arena.at(x, 0, 0));
                if (hateful.getMoveStart() != begun[0]) {
                    begun[0] = hateful.getMoveStart();
                    attacks[number]++;
                } else if (hateful.isFree()) {
                    waited[number]++;
                }
            });
        }
        arena.after(800, () -> {
            double calm = waited[0] / attacks[0];
            double enraged = waited[1] / attacks[1];
            arena.expect(attacks[0] >= 10 && attacks[1] >= 10, "she attacked only " + attacks[0] + " and " + attacks[1] + " times");
            arena.expect(enraged < calm * 0.66D, "enraged she waits " + enraged + " ticks on average, calm " + calm);
            arena.succeed();
        });
    }

    /**
     * WHAT: Her dash ends in front of her enemy, whoever stands in the way is hurt a little and pushed aside, and it never goes farther than 8 blocks.
     * WHY: HA-12.
     * HOW: One Hateful dashes at a husk 7 blocks away, with another husk half a block beside her way. A second one dashes at a husk 14 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulDash_stopsInFrontOfHerEnemy(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -8, -8);
        Hateful other = still(arena, 8, -8);
        Husk enemy = arena.dummy(-8, 0, -1, 200);
        Husk inTheWay = arena.dummy(-7.5, 0, -4.5, 200);
        Husk far = arena.dummy(8, 0, 6, 200);
        BossMove dash = hateful.findMove("dash");
        arena.after(1, () -> {
            hateful.begin(dash, enemy);
            other.begin(dash, far);
        });
        arena.after(1 + dash.getDuration() + 10, () -> {
            double gap = hateful.distanceBetweenBodies(enemy);
            arena.expect(gap > 0.9D && gap < 1.8D, "she stopped " + gap + " blocks away from her enemy");
            arena.expectNear(lost(enemy), 0.0D, 0.01D, "health her enemy lost to the dash");
            arena.expectNear(lost(inTheWay), 5.0D, 0.5D, "damage to whoever stood in the way");
            arena.expect(arena.relative(inTheWay.position()).x > -7.0D, "whoever stood in the way was not pushed aside");
            arena.expectNear(arena.relative(other.position()).z, 0.0D, 0.3D, "where the longest dash ends");
            arena.succeed();
        });
    }
}
