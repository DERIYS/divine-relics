package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfFire;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.boss.hrolf.HrolfSettings;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossWarning;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.deriys.divinerelics.gametest.GreatBossTests.middles;
import static com.deriys.divinerelics.gametest.support.TestPlayer.lost;

/** King Hrolf's attacks, his smoke and his wrath. His grave is in {@link HrolfGraveTests}, and what he shares with Sigrun in {@link GreatBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class HrolfTests {
    private static final String BATCH = "hrolf";
    /** He looks south, so his right is west, and he usually stands here. */
    private static final double HERE = -10.0D;
    private static final double SPRINT = 5.6D / 20.0D;

    private static Hrolf hrolf(Arena arena, double x, double z) {
        return MiniBossTests.still(arena, DREntityTypes.HROLF.get(), x, z);
    }

    /** He has his wrath behind him. */
    static Hrolf late(Arena arena, double x, double z) {
        Hrolf hrolf = hrolf(arena, x, z);
        CompoundTag tag = hrolf.saveWithoutId(new CompoundTag());
        tag.putInt("Phase", Hrolf.LATE);
        hrolf.load(tag);
        return hrolf;
    }

    /** A husk that no blow throws away, so that all of them find it. */
    private static Husk rooted(Arena arena, double x, double z) {
        Husk husk = arena.dummy(x, 0, z, 1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        return husk;
    }

    private static TestPlayer strong(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        player.setHealth(1000.0F);
        return player;
    }

    // ---------------------------------------------------------------- smoke

    /**
     * WHAT: The falling blow does all of its damage in the middle of the red ring, half of it at its edge, and none outside. It comes down exactly where the ring is.
     * WHY: KH-3, GB-3.
     * HOW: One husk stands still, one two blocks beside it, one four blocks beside it: all, half and none of the damage, and nothing before the blow.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void hrolfSmokeFall_strikesTheRing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, HERE);
        Husk middle = arena.dummy(0, 0, HERE + 8, 500);
        Husk edge = arena.dummy(2.2, 0, HERE + 8, 500);
        Husk outside = arena.dummy(4.0, 0, HERE + 8, 500);
        BossMove move = HrolfMoves.SMOKE_FALL;
        hrolf.begin(move, middle);
        arena.after(move.getHit(0), () -> arena.expectNear(lost(middle) + lost(edge), 0.0D, 0.01D, "damage before the blow"));
        arena.after(move.getHit(0) + 3, () -> {
            arena.expectNear(lost(middle), HrolfSettings.SMOKE_FALL_DAMAGE.get(), 0.5D, "damage in the middle of the ring");
            arena.expectNear(lost(edge), HrolfSettings.SMOKE_FALL_DAMAGE.get() * HrolfSettings.EDGE.get(), 0.5D, "damage at its edge");
            arena.expectNear(lost(outside), 0.0D, 0.01D, "damage outside of it");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever runs as soon as the ring stands still gets out of the falling blow, however he has glided. Whoever stays is hit, from wherever he begins it.
     * WHY: KH-3, GB-3.
     * HOW: From 5.5, 9 and 27 blocks away he falls on a husk that stays, and it must lose health. From 9 blocks he also falls on one that sprints sideways a quarter of a second after the ring has
     * become whole: it must lose at most half of the damage, because it is out of the middle.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void hrolfSmokeFall_canOnlyBeOutrun(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        falls(arena, 5.5D, false, () -> falls(arena, 9.0D, false, () -> falls(arena, 27.0D, false, () -> falls(arena, 9.0D, true, arena::succeed))));
    }

    private static void falls(Arena arena, double away, boolean runs, Runnable then) {
        Hrolf hrolf = hrolf(arena, 0, away > 20.0D ? -14 : HERE);
        double z = arena.relative(hrolf.position()).z + away;
        Husk husk = arena.dummy(0, 0, z, 500);
        husk.setYRot(180.0F); // it looks at him
        BossMove move = away > 10.5D ? HrolfMoves.SMOKE_FROM_AFAR : HrolfMoves.SMOKE_FALL;
        BossMark mark = move.getMarks().get(0);
        hrolf.begin(move, husk);
        for (int i = 1; runs && i <= move.getHit(0); i++) {
            int since = i - mark.locked() - 5;
            arena.after(i, () -> husk.setPos(arena.at(SPRINT * Math.max(0, since), 0, z)));
        }
        arena.after(move.getHit(0) + 2, () -> {
            double lost = lost(husk);
            double all = HrolfSettings.SMOKE_FALL_DAMAGE.get();
            arena.expect(runs ? lost <= all / 2.0D + 0.5D : lost > all - 1.0D, "from " + away + " blocks away the husk that " + (runs ? "ran" : "stayed") + " lost " + lost);
            arena.expect(middles(hrolf, husk) < 5.0D, "he came down " + middles(hrolf, husk) + " blocks away from it");
            hrolf.discard();
            husk.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: As long as he is smoke nothing gets at him.
     * WHY: KH-2.
     * HOW: He goes up in smoke. Right before it a blow hurts him. In the middle of it he loses nothing by a blow and by fire, and an arrow that flies right through him goes on. When he has taken shape
     * again a blow hurts him as before.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void hrolfSmoke_nothingGetsAtHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, HERE);
        hrolf.begin(HrolfMoves.SMOKE_FALL, arena.dummy(0, 0, HERE + 8, 500));
        double[] before = new double[1];
        arena.after(4, () -> arena.expect(hrolf.hurt(DamageSource.GENERIC, 5.0F), "he could not be hurt before he was smoke"));
        arena.after(16, () -> {
            before[0] = hrolf.getHealth();
            hrolf.invulnerableTime = 0;
            arena.expect(!hrolf.hurt(DamageSource.GENERIC, 5.0F) && !hrolf.hurt(DamageSource.IN_FIRE, 5.0F), "he was hurt while he was smoke");
            arena.expect(!hrolf.isPickable(), "one can aim at him while he is smoke");
            Arrow arrow = new Arrow(arena.level(), hrolf.getX() + 3.0D, hrolf.getY() + 1.5D, hrolf.getZ());
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(-2.0D, 0.0D, 0.0D);
            arena.add(arrow);
            arena.after(4, () -> {
                arena.expect(arrow.getX() < hrolf.getX() - 1.0D, "the arrow did not fly through the smoke");
                arena.expectNear(hrolf.getHealth(), before[0], 0.01D, "his health while he was smoke");
            });
        });
        arena.after(29, () -> {
            hrolf.invulnerableTime = 0;
            arena.expect(hrolf.isPickable() && hrolf.hurt(DamageSource.GENERIC, 5.0F), "he could not be hurt when he had taken shape again");
            arena.succeed();
        });
    }

    /**
     * WHAT: As long as he is smoke nobody can push him, put an effect on him or bring him down with a parry.
     * WHY: KH-2, GB-5.
     * HOW: He goes up in smoke. Right before it a strong push moves him. In the middle of it the same push changes nothing about how he moves, and neither slowness nor a stun gets hold of him. When he
     * has taken shape again slowness does. The parry of something he has thrown before does not bring him out of the smoke either.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void hrolfSmoke_cannotBePushedOrStunned(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, HERE);
        hrolf.begin(HrolfMoves.SMOKE_FALL, arena.dummy(0, 0, HERE + 8, 500));
        arena.after(4, () -> arena.expect(isPushed(hrolf), "he could not be pushed before he was smoke"));
        arena.after(16, () -> {
            arena.expect(!isPushed(hrolf), "he was pushed while he was smoke");
            arena.expect(!hrolf.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200)) && !hrolf.addEffect(new MobEffectInstance(DREffects.ZAPPED.get(), 200)), "an effect got hold of him while he was smoke");
            arena.expect(hrolf.getActiveEffects().isEmpty(), "he has an effect that he got while he was smoke");
            hrolf.whenParried();
        });
        arena.after(18, () -> arena.expect(hrolf.getMove() == HrolfMoves.SMOKE_FALL, "a parry brought him out of the smoke, he does " + hrolf.getMove()));
        arena.after(29, () -> {
            arena.expect(hrolf.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200)), "no effect gets hold of him when he has taken shape again");
            arena.succeed();
        });
    }

    /** Pushes him hard, and takes it back. */
    private static boolean isPushed(Hrolf hrolf) {
        Vec3 before = hrolf.getDeltaMovement();
        hrolf.knockback(10.0D, 1.0D, 0.0D);
        boolean isPushed = !hrolf.getDeltaMovement().equals(before);
        hrolf.setDeltaMovement(before);
        return isPushed;
    }

    /**
     * WHAT: He takes shape where he stands on the ground, before his enemy and not behind their back, with no wall between them.
     * WHY: KH-2.
     * HOW: A husk looks away from him, to the south, and stands between a lake in the east and a wall in the west. When he takes shape he has to be south of it, at least 3 blocks away, on the
     * ground and not in the lake, and it has to see him.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void hrolfSmoke_takesShapeInSight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int z = -8; z <= 14; z++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(-5, y, z, Blocks.STONE);
            }
            for (int x = 4; x <= 12; x++) {
                arena.setBlock(x, -1, z, Blocks.WATER);
            }
        }
        Hrolf hrolf = hrolf(arena, 0, -8);
        Husk husk = arena.dummy(0, 0, 0, 500);
        husk.setYRot(0.0F);
        hrolf.begin(HrolfMoves.SMOKE_FALL, husk);
        arena.after(27, () -> {
            Vec3 place = arena.relative(hrolf.position());
            arena.expect(place.z > -2.0D, "he took shape at " + place + ", behind the back of a husk that looks south");
            arena.expect(place.x > -4.5D && place.x < 4.0D, "he took shape at " + place + ", behind the wall or in the lake");
            arena.expect(middles(hrolf, husk) >= 3.0D, "he took shape only " + middles(hrolf, husk) + " blocks away");
            arena.expectNear(place.y, 0.0D, 0.05D, "how high above the ground he took shape");
            arena.expect(husk.hasLineOfSight(hrolf), "the husk does not see him");
            arena.succeed();
        });
    }

    /**
     * WHAT: On the screen of a player he falls where he falls on the server, also after he has glided there from far away.
     * WHY: KH-3, MB-13.
     * HOW: A player looks on while he falls on a husk 24 blocks away. In the moment of the blow he may be a third of a block from his place, and at the end he has to be there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hrolfSmokeFall_isInStepOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("Viewer", 12, 0, 0);
        Hrolf hrolf = hrolf(arena, 0, -13);
        Husk husk = arena.dummy(0, 0, 11, 500);
        husk.setYRot(180.0F);
        BossMove move = HrolfMoves.SMOKE_FROM_AFAR;
        arena.after(10, () -> arena.when(() -> ClientCopy.of(viewer, hrolf) != null, () -> {
            ClientCopy<Hrolf> screen = ClientCopy.of(viewer, hrolf);
            hrolf.begin(move, husk);
            for (int i = 1; i <= move.getDuration() + 10; i++) {
                int tick = i;
                arena.after(i, () -> {
                    screen.tick();
                    double aside = screen.entity().position().subtract(hrolf.position()).horizontalDistance();
                    arena.expect(tick != move.getHit(0) || aside < 0.34D, "when he strikes he is " + aside + " blocks from his place on the screen of a player");
                    if (tick == move.getDuration() + 10) {
                        arena.expect(aside < 0.06D, "afterwards he stays " + aside + " blocks from his place");
                        arena.succeed();
                    }
                });
            }
        }));
    }

    // ---------------------------------------------------------------- his weapons

    /**
     * WHAT: His flying attacks strike whoever stands still or runs away, from the nearest to the farthest place from where he begins them, with every one of their blows, and everybody once for each.
     * WHY: KH-4, KH-5, KH-6, KH-8, GB-1, GB-4.
     * HOW: The punch, the sword leap, the whirl and the clap against husks at the nearest place, in the middle and at the farthest, and against one that walks away from the middle to the farthest.
     * Nothing throws the husks away. Each has to lose exactly the damage of all blows together.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1700)
    public static void hrolfFlyingAttacks_strikeAtEveryDistance(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Consumer<Runnable>> all = new ArrayList<>();
        double[][] distances = {{4.1D, 6.0D, 7.9D}, {4.6D, 8.0D, 10.9D}, {1.0D, 3.2D, 5.3D}, {2.4D, 4.5D, 6.1D}};
        BossMove[] moves = {HrolfMoves.LEAP_FIST, HrolfMoves.SWORD_LEAP, HrolfMoves.MAUL_SPIN, HrolfMoves.MACE_CLAP};
        double[] damage = {HrolfSettings.FIST_DAMAGE.get(), HrolfSettings.FIRST_CUT_DAMAGE.get() + HrolfSettings.SECOND_CUT_DAMAGE.get(), 2.0D * HrolfSettings.WHIRL_DAMAGE.get() + HrolfSettings.LAST_WHIRL_DAMAGE.get(), HrolfSettings.CLAP_DAMAGE.get()};
        for (int i = 0; i < moves.length; i++) {
            for (int j = 0; j <= 3; j++) {
                BossMove move = moves[i];
                double away = distances[i][j == 3 ? 1 : j];
                double farthest = distances[i][2];
                double sum = damage[i];
                double pace = j == 3 ? 2.6D / 20.0D : 0.0D;
                all.add(then -> strikes(arena, move, away, farthest, pace, sum, then));
            }
        }
        inTurn(all, 0, arena::succeed);
    }

    private static void inTurn(List<Consumer<Runnable>> all, int number, Runnable then) {
        if (number >= all.size()) {
            then.run();
        } else {
            all.get(number).accept(() -> inTurn(all, number + 1, then));
        }
    }

    private static void strikes(Arena arena, BossMove move, double away, double farthest, double pace, double damage, Runnable then) {
        Hrolf hrolf = hrolf(arena, 0, HERE);
        Husk husk = rooted(arena, 0, HERE + away);
        hrolf.begin(move, husk);
        int last = move.getHit(move.getHits() - 1);
        for (int i = 1; i <= last; i++) {
            int tick = i;
            arena.after(i, () -> husk.setPos(arena.at(0, 0, HERE + Math.min(Math.max(away, farthest), away + pace * tick))));
        }
        arena.after(move.getHit(0) - 2, () -> arena.expectNear(lost(husk), 0.0D, 0.01D, "damage before his " + move));
        arena.after(last + 5, () -> {
            arena.expectNear(lost(husk), damage, 0.6D, "damage of his " + move + " from " + away + " blocks away at a husk that goes " + pace + " blocks a tick, he stands " + middles(hrolf, husk) + " blocks before it");
            hrolf.discard();
            husk.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: Whoever steps aside right before a blow is not hit by it, and neither is anybody behind a wall.
     * WHY: KH-4, KH-5, KH-6, KH-8, GB-2, MB-7.
     * HOW: The same four attacks. Two ticks before the first blow each husk is moved 3 blocks to his right: it may not lose anything by that blow. On his left the sword runs on. Then again at
     * husks behind a wall.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void hrolfFlyingAttacks_missAStepAsideAndStopAtAWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Consumer<Runnable>> all = new ArrayList<>();
        BossMove[] moves = {HrolfMoves.LEAP_FIST, HrolfMoves.SWORD_LEAP, HrolfMoves.MAUL_SPIN, HrolfMoves.MACE_CLAP};
        double[] distances = {6.0D, 8.0D, 4.0D, 4.5D};
        for (int i = 0; i < moves.length; i++) {
            BossMove move = moves[i];
            double away = distances[i];
            all.add(then -> misses(arena, move, away, false, then));
            all.add(then -> misses(arena, move, away, true, then));
        }
        inTurn(all, 0, arena::succeed);
    }

    private static void misses(Arena arena, BossMove move, double away, boolean wall, Runnable then) {
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y < 5; y++) {
                arena.setBlock(x, y, (int) HERE + 2, wall ? Blocks.STONE : Blocks.AIR);
            }
        }
        Hrolf hrolf = hrolf(arena, 0, HERE);
        Husk husk = rooted(arena, 0, HERE + away);
        hrolf.begin(move, husk);
        if (!wall) {
            arena.after(move.getHit(0) - 2, () -> husk.setPos(arena.at(-3.0D, 0, HERE + away)));
        }
        arena.after(move.getHit(0) + 4, () -> {
            arena.expectNear(lost(husk), 0.0D, 0.01D, "damage of his " + move + (wall ? " behind a wall" : " after a step aside"));
            hrolf.discard();
            husk.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: Every blow with a yellow ring breaks a shield that is only held up, whichever blow of its attack it is.
     * WHY: KH-4, KH-5, KH-6, GB-6.
     * HOW: A player holds up the Guardian Shield against each blow of each of his attacks that have such a ring, too long for a parry, and is put back in front of him all the time. For the second and the
     * third blow of an attack they raise it only after the one before. They may not lose anything by the blow, and then the shield has to be on its cooldown.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void hrolfYellowAttacks_breakAShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Map<BossMove, Double> distances = Map.of(HrolfMoves.LEAP_FIST, 6.0D, HrolfMoves.SWORD_LEAP, 8.0D, HrolfMoves.MAUL_SPIN, 3.5D);
        List<Consumer<Runnable>> all = new ArrayList<>();
        for (BossMove move : HrolfMoves.ALL) {
            if (move.getWarnings().stream().anyMatch(ring -> ring.kind() == BossWarning.Kind.YELLOW)) {
                arena.expect(distances.containsKey(move), "Set-up: from where is his " + move + " tested?");
                for (int i = 0; i < move.getHits(); i++) {
                    int blow = i;
                    all.add(then -> againstAShield(arena, move, distances.get(move), blow, then));
                }
            }
        }
        arena.expect(all.size() == 6, "Set-up: " + all.size() + " yellow blows instead of 6");
        inTurn(all, 0, arena::succeed);
    }

    /** @param blow the number of the one that has to break it */
    private static void againstAShield(Arena arena, BossMove move, double away, int blow, Runnable then) {
        Hrolf hrolf = hrolf(arena, 0, HERE);
        TestPlayer player = strong(arena, "Shielded " + move + blow, 0, HERE + away);
        Vec3 stands = player.position();
        String which = "blow " + blow + " of his " + move;
        player.hold(DRItems.GUARDIAN_SHIELD.get());
        player.look(180.0F, 0.0F);
        arena.after(8, () -> hrolf.begin(move, player));
        int hit = 8 + move.getHit(blow);
        int raises = blow == 0 ? 1 : 8 + move.getHit(blow - 1) + 5;
        for (int i = 9; i < hit; i++) {
            int tick = i;
            arena.after(i, () -> {
                player.setPos(stands);
                player.face(hrolf.getEyePosition());
                if (tick == raises - 1) { // what the blows before have done does not matter here
                    player.setHealth(1000.0F);
                    player.invulnerableTime = 0;
                }
            });
        }
        arena.after(raises, player::rightClick);
        arena.after(hit - 3, () -> arena.expect(player.isBlocking() && !player.getCooldowns().isOnCooldown(DRItems.GUARDIAN_SHIELD.get()), "the shield is not up before " + which));
        arena.after(hit + 3, () -> {
            arena.expectNear(TestPlayer.lost(player, 1000.0F), 0.0D, 0.01D, "health lost behind the shield by " + which);
            arena.expect(player.getCooldowns().isOnCooldown(DRItems.GUARDIAN_SHIELD.get()), which + " did not break the shield");
            hrolf.discard();
            player.leave();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: Whoever parries the first cut with Skofnung is safe from that one only: he neither falls nor is pushed or stunned, and cuts back. Whoever parries the second brings him down.
     * WHY: KH-5, MB-20.
     * HOW: A player raises the Guardian Shield 4 ticks before each of the two cuts and may not lose anything. After the first he has to go on, a little hurt, after the second he has to stagger.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void hrolfSwordLeap_fallsOnlyByItsLastCut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, HERE);
        TestPlayer player = strong(arena, "Parries", 0, HERE + 8);
        player.look(180.0F, 0.0F);
        player.hold(DRItems.GUARDIAN_SHIELD.get());
        BossMove move = HrolfMoves.SWORD_LEAP;
        hrolf.begin(move, player);
        for (int blow = 0; blow < 2; blow++) {
            arena.after(move.getHit(blow) - 4, () -> {
                player.face(hrolf.getEyePosition());
                player.rightClick();
            });
        }
        arena.after(move.getHit(0) + 3, () -> {
            arena.expect(hrolf.getHealth() < hrolf.getMaxHealth(), "the first parry did not hurt him");
            arena.expect(hrolf.getMove() == move && hrolf.getActiveEffects().isEmpty(), "after the first parry he does " + hrolf.getMove() + " and has " + hrolf.getActiveEffects());
        });
        arena.after(move.getHit(1) + 3, () -> {
            arena.expect(hrolf.isDoing(BossMove.STAGGER), "after the second parry he does " + hrolf.getMove());
            arena.expectNear(TestPlayer.lost(player, 1000.0F), 0.0D, 0.01D, "health lost by the player who parried both");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- poison

    /**
     * WHAT: The pool is there long before the slam, holds the feet and hurts a little. The slam does less damage at the edge, poisons, and hurts nobody outside. The pool stays for a while.
     * WHY: KH-7.
     * HOW: One husk stands 2 blocks from him, one 8.5, one 11. Before the slam the first two lose a little every half second and are slow, the third neither. The slam takes most of its damage and a good half of it from
     * them, and nothing from the third. A player in the pool is poisoned by it, unlike husks. A fourth husk that is put into the pool two seconds later is slowed as well, and one that is put there six seconds later is not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 260)
    public static void hrolfPoisonSlam_fillsNineBlocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, 0);
        Husk near = rooted(arena, 0, 2);
        Husk far = rooted(arena, 8.5, 0);
        Husk outside = rooted(arena, 0, -11);
        TestPlayer player = strong(arena, "Poisoned", -6, -2);
        BossMove move = HrolfMoves.POISON_SLAM;
        double[] before = new double[2];
        double pool = HrolfSettings.POOL_DAMAGE.get();
        double slam = HrolfSettings.POISON_SLAM_DAMAGE.get();
        hrolf.begin(move, near);
        arena.after(move.getHit(0), () -> {
            before[0] = lost(near);
            before[1] = lost(far);
            arena.expect(before[0] >= 4.0D * pool && before[0] <= 5.0D * pool && before[1] >= 4.0D * pool && before[1] <= 5.0D * pool, "before the slam the pool took " + before[0] + " and " + before[1]);
            arena.expect(near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the pool does not hold their feet");
            arena.expect(!outside.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "somebody outside of the pool is slow");
        });
        arena.after(move.getHit(0) + 3, () -> {
            arena.expectNear(lost(near) - before[0], slam * (1.0D - 2.0D / 9.0D / 2.0D) + pool, pool + 0.3D, "damage of the slam 2 blocks from him, and perhaps of the pool");
            arena.expectNear(lost(far) - before[1], slam * (1.0D - 8.5D / 9.0D / 2.0D) + pool, pool + 0.3D, "damage of the slam 8.5 blocks from him, and perhaps of the pool");
            arena.expectNear(lost(outside), 0.0D, 0.01D, "damage 11 blocks from him");
            arena.expect(player.hasEffect(MobEffects.POISON), "the slam does not poison");
        });
        arena.after(move.getHit(0) + 40, () -> {
            Husk later = rooted(arena, -5, 0);
            arena.after(12, () -> arena.expect(later.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "two seconds after the slam the pool is gone"));
        });
        arena.after(move.getHit(0) + 120, () -> {
            Husk last = rooted(arena, -3, 3);
            arena.after(15, () -> {
                arena.expect(!last.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "six seconds after the slam the pool is still there");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When the slam is broken off the pool is gone. His own poison does nothing to him.
     * WHY: KH-7, MB-21.
     * HOW: He is brought down one second after the pool has appeared. Half a second later a husk in it may not be slow any more, and nothing more happens to it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void hrolfPoisonSlam_isGoneWhenHeIsBroughtDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, 0);
        Husk husk = rooted(arena, 0, 5);
        hrolf.begin(HrolfMoves.POISON_SLAM, husk);
        arena.after(30, () -> hrolf.whenStruckByRunes(new Object()));
        arena.after(50, () -> {
            double before = lost(husk);
            arena.expect(!husk.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the pool is still there after he was brought down");
            arena.after(60, () -> {
                arena.expectNear(lost(husk), before, 0.01D, "health lost after he was brought down");
                arena.expect(!hrolf.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)), "he can be poisoned");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When he is loaded again in the middle of his poison slam, the slam does not come any more: nobody could see the pool.
     * WHY: KH-7, MB-9.
     * HOW: He is saved when the pool is there and loaded as another one, who may not do anything then.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 60)
    public static void hrolfPoisonSlam_isOverAfterAReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, 0);
        hrolf.begin(HrolfMoves.POISON_SLAM, rooted(arena, 0, 5));
        arena.after(30, () -> {
            CompoundTag saved = new CompoundTag();
            hrolf.save(saved);
            Hrolf again = (Hrolf) EntityType.create(saved, arena.level()).orElseThrow();
            arena.expect(hrolf.getMove() == HrolfMoves.POISON_SLAM && again.getMove() == null, "after loading he does " + again.getMove());
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- what one has to break off

    /**
     * WHAT: The clap goes through a shield and nails its victim to the spot. A hard blow from close by breaks it off, a weak one does not, and any blow by somebody with a shield does.
     * WHY: KH-8, KH-12.
     * HOW: A player behind a raised shield is hurt and cannot move. Then he claps again while a player strikes him with 3 damage: it goes on. Then with 9 damage, and with 1 damage by one who
     * holds a shield: each time he has to stagger, and nobody is hurt. While he lies there he loses one and a half times as much by the same blow as usual.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void hrolfClap_canBeBrokenOff(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf first = hrolf(arena, 0, HERE);
        TestPlayer shielded = strong(arena, "Shielded", 0, HERE + 4.5);
        shielded.look(180.0F, 0.0F);
        shielded.hold(Items.SHIELD);
        shielded.rightClick();
        first.begin(HrolfMoves.MACE_CLAP, shielded);
        arena.after(HrolfMoves.MACE_CLAP.getHit(0) + 3, () -> {
            arena.expectNear(TestPlayer.lost(shielded, 1000.0F), HrolfSettings.CLAP_DAMAGE.get(), 0.5D, "damage of the clap behind a shield");
            arena.expect(Zapped.holds(shielded), "whoever is hit by the clap can still move");
            first.discard();
            shielded.leave();
            clapped(arena, 3.0F, false, false, () -> clapped(arena, 9.0F, false, true, () -> clapped(arena, 1.0F, true, true, arena::succeed)));
        });
    }

    private static void clapped(Arena arena, float damage, boolean shield, boolean breaks, Runnable then) {
        Hrolf hrolf = hrolf(arena, 0, HERE);
        TestPlayer player = strong(arena, "Striker" + damage, 0, HERE + 3);
        if (shield) {
            player.holdOffhand(Items.SHIELD);
        }
        hrolf.begin(HrolfMoves.MACE_CLAP, player);
        arena.after(30, () -> hrolf.hurt(DamageSource.playerAttack(player), damage));
        arena.after(32, () -> {
            arena.expect(hrolf.isDoing(BossMove.STAGGER) == breaks, "after a blow of " + damage + (shield ? " by somebody with a shield" : "") + " he does " + hrolf.getMove());
            if (breaks) {
                float usual = usualDamage(arena);
                float before = hrolf.getHealth();
                hrolf.invulnerableTime = 0;
                hrolf.hurt(DamageSource.playerAttack(player), 20.0F);
                arena.expectNear((before - hrolf.getHealth()) / usual, 1.5D, 0.03D, "how much more he loses while he lies there");
            }
        });
        arena.after(HrolfMoves.MACE_CLAP.getHit(0) + 3, () -> {
            arena.expect(TestPlayer.lost(player, 1000.0F) > 0.0F != breaks, "the player lost " + TestPlayer.lost(player, 1000.0F) + " although the clap was " + (breaks ? "" : "not ") + "broken off");
            hrolf.discard();
            player.leave();
            arena.after(2, then);
        });
    }

    /** What a blow of 20 usually costs him. */
    private static float usualDamage(Arena arena) {
        Hrolf other = hrolf(arena, 15, 15);
        other.hurt(DamageSource.mobAttack(arena.dummy(15, 0, 17, 20)), 20.0F);
        float lost = other.getMaxHealth() - other.getHealth();
        other.discard();
        return lost;
    }

    /**
     * WHAT: Whoever runs is not hit by his storm, and whoever stands still is hit four times, by the later strikes less, because they still cannot move. After his wrath there are six circles.
     * WHY: KH-9.
     * HOW: A husk stands still below him: all of the damage by the first strike and a third by each of the others, because the one before has nailed it to the spot. It is counted how often it is hurt: 4 times,
     * and 6 times by one who has his wrath behind him. Another husk that sprints all the time is never hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 900)
    public static void hrolfStorm_strikesTheCircles(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        storms(arena, false, 0.0D, 4, () -> storms(arena, true, 0.0D, 6, () -> storms(arena, false, SPRINT, 0, arena::succeed)));
    }

    private static void storms(Arena arena, boolean late, double pace, int strikes, Runnable then) {
        Hrolf hrolf = late ? late(arena, 0, HERE) : hrolf(arena, 0, HERE);
        Husk husk = rooted(arena, 0, 0);
        List<Double> wounds = new ArrayList<>();
        hrolf.begin(HrolfMoves.STORM, husk);
        hrolf.setTarget(husk);
        double[] before = new double[1];
        double[] highest = new double[1];
        int ends = HrolfMoves.STORM.getDuration() + (late ? 60 : 0) + 5;
        for (int i = 1; i < ends; i++) {
            int tick = i;
            arena.after(i, () -> {
                if (pace > 0.0D) { // round and round
                    double angle = tick * pace / 6.0D;
                    husk.setPos(arena.at(6.0D * Math.sin(angle), 0, 6.0D * Math.cos(angle)));
                }
                if (lost(husk) > before[0]) {
                    wounds.add(lost(husk) - before[0]);
                    before[0] = lost(husk);
                }
                highest[0] = Math.max(highest[0], hrolf.getY() - arena.at(0, 0, 0).y);
            });
        }
        arena.after(ends, () -> {
            arena.expect(wounds.size() == strikes, "his storm struck a husk that goes " + pace + " blocks a tick " + wounds.size() + " times: " + wounds);
            arena.expect(highest[0] > 3.0D, "he only rose " + highest[0] + " blocks");
            arena.expectNear(hrolf.getY(), arena.at(0, 0, 0).y, 0.05D, "how high he is after his storm");
            arena.expect(hrolf.getMove() == null, "after his storm he still does " + hrolf.getMove());
            if (strikes > 0) {
                arena.expectNear(wounds.get(0), HrolfSettings.STORM_DAMAGE.get(), 0.5D, "damage of the first strike");
                arena.expect(wounds.stream().skip(1).allMatch(wound -> Math.abs(wound - HrolfSettings.STORM_DAMAGE.get() * HrolfSettings.STORM_REPEAT.get()) < 0.3D), "whoever was nailed to the spot lost " + wounds);
            }
            hrolf.discard();
            husk.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: Whoever cannot move for another reason takes only a third of a strike as well.
     * WHY: KH-9.
     * HOW: A husk has been nailed to the spot by something else when lightning strikes it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void hrolfStorm_isMercifulToWhoCannotMove(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, HERE);
        Husk husk = rooted(arena, 0, 0);
        hrolf.begin(HrolfMoves.STORM, husk);
        arena.after(30, () -> husk.addEffect(new MobEffectInstance(DREffects.ZAPPED.get(), 40)));
        arena.after(HrolfMoves.STORM.getHit(0) + 3, () -> {
            arena.expectNear(lost(husk), HrolfSettings.STORM_DAMAGE.get() * HrolfSettings.STORM_REPEAT.get(), 0.3D, "damage to somebody who could not move");
            arena.succeed();
        });
    }

    /**
     * WHAT: A thrown weapon brings him down from his storm, an arrow does not. The light of the Bifrost is broken off by an arrow as well.
     * WHY: KH-9, KH-11, KH-12.
     * HOW: Two of them hang in the air in their storm, one is struck by a trident and one by an arrow, and a third gathers the light and is struck by an arrow. The first and the last have to stagger,
     * come down and not hurt the husk below them.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void hrolfAloft_isBroughtDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        aloft(arena, hrolf(arena, -12, 0), HrolfMoves.STORM, true, true);
        aloft(arena, hrolf(arena, 0, 0), HrolfMoves.STORM, false, false);
        aloft(arena, late(arena, 12, 0), HrolfMoves.BIFROST, false, true);
        arena.after(75, arena::succeed);
    }

    private static void aloft(Arena arena, Hrolf hrolf, BossMove move, boolean trident, boolean falls) {
        double x = arena.relative(hrolf.position()).x;
        Husk husk = rooted(arena, x, 5);
        hrolf.begin(move, husk);
        arena.after(24, () -> {
            String what = (trident ? "a trident" : "an arrow") + " in his " + move;
            arena.expect(hrolf.getY() - arena.at(0, 0, 0).y > 2.5D, "he does not hang in the air");
            DamageSource source = trident ? DamageSource.trident(new ThrownTrident(arena.level(), husk, new ItemStack(Items.TRIDENT)), husk) : DamageSource.arrow(new Arrow(arena.level(), husk), husk);
            arena.expect(hrolf.hurt(source, 8.0F), what + " did not hurt him");
            arena.after(3, () -> arena.expect(hrolf.isDoing(BossMove.STAGGER) == falls, "after " + what + " he does " + hrolf.getMove()));
            arena.after(20, () -> arena.expect(!falls || hrolf.getY() - arena.at(0, 0, 0).y < 0.1D, "after " + what + " he still hangs in the air"));
            arena.after(45, () -> arena.expect(!falls || lost(husk) == 0.0D, "after " + what + " the husk was hurt all the same"));
        });
    }

    /**
     * WHAT: He is brought out of the air only once in a while. As long as nobody could break off his mace clap, he does not do it.
     * WHY: KH-8, KH-9, KH-12, MB-23.
     * HOW: One is struck by a trident in his storm twice, the second time as soon as he is up again: he goes on. Two others stand before a player with a sword, and the clap is the only attack that is
     * ready. The one whose attack has just been broken off may not do it within five seconds, the other one has to.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void hrolf_isBrokenOffOnlyOnceInAWhile(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf storms = hrolf(arena, 0, 12);
        Husk husk = rooted(arena, 0, 17);
        DamageSource trident = DamageSource.trident(new ThrownTrident(arena.level(), husk, new ItemStack(Items.TRIDENT)), husk);
        storms.begin(HrolfMoves.STORM, husk);
        arena.after(24, () -> storms.hurt(trident, 8.0F));
        arena.after(27, () -> {
            arena.expect(storms.isDoing(BossMove.STAGGER), "after a trident in his storm he does " + storms.getMove());
            arena.when(() -> !storms.isDoing(BossMove.STAGGER), () -> {
                storms.begin(HrolfMoves.STORM, husk);
                arena.after(24, () -> {
                    float before = storms.getHealth();
                    storms.invulnerableTime = 0;
                    storms.hurt(trident, 8.0F);
                    arena.expect(storms.getHealth() < before, "the second trident did not hurt him");
                });
                arena.after(27, () -> arena.expect(storms.getMove() == HrolfMoves.STORM, "after a second trident too soon he does " + storms.getMove()));
            });
        });
        Hrolf wary = onlyClaps(arena, -10, 400);
        Hrolf ready = onlyClaps(arena, 10, 0);
        boolean[] claps = new boolean[2];
        arena.everyTick(() -> {
            claps[0] |= wary.getMove() == HrolfMoves.MACE_CLAP;
            claps[1] |= ready.getMove() == HrolfMoves.MACE_CLAP;
        });
        arena.after(100, () -> {
            arena.expect(claps[1], "Set-up: with nothing else to do he does not clap, so this tests nothing");
            arena.expect(!claps[0], "he claps although nobody could bring him down by breaking it off");
            wary.discard();
            ready.discard();
        });
        arena.after(200, arena::succeed);
    }

    /** One who fights a player with a sword three blocks before him, and has nothing but his clap. @param pause for so many ticks nobody can bring him down by breaking off an attack */
    private static Hrolf onlyClaps(Arena arena, double x, int pause) {
        Hrolf hrolf = arena.spawn(DREntityTypes.HROLF.get(), x, 0, -12);
        CompoundTag tag = hrolf.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        int[] pauses = new int[HrolfMoves.ALL.size()];
        Arrays.fill(pauses, 1000);
        pauses[HrolfMoves.ALL.indexOf(HrolfMoves.MACE_CLAP)] = 0;
        tag.putIntArray("Pauses", pauses);
        tag.putIntArray("StaggerPauses", new int[]{0, 0, 0, pause});
        hrolf.load(tag);
        hrolf.targetSelector.removeAllGoals();
        TestPlayer player = strong(arena, "Clapped " + (int) x, x, -8);
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12.0D);
        hrolf.setTarget(player);
        return hrolf;
    }

    /**
     * WHAT: When nobody breaks it off, the light of the Bifrost hurts everybody within 6.5 blocks of the place he hangs over, less at the edge, through every shield. He only does it after his wrath.
     * WHY: KH-11.
     * HOW: One husk stands a block beside him, one 6 blocks away, one 8, and none of them can be thrown: the last one is not hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void hrolfBifrost_breaksOutAroundHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = late(arena, 0, 0);
        Husk below = rooted(arena, 1, 0);
        Husk edge = rooted(arena, 0, 6);
        Husk outside = rooted(arena, 0, -8);
        BossMove move = HrolfMoves.BIFROST;
        hrolf.begin(move, edge);
        arena.after(move.getHit(0), () -> arena.expectNear(lost(below) + lost(edge), 0.0D, 0.01D, "damage before the light breaks out"));
        arena.after(move.getHit(0) + 3, () -> {
            arena.expectNear(lost(below), HrolfSettings.BIFROST_DAMAGE.get() * (1.0D - 1.0D / 6.5D / 2.0D), 0.6D, "damage a block beside him");
            arena.expectNear(lost(edge), HrolfSettings.BIFROST_DAMAGE.get() * (1.0D - 6.0D / 6.5D / 2.0D), 0.6D, "damage 6 blocks away");
            arena.expectNear(lost(outside), 0.0D, 0.01D, "damage 8 blocks away");
        });
        arena.after(move.getDuration() + 5, () -> {
            arena.expectNear(hrolf.getY(), arena.at(0, 0, 0).y, 0.05D, "how high he is afterwards");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- fire

    /**
     * WHAT: The two balls of fire arrive at the same moments, however far away his enemy is, and where they walk to. Both hurt, and they burn.
     * WHY: KH-10.
     * HOW: He throws them at husks 5, 13 and 22 blocks away and at one that walks aside. Right before the first moment they may not have lost anything, right after the second the damage of both, and they are on
     * fire.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void hrolfFire_arrivesInTime(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        throwsFire(arena, 5.0D, 0.0D, () -> throwsFire(arena, 13.0D, 0.0D, () -> throwsFire(arena, 22.0D, 0.0D, () -> throwsFire(arena, 10.0D, 0.15D, arena::succeed))));
    }

    private static void throwsFire(Arena arena, double away, double pace, Runnable then) {
        Hrolf hrolf = hrolf(arena, 0, HERE);
        Husk husk = rooted(arena, 0, HERE + away);
        BossMove move = HrolfMoves.FIRE_ORBS;
        hrolf.begin(move, husk);
        for (int i = 1; i <= move.getHit(1) + 4; i++) {
            int tick = i;
            arena.after(i, () -> husk.setPos(arena.at(-6.0D * Math.signum(pace) + pace * tick, 0, HERE + away)));
        }
        arena.after(move.getHit(0) - 2, () -> arena.expectNear(lost(husk), 0.0D, 0.01D, "damage before the first ball arrives " + away + " blocks away"));
        arena.after(move.getHit(1) + 4, () -> {
            double both = 2.0D * HrolfSettings.FIRE_DAMAGE.get();
            arena.expect(lost(husk) >= both && lost(husk) < both + 2.5D, "the two balls took " + lost(husk) + " from a husk " + away + " blocks away that goes " + pace + " blocks a tick");
            arena.expect(husk.isOnFire(), "it does not burn");
            hrolf.discard();
            husk.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: A shield and a wall stop the balls of fire. Whoever strikes one in the air bursts it, and it hurts nobody.
     * WHY: KH-10.
     * HOW: He throws at a player with a raised shield, at a husk behind a wall, and at a husk while both balls are struck by an arrow on their way. None of them may lose anything or burn.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 120)
    public static void hrolfFire_canBeStopped(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = strong(arena, "Shielded", -12, 0);
        player.look(180.0F, 0.0F);
        player.hold(Items.SHIELD);
        player.rightClick();
        hrolf(arena, -12, HERE).begin(HrolfMoves.FIRE_ORBS, player);
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y < 5; y++) {
                arena.setBlock(x, y, -5, Blocks.STONE);
            }
        }
        Husk hidden = rooted(arena, 0, 0);
        hrolf(arena, 0, HERE).begin(HrolfMoves.FIRE_ORBS, hidden);
        Husk saved = rooted(arena, 12, 4);
        Hrolf struck = hrolf(arena, 12, HERE);
        struck.begin(HrolfMoves.FIRE_ORBS, saved);
        int[] burst = new int[1];
        arena.everyTick(() -> {
            for (HrolfFire fire : arena.find(HrolfFire.class)) {
                if (fire.getOwner() == struck && fire.tickCount >= 4 && !fire.hasBurst()) {
                    burst[0] += fire.hurt(DamageSource.arrow(new Arrow(arena.level(), saved), saved), 3.0F) ? 1 : 0;
                }
            }
        });
        arena.after(HrolfMoves.FIRE_ORBS.getHit(1) + 25, () -> {
            arena.expectNear(TestPlayer.lost(player, 1000.0F), 0.0D, 0.01D, "health lost behind the shield");
            arena.expect(!player.isOnFire() && !hidden.isOnFire() && !saved.isOnFire(), "somebody burns");
            arena.expectNear(lost(hidden), 0.0D, 0.01D, "health lost behind the wall");
            arena.expect(burst[0] == 2, burst[0] + " balls were struck in the air");
            arena.expectNear(lost(saved), 0.0D, 0.01D, "health lost although both balls were struck in the air");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- his wrath

    /**
     * WHAT: At half of his health his wrath comes, once. Nothing hurts him while he gathers it, then he bursts open and is another one. No blow kills him before that.
     * WHY: KH-13.
     * HOW: A blow of 5000 leaves him alive. He begins his wrath at once, and another blow costs him nothing. When he bursts open a husk 4 blocks away loses 12 health and one 6 blocks away none, and he
     * is in his second phase. It stays so when he is saved and loaded, and after the wrath a blow can kill him.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hrolfWrath_comesOnceAtHalfOfHisHealth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = hrolf(arena, 0, 0);
        Husk near = arena.dummy(0, 0, 4, 500);
        Husk far = arena.dummy(6, 0, 0, 500);
        BossMove wrath = HrolfMoves.WRATH;
        arena.after(3, () -> hrolf.hurt(DamageSource.mobAttack(near), 5000.0F));
        arena.after(5, () -> {
            arena.expect(hrolf.isAlive() && hrolf.getMove() == wrath, "after a blow of 5000 he does " + hrolf.getMove() + " with " + hrolf.getHealth() + " health");
            float before = hrolf.getHealth();
            hrolf.invulnerableTime = 0;
            hrolf.hurt(DamageSource.mobAttack(near), 50.0F);
            arena.expectNear(hrolf.getHealth(), before, 0.01D, "his health while he gathers his wrath");
            arena.expect(hrolf.getPhase() == 0, "he is another one before he has burst open");
        });
        arena.after(5 + wrath.getHit(0) + 2, () -> {
            arena.expectNear(lost(near), HrolfSettings.WRATH_DAMAGE.get(), 0.5D, "damage 4 blocks away when he bursts open");
            arena.expectNear(lost(far), 0.0D, 0.01D, "damage 6 blocks away");
            arena.expect(hrolf.getPhase() == Hrolf.LATE, "he is not another one after he has burst open");
        });
        arena.after(5 + wrath.getDuration() + 3, () -> {
            arena.expect(hrolf.getMove() != wrath, "his wrath came again");
            CompoundTag saved = new CompoundTag();
            hrolf.save(saved);
            Hrolf again = (Hrolf) EntityType.create(saved, arena.level()).orElseThrow();
            arena.expect(again.getPhase() == Hrolf.LATE, "after loading he is the first one again");
            hrolf.invulnerableTime = 0;
            hrolf.hurt(DamageSource.mobAttack(near), 5000.0F);
            arena.expect(hrolf.isDoing(BossMove.DEATH), "after his wrath a blow of 5000 did not kill him");
            arena.succeed();
        });
    }

    /**
     * WHAT: If he hangs in the air or lies there when his wrath is due, it comes as soon as he stands.
     * WHY: KH-13, MB-21.
     * HOW: One is struck by an arrow in his storm and goes on with it, one is brought down by a runic attack in the same moment in which he has lost half of his health. Neither may begin his wrath
     * before, both have to right afterwards. A third one swims in deep water, and his has to come as well.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void hrolfWrath_waitsUntilHeStands(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = rooted(arena, 0, 15);
        Hrolf aloft = hrolf(arena, -10, 0);
        aloft.begin(HrolfMoves.STORM, husk);
        arena.after(30, () -> aloft.hurt(DamageSource.arrow(new Arrow(arena.level(), husk), husk), 2000.0F));
        Hrolf down = hrolf(arena, 10, 0);
        arena.after(3, () -> {
            down.hurt(DamageSource.mobAttack(husk), 2000.0F);
            down.whenStruckByRunes(new Object());
        });
        arena.after(8, () -> arena.expect(down.isDoing(BossMove.STAGGER), "brought down when his wrath was due he does " + down.getMove()));
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 0; y < 5; y++) {
                    arena.setBlock(x, y, z - 12, Math.max(Math.abs(x), Math.abs(z)) == 3 ? Blocks.STONE : Blocks.WATER);
                }
            }
        }
        Hrolf swims = arena.spawn(DREntityTypes.HROLF.get(), 0, 2, -12);
        MiniBossTests.introduced(swims);
        swims.targetSelector.removeAllGoals();
        arena.after(20, () -> swims.hurt(DamageSource.mobAttack(husk), 2000.0F));
        boolean[] seen = new boolean[3];
        arena.everyTick(() -> {
            arena.expect(aloft.getMove() != HrolfMoves.WRATH || aloft.getY() - arena.at(0, 0, 0).y < 0.1D, "his wrath came in the air");
            seen[0] |= aloft.getMove() == HrolfMoves.WRATH;
            seen[1] |= down.getMove() == HrolfMoves.WRATH;
            seen[2] |= swims.getMove() == HrolfMoves.WRATH;
        });
        arena.after(230, () -> {
            arena.expect(seen[0], "the one who hung in the air has never had his wrath");
            arena.expect(seen[1], "the one who was brought down has never had his wrath");
            arena.expect(seen[2], "the one who swims has never had his wrath");
            arena.succeed();
        });
    }

    /**
     * WHAT: Neither a parry nor a runic attack stops his wrath, before he bursts open and after it.
     * WHY: KH-13, MB-22.
     * HOW: One of them is parried and struck by runes half a second after his wrath has begun, another one a second after he has burst open. Both have to go on to the end, and the husk beside the
     * first one is hurt when he bursts open.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void hrolfWrath_cannotBeStopped(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove wrath = HrolfMoves.WRATH;
        int[] when = {10, wrath.getHit(0) + 20};
        Husk husk = rooted(arena, -10, 3);
        for (int i = 0; i < when.length; i++) {
            Hrolf hrolf = hrolf(arena, -10 + 20 * i, 0);
            hrolf.begin(wrath, husk);
            int tick = when[i];
            arena.after(tick, () -> {
                hrolf.whenParried();
                hrolf.whenStruckByRunes(new Object());
            });
            arena.after(tick + 3, () -> arena.expect(hrolf.getMove() == wrath, "stopped at tick " + tick + " of his wrath he does " + hrolf.getMove()));
            arena.after(wrath.getDuration() - 3, () -> arena.expect(hrolf.getMove() == wrath && hrolf.getPhase() == Hrolf.LATE, "his wrath did not end as it should: he does " + hrolf.getMove() + " in phase " + hrolf.getPhase()));
        }
        arena.after(wrath.getDuration() + 5, () -> {
            arena.expectNear(lost(husk), HrolfSettings.WRATH_DAMAGE.get(), 0.5D, "damage when he burst open");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- how he fights

    /**
     * WHAT: Whoever strikes him three times in a row from close by makes him give way, and he comes back with Skofnung. With a wall on his way he stays, also when it is not behind his back yet.
     * WHY: KH-15, KH-16.
     * HOW: Two of them whirl their maul, and are struck three times from close by before they stand again. One of them stands before a wall. The first has to leap back at least 4 blocks and then to
     * leap with his sword. The enemy of the third one stands beside him, and opposite there is a wall, although the ground behind his back is free.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void hrolf_givesWayWhenCrowded(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -2; x <= 6; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, -3, Blocks.STONE);
                arena.setBlock(9, y, x, Blocks.STONE);
            }
        }
        Hrolf free = crowded(arena, -12, 0.0D);
        Hrolf cornered = crowded(arena, 2, 0.0D);
        Hrolf flanked = crowded(arena, 13, -2.0D);
        List<BossMove> moves = new ArrayList<>();
        double[] from = new double[1];
        double[] back = new double[1];
        arena.everyTick(() -> {
            if (free.getMove() != null && free.getMove() != HrolfMoves.MAUL_SPIN && (moves.isEmpty() || moves.get(moves.size() - 1) != free.getMove())) {
                moves.add(free.getMove());
            }
            if (free.getMove() == HrolfMoves.LEAP_BACK) {
                from[0] = free.getMoveTick() <= 1 ? arena.relative(free.position()).z : from[0];
                back[0] = Math.max(back[0], from[0] - arena.relative(free.position()).z);
            }
            arena.expect(cornered.getMove() != HrolfMoves.LEAP_BACK, "he leapt back although there is a wall behind him");
            arena.expect(flanked.getMove() != HrolfMoves.LEAP_BACK, "he leapt away from somebody beside him, towards a wall");
        });
        arena.after(190, () -> {
            arena.expect(moves.equals(List.of(HrolfMoves.LEAP_BACK, HrolfMoves.SWORD_LEAP)) || moves.size() > 2 && moves.subList(0, 2).equals(List.of(HrolfMoves.LEAP_BACK, HrolfMoves.SWORD_LEAP)),
                    "after three blows from close by he did " + moves);
            arena.expect(back[0] > 4.0D, "he only leapt " + back[0] + " blocks back");
            arena.succeed();
        });
    }

    /** @param right so far to his right his enemy stands when they strike him, or 0 for right before him */
    private static Hrolf crowded(Arena arena, double x, double right) {
        Hrolf hrolf = arena.spawn(DREntityTypes.HROLF.get(), x, 0, 0);
        MiniBossTests.introduced(hrolf);
        hrolf.targetSelector.removeAllGoals();
        hrolf.setYRot(0.0F);
        hrolf.yBodyRot = 0.0F;
        Husk husk = rooted(arena, x, 2.3);
        hrolf.setTarget(husk);
        hrolf.begin(HrolfMoves.MAUL_SPIN, husk);
        for (int i = 0; i < 3; i++) {
            arena.after(75 + 8 * i, () -> {
                husk.setPos(right == 0.0D ? hrolf.place(2.0D, 0.0D, 0.0D) : hrolf.place(0.0D, right, 0.0D));
                hrolf.invulnerableTime = 0;
                hrolf.hurt(DamageSource.mobAttack(husk), 5.0F);
            });
        }
        return hrolf;
    }

    /**
     * WHAT: Each of his streaks plays out: one attack follows the other, and each finds its enemy.
     * WHY: KH-16, MB-16, MB-17.
     * HOW: He begins each streak at a husk that has as much health as it needs and is thrown about by it. All attacks have to come in their order, and the husk has to lose health by every one that does
     * damage. The clap only comes at somebody who could break it off, so there he has his wrath behind him.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 2400)
    public static void hrolfStreaks_playOut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<Consumer<Runnable>> all = new ArrayList<>();
        double[] distances = {6.0D, 8.0D, 3.0D, 4.0D, 9.0D, 9.0D, 6.0D};
        List<BossStreak> streaks = hrolf(arena, 15, 15).getStreaks();
        for (int i = 0; i < streaks.size(); i++) {
            BossStreak streak = streaks.get(i);
            double away = distances[i];
            all.add(then -> streak(arena, streak, away, then));
        }
        inTurn(all, 0, arena::succeed);
    }

    private static void streak(Arena arena, BossStreak streak, double away, Runnable then) {
        Hrolf hrolf = arena.spawn(DREntityTypes.HROLF.get(), 0, 0, HERE);
        CompoundTag tag = hrolf.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putInt("Phase", Hrolf.LATE);
        hrolf.load(tag);
        hrolf.targetSelector.removeAllGoals();
        hrolf.setYRot(0.0F);
        hrolf.yBodyRot = 0.0F;
        Husk husk = arena.dummy(0, 0, HERE + away, 1000);
        husk.setYRot(180.0F);
        hrolf.setTarget(husk);
        List<BossMove> done = new ArrayList<>();
        List<Double> after = new ArrayList<>();
        if (streak.first() == HrolfMoves.LEAP_BACK) {
            hrolf.begin(streak, husk);
        } else {
            arena.after(1, () -> hrolf.begin(streak, husk));
        }
        int[] begun = {Integer.MIN_VALUE};
        boolean[] over = new boolean[1];
        int longest = streak.moves().stream().mapToInt(BossMove::getDuration).sum() + 90;
        for (int i = 2; i <= longest; i++) {
            arena.after(i, () -> {
                if (over[0]) {
                    return;
                }
                boolean isNew = hrolf.getMove() != null && hrolf.getMoveStart() != begun[0] && !(hrolf.getMove() == HrolfMoves.STORM && !done.isEmpty() && done.get(done.size() - 1) == HrolfMoves.STORM);
                if (isNew) {
                    begun[0] = hrolf.getMoveStart();
                    done.add(hrolf.getMove());
                    after.add(lost(husk));
                }
                if (hrolf.getMove() == null && done.size() >= streak.moves().size() || done.size() > streak.moves().size()) {
                    over[0] = true;
                    after.add(lost(husk));
                    arena.expect(done.subList(0, streak.moves().size()).equals(streak.moves()), "instead of " + streak.moves() + " he did " + done);
                    for (int j = 0; j < streak.moves().size(); j++) {
                        BossMove move = streak.moves().get(j);
                        arena.expect(move == HrolfMoves.LEAP_BACK || after.get(j + 1) > after.get(j) + 5.0D, "in " + streak.moves() + " his " + move + " found nobody: " + after);
                    }
                    hrolf.discard();
                    husk.discard();
                    arena.after(2, then);
                }
            });
        }
        arena.after(longest + 1, () -> arena.expect(over[0], "of " + streak.moves() + " he only did " + done));
    }

    /**
     * WHAT: In a long fight he waits between two attacks, never does the same one three times in a row, and uses many of them. After his wrath he waits half as long.
     * WHY: KH-14, KH-1, MB-3.
     * HOW: He fights a husk that is moved to and fro, for a minute and a half before his wrath and as long after it. Every attack is written down. The same one may only come three times in a row
     * after three seconds in which nothing else has fitted, and he has to use at least five different ones each time. The storm may come at most once in 30 seconds and the poison slam once in 25.
     * Between two attacks that are no streak he has to wait at least 0.8 seconds, and after his wrath sometimes less than that, but at least 0.4.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 4200)
    public static void hrolf_neverRepeatsHimself(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        fights(arena, false, () -> fights(arena, true, arena::succeed));
    }

    private static void fights(Arena arena, boolean late, Runnable then) {
        Hrolf hrolf = arena.spawn(DREntityTypes.HROLF.get(), 0, 0, HERE);
        CompoundTag tag = hrolf.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putInt("Phase", late ? Hrolf.LATE : 0);
        hrolf.load(tag);
        hrolf.targetSelector.removeAllGoals();
        Husk enemy = rooted(arena, 0, 0);
        enemy.setSilent(true);
        hrolf.setTarget(enemy);
        List<BossMove> done = new ArrayList<>();
        List<Integer> times = new ArrayList<>();
        List<Integer> pauses = new ArrayList<>();
        int[] begun = {Integer.MIN_VALUE};
        int lasts = 1900;
        for (int i = 1; i < lasts; i++) {
            int tick = i;
            arena.after(i, () -> {
                enemy.setHealth(1000.0F);
                enemy.setPos(arena.at(9.0D * Math.sin(tick / 90.0D), 0, 12.0D * Math.sin(tick / 57.0D)));
                BossMove move = hrolf.getMove();
                boolean goesOn = move == HrolfMoves.STORM && !done.isEmpty() && done.get(done.size() - 1) == move && tick - times.get(times.size() - 1) < 250;
                if (move != null && hrolf.getMoveStart() != begun[0] && !goesOn) {
                    BossStreak streak = hrolf.getStreak().get();
                    if (!done.isEmpty() && done.get(done.size() - 1) != HrolfMoves.STORM && (streak == null || streak.first() == move)) {
                        pauses.add(tick - times.get(times.size() - 1) - done.get(done.size() - 1).getFreeFrom());
                    }
                    begun[0] = hrolf.getMoveStart();
                    done.add(move);
                    times.add(tick);
                }
            });
        }
        arena.after(lasts, () -> {
            for (int i = 0; i < done.size(); i++) {
                BossMove move = done.get(i);
                boolean isThird = i >= 2 && done.get(i - 1).getName().equals(move.getName()) && done.get(i - 2).getName().equals(move.getName());
                arena.expect(!isThird || times.get(i) - times.get(i - 1) - move.getDuration() > 55, "he did " + move + " three times in a row: " + done);
                for (int j = i + 1; j < done.size(); j++) {
                    int least = move == HrolfMoves.STORM ? 600 : move == HrolfMoves.POISON_SLAM ? 500 : move == HrolfMoves.BIFROST ? 800 : 0;
                    arena.expect(done.get(j) != move || times.get(j) - times.get(i) >= least, move + " came again after " + (times.get(j) - times.get(i)) + " ticks");
                }
            }
            int shortest = pauses.stream().mapToInt(Integer::intValue).min().orElse(0);
            arena.expect(late ? shortest >= 7 && shortest < 15 : shortest >= 15, "the shortest pause between two attacks was " + shortest + " ticks: " + pauses);
            arena.expect(done.stream().distinct().count() >= 5, "in a minute and a half he only did " + done);
            arena.expect(late || !done.contains(HrolfMoves.BIFROST), "he drew the light of the Bifrost before his wrath");
            arena.expect(done.size() >= 14, "in a minute and a half he only attacked " + done.size() + " times: " + done);
            hrolf.discard();
            enemy.discard();
            arena.after(2, then);
        });
    }

    /**
     * WHAT: He dies with his own movement: he lies there and dissolves, is gone after it, and leaves steel and experience.
     * WHY: KH-17, MB-8.
     * HOW: A player kills one who has his wrath behind him. For all of his death he has to be there, then gone, with things on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 250)
    public static void hrolfDeath_takesItsTime(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Hrolf hrolf = late(arena, 0, 0);
        TestPlayer player = strong(arena, "Killer", 0, 3);
        hrolf.hurt(DamageSource.playerAttack(player), 100000.0F);
        int lasts = hrolf.getDeathTime();
        arena.after(lasts - 3, () -> arena.expect(!hrolf.isRemoved() && hrolf.isDoing(BossMove.DEATH), "he was gone before his death was over"));
        arena.after(lasts + 3, () -> {
            arena.expect(hrolf.isRemoved(), "he is still there after his death");
            arena.expect(arena.itemsOnGround(DRItems.SVARTALFHEIM_STEEL_INGOT.get()) >= 4, "he left no steel");
            int experience = player.totalExperience + arena.find(ExperienceOrb.class).stream().mapToInt(ExperienceOrb::getValue).sum();
            arena.expect(experience >= 1500, "he left only " + experience + " experience");
            arena.succeed();
        });
    }
}
