package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.hrolf.HrolfSettings;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.boss.sigrun.SigrunSettings;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.packets.GuardBreakS2CPacket;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossBody;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSweep;
import com.deriys.divinerelics.runic.RunicSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** What Sigrun and King Hrolf have in common, besides what they share with the mini bosses. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class GreatBossTests {
    private static final String BATCH = "great_bosses";

    /** How far apart their middles are, seen from above. */
    static double middles(LivingEntity a, LivingEntity b) {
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
        arena.after(10, () -> arena.when(() -> ClientCopy.of(viewer, boss) != null, () -> onAScreen(arena, ClientCopy.of(viewer, boss), boss, husk, SigrunMoves.LUNGE, // not at once, see MiniBossTests
                () -> onAScreen(arena, ClientCopy.of(viewer, boss), boss, husk, SigrunMoves.PLUNGE, arena::succeed))));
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
     * WHAT: Both are harder than Thor. They endure almost twice as many blows as he does, at least, of whatever a player may have by then. The hardest blow of each does more than his, but not even on
     * the highest difficulty any of them kills somebody at once who is unhurt and wears full netherite with Protection IV.
     * WHY: GB-7.
     * HOW: By Minecraft's own rules for armor: a critical blow with a good netherite sword, with the Leviathan Axe and with Mjölnir, and a heavy and a light runic attack against all three of them. Then
     * every direct blow of theirs against such a player.
     */
    @GameTest(template = Arena.LARGE, batch = "great_bosses", timeoutTicks = 60)
    public static void greatBosses_areHarderThanThor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        LivingEntity thor = arena.calmThor(0, 0, 0);
        List<LivingEntity> bosses = List.of(MiniBossTests.still(arena, DREntityTypes.HROLF.get(), -8, 0), MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 8, 0));
        double runes = RunicSettings.STRENGTH.get();
        double[] weapons = {15.0D, DivineRelicsCommonConfig.LEVIATHAN_AXE_DAMAGE.get() * 1.5D, DivineRelicsCommonConfig.MJOLNIR_DAMAGE.get() * 1.5D, RunicSettings.STAR_MIDDLE.get() * runes, RunicSettings.UTGARD_SECOND.get() * runes};
        for (LivingEntity boss : bosses) {
            for (double weapon : weapons) {
                double more = blowsToKill(boss, weapon) / blowsToKill(thor, weapon);
                arena.expect(more >= 1.8D && more <= 5.0D, boss.getScoreboardName() + " endures " + more + " times as many blows of " + weapon + " damage as Thor");
            }
        }
        double his = hurtsInNetherite(Math.max(DivineRelicsCommonConfig.THOR_GROUND_DAMAGE.get(), DivineRelicsCommonConfig.THOR_SHOCKWAVE_DAMAGE.get()));
        for (List<ForgeConfigSpec.DoubleValue> blows : List.of(List.of(HrolfSettings.SMOKE_FALL_DAMAGE, HrolfSettings.FIST_DAMAGE, HrolfSettings.FIRST_CUT_DAMAGE, HrolfSettings.SECOND_CUT_DAMAGE, HrolfSettings.WHIRL_DAMAGE,
                HrolfSettings.LAST_WHIRL_DAMAGE, HrolfSettings.POISON_SLAM_DAMAGE, HrolfSettings.CLAP_DAMAGE, HrolfSettings.STORM_DAMAGE, HrolfSettings.FIRE_DAMAGE, HrolfSettings.BIFROST_DAMAGE, HrolfSettings.WRATH_DAMAGE),
                List.of(SigrunSettings.WING_BLOW_DAMAGE, SigrunSettings.LAST_WING_BLOW_DAMAGE, SigrunSettings.WING_SPEAR_DAMAGE, SigrunSettings.LUNGE_DAMAGE, SigrunSettings.PLUNGE_DAMAGE, SigrunSettings.SWOOP_DAMAGE,
                        SigrunSettings.PILLAR_DAMAGE, SigrunSettings.HAMMER_DAMAGE, SigrunSettings.SCYTHE_DAMAGE, SigrunSettings.LAST_SCYTHE_DAMAGE, SigrunSettings.FURY_DAMAGE))) {
            double hardest = blows.stream().mapToDouble(ForgeConfigSpec.DoubleValue::get).max().orElse(0.0D);
            arena.expect(hurtsInNetherite(hardest) > his * 1.2D, "the hardest blow of " + hardest + " takes " + hurtsInNetherite(hardest) + " health, and Thor's " + his);
            arena.expect(hurtsInNetherite(hardest * 1.5D) < 20.0D, "on the highest difficulty a blow of " + hardest + " kills at once: it takes " + hurtsInNetherite(hardest * 1.5D));
        }
        arena.succeed();
    }

    private static double blowsToKill(LivingEntity boss, double damage) {
        return boss.getMaxHealth() / CombatRules.getDamageAfterAbsorb((float) damage, boss.getArmorValue(), (float) boss.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
    }

    /** What a blow takes from somebody in full netherite armor, all of it with Protection IV. */
    private static double hurtsInNetherite(double damage) {
        return CombatRules.getDamageAfterMagicAbsorb(CombatRules.getDamageAfterAbsorb((float) damage, 20.0F, 12.0F), 16.0F);
    }

    /**
     * WHAT: Before every single blow of a series it turns again towards where its enemy is by then.
     * WHY: GB-2.
     * HOW: A husk walks round Hrolf as fast as a player while he whirls his maul, which strikes three times. At each blow he may look past it by no more than 25 degrees: in the last three ticks he does not follow it any more.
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
                    arena.expect(past < 25.0D, "at blow " + whirl.hitNumber(tick - 1) + " he looks " + past + " degrees past the husk that walks round him");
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
        BossBody<Place> body = new BossBody<>("sigrun", List.of(Place.values()), 0.8D);
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8);
        BossMove lunge = SigrunMoves.LUNGE;
        boss.begin(lunge, arena.dummy(0, 0, 7, 500));
        int[] fast = new int[1];
        for (int i = 6; i < lunge.getHit(0); i++) {
            int tick = i;
            arena.after(i, () -> {
                Vec3 before = new Vec3(boss.xo, boss.yo, boss.zo);
                Vec3 step = boss.position().subtract(before);
                Vec3 at = body.at(Place.HEAD, lunge.getName(), boss.getMoveTick() - 0.5D);
                Vec3 middle = before.add(step.scale(0.5D)).add(-at.x, at.y, at.z); // she looks south: her right is west
                BossSweep sweep = BossSweep.of(boss, body, lunge, boss.getMoveTick() - 1, 0.1D, Place.HEAD, Place.HEAD);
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

    /**
     * WHAT: A blow that breaks the guard of a Guardian Shield pushes it the way the weapon really goes there.
     * WHY: GS-14.
     * HOW: Three players hold up a shield. Sigrun's scythe comes down on the first one, her wing is thrust at the second one, and Hrolf's sword comes down on the third one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossBlow_pushesAShieldWhereItGoes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        record Blow(EntityType<? extends GreatBoss> kind, BossMove move, double far, BrokenGuard way) {
        }
        List<Blow> blows = List.of(new Blow(DREntityTypes.SIGRUN.get(), SigrunMoves.SCYTHE, 4.0D, BrokenGuard.DOWN), new Blow(DREntityTypes.SIGRUN.get(), SigrunMoves.WING_SPEAR, 4.5D, BrokenGuard.BACK),
                new Blow(DREntityTypes.HROLF.get(), HrolfMoves.SWORD_LEAP, 5.5D, BrokenGuard.DOWN));
        int[] done = {0};
        for (int i = 0; i < blows.size(); i++) {
            Blow blow = blows.get(i);
            double x = -12.0D + 12.0D * i;
            GreatBoss boss = MiniBossTests.still(arena, blow.kind, x, -8);
            TestPlayer player = arena.player("Blocks" + i, x, 0, -8 + blow.far);
            player.look(180.0F, 0.0F);
            player.hold(DRItems.GUARDIAN_SHIELD.get());
            player.rightClick(InteractionHand.MAIN_HAND);
            arena.after(10, () -> boss.begin(blow.move, player));
            arena.after(10 + blow.move.getHit(0) + 4, () -> {
                List<BrokenGuard> ways = player.messages(GuardBreakS2CPacket.class).stream().filter(message -> message.playerId() == player.getId()).map(GuardBreakS2CPacket::way).toList();
                arena.expect(!player.isUsingItem(), blow.move + " did not force the shield down");
                arena.expect(ways.equals(List.of(blow.way)), blow.move + " should push the shield " + blow.way + ", but did " + ways);
                boss.discard();
                if (++done[0] == blows.size()) {
                    arena.succeed();
                }
            });
        }
    }

    /**
     * WHAT: A weapon also strikes an enemy who stands up to two blocks lower, as on a slope.
     * WHY: GB-4.
     * HOW: Right before their feet the ground falls by one block, or by two. Sigrun thrusts her wing at a husk down there and lunges at another one, and Hrolf cuts at a third one with his sword, twice.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossBlow_strikesWhoeverStandsLower(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -15; x <= 15; x++) {
            for (int z = -5; z <= 8; z++) {
                int deep = x < -5 ? 1 : 2;
                for (int y = -deep; y < 0; y++) {
                    arena.setBlock(x, y, z, Blocks.AIR);
                }
                arena.setBlock(x, -deep - 1, z, Blocks.STONE);
            }
        }
        GreatBoss[] bosses = {MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -11, -6), MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -6), MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 10, -6)};
        BossMove[] moves = {SigrunMoves.WING_SPEAR, SigrunMoves.LUNGE, HrolfMoves.SWORD_LEAP};
        Husk[] husks = {arena.dummy(-11, -1, -3.4D, 500), arena.dummy(0, -2, -3.4D, 500), arena.dummy(10, -2, -2.4D, 500)};
        int[] hits = new int[3];
        for (int i = 0; i < 3; i++) {
            int number = i;
            float[] health = {500.0F};
            husks[i].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
            arena.after(2, () -> bosses[number].begin(moves[number], husks[number]));
            arena.everyTick(() -> {
                hits[number] += husks[number].getHealth() < health[0] - 1.0F ? 1 : 0;
                health[0] = husks[number].getHealth();
            });
        }
        arena.after(70, () -> {
            arena.expect(hits[0] == 1, "the wing went over the husk one block lower: " + hits[0] + " blows");
            arena.expect(hits[1] == 1, "the lunge went over the husk two blocks lower: " + hits[1] + " blows");
            arena.expect(hits[2] == 2, "of the two cuts, so many met the husk two blocks lower: " + hits[2]);
            arena.succeed();
        });
    }

    /**
     * WHAT: A weapon hurts somebody in the tick in which it reaches them, not before and not later.
     * WHY: GB-4.
     * HOW: Sigrun lunges past a husk, and in every tick her body strikes whoever it meets. The husk has to be unhurt until the tick in which it goes through it, and hurt in that one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void greatBossBlow_hurtsWhenItArrives(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossBody<Place> body = new BossBody<>("sigrun", List.of(Place.values()), 0.8D);
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8);
        Husk husk = arena.dummy(-1.0, 0, -1, 500);
        boss.begin(SigrunMoves.LUNGE, arena.dummy(0, 0, 7, 500));
        boolean[] met = new boolean[1];
        for (int i = 6; i < SigrunMoves.LUNGE.getHit(0); i++) {
            int tick = i;
            arena.after(i, () -> {
                BossSweep sweep = BossSweep.of(boss, body, SigrunMoves.LUNGE, boss.getMoveTick() - 1, 0.8D, Place.WAIST, Place.WAIST);
                met[0] |= sweep.touches(husk.getBoundingBox());
                BossBlow.of(boss, 5.0D).through(sweep);
                arena.expect(husk.getHealth() < 500.0F == met[0], "at tick " + tick + " the husk has " + husk.getHealth() + " health, and the weapon has " + (met[0] ? "" : "not ") + "reached it");
            });
        }
        arena.after(SigrunMoves.LUNGE.getHit(0) + 1, () -> {
            arena.expect(met[0], "she did not come near the husk, so this tests nothing");
            arena.succeed();
        });
    }

    /**
     * WHAT: A step aside right before a blow gets one out of it, also when it is one of a series or belongs to a very short flight: it does not turn after them any more.
     * WHY: GB-2.
     * HOW: Husks stand before Hrolf in his whirl, his leaping punch and his mace clap. Two ticks before the first blow each is moved two blocks aside. At the blow he has to look at where it was.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 120)
    public static void greatBoss_doesNotFollowALateStepAside(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove[] moves = {HrolfMoves.MAUL_SPIN, HrolfMoves.LEAP_FIST, HrolfMoves.MACE_CLAP};
        for (int i = 0; i < moves.length; i++) {
            BossMove move = moves[i];
            double x = -12 + 12 * i;
            Hrolf boss = MiniBossTests.still(arena, DREntityTypes.HROLF.get(), x, -4);
            Husk husk = arena.dummy(x, 0, 1.5, 500);
            boss.begin(move, husk);
            int hit = move.getHit(0);
            for (int tick = 1; tick <= hit; tick++) {
                int now = tick;
                arena.after(tick, () -> husk.setPos(arena.at(now < hit - 1 ? x : x + 2, 0, 1.5)));
            }
            arena.after(hit + 1, () -> arena.expect(Math.abs(Mth.wrapDegrees(boss.getYRot())) < 8.0D, "in his " + move + " he turned " + boss.getYRot() + " degrees after a husk that stepped aside at the last moment"));
        }
        arena.after(70, arena::succeed);
    }

    /**
     * WHAT: Before the red ring appears it turns towards its enemy, and not towards the place that the last blow has hit.
     * WHY: GB-2, GB-3.
     * HOW: Sigrun has just plunged at a husk behind her when she plunges at another one in front of her. Until the ring appears she must not look farther past it than at the beginning.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void greatBoss_forgetsTheOldMark(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, 0);
        BossMove plunge = SigrunMoves.PLUNGE;
        boss.begin(plunge, arena.dummy(0, 0, -8, 500));
        arena.after(plunge.getDuration() + 2, () -> {
            Husk next = arena.dummy(0, 0, 2, 500);
            boss.setYRot(20.0F);
            boss.begin(plunge, next);
            for (int i = 1; i <= plunge.getMarks().get(0).shown(); i++) {
                arena.after(i, () -> arena.expect(past(boss, next) < 21.0D, "she turned " + past(boss, next) + " degrees away from the husk before the ring appeared"));
            }
            arena.after(plunge.getHit(0) + 2, arena::succeed);
        });
    }

    /**
     * WHAT: It does not fly farther than an attack reaches, and when its enemy is suddenly gone it flies on to where they were.
     * WHY: GB-1.
     * HOW: One husk is moved 28 blocks away when Sigrun has just taken off to lunge at it: she has to stop after as many blocks as her lunge reaches. Another one disappears in the middle of her way:
     * she must not be jerked back, and has to end where it stood.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void greatBossFlight_hasAnEnd(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove lunge = SigrunMoves.LUNGE;
        double stop = lunge.getFlights().get(0).stop();
        Sigrun far = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -8, -14);
        Husk runs = arena.dummy(-8, 0, -6, 500);
        Sigrun lost = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 8, -14);
        Husk gone = arena.dummy(8, 0, -1, 500);
        far.begin(lunge, runs);
        lost.begin(lunge, gone);
        arena.after(8, () -> runs.setPos(arena.at(-8, 0, 14)));
        arena.after(15, gone::discard);
        double[] before = {-14.0D};
        for (int i = 10; i <= lunge.getHit(0); i++) {
            arena.after(i, () -> {
                double z = arena.relative(lost.position()).z;
                arena.expect(z >= before[0] - 0.01D, "she was jerked back " + (before[0] - z) + " blocks when her enemy was gone");
                before[0] = z;
            });
        }
        arena.after(lunge.getHit(0), () -> {
            double flown = arena.relative(far.position()).z + 14.0D;
            arena.expect(flown > 10.0D && flown <= 16.0D - stop + 0.5D, "her lunge reaches 16 blocks, but she flew " + flown + " to end " + stop + " blocks before her enemy");
            arena.expectNear(arena.relative(lost.position()).z, -1.0D - stop, 0.6D, "where she ended when her enemy had gone");
            arena.succeed();
        });
    }

    /**
     * WHAT: It does not fly through walls.
     * WHY: GB-1, MB-7.
     * HOW: A wall stands between Sigrun and the husk she lunges at. She has to stop before it, and may not have been turned aside.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void greatBossFlight_stopsAtAWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y <= 6; y++) {
                arena.setBlock(x, y, 0, Blocks.STONE);
            }
        }
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0.5, -8);
        boss.begin(SigrunMoves.LUNGE, arena.dummy(0.5, 0, 5, 500));
        arena.after(SigrunMoves.LUNGE.getHit(0) + 5, () -> {
            double z = arena.relative(boss.position()).z;
            arena.expect(z < 0.0D && z > -2.0D, "she is at " + z + ", the wall begins at 0");
            arena.succeed();
        });
    }

    /**
     * WHAT: When it is saved in the middle of a flight, it comes down after loading and goes on fighting. Nothing keeps it in the air.
     * WHY: GB-1, MB-9.
     * HOW: Sigrun is saved high up in her plunge, and Hrolf in the air of his storm. Each is loaded again as another one: its plunge must be over, gravity has to pull at it, and two seconds later it
     * stands on the ground, unhurt, where it was in the air.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void greatBoss_comesDownAfterAReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        reloaded(arena, MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), -8, 0), SigrunMoves.PLUNGE, 18);
        reloaded(arena, MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 8, 0), HrolfMoves.STORM, 40);
        arena.after(100, arena::succeed);
    }

    private static void reloaded(Arena arena, GreatBoss boss, BossMove move, int tick) {
        String name = boss.getBossName();
        boss.begin(move, arena.dummy(arena.relative(boss.position()).x, 0, 6, 500));
        arena.after(tick, () -> {
            double height = boss.getY() - arena.at(0, 0, 0).y;
            arena.expect(height > 1.5D, name + " was only " + height + " blocks high when it was saved, so this tests nothing");
            CompoundTag saved = new CompoundTag();
            boss.save(saved);
            boss.discard();
            GreatBoss again = (GreatBoss) EntityType.create(saved, arena.level()).orElseThrow();
            again.setUUID(UUID.randomUUID());
            arena.level().addFreshEntity(again);
            again.goalSelector.removeAllGoals();
            again.targetSelector.removeAllGoals();
            Vec3 there = again.position();
            arena.after(1, () -> arena.expect(again.getMove() == null && !again.isNoGravity(), name + " still does " + again.getMove() + " after loading, gravity: " + !again.isNoGravity()));
            arena.after(40, () -> {
                arena.expectNear(again.getY(), arena.at(0, 0, 0).y, 0.1D, "how high " + name + " is two seconds after loading");
                arena.expectNear(again.position().subtract(there).horizontalDistance(), 0.0D, 0.5D, "how far " + name + " has gone aside after loading");
                arena.expectNear(again.getHealth(), again.getMaxHealth(), 0.01D, "health of " + name + " after its fall");
                again.discard();
            });
        });
    }

    /**
     * WHAT: A blow that goes where the weapon goes hurts whoever it touches, but nobody behind a wall.
     * WHY: GB-4, MB-7.
     * HOW: Sigrun lunges between two husks that stand close to her way. In every tick her body strikes through everybody it meets, with two blocks all around it. The first husk is hurt; the second
     * one is as close, but there is a wall in between.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void greatBossBlow_doesNotReachThroughWalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossBody<Place> body = new BossBody<>("sigrun", List.of(Place.values()), 0.8D);
        for (int y = 0; y <= 3; y++) {
            for (int z = -5; z <= 3; z++) {
                arena.setBlock(1, y, z, Blocks.GLASS);
            }
        }
        Sigrun boss = MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), 0, -8);
        Husk open = arena.dummy(-1.3, 0, -1, 500);
        Husk hidden = arena.dummy(2.0, 0, -1, 500);
        boss.begin(SigrunMoves.LUNGE, arena.dummy(0, 0, 7, 500));
        for (int i = 6; i < SigrunMoves.LUNGE.getHit(0); i++) {
            arena.after(i, () -> BossBlow.of(boss, 5.0D).through(BossSweep.of(boss, body, SigrunMoves.LUNGE, boss.getMoveTick() - 1, 2.0D, Place.WAIST, Place.WAIST)));
        }
        arena.after(SigrunMoves.LUNGE.getHit(0) + 1, () -> {
            arena.expect(open.getHealth() < 500.0F, "the husk beside her way was not struck");
            arena.expectNear(hidden.getHealth(), 500.0D, 0.01D, "health of the husk behind the wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: A burst on the ground strikes whoever stands there, also when the boss itself hangs high in the air.
     * WHY: GB-4.
     * HOW: Hrolf hangs four blocks high in his storm. A burst with a radius of two blocks goes off on the ground eight blocks away from him: it has to hurt the husk that stands in it, and not the one
     * four blocks beside it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void greatBossBurst_reachesTheGroundFromTheAir(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf boss = MiniBossTests.still(arena, DREntityTypes.HROLF.get(), 0, -6);
        Husk inside = arena.dummy(0.5, 0, 2, 500);
        Husk outside = arena.dummy(5, 0, 2, 500);
        boss.setNoGravity(true);
        boss.setPos(arena.at(0, 4, -6));
        BossBlow.of(boss, 10.0D).burst(arena.at(0, 0, 2), 2.0D);
        arena.expect(inside.getHealth() < 500.0F, "the burst did not reach the husk on the ground");
        arena.expectNear(outside.getHealth(), 500.0D, 0.01D, "health of the husk beside the burst");
        arena.succeed();
    }

    private enum Place implements BossBody.Place {
        HEAD("head", 50.0D),
        WAIST("body", 26.0D);

        private final String bone;
        private final double height;

        Place(String bone, double height) {
            this.bone = bone;
            this.height = height;
        }

        @Override
        public String bone() {
            return this.bone;
        }

        @Override
        public Vec3 rest() {
            return BossBody.Place.onModel(0.0D, this.height, 0.0D);
        }
    }
}
