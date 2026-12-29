package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossBody;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSweep;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What Sigrun and King Hrolf have in common, besides what they share with the mini bosses. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class GreatBossTests {
    private static final String BATCH = "great_bosses";

    private static double middles(LivingEntity a, LivingEntity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    /** How many degrees it looks past somebody. */
    private static double past(LivingEntity boss, LivingEntity other) {
        Vec3 way = other.position().subtract(boss.position());
        return Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-way.x, way.z)) - boss.getYRot()));
    }

    /**
     * WHAT: A flying attack ends right before its enemy, however far away they stand, higher or lower as well, and always in the same time.
     * WHY: GB-1.
     * HOW: Three Sigruns lunge at husks 6.5, 10 and 15.5 blocks away, a fourth one at one who stands two blocks higher, and a Hrolf leaps with his sword over 8 blocks. At the moment of the blow
     * each has to be as far before its husk as the attack says, and to look at it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossFlight_endsAtItsEnemy(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = 7; x <= 9; x++) {
            for (int z = 0; z <= 6; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
                arena.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        flies(arena, MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -14, -8), arena.dummy(-14, 0, -1.5, 500), SigrunMoves.LUNGE);
        flies(arena, MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -7, -8), arena.dummy(-7, 0, 2, 500), SigrunMoves.LUNGE);
        flies(arena, MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8), arena.dummy(0, 0, 7.5, 500), SigrunMoves.LUNGE);
        flies(arena, MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 8, -8), arena.dummy(8, 2, 3, 500), SigrunMoves.LUNGE);
        flies(arena, MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 14, -8), arena.dummy(14, 0, 0, 500), HrolfMoves.SWORD_LEAP);
        arena.after(40, arena::succeed);
    }

    private static void flies(Arena arena, GreatBoss boss, Husk target, BossMove move) {
        Vec3 stands = target.position();
        double far = middles(boss, target);
        boss.begin(move, target);
        arena.after(move.getHit(0), () -> {
            target.setPos(stands);
            arena.expectNear(middles(boss, target), move.getFlights().get(0).stop(), 0.35D, "how far " + boss.getBossName() + " is from a husk that stood " + far + " blocks away");
            arena.expectNear(boss.getY(), stands.y + move.up(boss.getMoveTick()), 0.4D, "how high " + boss.getBossName() + " is before a husk " + far + " blocks away");
            arena.expect(past(boss, target) < 12.0D, boss.getBossName() + " looks " + past(boss, target) + " degrees past the husk");
        });
    }

    /**
     * WHAT: Until right before the blow it follows whoever walks. A step aside in the last moment gets one out of its way.
     * WHY: GB-1, GB-2.
     * HOW: One husk walks away from Sigrun as fast as a player, another one across her way: she has to be right before both. A third one stands still and is moved three blocks aside two ticks
     * before the blow: she has to fly past it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossFlight_followsUntilTheLastMoment(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove lunge = SigrunMoves.LUNGE;
        double pace = 4.3D / 20.0D;
        Sigrun[] boss = new Sigrun[3];
        Husk[] husk = new Husk[3];
        double[][] ways = {{0.0D, pace}, {pace, 0.0D}, {0.0D, 0.0D}};
        for (int i = 0; i < 3; i++) {
            boss[i] = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -12 + 10 * i, -8);
            husk[i] = arena.dummy(-12 + 10 * i, 0, 0, 500);
            boss[i].begin(lunge, husk[i]);
        }
        for (int tick = 1; tick <= lunge.getHit(0); tick++) {
            int now = tick;
            arena.after(tick, () -> {
                for (int i = 0; i < 2; i++) {
                    husk[i].setPos(arena.at(-12 + 10 * i + ways[i][0] * now, 0, ways[i][1] * now));
                }
                husk[2].setPos(arena.at(now < lunge.getHit(0) - 1 ? 8 : 11, 0, 0));
            });
        }
        arena.after(lunge.getHit(0) + 1, () -> {
            for (int i = 0; i < 2; i++) {
                arena.expect(middles(boss[i], husk[i]) < lunge.getFlights().get(0).stop() + 0.9D, "she was " + middles(boss[i], husk[i]) + " blocks away from husk " + i + " that walked");
            }
            arena.expectNear(arena.relative(boss[2].position()).x, 8.0D, 0.3D, "where she flew when the husk stepped aside in the last moment");
            arena.succeed();
        });
    }

    /**
     * WHAT: On the screen of a player it is where the server has it, also while it still follows its enemy, and above all when it strikes.
     * WHY: GB-1, MB-13.
     * HOW: A player looks on while Sigrun lunges at a husk that walks aside, and while she plunges at it. At the moment of each blow she may be a third of a block from her place on the server, and has to be as high as her animation.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void greatBossFlight_isInStepOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("Viewer", 12, 0, 0);
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -9);
        Husk husk = arena.dummy(-2, 0, 1, 500);
        arena.when(() -> ClientCopy.of(viewer, boss) != null, () -> onAScreen(arena, ClientCopy.of(viewer, boss), boss, husk, SigrunMoves.LUNGE, () -> onAScreen(arena, ClientCopy.of(viewer, boss), boss, husk,
                SigrunMoves.PLUNGE, arena::succeed)));
    }

    private static void onAScreen(Arena arena, ClientCopy<Sigrun> screen, Sigrun boss, Husk husk, BossMove move, Runnable then) {
        Vec3 stands = husk.position();
        boss.begin(move, husk);
        for (int i = 1; i <= move.getDuration() + 10; i++) {
            int tick = i;
            arena.after(i, () -> {
                husk.setPos(stands.add(0.1D * Math.min(tick, move.getHit(0)), 0.0D, 0.0D));
                screen.tick();
                double apart = screen.entity().position().distanceTo(boss.position());
                if (tick == move.getHit(0)) {
                    double aside = screen.entity().position().subtract(boss.position()).horizontalDistance();
                    arena.expect(aside < 0.34D, "when her " + move + " strikes she is " + aside + " blocks from her place on the screen of a player");
                    // A screen is always on the way to the next tick already.
                    arena.expectNear(screen.entity().getY() - stands.y, move.up((int) screen.entity().getMoveTick(0.0F) + 1), 0.1D, "how high she is on the screen of a player when her " + move + " strikes");
                }
                if (tick == move.getDuration() + 10) {
                    arena.expect(apart < 0.06D, "after her " + move + " she stays " + apart + " blocks from her place on the screen of a player");
                    then.run();
                }
            });
        }
    }

    /**
     * WHAT: A place that is marked follows the enemy at first and then stays. The blow falls there, and nowhere else, however fast they run.
     * WHY: GB-3.
     * HOW: A husk runs away while Sigrun plunges at it. From the moment on at which the ring is whole its place may not change any more. She has to be high in the air in between and come down in the
     * middle of it, without being hurt, and by then the husk is out of it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossMark_staysWhereTheBlowFalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8);
        Husk husk = arena.dummy(0, 0, -2, 500);
        BossMove plunge = SigrunMoves.PLUNGE;
        BossMark mark = plunge.getMarks().get(0);
        Vec3[] fixed = new Vec3[1];
        double[] highest = new double[1];
        boss.begin(plunge, husk);
        for (int i = 1; i <= mark.blow() + 1; i++) {
            int tick = i;
            arena.after(i, () -> {
                husk.setPos(arena.at(0, 0, -2 + 0.28D * tick)); // sprinting
                highest[0] = Math.max(highest[0], boss.getY() - arena.at(0, 0, 0).y);
                if (tick == mark.locked() + 2) {
                    fixed[0] = boss.getMark();
                } else if (fixed[0] != null) {
                    arena.expectNear(boss.getMark().distanceTo(fixed[0]), 0.0D, 0.001D, "how far the place moved after its ring was whole");
                }
            });
        }
        arena.after(mark.blow() + 2, () -> {
            arena.expect(highest[0] > 6.0D, "she was only " + highest[0] + " blocks high");
            arena.expectNear(boss.position().subtract(fixed[0]).horizontalDistance(), 0.0D, 0.6D, "how far from the middle of the ring she came down");
            arena.expectNear(boss.getY(), fixed[0].y, 0.3D, "how high she is when she has landed");
            arena.expect(husk.position().subtract(fixed[0]).horizontalDistance() > mark.radius(), "whoever sprints does not get out of the ring");
            arena.expectNear(boss.getHealth(), boss.getMaxHealth(), 0.01D, "her health after she has come down");
            arena.succeed();
        });
    }

    /**
     * WHAT: Before every single blow of a series it turns again towards where its enemy is by then.
     * WHY: GB-2.
     * HOW: A husk walks round Hrolf as fast as a player while he whirls his maul, which strikes three times. At each blow he may look past it by no more than twenty degrees.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void greatBoss_turnsBeforeEveryBlow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf boss = MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 0, 0);
        Husk husk = arena.dummy(0, 0, 4, 500);
        BossMove whirl = HrolfMoves.MAUL_SPIN;
        boss.begin(whirl, husk);
        for (int i = 1; i <= whirl.getHit(2) + 1; i++) {
            int tick = i;
            arena.after(i, () -> {
                if (whirl.hitsAt(tick - 1)) {
                    double past = past(boss, husk);
                    arena.expect(past < 20.0D, "at blow " + whirl.hitNumber(tick - 1) + " he looks " + past + " degrees past the husk that walks round him");
                }
                Vec3 out = husk.position().subtract(boss.position()).multiply(1.0D, 0.0D, 1.0D);
                Vec3 along = new Vec3(-out.z, 0.0D, out.x).normalize().scale(4.3D / 20.0D);
                Vec3 next = out.add(along);
                husk.setPos(boss.position().add(next.scale(Math.max(3.2D, Math.min(4.5D, out.length())) / next.length())).with(net.minecraft.core.Direction.Axis.Y, husk.getY()));
            });
        }
        arena.after(whirl.getHit(2) + 3, arena::succeed);
    }

    /**
     * WHAT: A blow strikes whoever the weapon goes through, also when it covers several blocks in a tick, and nobody beside its way.
     * WHY: GB-4.
     * HOW: While Sigrun lunges, the way of her head from one tick to the next is asked about boxes that lie right in the middle of it, where she never is at the end of a tick, and about others
     * two blocks aside.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void greatBossBlow_strikesWhatTheWeaponGoesThrough(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossBody<Head> body = new BossBody<>("sigrun", List.of(Head.values()));
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8);
        BossMove lunge = SigrunMoves.LUNGE;
        boss.begin(lunge, arena.dummy(0, 0, 7, 500));
        int[] fast = new int[1];
        for (int i = 6; i < lunge.getHit(0); i++) {
            int tick = i;
            arena.after(i, () -> {
                Vec3 before = new Vec3(boss.xo, boss.yo, boss.zo);
                Vec3 step = boss.position().subtract(before);
                Vec3 at = body.at(Head.HEAD, lunge.getName(), boss.getMoveTick() - 0.5D);
                Vec3 middle = before.add(step.scale(0.5D)).add(-at.x, at.y, at.z); // she looks south: her right is west
                BossSweep sweep = BossSweep.of(boss, body, lunge, boss.getMoveTick() - 1, 0.1D, Head.HEAD, Head.HEAD);
                fast[0] += step.length() > 0.9D ? 1 : 0;
                arena.expect(sweep.touches(AABB.ofSize(middle, 0.3D, 0.3D, 0.3D)), "at tick " + tick + " her head flew through a box without touching it");
                arena.expect(!sweep.touches(AABB.ofSize(middle.add(2.0D, 0.0D, 0.0D), 0.3D, 0.3D, 0.3D)), "at tick " + tick + " her head touched a box two blocks aside");
            });
        }
        arena.after(lunge.getHit(0) + 1, () -> {
            arena.expect(fast[0] >= 3, "she was never fast enough for this to test anything");
            arena.succeed();
        });
    }

    private enum Head implements BossBody.Place {
        HEAD;

        @Override
        public String bone() {
            return "head";
        }

        @Override
        public Vec3 rest() {
            return BossBody.Place.onModel(0.0D, 56.0D, 0.0D);
        }
    }
}
