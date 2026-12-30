package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.BooleanSupplier;

/** Several players against one boss: it fights all of them. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class SeveralPlayersTests {
    private static final String BATCH = "several_players";
    /** By then a boss has looked who is there. */
    private static final int LOOKED = 15;

    /** With as much health as Minecraft allows. In a long fight even that is not enough, see {@link #immortal}. */
    private static TestPlayer strong(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024.0D);
        player.setHealth(1024.0F);
        return player;
    }

    private static double lost(LivingEntity victim) {
        return victim.getMaxHealth() - victim.getHealth();
    }

    private static void rooted(Arena arena, TestPlayer... players) {
        for (TestPlayer player : players) {
            Vec3 stands = player.position();
            arena.everyTick(() -> {
                player.setPos(stands);
                player.setDeltaMovement(Vec3.ZERO);
            });
        }
    }

    private static void immortal(Arena arena, TestPlayer... players) {
        for (TestPlayer player : players) {
            arena.everyTick(() -> player.setHealth(player.getMaxHealth()));
        }
    }

    private static <B extends MiniBoss> B boss(Arena arena, EntityType<B> kind, double x, double z) {
        B boss = arena.spawn(kind, x, 0, z);
        MiniBossTests.introduced(boss);
        return boss;
    }

    /** It knows everybody, but only does what the test tells it to. */
    private static <B extends MiniBoss> B waits(Arena arena, EntityType<B> kind, double x, double z, int phase) {
        B boss = boss(arena, kind, x, z);
        boss.goalSelector.removeAllGoals();
        if (phase > 0) {
            CompoundTag tag = boss.saveWithoutId(new CompoundTag());
            tag.putInt("Phase", phase);
            boss.load(tag);
        }
        return boss;
    }

    /** He stands in the middle. Made without his arrival, which would bring a storm. */
    private static ThorEntity thor(Arena arena) {
        ThorEntity thor = new ThorEntity(DREntityTypes.THOR.get(), arena.level());
        thor.setSummoningComplete(true);
        thor.setPersistenceRequired();
        Vec3 middle = arena.at(0, 0, 0);
        thor.moveTo(middle.x, middle.y, middle.z);
        return arena.add(thor);
    }

    // ---------------------------------------------------------------- everybody gets their share

    /**
     * WHAT: Every boss attacks both of two players who stand on either side of it, and not one of them after the other in a fixed order.
     * WHY: CO-1, CO-7.
     * HOW: Each kind fights two players 3.5 blocks away on its left and on its right for 30 attacks. Each has to get at least a fifth of them, at least once the same one has to be attacked twice in
     * a row, and never more than ten times: otherwise the other one could strike its back in peace.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_hatefulAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.HATEFUL.get());
    }

    /**
     * WHAT: The same for the Traveller.
     * WHY: CO-1.
     * HOW: As for the Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_travellerAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.TRAVELLER.get());
    }

    /**
     * WHAT: The same for the Frost Ancient.
     * WHY: CO-1.
     * HOW: As for the Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_frostAncientAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.FROST_ANCIENT.get());
    }

    /**
     * WHAT: The same for the Dreki.
     * WHY: CO-1.
     * HOW: As for the Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_drekiAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.DREKI.get());
    }

    /**
     * WHAT: The same for Sigrun.
     * WHY: CO-1.
     * HOW: As for the Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_sigrunAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.SIGRUN.get());
    }

    /**
     * WHAT: The same for King Hrolf.
     * WHY: CO-1.
     * HOW: As for the Hateful. His attacks take four to eight seconds each, so it takes much longer.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 6000)
    public static void severalPlayers_hrolfAttacksBoth(GameTestHelper helper) {
        attacksBoth(helper, DREntityTypes.HROLF.get());
    }

    private static void attacksBoth(GameTestHelper helper, EntityType<? extends MiniBoss> kind) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = boss(arena, kind, 0, 0);
        int[] before = {boss.getMoveStart()};
        shares(arena, boss, () -> {
            BossMove move = boss.getMove();
            boolean begins = move != null && boss.getMoveStart() != before[0];
            before[0] = boss.getMoveStart();
            return begins && move.getWeight() > 0;
        });
    }

    /**
     * WHAT: The same for Thor.
     * WHY: CO-7.
     * HOW: As for the Hateful.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4000)
    public static void severalPlayers_thorAttacksBoth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = thor(arena);
        boolean[] before = {false};
        shares(arena, thor, () -> {
            boolean begins = thor.isAttacking() && !before[0];
            before[0] = thor.isAttacking();
            return begins;
        });
    }

    /** @param begins whether it begins an attack in this tick */
    private static void shares(Arena arena, Mob boss, BooleanSupplier begins) {
        TestPlayer left = strong(arena, "Left", 3.5D, 0);
        TestPlayer right = strong(arena, "Right", -3.5D, 0);
        rooted(arena, left, right);
        immortal(arena, left, right);
        int[] attacks = new int[2];
        int[] again = {0};
        int[] row = new int[2];
        LivingEntity[] last = new LivingEntity[1];
        arena.everyTick(() -> {
            if (begins.getAsBoolean()) {
                LivingEntity target = boss.getTarget();
                attacks[target == left ? 0 : 1]++;
                again[0] += target == last[0] ? 1 : 0;
                row[0] = target == last[0] ? row[0] + 1 : 1;
                row[1] = Math.max(row[0], row[1]);
                last[0] = target;
            }
        });
        arena.when(() -> attacks[0] + attacks[1] >= 30, () -> {
            arena.expect(Math.min(attacks[0], attacks[1]) >= 6, "of 30 attacks " + attacks[0] + " went to one player and " + attacks[1] + " to the other");
            arena.expect(row[1] <= 10, "it attacks the same player " + row[1] + " times in a row");
            arena.expect(again[0] > 0, "it always attacks one after the other, so everybody knows who is next");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever is far closer gets most of the attacks, but not all of them. When the other one comes as close, both get about as many. Whoever hurts it more becomes more likely.
     * WHY: CO-1, CO-2.
     * HOW: The Hateful makes up her mind 2000 times while one player stands 2.5 blocks away and one 14. Then the second one comes to 2.5 blocks as well, and then he strikes her.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void severalPlayers_theNearestOneComesFirstButNotAlways(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = waits(arena, DREntityTypes.HATEFUL.get(), 0, 0, 0);
        TestPlayer near = strong(arena, "Near", 2.5D, 0);
        TestPlayer far = strong(arena, "Far", 0, 14);
        arena.after(LOOKED, () -> {
            double share = share(boss, near);
            arena.expect(share > 0.75D && share < 0.95D, "whoever is far closer gets " + share + " of the attacks");
            far.setPos(arena.at(-2.5D, 0, 0));
            double both = share(boss, near);
            arena.expect(both > 0.4D && both < 0.6D, "of two who are equally close one gets " + both + " of the attacks");
            boss.hurt(DamageSource.playerAttack(far), 30.0F);
            double angry = share(boss, far);
            arena.expect(angry > 0.58D && angry < 0.8D, "whoever has hurt it gets " + angry + " of the attacks");
            arena.succeed();
        });
    }

    private static double share(MiniBoss boss, LivingEntity one) {
        int count = 0;
        for (int i = 0; i < 2000; i++) {
            count += boss.getFoes().choose(foe -> true, 1.0D) == one ? 1 : 0;
        }
        return count / 2000.0D;
    }

    /**
     * WHAT: An attack that reaches two players is three times as likely as with one, but only if it really reaches both.
     * WHY: CO-3.
     * HOW: Two players stand before the Traveller. His sweep reaches both, his charge only one of them. Then the second one goes ten blocks away, and nothing is more likely any more.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void severalPlayers_likeAttacksThatReachBoth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = waits(arena, DREntityTypes.TRAVELLER.get(), 0, 0, 0);
        TestPlayer one = strong(arena, "One", 1.6D, 2);
        TestPlayer other = strong(arena, "Other", -1.6D, 2);
        arena.after(LOOKED, () -> {
            arena.expectNear(boss.crowd(TravellerMoves.SWEEP, one), 3.0D, 0.01D, "how much more likely the sweep becomes");
            arena.expectNear(boss.crowd(TravellerMoves.CHARGE, one), 1.0D, 0.01D, "how much more likely the charge becomes");
            other.setPos(arena.at(-1.6D, 0, 12));
            arena.expectNear(boss.crowd(TravellerMoves.SWEEP, one), 1.0D, 0.01D, "how much more likely the sweep becomes for one alone");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- attacks for several

    /**
     * WHAT: Attacks that strike at several places or throw several things go for everybody in turn: nobody can stand aside and wait until the other one has got out of all of them.
     * WHY: CO-4.
     * HOW: Two players who stand 7 blocks apart and do not move: Hrolf's storm and his balls of fire, Sigrun's three plunges, pillars and ice, the Frost Ancient's ice and Thor's lightning have to
     * hurt both of them.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1600)
    public static void severalPlayers_attacksAreSharedOut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer one = strong(arena, "One", 3.5D, 8);
        TestPlayer other = strong(arena, "Other", -3.5D, 8);
        rooted(arena, one, other);
        sharedOut(arena, one, other, DREntityTypes.HROLF.get(), 0, HrolfMoves.STORM, () -> sharedOut(arena, one, other, DREntityTypes.HROLF.get(), 0, HrolfMoves.FIRE_ORBS,
                () -> sharedOut(arena, one, other, DREntityTypes.SIGRUN.get(), 1, SigrunMoves.PLUNGE_THRICE, () -> sharedOut(arena, one, other, DREntityTypes.SIGRUN.get(), 1, SigrunMoves.PILLARS,
                        () -> sharedOut(arena, one, other, DREntityTypes.SIGRUN.get(), 1, SigrunMoves.ICE, () -> sharedOut(arena, one, other, DREntityTypes.FROST_ANCIENT.get(), 0, FrostAncientMoves.ICE_MISSILES,
                                () -> lightning(arena, one, other)))))));
    }

    private static void sharedOut(Arena arena, TestPlayer one, TestPlayer other, EntityType<? extends MiniBoss> kind, int phase, BossMove move, Runnable then) {
        MiniBoss boss = waits(arena, kind, 0, 0, phase);
        double[] before = new double[2];
        arena.after(LOOKED, () -> {
            boss.setYRot(0.0F);
            before[0] = lost(one);
            before[1] = lost(other);
            boss.setTarget(one);
            boss.begin(move, one);
            arena.after(move.getHit(move.getHits() - 1) + 8, () -> {
                arena.expect(lost(one) > before[0] && lost(other) > before[1], boss.getBossName() + "'s " + move + " took " + (lost(one) - before[0]) + " from one player and " + (lost(other) - before[1]) + " from the other");
                boss.discard();
                arena.after(2, then);
            });
        });
    }

    private static void lightning(Arena arena, TestPlayer one, TestPlayer other) {
        ThorEntity thor = thor(arena);
        thor.goalSelector.removeAllGoals();
        arena.after(LOOKED, () -> {
            double[] before = {lost(one), lost(other)};
            thor.setTarget(one);
            thor.startAttack(ThorAttackState.LIGHTNING_ATTACK, one);
            arena.after(ThorAttackState.LIGHTNING_ATTACK.getDurationTicks(), () -> {
                arena.expect(lost(one) > before[0] && lost(other) > before[1], "Thor's lightning took " + (lost(one) - before[0]) + " from one player and " + (lost(other) - before[1]) + " from the other");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: If the one a streak was meant for gets away, its next attack goes for somebody else whom it reaches.
     * WHY: CO-5.
     * HOW: The Traveller spins at a player who then runs off, farther than his charge reaches. A second one stands 9 blocks away: he has to charge at that one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void severalPlayers_aStreakGoesOnWithSomebodyElse(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = boss(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        TestPlayer runs = strong(arena, "Runs", 0, -5.8D);
        TestPlayer stays = strong(arena, "Stays", 0, 1);
        arena.after(LOOKED, () -> {
            boss.setTarget(runs);
            boss.begin(BossStreak.of(TravellerMoves.SPIN, TravellerMoves.CHARGE), runs);
            arena.after(TravellerMoves.SPIN.getHit(0) + 1, () -> runs.setPos(arena.at(0, 0, 18)));
            arena.when(() -> boss.getMove() != TravellerMoves.SPIN, () -> {
                arena.expect(boss.getMove() == TravellerMoves.CHARGE && boss.getTarget() == stays, "after the spin he does " + boss.getMove() + " and goes for " + boss.getTarget());
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Nobody is safe right beside Sigrun because she goes for somebody else.
     * WHY: CO-6, SG-18.
     * HOW: She goes for a player ten blocks away while another one stays half a block in front of her wherever she is. She has to dodge back from them or close her wings.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void severalPlayers_sigrunIsNotHuggedInPeace(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss sigrun = boss(arena, DREntityTypes.SIGRUN.get(), 0, 0);
        TestPlayer far = strong(arena, "Far", 0, 10);
        arena.after(LOOKED, () -> sigrun.setTarget(far));
        TestPlayer hugs = strong(arena, "Hugs", 0, 1.2D);
        arena.everyTick(() -> hugs.setPos(sigrun.position().add(sigrun.forward().scale(1.2D))));
        arena.when(() -> arena.time() > LOOKED && (sigrun.getMove() == SigrunMoves.DODGE || sigrun.getMove() == SigrunMoves.GUARD) && sigrun.getTarget() == hugs, arena::succeed);
    }

    /**
     * WHAT: Nobody is safe at the Frost Ancient's back because he goes for somebody else.
     * WHY: CO-6, FA-5.
     * HOW: He goes for a player ten blocks away while another one stands right behind him wherever he turns, for much longer than he bears that. His core burst has to come, meant for that one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void severalPlayers_frostAncientAnswersWhoeverIsClose(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss ancient = boss(arena, DREntityTypes.FROST_ANCIENT.get(), 0, 0);
        TestPlayer far = strong(arena, "Far", 0, 10);
        TestPlayer behind = strong(arena, "Behind", 0, -1.8D);
        arena.after(LOOKED, () -> ancient.setTarget(far));
        arena.everyTick(() -> behind.setPos(ancient.position().subtract(ancient.forward().scale(1.8D))));
        arena.when(() -> ancient.getMove() == FrostAncientMoves.CORE_BURST, () -> {
            arena.expect(ancient.getTarget() == behind, "his core burst is meant for " + ancient.getTarget());
            arena.succeed();
        });
    }

    /**
     * WHAT: Thor claps and strikes the ground much more often when that reaches two players.
     * WHY: CO-3, CO-7.
     * HOW: He fights two players who stand right before him for 80 attacks. Against one alone it would be about 13 of them, against both it has to be at least 20.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 9000)
    public static void severalPlayers_thorLikesToHitBoth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = thor(arena);
        TestPlayer one = strong(arena, "One", 1.2D, 2.2D);
        TestPlayer other = strong(arena, "Other", -1.2D, 2.2D);
        rooted(arena, one, other);
        immortal(arena, one, other);
        int[] attacks = new int[2];
        boolean[] before = {false};
        arena.everyTick(() -> {
            if (thor.isAttacking() && !before[0]) {
                ThorAttackState state = thor.getAttackState();
                attacks[state == ThorAttackState.CLAP_ATTACK || state == ThorAttackState.GROUND_ATTACK ? 0 : 1]++;
            }
            before[0] = thor.isAttacking();
        });
        arena.when(() -> attacks[0] + attacks[1] >= 80, () -> {
            arena.expect(attacks[0] >= 20, "only " + attacks[0] + " of 80 attacks reached both");
            arena.succeed();
        });
    }

    /**
     * WHAT: If one of them leaves in the middle of an attack for several, the others get what was left for them.
     * WHY: CO-4.
     * HOW: Hrolf calls his storm down on two players. The one it was meant for first leaves after the first strike. The other one has to be struck by at least two of the other three.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 250)
    public static void severalPlayers_nothingIsWastedOnWhoeverHasLeft(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss hrolf = waits(arena, DREntityTypes.HROLF.get(), 0, 0, 0);
        TestPlayer leaves = strong(arena, "Leaves", 3.5D, 8);
        TestPlayer stays = strong(arena, "Stays", -3.5D, 8);
        rooted(arena, stays);
        int[] strikes = {0};
        double[] before = {0.0D};
        arena.everyTick(() -> {
            strikes[0] += lost(stays) > before[0] ? 1 : 0;
            before[0] = lost(stays);
        });
        arena.after(LOOKED, () -> {
            hrolf.setTarget(leaves);
            hrolf.begin(HrolfMoves.STORM, leaves);
            arena.after(HrolfMoves.STORM.getHit(0) + 2, leaves::leave);
            arena.after(HrolfMoves.STORM.getHit(3) + 5, () -> {
                arena.expect(strikes[0] >= 2, "only " + strikes[0] + " strikes for the one who has stayed");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Sigrun does not plunge from one to the other if they stand too far apart: she would come down between them.
     * WHY: CO-4, SG-5.
     * HOW: Two players stand 16 blocks apart, she between them. After her three plunges at one of them, that one is hurt and the other one is not. At the moment of each blow she has to be where the
     * circle is.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void severalPlayers_sigrunComesDownWhereTheCircleIs(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = waits(arena, DREntityTypes.SIGRUN.get(), 0, 0, 1);
        TestPlayer one = strong(arena, "One", 8, 0);
        TestPlayer other = strong(arena, "Other", -8, 0);
        rooted(arena, one, other);
        arena.after(LOOKED, () -> {
            sigrun.setTarget(one);
            sigrun.begin(SigrunMoves.PLUNGE_THRICE, one);
            for (int i = 0; i < 3; i++) {
                int plunge = i;
                arena.after(SigrunMoves.PLUNGE_THRICE.getHit(i) + 1, () -> arena.expectNear(sigrun.position().subtract(sigrun.getMark()).horizontalDistance(), 0.0D, 1.0D, "how far from its circle she comes down with plunge " + plunge));
            }
            arena.after(SigrunMoves.PLUNGE_THRICE.getHit(2) + 5, () -> {
                arena.expect(lost(one) > 0.0D && lost(other) == 0.0D, "she took " + lost(one) + " from one player and " + lost(other) + " from the other");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever leaves the game, goes over to creative mode or dies is forgotten, and the fight goes on with the others at once.
     * WHY: CO-1.
     * HOW: The Hateful fights four players. One after the other whom she goes for leaves, becomes creative and dies: a few ticks later she has to go for one of those who are left, and in the end she
     * knows only the last one.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void severalPlayers_whoeverIsGoneIsForgotten(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = waits(arena, DREntityTypes.HATEFUL.get(), 0, 0, 0);
        TestPlayer leaves = strong(arena, "Leaves", 5, 0);
        TestPlayer builds = strong(arena, "Builds", 0, 5);
        TestPlayer dies = strong(arena, "Dies", 0, -5);
        TestPlayer stays = strong(arena, "Stays", -5, 0);
        arena.after(LOOKED, () -> isReplaced(arena, boss, leaves, leaves::leave, () -> isReplaced(arena, boss, builds, () -> builds.setGameMode(GameType.CREATIVE), () -> isReplaced(arena, boss, dies, dies::kill, () -> {
            arena.expect(boss.getTarget() == stays, "at last she goes for " + boss.getTarget());
            arena.after(12, () -> {
                arena.expect(boss.getFoes().all().equals(List.of(stays)), "she still knows " + boss.getFoes().all());
                arena.succeed();
            });
        }))));
    }

    private static void isReplaced(Arena arena, MiniBoss boss, TestPlayer player, Runnable goes, Runnable then) {
        boss.setTarget(player);
        goes.run();
        arena.after(3, () -> {
            arena.expect(boss.getTarget() != null && boss.getTarget() != player && boss.getTarget().isAlive(), "three ticks after " + player.getScoreboardName() + " has gone she goes for " + boss.getTarget());
            then.run();
        });
    }
}
