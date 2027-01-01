package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.deriys.divinerelics.gametest.support.TestPlayer.lost;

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

    /** Without the pause after a hit, in which a second blow of the same strength does nothing. Only so it shows whether somebody is struck twice. */
    private static void withoutPause(Arena arena, Husk... husks) {
        arena.everyTick(() -> {
            for (Husk husk : husks) {
                husk.invulnerableTime = 0;
            }
        });
    }

    /**
     * WHAT: The three blows of the flurry land when the axes do, 8 damage each, and set their victim on fire. The first two throw a little to her left. She follows up to two blocks.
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
            double steps = arena.relative(hateful.position()).distanceTo(new Vec3(0, 0, -8));
            arena.expect(steps > 0.6D && steps < 2.2D, "she stepped " + steps + " blocks with the flurry");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever parries the first two blows of the flurry is safe from them, and she goes on. The parry of the third one staggers her. A shield that only blocks stops all three as well.
     * WHY: HA-2, HA-3.
     * HOW: One player raises the Guardian Shield 4 ticks before each blow, another one holds up an ordinary shield all the time. Neither may lose health. The first Hateful is after
     * her player and may do what she wants: she must go on until the third parry, then stagger, do nothing else until that is over, and attack again afterwards. The second one must not stagger.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulFlurry_endsWithAParryOfTheLastBlow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful parried = arena.spawn(DREntityTypes.HATEFUL.get(), -8, 0, 0);
        MiniBossTests.introduced(parried);
        parried.targetSelector.removeAllGoals();
        Hateful blocked = still(arena, 8, 0);
        TestPlayer parrying = shielded(arena, "Parrying", -8, 2.0, DRItems.GUARDIAN_SHIELD.get());
        TestPlayer blocking = shielded(arena, "Blocking", 8, 2.0, Items.SHIELD);
        BossMove flurry = parried.findMove("flurry");
        blocking.rightClick();
        arena.after(1, () -> {
            parried.setYRot(0.0F);
            parried.setTarget(parrying);
            parried.begin(flurry, parrying);
        });
        for (int tick = 1; tick <= 1 + flurry.getHit(2); tick++) {
            arena.after(tick, () -> parrying.face(parried.getEyePosition()));
        }
        for (int blow = 0; blow < 3; blow++) {
            arena.after(1 + flurry.getHit(blow) - 4, parrying::rightClick);
        }
        for (int blow = 0; blow < 2; blow++) {
            arena.after(1 + flurry.getHit(blow) + 3, () -> {
                arena.expect(parried.isDoing("flurry") && parried.getActiveEffects().isEmpty(), "after a parry of one of the first two blows she does " + parried.getMove() + " and has " + parried.getActiveEffects());
                arena.expect(parried.getHealth() < parried.getMaxHealth(), "a parry did not strike back");
            });
        }
        arena.after(20, () -> blocked.begin(flurry, blocking));
        arena.after(1 + flurry.getHit(2) + 3, () -> arena.expect(parried.isDoing(BossMove.STAGGER), "the last parry did not stagger her, she is doing " + parried.getMove()));
        int spent = flurry.getHit(2) + parried.findMove(BossMove.STAGGER).getDuration();
        arena.after(spent - 2, () -> {
            arena.expect(parried.isDoing(BossMove.STAGGER), "she did something else before she was done with staggering: " + parried.getMove());
            arena.expectNear(TestPlayer.lost(parrying, 20.0F), 0.0D, 0.01D, "health lost by the player who parried");
        });
        boolean[] again = {false};
        arena.everyTick(() -> again[0] |= arena.time() > spent && parried.getMove() != null && !parried.isDoing(BossMove.STAGGER));
        arena.after(20 + flurry.getHit(2) + 5, () -> {
            arena.expect(blocked.isDoing("flurry"), "a shield that only blocks broke off the flurry");
            arena.expectNear(TestPlayer.lost(blocking, 20.0F), 0.0D, 0.01D, "health lost by the player who blocked");
            arena.when(() -> again[0], arena::succeed);
        });
    }

    /**
     * WHAT: The first cleave throws to her right, both together do 24 damage, and she covers up to two blocks. A shield is pushed down by the first one.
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
     * WHAT: Nobody is safe right in front of her or beside her: every blow of flurry, cleave and slam strikes whoever is that close, and she does not walk through them. Behind her back they
     * do not reach.
     * WHY: HA-14, HA-2, HA-4, HA-5.
     * HOW: For each of the three attacks one husk stands half a block in front of a Hateful, one half a block beside her, and one behind her. The one in front is her enemy and is held in
     * place, or it would be thrown out of the way. It has to feel all the blows of the attack, the one beside her at least one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hateful_strikesWhoeverIsClose(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        String[] attacks = {"flurry", "cleave", "slam"};
        double[] all = {24.0D, 24.0D, 18.0D};
        double[] one = {8.0D, 12.0D, 18.0D};
        for (int i = 0; i < attacks.length; i++) {
            int number = i;
            double x = -10 + 10 * i;
            Hateful hateful = still(arena, x, 0);
            Husk front = arena.dummy(x, 0, 1.1, 200);
            Husk beside = arena.dummy(x + 1.1, 0, 0.1, 200);
            Husk behind = arena.dummy(x, 0, -1.3, 200);
            BossMove attack = hateful.findMove(attacks[i]);
            arena.everyTick(() -> {
                front.setPos(arena.at(x, 0, 1.1));
                for (Husk husk : new Husk[]{front, beside, behind}) {
                    husk.clearFire();
                }
            });
            arena.after(1, () -> hateful.begin(attack, front));
            arena.after(1 + attack.getDuration(), () -> {
                arena.expectNear(lost(front), all[number], 1.5D, "health lost right in front of her to the " + attack);
                arena.expect(lost(beside) >= one[number] - 0.5D, "right beside her the " + attack + " took only " + lost(beside) + " health");
                arena.expectNear(lost(behind), 0.0D, 0.01D, "health lost behind her back to the " + attack);
                arena.expect(arena.relative(hateful.position()).z < 0.9D, "she walked through her enemy to z " + arena.relative(hateful.position()).z);
            });
        }
        arena.after(65, arena::succeed); // the longest of them lasts 60 ticks
    }

    /**
     * WHAT: Walking round her does not help against flurry, cleave and slam: she turns after her enemy until right before each blow. Whoever runs escapes.
     * WHY: HA-13.
     * HOW: Three husks walk round a Hateful each, 1.9 blocks away and as fast as a player walks, whatever throws them. Each has to feel every blow of her attack. A fourth one runs straight
     * away from the flurry as fast as a player sprints, and a fifth one sprints aside a quarter of a second before the slam, which no shield stops. These two may feel nothing.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hateful_turnsAfterWhoeverWalksAside(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        String[] attacks = {"flurry", "cleave", "slam"};
        double[] all = {24.0D, 24.0D, 18.0D};
        for (int i = 0; i < attacks.length; i++) {
            int number = i;
            double x = -10 + 10 * i;
            Hateful hateful = still(arena, x, 0);
            Husk walks = arena.dummy(x, 0, 1.9, 200);
            BossMove attack = hateful.findMove(attacks[i]);
            arena.everyTick(() -> { // 0.216 blocks a tick, on a circle round the place where she is now
                Vec3 out = walks.position().subtract(hateful.position()).multiply(1.0D, 0.0D, 1.0D).normalize().yRot((float) (0.216D / 1.9D));
                walks.setPos(hateful.position().add(out.scale(1.9D)));
                walks.setDeltaMovement(Vec3.ZERO);
                walks.clearFire();
            });
            arena.after(1, () -> hateful.begin(attack, walks));
            arena.after(1 + attack.getDuration(), () -> arena.expect(lost(walks) >= all[number] - 0.5D, "whoever walked round her lost only " + lost(walks) + " to the " + attack + " instead of " + all[number]));
        }
        Hateful left = still(arena, 0, -12);
        Husk runs = arena.dummy(0, 0, -10, 200);
        arena.after(1, () -> left.begin(left.findMove("flurry"), runs));
        for (int i = 3; i < 50; i++) {
            arena.after(i, () -> runs.setPos(runs.position().add(0.0D, 0.0D, 0.28D)));
        }
        Hateful slams = still(arena, 12, -12);
        Husk sprints = arena.dummy(12, 0, -9.7, 200);
        BossMove slam = slams.findMove("slam");
        arena.after(1, () -> slams.begin(slam, sprints));
        for (int i = slam.getHit(0) - 5; i < slam.getHit(0) + 10; i++) {
            arena.after(1 + i, () -> sprints.setPos(sprints.position().add(0.28D, 0.0D, 0.0D)));
        }
        arena.after(65, () -> { // the longest attack lasts 60 ticks
            arena.expectNear(lost(sprints), 0.0D, 0.01D, "health lost by whoever sprinted aside right before the slam");
            arena.expectNear(lost(runs), 0.0D, 0.01D, "health lost by whoever ran away from the flurry");
            arena.succeed();
        });
    }

    /**
     * WHAT: While she turns after somebody in the middle of her lunges, she goes the same way on the screen of a player as on the server.
     * WHY: HA-13, MB-13.
     * HOW: A husk walks round her, 1.9 blocks away, while a player looks on. In every tick of flurry and cleave she may be no farther than half a block from where the server has her.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hateful_turnsTheSameWayOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, 0);
        Husk walks = arena.dummy(0, 0, 3.0, 100000);
        TestPlayer viewer = arena.player("Viewer", 10, 0, 0);
        arena.when(() -> ClientCopy.of(viewer, hateful) != null, () -> {
            ClientCopy<Hateful> screen = ClientCopy.of(viewer, hateful);
            double[] apart = {0.0D};
            double[] turned = {0.0D};
            float[] before = {hateful.getYRot()};
            hateful.begin(hateful.findMove("cleave"), walks);
            arena.after(60, () -> hateful.begin(hateful.findMove("flurry"), walks));
            for (int i = 1; i < 125; i++) {
                arena.after(i, () -> {
                    Vec3 out = walks.position().subtract(hateful.position()).multiply(1.0D, 0.0D, 1.0D).normalize().yRot((float) (0.216D / 3.0D));
                    walks.setPos(hateful.position().add(out.scale(3.0D)));
                    walks.setDeltaMovement(Vec3.ZERO);
                    screen.tick();
                    apart[0] = Math.max(apart[0], screen.entity().position().distanceTo(hateful.position()));
                    turned[0] += Mth.degreesDifferenceAbs(before[0], hateful.getYRot());
                    before[0] = hateful.getYRot();
                });
            }
            arena.after(126, () -> {
                arena.expect(turned[0] > 90.0D, "she turned only by " + turned[0] + " degrees, so this tests nothing");
                arena.expect(apart[0] < 0.5D, "on the screen she was " + apart[0] + " blocks from where the server had her");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: One sees her whole dash, also when the clock of one's own game is wrong for a moment, as it is after every stutter. Without that she was just somewhere else.
     * WHY: MB-13 (the user: "sometime hateful just teleports to another spot instead of doing it with its animation").
     * HOW: She dashes at a husk nine blocks away while three players look on. The clock of one is right, one is 8 ticks ahead, one 8 behind. All of them have to see the dash from its beginning, and her body has to
     * go most of its way while they do.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulDash_isSeenAlsoIfTheClockIsWrong(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, -8);
        Husk husk = arena.dummy(0, 0, 1, 1000);
        BossMove dash = hateful.findMove("dash");
        int[] clocks = {0, 8, -8};
        List<TestPlayer> viewers = new ArrayList<>();
        for (int i = 0; i < clocks.length; i++) {
            viewers.add(arena.player("Viewer" + i, 8 + i, 0, 0));
        }
        arena.after(10, () -> arena.when(() -> viewers.stream().allMatch(viewer -> ClientCopy.of(viewer, hateful) != null), () -> {
            double start = hateful.getZ();
            for (int i = 0; i < clocks.length; i++) {
                String who = "on the screen whose clock is " + clocks[i] + " ticks ahead";
                ClientCopy<Hateful> screen = ClientCopy.of(viewers.get(i), hateful);
                screen.tick(); // they have seen her before
                screen.setClockAhead(clocks[i]);
                double[] way = {0.0D, 0.0D};
                StringBuilder path = new StringBuilder();
                for (int j = 1; j <= 30; j++) {
                    arena.after(j, () -> {
                        double before = screen.entity().getZ();
                        screen.tick();
                        double step = screen.entity().getZ() - before;
                        double tick = screen.entity().getMoveTick(0.0F);
                        way[screen.entity().getMove() == dash && tick >= 0.0D && tick <= 12.0D ? 0 : 1] += Math.abs(step);
                        path.append(String.format(Locale.ROOT, " %.0f:%.1f", tick, screen.entity().getZ() - start));
                    });
                }
                arena.after(31, () -> {
                    double whole = hateful.getZ() - start;
                    arena.expect(whole > 6.0D, "she only dashed " + whole + " blocks, so this tests nothing");
                    arena.expect(way[0] > whole - 0.5D && way[1] < 0.7D, who + " she went " + way[0] + " of " + whole + " blocks in her dash, and " + way[1] + " without it: " + path);
                    arena.expectNear(screen.entity().getZ(), hateful.getZ(), 0.05D, "where she is in the end " + who);
                });
            }
            hateful.begin(dash, husk);
            arena.after(32, arena::succeed);
        }));
    }

    /**
     * WHAT: Out of her dash she strikes at once.
     * WHY: HA-12.
     * HOW: Her enemy is 9 blocks away, and she may use nothing but her dash, the flurry and the cleave. As soon as the dash lets her, the next attack has to begin.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hatefulDash_leadsIntoTheNextAttack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), 0, 0, -8);
        CompoundTag tag = hateful.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putIntArray("Pauses", hateful.getMoves().stream().mapToInt(move -> List.of("dash", "flurry", "cleave").contains(move.getName()) ? 0 : 1000).toArray());
        hateful.load(tag);
        hateful.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 1, 1000);
        hateful.setTarget(husk);
        int[] dashedAt = {-1};
        arena.everyTick(() -> {
            if (dashedAt[0] < 0 && hateful.isDoing("dash")) {
                dashedAt[0] = arena.time();
            } else if (dashedAt[0] >= 0 && hateful.getMove() != null && !hateful.isDoing("dash")) {
                int waited = arena.time() - dashedAt[0] - hateful.findMove("dash").getFreeFrom();
                arena.expect(waited <= 3, "after her dash she waited " + waited + " ticks for the " + hateful.getMove());
                arena.succeed();
            }
        });
    }

    /**
     * WHAT: The slam strikes whoever stands right in front of her, and a line of fire runs 9 blocks away from there. It strikes everybody once, goes through shields, and leaves
     * alone whoever is behind its end or has stepped aside.
     * WHY: HA-5, HA-7, MB-6.
     * HOW: Husks stand 1.8, 6 and 10 blocks ahead of her, one 13 blocks ahead, one 2 blocks beside the line, and a player with a raised shield in front of another Hateful. The closest
     * husk has no pause after a hit, so a second one would be noticed.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulSlam_sendsALineOfFire(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -8, -10);
        Hateful other = still(arena, 8, -10);
        Husk close = arena.dummy(-8, 0, -8.2, 200);
        withoutPause(arena, close);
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
            arena.expectNear(lost(close), 18.0D, 1.5D, "damage of the slam itself, with the first burn");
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
     * HOW: Four slams next to each other: over a hill of wood, two steps high; against a wall; along a wall as thin as a trapdoor with a husk right behind it; and into water. Whoever
     * stands on the hill must be hurt, everybody else not. Afterwards nothing may be burning.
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
        for (int z = -7; z <= 2; z++) { // the fire runs so close by that it would reach whoever stands behind them
            for (int y = 0; y < 3; y++) {
                arena.setBlock(6, y, z, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
            }
        }
        for (int x = 13; x <= 17; x++) {
            for (int z = -5; z <= -3; z++) {
                arena.setBlock(x, -1, z, Blocks.WATER);
            }
        }
        Husk uphill = arena.dummy(-15, 2, -4, 200);
        Husk downhill = arena.dummy(-15, 0, 0, 200);
        Husk behindWall = arena.dummy(-5, 0, -2, 200);
        Husk besideWall = arena.dummy(6.02, 0, -3, 200);
        Husk acrossWater = arena.dummy(15, 0, -1, 200);
        BossMove slam = still(arena, -15, -10).findMove("slam");
        Hateful[] all = {arena.find(Hateful.class).get(0), still(arena, -5, -10), still(arena, 5.3, -10), still(arena, 15, -10)};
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

    /**
     * WHAT: At a cliff the fire goes out. Nothing of it burns on in the air, and it does not reach whoever stands below.
     * WHY: HA-7.
     * HOW: She slams on a floor of stone six blocks up that ends 5 blocks ahead of her. One second later one husk is held in the air where the line would go on, and one is put on the
     * edge. Only the one on the edge may be burnt. A third one stands below all the time.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulFire_goesOutAtACliff(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -2; x <= 2; x++) {
            for (int z = -10; z <= -4; z++) {
                arena.setBlock(x, 5, z, Blocks.STONE);
            }
        }
        Hateful hateful = still(arena, 0, -9);
        hateful.setPos(arena.at(0, 6, -9));
        Husk below = arena.dummy(0, 0, -2.5, 200);
        Husk inTheAir = arena.dummy(10, 0, 0, 200);
        Husk onTheEdge = arena.dummy(12, 0, 0, 200);
        inTheAir.setNoGravity(true);
        BossMove slam = hateful.findMove("slam");
        arena.after(5, () -> hateful.begin(slam, null));
        arena.after(5 + slam.getHit(0) + 15, () -> {
            inTheAir.setPos(arena.at(0, 6, -2.2));
            onTheEdge.setPos(arena.at(0, 6, -4.5));
        });
        arena.after(5 + slam.getHit(0) + 38, () -> {
            arena.expect(lost(onTheEdge) >= 2.0D, "the ground does not burn up to the edge of the cliff");
            arena.expectNear(lost(inTheAir), 0.0D, 0.01D, "health lost in the air beyond the edge");
            arena.expectNear(lost(below), 0.0D, 0.01D, "health lost at the foot of the cliff");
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
     * HOW: Husks stand 2.5 and 6 blocks ahead of her, 7.5 blocks away between two tongues, 7.5 blocks away in the left one, 12 blocks ahead and behind her. The closest one has no pause
     * after a hit, so a second one would be noticed. In front of another Hateful stands a player with a raised shield, who stays there and must not be burnt later either.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulWave_runsInThreeTongues(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -6, -10);
        Hateful other = still(arena, 12, -10);
        Husk close = arena.dummy(-6, 0, -7.5, 200);
        withoutPause(arena, close);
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
            arena.expectNear(lost(close), 10.0D, 1.5D, "damage of the fan right in front of her, with the first burn");
            arena.expectNear(lost(middle), 10.0D, 0.5D, "damage of the middle tongue");
            arena.expectNear(lost(left), 10.0D, 0.5D, "damage of the left tongue");
            arena.expect(middle.isOnFire(), "the fan did not set its victim on fire");
        });
        arena.after(8 + wave.getHit(0) + 40, () -> {
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost to the fan behind a shield");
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
     * WHAT: A runic blow brings her down first, also when the same blow makes her roar. The roar comes when she has got up.
     * WHY: MB-21, MB-22.
     * HOW: She has an enemy whom no attack of hers reaches. At once her health falls to 55 percent and she is struck by runes: she has to stagger, and to roar later.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hateful_fallsBeforeSheRoars(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), 0, 0, -14);
        MiniBossTests.introduced(hateful);
        hateful.targetSelector.removeAllGoals();
        hateful.setTarget(arena.dummy(0, 0, 14, 500));
        arena.after(5, () -> {
            arena.expect(hateful.getMove() == null, "Set-up: she should not be able to attack anybody, but she does " + hateful.getMove());
            hateful.setHealth(hateful.getMaxHealth() * 0.55F);
            hateful.whenStruckByRunes(new Object());
        });
        arena.after(7, () -> arena.expect(hateful.isDoing(BossMove.STAGGER) && hateful.getRoars() == 0, "the runes did not bring her down before her roar, she does " + hateful.getMove()));
        arena.when(() -> hateful.getRoars() == 1, () -> {
            arena.expect(hateful.isDoing("roar") && arena.time() > 15, "she did not roar when she had got up");
            arena.succeed();
        });
    }

    /**
     * WHAT: When she is loaded again in the middle of a roar, it still ends in its burst, and an attack comes before the next roar.
     * WHY: HA-10, MB-9.
     * HOW: With a quarter of her health she begins her first roar next to a husk, and is saved and loaded. The husk has to be hurt, and what she does next may not be the second roar yet.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulRoar_burstsAfterAReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, 0);
        Husk near = arena.dummy(0, 0, 2.5, 500);
        hateful.setHealth(hateful.getMaxHealth() * 0.25F);
        hateful.begin(hateful.findMove("roar"), null);
        arena.after(10, () -> {
            CompoundTag saved = new CompoundTag();
            hateful.save(saved);
            hateful.discard();
            Hateful again = (Hateful) EntityType.create(saved, arena.level()).orElseThrow();
            again.setUUID(UUID.randomUUID());
            again.targetSelector.removeAllGoals();
            arena.add(again);
            again.setTarget(near);
            int[] roar = new int[1];
            arena.after(3, () -> {
                arena.expect(again.isDoing("roar"), "Set-up: she does not roar any more after loading, but " + again.getMove());
                roar[0] = again.getMoveStart();
                arena.when(() -> again.getMove() != null && again.getMoveStart() != roar[0], () -> {
                    arena.expect(near.getHealth() < 500.0F, "her roar did not burst after loading");
                    arena.expect(!again.isDoing("roar"), "she roared twice in a row");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Whoever takes her from full health to below 30 percent at once hears both roars, with one attack in between.
     * WHY: HA-10.
     * HOW: She fights a husk that is held in place, with a fifth of her health left. Her moves are written down until the second roar.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void hateful_roarsTwiceWhenHurtBadly(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), 0, 0, 0);
        MiniBossTests.introduced(hateful);
        hateful.targetSelector.removeAllGoals();
        Husk enemy = arena.dummy(0, 0, 2, 100000);
        hateful.setHealth(hateful.getMaxHealth() * 0.2F);
        hateful.setTarget(enemy);
        List<String> moves = new ArrayList<>();
        int[] begun = {hateful.getMoveStart()};
        arena.everyTick(() -> {
            enemy.setPos(arena.at(0, 0, 2));
            hateful.setPos(arena.at(0, 0, 0));
            if (hateful.getMove() != null && hateful.getMoveStart() != begun[0]) {
                begun[0] = hateful.getMoveStart();
                moves.add(hateful.getMove().getName());
            }
        });
        arena.when(() -> hateful.getRoars() == 2, () -> {
            arena.expect(moves.size() == 3 && moves.get(0).equals("roar") && !moves.get(1).equals("roar") && moves.get(2).equals("roar"), "she did " + moves);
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
     * HOW: One Hateful dashes at a husk 7 blocks away, with another husk half a block beside her way. A second one dashes at a husk 14 blocks away, up a step on the way.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulDash_stopsInFrontOfHerEnemy(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, -8, -8);
        Hateful other = still(arena, 8, -8);
        Husk enemy = arena.dummy(-8, 0, -1, 200);
        Husk inTheWay = arena.dummy(-7.5, 0, -4.5, 200);
        for (int x = 7; x <= 9; x++) {
            for (int z = -4; z <= 8; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        Husk far = arena.dummy(8, 1, 6, 200);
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
            arena.expectNear(arena.relative(other.position()).y, 1.0D, 0.01D, "how high the step has taken her");
            arena.succeed();
        });
    }

    /**
     * WHAT: She only dashes at somebody she is facing, and on the screen of a player she takes the same straight way as on the server.
     * WHY: HA-12, MB-13.
     * HOW: A Hateful who may use nothing but her dash has a husk 10 blocks away at her side, so she has to turn first. A player looks on. When she dashes she must face the husk, and on
     * the player's screen she may not stray from her way to either side. At the end she must be where the server has her.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hatefulDash_goesStraightOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = arena.spawn(DREntityTypes.HATEFUL.get(), 0, 0, -8);
        CompoundTag tag = hateful.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putIntArray("Pauses", hateful.getMoves().stream().mapToInt(move -> move.getName().equals("dash") ? 0 : 1000).toArray());
        hateful.load(tag);
        hateful.targetSelector.removeAllGoals();
        hateful.setYRot(-90.0F);
        hateful.yBodyRot = -90.0F;
        hateful.yHeadRot = -90.0F;
        Husk husk = arena.dummy(0, 0, 2, 200);
        hateful.setTarget(husk);
        TestPlayer viewer = arena.player("Viewer", 10, 0, 0);
        arena.when(() -> ClientCopy.of(viewer, hateful) != null, () -> {
            ClientCopy<Hateful> screen = ClientCopy.of(viewer, hateful);
            Vec3[] from = new Vec3[1];
            double[] strays = {0.0D};
            arena.everyTick(() -> {
                screen.tick();
                if (from[0] == null && hateful.isDoing("dash")) {
                    from[0] = hateful.position();
                    hateful.goalSelector.removeAllGoals(); // she stays where the dash ends
                    Vec3 way = husk.position().subtract(from[0]).normalize();
                    arena.expect(way.dot(hateful.forward()) > Math.cos(Math.toRadians(13.0D)), "she dashes without facing the husk");
                    arena.after(hateful.findMove("dash").getDuration() + 10, () -> {
                        arena.expect(hateful.position().distanceTo(from[0]) > 5.0D, "she did not get far, so this tests nothing");
                        arena.expectNear(strays[0], 0.0D, 0.3D, "how far beside her way she was on the screen");
                        arena.expectNear(screen.entity().position().distanceTo(hateful.position()), 0.0D, 0.05D, "how far apart she is on the screen and on the server after the dash");
                        arena.succeed();
                    });
                }
                if (from[0] != null) {
                    Vec3 gone = screen.entity().position().subtract(from[0]);
                    Vec3 forward = hateful.forward();
                    strays[0] = Math.max(strays[0], Math.abs(gone.x * forward.z - gone.z * forward.x));
                }
            });
        });
    }

    /**
     * WHAT: When a dash follows right on a cleave that still carries her, she dashes on the screen of a player as well.
     * WHY: MB-13.
     * HOW: The dash is begun in the last tick in which the cleave carries her. All the time she may be no farther than two of her steps from where the server has her.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hatefulDash_rightAfterACleaveOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = MiniBossTests.still(arena, DREntityTypes.HATEFUL.get(), 0, -10);
        BossMove cleave = hateful.findMove("cleave");
        int last = 0;
        while (last < cleave.getDuration() && (!cleave.isCarriedAt(last) || cleave.isCarriedAt(last + 1))) {
            last++;
        }
        int carried = last;
        Husk husk = arena.dummy(0, 0, 8, 200);
        TestPlayer viewer = arena.player("Viewer", 10, 0, 0);
        arena.when(() -> ClientCopy.of(viewer, hateful) != null, () -> {
            ClientCopy<Hateful> screen = ClientCopy.of(viewer, hateful);
            hateful.begin(cleave, husk);
            double[] apart = {0.0D};
            double[] from = {0.0D};
            for (int i = 1; i <= carried + 30; i++) {
                int tick = i;
                arena.after(i, () -> {
                    if (tick == carried) {
                        from[0] = hateful.getZ();
                        hateful.begin(hateful.findMove("dash"), husk);
                    }
                    screen.tick();
                    apart[0] = Math.max(apart[0], screen.entity().position().distanceTo(hateful.position()));
                });
            }
            arena.after(carried + 31, () -> {
                arena.expect(hateful.getZ() - from[0] > 4.0D, "she dashed only " + (hateful.getZ() - from[0]) + " blocks, so this tests nothing");
                arena.expect(apart[0] < 2.6D, "on the screen she was " + apart[0] + " blocks from where the server had her");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Her streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown.
     * WHY: HA-15, MB-16.
     * HOW: See {@link MiniBossTests#streaks}.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 2400)
    public static void hateful_doesHerStreaks(GameTestHelper helper) {
        MiniBossTests.streaks(helper, DREntityTypes.HATEFUL.get());
    }

    /**
     * WHAT: She walks over burning ground as if it were any other, and it does not hurt her. A wall of it stops her like any wall: she walks round it.
     * WHY: HA-16. Her own place is full of it.
     * HOW: A field of magma lies between her and where she is sent to. She must go straight across, and arrive as soon as she would anywhere, unhurt and not on fire.
     *      A second one has a wall of magma before her, two blocks high and five wide. She has to arrive behind it as well.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hateful_walksOverBurningGround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hateful hateful = still(arena, 0, -6);
        for (int x = -4; x <= 4; x++) {
            for (int z = -2; z <= 2; z++) {
                arena.setBlock(x, -1, z, Blocks.MAGMA_BLOCK);
            }
        }
        Hateful walled = still(arena, 9, -4);
        for (int x = 7; x <= 11; x++) {
            arena.setBlock(x, 0, 0, Blocks.MAGMA_BLOCK);
            arena.setBlock(x, 1, 0, Blocks.MAGMA_BLOCK);
        }
        Vec3 there = arena.at(0, 0, 6);
        Vec3 behind = arena.at(9, 0, 4);
        arena.after(10, () -> arena.expect(walled.getNavigation().moveTo(behind.x, behind.y, behind.z, 1.0D), "Test set-up: she finds no way round the wall"));
        arena.after(10, () -> arena.expect(hateful.getNavigation().moveTo(there.x, there.y, there.z, 1.0D), "Test set-up: she finds no way")); // not before she stands on the ground
        arena.everyTick(() -> arena.expect(Math.abs(arena.relative(hateful.position()).x) < 1.5D, "she walks round the burning ground, at x " + arena.relative(hateful.position()).x));
        arena.after(150, () -> {
            arena.expect(arena.relative(hateful.position()).z > 4.5D, "after 7 seconds she has only come to z " + arena.relative(hateful.position()).z);
            arena.expect(hateful.getHealth() == hateful.getMaxHealth() && !hateful.isOnFire(), "the burning ground has hurt her");
            arena.expect(arena.relative(walled.position()).z > 2.5D, "she does not get past a wall of magma, but stands at " + arena.relative(walled.position()));
            arena.succeed();
        });
    }
}
