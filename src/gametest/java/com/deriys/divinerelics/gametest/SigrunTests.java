package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunMoves;
import com.deriys.divinerelics.boss.sigrun.SigrunSettings;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossWarning;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.gametest.support.RunicPlayer;
import com.deriys.divinerelics.progression.ProgressionSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static com.deriys.divinerelics.gametest.support.TestPlayer.lost;

/** Sigrun's attacks, her shield of wings and her fury. What she shares with King Hrolf is in {@link GreatBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class SigrunTests {
    private static final String BATCH = "sigrun";
    /** Her attacks with wings and scythe, and the damage of all their blows together. */
    private static final Map<BossMove, Double> DIRECT = new LinkedHashMap<>();

    /** What follows when she has got out of the way of somebody. */
    private static final List<BossMove> BREAKS_OUT_WITH = List.of(SigrunMoves.LUNGE, SigrunMoves.WING_SPEAR, SigrunMoves.FEATHERS);

    static {
        DIRECT.put(SigrunMoves.WING_COMBO, 2.0D * SigrunSettings.WING_BLOW_DAMAGE.get() + SigrunSettings.LAST_WING_BLOW_DAMAGE.get());
        DIRECT.put(SigrunMoves.WING_SPEAR, SigrunSettings.WING_SPEAR_DAMAGE.get());
        DIRECT.put(SigrunMoves.LUNGE, SigrunSettings.LUNGE_DAMAGE.get());
        DIRECT.put(SigrunMoves.SWOOP, SigrunSettings.SWOOP_DAMAGE.get());
        DIRECT.put(SigrunMoves.SCYTHE, 2.0D * SigrunSettings.SCYTHE_DAMAGE.get() + SigrunSettings.LAST_SCYTHE_DAMAGE.get());
    }

    /** She looks south, so her right is west. */
    private static Sigrun sigrun(Arena arena, double x, double z) {
        return MiniBossTests.still(arena, DREntityTypes.SIGRUN.get(), x, z);
    }

    private static Sigrun furious(Arena arena, double x, double z) {
        Sigrun sigrun = sigrun(arena, x, z);
        CompoundTag tag = sigrun.saveWithoutId(new CompoundTag());
        tag.putInt("Phase", 1);
        sigrun.load(tag);
        return sigrun;
    }

    private static TestPlayer strong(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        player.setHealth(1000.0F);
        player.look(180.0F, 0.0F);
        return player;
    }

    /** Between the middles of the two bodies. */
    private static double nearest(BossMove move) {
        return move.getNearest() + 0.75D;
    }

    private static double farthest(BossMove move) {
        return move.getFarthest() + 0.75D;
    }

    private static int last(BossMove move) {
        return move.getHit(move.getHits() - 1);
    }

    // ---------------------------------------------------------------- how she comes and goes

    /**
     * WHAT: She comes out of the sky behind the place where she is called and lands right there. Before she shoots out of the rift nobody can aim at her. Under a roof she comes from lower down and
     * never goes through a block.
     * WHY: SG-1, SG-2, MB-2.
     * HOW: One is called in the open, another one under a roof five blocks high. After 6 ticks the first has to be more than 6 blocks up and 5 behind, and cannot be picked; the other one below the roof. At 1.5
     * seconds both have to stand on their places, unhurt, and later both have to be introduced.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrun_comesOutOfTheSky(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = 4; x <= 14; x++) {
            for (int z = -14; z <= 8; z++) {
                arena.setBlock(x, 5, z, Blocks.STONE);
            }
        }
        Sigrun open = arena.passive(DREntityTypes.SIGRUN.get(), -9, 0, 0);
        Sigrun roofed = arena.passive(DREntityTypes.SIGRUN.get(), 9, 0, 0);
        arena.after(6, () -> {
            Vec3 rift = arena.relative(open.position());
            double behind = rift.subtract(-9, 0, 0).horizontalDistance();
            arena.expectNear(rift.y, 6.5D, 0.1D, "how high the rift is");
            arena.expectNear(behind, 5.5D, 0.1D, "how far behind the place where she lands the rift is");
            arena.expect(open.isHidden() && !open.isPickable(), "somebody can aim at her while she is still behind the sky");
            arena.expect(arena.relative(roofed.position()).y + roofed.getBbHeight() <= 5.01D, "under a roof five blocks high she is " + arena.relative(roofed.position()).y + " blocks up");
        });
        arena.everyTick(() -> arena.expect(arena.level().noCollision(roofed, roofed.getBoundingBox().deflate(0.05D)), "she is stuck in the roof at " + arena.relative(roofed.position())));
        arena.after(30, () -> {
            arena.expect(!open.isHidden() && open.isPickable(), "nobody can aim at her after she has landed");
            arena.expectNear(arena.relative(open.position()).distanceTo(new Vec3(-9, 0, 0)), 0.0D, 0.3D, "how far from the place where she was called she lands");
            arena.expectNear(arena.relative(roofed.position()).distanceTo(new Vec3(9, 0, 0)), 0.0D, 0.3D, "how far from her place she lands under a roof");
        });
        arena.after(SigrunMoves.INTRO.getDuration() + 3, () -> {
            arena.expect(open.isIntroduced() && roofed.isIntroduced(), "she has not finished her introduction in time");
            arena.expectNear(open.getHealth(), 900.0D, 0.01D, "her health after she has come down");
            arena.expectNear(open.getArmorValue(), 22.0D, 0.01D, "her armor");
            arena.expectNear(open.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 10.0D, 0.01D, "her armor toughness");
            arena.succeed();
        });
    }

    /**
     * WHAT: When she dies she falls, and is gone after 7.2 seconds. She leaves both kinds of steel, Hacksilver and 2000 experience to the player who killed her.
     * WHY: SG-20, MB-8.
     * HOW: A player kills one. She has to be there for 140 ticks and gone after 150, and the three metals have to lie there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 260)
    public static void sigrunDeath_leavesSteel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = strong(arena, "Victor", 0, 3);
        Sigrun sigrun = sigrun(arena, 0, 0);
        arena.expect(sigrun.getExperienceReward() == 2000, "she is worth " + sigrun.getExperienceReward() + " experience");
        sigrun.hurt(DamageSource.playerAttack(player), 100000.0F);
        arena.after(140, () -> arena.expect(!sigrun.isRemoved() && sigrun.isDoing(BossMove.DEATH), "she is gone too soon"));
        arena.after(150, () -> {
            arena.expect(sigrun.isRemoved(), "she still lies there");
            for (var item : List.of(DRItems.SVARTALFHEIM_STEEL_INGOT.get(), DRItems.HACKSILVER_INGOT.get(), DRItems.ASGARDIAN_STEEL_INGOT.get())) {
                arena.expect(arena.itemsOnGround(item) + player.getInventory().countItem(item) > 0, "she left no " + item);
            }
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- wings and scythe

    /**
     * WHAT: Her blows with wings and scythe meet whoever she flies to, however far away they stand, every blow once.
     * WHY: SG-3, SG-4, SG-6, SG-12, GB-1, GB-4.
     * HOW: Each of these five attacks is done at three husks: as near as she uses it, as far as she does, and in the middle. Each has to lose exactly the damage of all blows.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 700)
    public static void sigrunBlows_meetNearAndFar(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        nearAndFar(arena, new ArrayList<>(DIRECT.keySet()), 0);
    }

    private static void nearAndFar(Arena arena, List<BossMove> moves, int number) {
        if (number >= moves.size()) {
            arena.succeed();
            return;
        }
        BossMove move = moves.get(number);
        for (int i = 0; i < 3; i++) {
            double far = nearest(move) + 0.02D + (farthest(move) - nearest(move) - 0.04D) * i / 2.0D;
            double x = -13 + 13 * i;
            Sigrun sigrun = sigrun(arena, x, -9);
            Husk husk = arena.dummy(x, 0, -9 + far, 1000);
            sigrun.begin(move, husk);
            arena.after(last(move) + 6, () -> {
                arena.expectNear(lost(husk), DIRECT.get(move), 0.1D, "damage of her " + move + " to a husk that stood " + far + " blocks away");
                sigrun.discard();
                husk.discard();
            });
        }
        arena.after(last(move) + 12, () -> nearAndFar(arena, moves, number + 1));
    }

    /**
     * WHAT: Whoever keeps backing away from her is met all the same, as long as they stay within reach of the attack.
     * WHY: GB-1, GB-4.
     * HOW: A husk stands as near as she uses each attack, and is moved straight away from her until the first blow, so fast that it is just within reach then, but no faster than a player walks. It has to be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 400)
    public static void sigrunBlows_meetWhoeverWalksAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int number = 0;
        for (BossMove move : DIRECT.keySet()) {
            double x = -16 + 8 * number++;
            double far = nearest(move) + 0.2D;
            double pace = Math.min(4.3D / 20.0D, (farthest(move) - 0.3D - far) / move.getHit(0));
            Sigrun sigrun = sigrun(arena, x, -12);
            Husk husk = arena.dummy(x, 0, -12 + far, 1000);
            sigrun.begin(move, husk);
            for (int i = 1; i <= move.getHit(0) + 1; i++) {
                int tick = i;
                arena.after(i, () -> {
                    if (husk.getHealth() >= 1000.0F) {
                        husk.setPos(arena.at(x, 0, -12 + far + pace * tick));
                    }
                });
            }
            arena.after(move.getHit(0) + 4, () -> arena.expect(lost(husk) > 0.0D, "her " + move + " did not meet a husk that walked away from her"));
        }
        arena.after(50, arena::succeed);
    }

    /**
     * WHAT: Once she has decided where to fly she does not follow her enemy any more: whoever is not there meanwhile is not struck.
     * WHY: GB-2.
     * HOW: Husks stand in the way of each attack. As soon as she has decided where to fly and has turned there, two or three ticks before the blow, each is moved three blocks to her left. It must lose nothing
     * by that blow.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunBlows_canBeSidestepped(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int number = 0;
        for (BossMove move : DIRECT.keySet()) {
            double x = -17 + 8 * number++;
            double far = (nearest(move) + farthest(move)) / 2.0D;
            Sigrun sigrun = sigrun(arena, x, -12);
            Husk husk = arena.dummy(x, 0, -12 + far, 1000);
            sigrun.begin(move, husk);
            int hit = move.getHit(0);
            BossFlight flight = move.getFlights().get(0);
            int steps = Math.max(flight.lock(), flight.turnedAt()) + 1; // by then she has decided where to fly, and has turned there
            for (int i = 1; i <= hit + 2; i++) {
                int tick = i;
                arena.after(i, () -> husk.setPos(arena.at(tick < steps ? x : x + 3, 0, -12 + far)));
            }
            arena.after(hit + 3, () -> {
                arena.expectNear(lost(husk), 0.0D, 0.01D, "damage of her " + move + " to a husk that stepped aside in the last moment");
                sigrun.discard();
            });
        }
        arena.after(50, arena::succeed);
    }

    /**
     * WHAT: Whoever sprints and jumps aside in the last moment gets out of the way of the lunge, to both sides.
     * WHY: SG-4, GB-2.
     * HOW: She lunges at two husks 11 blocks away. As soon as she has decided where to fly, three ticks before the blow, one of them goes to the left and the other one to the right, 0.36 blocks a tick: so
     * fast is a player who sprints and jumps. Neither may lose anything.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sigrunLunge_isEscapedByALateJump(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove lunge = SigrunMoves.LUNGE;
        for (int side = -1; side <= 1; side += 2) {
            double x = 8 * side;
            double way = 0.36D * side;
            Husk husk = arena.dummy(x, 0, -1, 1000);
            sigrun(arena, x, -12).begin(lunge, husk);
            int decided = lunge.getFlights().get(0).lock();
            for (int i = 1; i <= lunge.getHit(0) + 4; i++) {
                int steps = Math.max(0, i - decided);
                arena.after(i, () -> husk.setPos(arena.at(x + way * steps, 0, -1)));
            }
            arena.after(lunge.getHit(0) + 5, () -> arena.expectNear(lost(husk), 0.0D, 0.01D, "damage of the lunge to a husk that jumped aside to x " + arena.relative(husk.position()).x));
        }
        arena.after(lunge.getHit(0) + 6, arena::succeed);
    }

    /**
     * WHAT: The last wing blow and the last stroke of the scythe throw along the way of the weapon, to her left; the spear and the lunge throw straight back.
     * WHY: SG-3, SG-4, SG-12, MB-5.
     * HOW: Each attack is done at a husk in front of her, and a second after its last blow one looks where it is.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunBlows_throwAlongTheWeapon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int number = 0;
        for (BossMove move : List.of(SigrunMoves.WING_COMBO, SigrunMoves.WING_SPEAR, SigrunMoves.LUNGE, SigrunMoves.SCYTHE)) {
            double x = -15 + 10 * number++;
            double z = -14 + (nearest(move) + farthest(move)) / 2.0D;
            Husk husk = arena.dummy(x, 0, z, 1000);
            sigrun(arena, x, -14).begin(move, husk);
            boolean aside = move == SigrunMoves.WING_COMBO || move == SigrunMoves.SCYTHE;
            double[] before = new double[1];
            arena.after(last(move) - 3, () -> before[0] = arena.relative(husk.position()).x);
            arena.after(last(move) + 20, () -> {
                double thrown = arena.relative(husk.position()).x - before[0];
                arena.expect(aside ? thrown > 0.6D : Math.abs(thrown) < 0.4D, "her " + move + " threw somebody " + thrown + " blocks to her left");
                arena.expect(arena.relative(husk.position()).z > z + 1.0D, "her " + move + " did not throw anybody back");
            });
        }
        arena.after(75, arena::succeed);
    }

    /**
     * WHAT: No attack goes through a wall.
     * WHY: MB-7, GB-1.
     * HOW: A long wall stands between five Sigruns and their husks. None may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunBlows_stopAtAWall(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -19; x <= 19; x++) {
            for (int y = 0; y <= 7; y++) {
                arena.setBlock(x, y, 0, Blocks.STONE);
            }
        }
        List<Husk> husks = new ArrayList<>();
        int number = 0;
        for (BossMove move : DIRECT.keySet()) {
            double x = -16 + 8 * number++;
            Husk husk = arena.dummy(x, 0, 1.3D, 1000);
            husks.add(husk);
            sigrun(arena, x, 1.3D - Math.max(3.0D, nearest(move) + 0.3D)).begin(move, husk);
        }
        arena.after(70, () -> {
            husks.forEach(husk -> arena.expectNear(lost(husk), 0.0D, 0.01D, "health lost behind a wall"));
            arena.succeed();
        });
    }

    /**
     * WHAT: A held-up shield stops her wing blows and the swoop and can be raised again at once. The spear, the lunge and the scythe are stopped as well, but break it: it cannot be used for a while.
     * WHY: SG-3, SG-4, SG-6, SG-12, GB-3.
     * HOW: Each attack is done at a player who holds up a shield towards her. The player must lose nothing by the first blow, and afterwards the shield has to rest after the three yellow ones and only after them.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunYellowBlows_breakAShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int number = 0;
        for (BossMove move : DIRECT.keySet()) {
            double x = -16 + 8 * number++;
            Sigrun sigrun = sigrun(arena, x, -10);
            TestPlayer player = strong(arena, "Shield " + move, x, -10 + (nearest(move) + farthest(move)) / 2.0D);
            player.hold(Items.SHIELD);
            player.rightClick();
            boolean yellow = move == SigrunMoves.WING_SPEAR || move == SigrunMoves.LUNGE || move == SigrunMoves.SCYTHE;
            arena.after(8, () -> {
                arena.expect(player.isBlocking(), "the player does not hold up the shield");
                sigrun.begin(move, player);
            });
            arena.after(8 + move.getHit(0) + 3, () -> {
                arena.expectNear(lost(player), 0.0D, 0.01D, "health lost behind a shield by her " + move);
                arena.expect(player.getCooldowns().isOnCooldown(Items.SHIELD) == yellow, "after her " + move + " the shield " + (yellow ? "can still" : "cannot") + " be used");
                if (move != SigrunMoves.WING_COMBO) {
                    sigrun.discard();
                }
            });
            arena.after(8 + last(move) + 4, () -> arena.expect(move != SigrunMoves.WING_COMBO || lost(player) < 0.01D, "a shield that is held up does not stop all three wing blows"));
        }
        arena.after(65, arena::succeed);
    }

    /**
     * WHAT: Every stroke of her scythe breaks a shield that is only held up, not only the first one.
     * WHY: SG-12, GB-6.
     * HOW: Three players, one for each stroke. They raise the Guardian Shield only for that one, too early for a parry, and are put back before her all the time. They may not lose anything by it,
     * and then the shield has to be on its cooldown.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 120)
    public static void sigrunScythe_breaksAShieldWithEveryStroke(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove move = SigrunMoves.SCYTHE;
        List<BossMove> yellow = SigrunMoves.ALL.stream().filter(some -> some.getWarnings().stream().anyMatch(ring -> ring.kind() == BossWarning.Kind.YELLOW)).toList();
        arena.expect(yellow.equals(List.of(SigrunMoves.WING_SPEAR, SigrunMoves.LUNGE, move)), "Set-up: the yellow attacks are " + yellow + ", are all of them tested?");
        for (int i = 0; i < move.getHits(); i++) {
            int blow = i;
            double x = -13 + 13 * i;
            Sigrun sigrun = sigrun(arena, x, -6);
            TestPlayer player = strong(arena, "Stroke " + blow, x, -6 + (nearest(move) + farthest(move)) / 2.0D);
            Vec3 stands = player.position();
            player.hold(DRItems.GUARDIAN_SHIELD.get());
            arena.after(8, () -> sigrun.begin(move, player));
            int hit = 8 + move.getHit(blow);
            int raises = blow == 0 ? 1 : 8 + move.getHit(blow - 1) + 2;
            for (int tick = 9; tick < hit; tick++) {
                arena.after(tick, () -> {
                    player.setPos(stands);
                    player.face(sigrun.getEyePosition());
                });
            }
            arena.after(raises, () -> {
                player.setHealth(1000.0F); // what the strokes before have done does not matter here
                player.rightClick();
            });
            arena.after(hit - 3, () -> arena.expect(!player.getCooldowns().isOnCooldown(DRItems.GUARDIAN_SHIELD.get()) && player.isUsingItem(), "the shield is not up before stroke " + blow));
            arena.after(hit + 3, () -> {
                arena.expectNear(lost(player), 0.0D, 0.01D, "health lost behind the shield by stroke " + blow);
                arena.expect(player.getCooldowns().isOnCooldown(DRItems.GUARDIAN_SHIELD.get()), "stroke " + blow + " did not break the shield");
                sigrun.discard();
            });
        }
        arena.after(80, arena::succeed);
    }

    /**
     * WHAT: Whoever parries her first two wing blows is safe from them, and she goes on. The parry of the third one brings her down, although it follows on the second after a quarter of a second.
     * WHY: SG-3, MB-20.
     * HOW: A player raises the Guardian Shield just before each of the first two, and right after the second parry once more, as if they held the button down. They may not lose anything, and only after
     * the third blow she has to stagger.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sigrunWingBlows_yieldOnlyAtTheLast(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove move = SigrunMoves.WING_COMBO;
        Sigrun sigrun = sigrun(arena, 0, -6);
        TestPlayer player = strong(arena, "Parries", 0, -6 + (nearest(move) + farthest(move)) / 2.0D);
        Vec3 stands = player.position();
        player.hold(DRItems.GUARDIAN_SHIELD.get());
        arena.everyTick(() -> {
            player.setPos(stands);
            player.face(sigrun.getEyePosition());
            if (arena.time() >= move.getHit(1) - 5 && !player.isUsingItem() && sigrun.getMove() == move) {
                player.rightClick();
            }
        });
        sigrun.begin(move, player);
        arena.after(move.getHit(0) - 5, player::rightClick);
        for (int blow : new int[]{0, 1}) {
            arena.after(move.getHit(blow) + 2, () -> arena.expect(sigrun.getMove() == move && sigrun.getHealth() < sigrun.getMaxHealth(), "after the parry of blow " + blow + " she does " + sigrun.getMove() + " with " + sigrun.getHealth() + " health"));
        }
        arena.after(move.getHit(2) + 3, () -> {
            arena.expect(sigrun.isDoing(BossMove.STAGGER), "after the parry of her last blow she does " + sigrun.getMove());
            arena.expectNear(lost(player), 0.0D, 0.01D, "health lost by the player who parried all three");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever crouches is under the swoop.
     * WHY: SG-6.
     * HOW: She swoops at two players side by side in different lanes. The one who crouches must lose nothing, the other one 12.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sigrunSwoop_goesOverWhoeverCrouches(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer stands = strong(arena, "Stands", -8, 0);
        TestPlayer crouches = strong(arena, "Crouches", 8, 0);
        arena.everyTick(() -> {
            crouches.setShiftKeyDown(true);
            crouches.setPose(Pose.CROUCHING);
        });
        arena.after(3, () -> {
            sigrun(arena, -8, -5).begin(SigrunMoves.SWOOP, stands);
            sigrun(arena, 8, -5).begin(SigrunMoves.SWOOP, crouches);
        });
        arena.after(3 + SigrunMoves.SWOOP.getHit(0) + 5, () -> {
            arena.expectNear(lost(stands), SigrunSettings.SWOOP_DAMAGE.get(), 0.5D, "damage of the swoop to a player who stands");
            arena.expectNear(lost(crouches), 0.0D, 0.01D, "damage of the swoop to a player who crouches");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever stands right beside her is taken along by her swoop as well, unless they crouch.
     * WHY: SG-6.
     * HOW: Two husks touch her, one in front and one half behind her, and a player crouches right in front of another Sigrun. The husks have to be hurt, the player not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sigrunSwoop_takesAlongWhoeverIsClose(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer crouches = strong(arena, "Crouches", 10, -4.1D);
        arena.everyTick(() -> {
            crouches.setShiftKeyDown(true);
            crouches.setPose(Pose.CROUCHING);
        });
        List<Husk> husks = List.of(arena.dummy(-10, 0, -4.2D, 200), arena.dummy(0.6D, 0, -5.6D, 200));
        arena.after(3, () -> {
            sigrun(arena, -10, -5).begin(SigrunMoves.SWOOP, husks.get(0));
            sigrun(arena, 0, -5).begin(SigrunMoves.SWOOP, husks.get(1));
            sigrun(arena, 10, -5).begin(SigrunMoves.SWOOP, crouches);
        });
        arena.after(3 + SigrunMoves.SWOOP.getHit(0) + 5, () -> {
            for (Husk husk : husks) {
                arena.expectNear(200.0D - husk.getHealth(), SigrunSettings.SWOOP_DAMAGE.get(), 0.1D, "damage of the swoop to somebody right beside her");
            }
            arena.expectNear(lost(crouches), 0.0D, 0.01D, "damage of the swoop to a player who crouches right before her");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- out of the air

    /**
     * WHAT: Her plunge hurts whoever she lands on, and everybody else in the red ring less, through every shield. Whoever has left the ring in time is not hurt, and three plunges each come down
     * where their enemy is then.
     * WHY: SG-5, GB-3.
     * HOW: She plunges at a player who holds up a shield, and a husk stands two blocks beside them. Another Sigrun plunges at a husk that is moved four blocks away as soon as the ring stays. A third one
     * plunges three times at a husk that is put to another place after every landing: it has to lose 20 each time.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunPlunge_strikesTheRedRing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove plunge = SigrunMoves.PLUNGE;
        TestPlayer below = strong(arena, "Below", -12, -4);
        below.hold(Items.SHIELD);
        below.rightClick();
        Husk beside = arena.dummy(-10, 0, -4, 1000);
        sigrun(arena, -12, -10).begin(plunge, below);
        Husk leaves = arena.dummy(4, 0, -4, 1000);
        sigrun(arena, 4, -10).begin(plunge, leaves);
        BossMark mark = plunge.getMarks().get(0);
        arena.after(mark.locked() + 2, () -> leaves.setPos(arena.at(4, 0, 0)));
        Husk endures = arena.dummy(13, 0, 4, 1000);
        furious(arena, 13, 0).begin(SigrunMoves.PLUNGE_THRICE, endures);
        for (int i = 1; i <= last(SigrunMoves.PLUNGE_THRICE) + 3; i++) {
            int landed = i <= plunge.getHit(0) + 2 ? 0 : i <= SigrunMoves.PLUNGE_THRICE.getHit(1) + 2 ? 1 : 2;
            arena.after(i, () -> endures.setPos(arena.at(13, 0, 4 - 5 * landed)));
        }
        arena.after(plunge.getHit(0) + 3, () -> {
            arena.expectNear(lost(below), SigrunSettings.PLUNGE_DAMAGE.get(), 0.1D, "damage to whoever she lands on");
            arena.expectNear(lost(beside), SigrunSettings.PLUNGE_AROUND_DAMAGE.get(), 0.1D, "damage two blocks beside");
            arena.expectNear(lost(leaves), 0.0D, 0.01D, "damage to whoever has left the ring");
        });
        arena.after(last(SigrunMoves.PLUNGE_THRICE) + 3, () -> {
            arena.expectNear(lost(endures), 3.0D * SigrunSettings.PLUNGE_DAMAGE.get(), 0.1D, "damage of three plunges to somebody who was somewhere else every time, but did not run from the ring");
            arena.succeed();
        });
    }

    /**
     * WHAT: Three lashes of feathers hurt, and with each of them one sees less, with the third nothing more. It lasts for two seconds after the last one. A shield and a wall stop them.
     * WHY: SG-7, MB-7.
     * HOW: She throws them at a husk, at a player behind a shield, and at a husk behind a wall that is only a little higher than it, so that she sees it from the air. The players'
     * games have to be told that the first one is a step blinder after each lash, and only after the third it may have the effect of blindness.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void sigrunFeathers_blindStepByStep(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove feathers = SigrunMoves.FEATHERS;
        Sigrun sigrun = sigrun(arena, -10, -9);
        Husk open = arena.dummy(-10, 0, 0, 1000);
        TestPlayer shielded = strong(arena, "Shielded", 0, 0);
        shielded.hold(Items.SHIELD);
        shielded.rightClick();
        Husk hidden = arena.dummy(10, 0, 0, 1000);
        for (int x = 7; x <= 13; x++) {
            for (int y = 0; y <= 2; y++) {
                arena.setBlock(x, y, -2, Blocks.STONE);
            }
        }
        arena.after(8, () -> {
            sigrun.begin(feathers, open);
            sigrun(arena, 0, -9).begin(feathers, shielded);
            sigrun(arena, 10, -9).begin(feathers, hidden);
        });
        for (int i = 0; i < 3; i++) {
            int lash = i;
            arena.after(8 + feathers.getHit(i) + 2, () -> {
                List<Sigrun.Blinded> told = sigrun.getBlinded();
                arena.expect(told.size() == 1 && told.get(0).whom() == open.getId() && told.get(0).step() == lash + 1, "after lash " + lash + " the players' games are told " + told);
                arena.expect(open.hasEffect(MobEffects.BLINDNESS) == (lash == 2), "after lash " + lash + " it is " + (lash == 2 ? "not blind" : "blind already"));
            });
        }
        arena.after(8 + feathers.getHit(0) + 2, () -> {
            arena.expectNear(lost(open), SigrunSettings.FEATHERS_DAMAGE.get(), 0.1D, "damage of the first lash");
        });
        arena.after(8 + last(feathers) + 3, () -> {
            arena.expectNear(lost(open), 3.0D * SigrunSettings.FEATHERS_DAMAGE.get(), 0.1D, "damage of all three lashes");
            arena.expect(open.getEffect(MobEffects.BLINDNESS).getDuration() <= 40, "they are blind for " + open.getEffect(MobEffects.BLINDNESS).getDuration() + " ticks");
            arena.expectNear(lost(shielded), 0.0D, 0.01D, "health lost behind a shield");
            arena.expect(!shielded.hasEffect(MobEffects.BLINDNESS), "a shield does not keep the feathers off");
            arena.expectNear(lost(hidden), 0.0D, 0.01D, "health lost behind a wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: Five splinters of ice hurt and slow their victim down. They fly to where somebody walks to, and none goes through a body.
     * WHY: SG-9.
     * HOW: She shoots at a husk that walks across her way: at least four have to hit. Another one shoots at a husk with a second one right before it: only the first may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunIce_slowsAndMeetsWhoeverWalks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove ice = SigrunMoves.ICE;
        Husk walks = arena.dummy(-15, 0, 0, 1000);
        furious(arena, -8, -9).begin(ice, walks);
        for (int i = 1; i <= last(ice) + 1; i++) {
            int tick = i;
            arena.after(i, () -> walks.setPos(arena.at(-17 + 3.0D / 20.0D * tick, 0, 0)));
        }
        Husk first = arena.dummy(11, 0, -1.5D, 1000);
        Husk second = arena.dummy(11, 0, 0, 1000);
        furious(arena, 11, -10).begin(ice, second);
        TestPlayer shielded = strong(arena, "Shielded", 4, 0);
        shielded.hold(Items.SHIELD);
        shielded.rightClick();
        Husk hidden = arena.dummy(16, 0, 0, 1000);
        for (int x = 14; x <= 17; x++) {
            for (int y = 0; y <= 2; y++) {
                arena.setBlock(x, y, -2, Blocks.STONE);
            }
        }
        furious(arena, 4, -9).begin(ice, shielded);
        furious(arena, 16, -9).begin(ice, hidden);
        arena.after(last(ice) + 4, () -> {
            arena.expect(lost(walks) >= 4.0D * SigrunSettings.ICE_DAMAGE.get(), "only " + lost(walks) + " damage to a husk that walked on");
            arena.expect(walks.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "her ice does not slow anybody down");
            arena.expectNear(lost(first), 5.0D * SigrunSettings.ICE_DAMAGE.get(), 0.1D, "damage to whoever stands in the way");
            arena.expectNear(lost(second), 0.0D, 0.01D, "damage to whoever stands behind somebody else");
            arena.expect(lost(shielded) < 0.01D && !shielded.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "her ice goes through a shield, or slows whoever holds it up");
            arena.expectNear(lost(hidden), 0.0D, 0.01D, "damage behind a wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: Two pillars of fire come down on marked places. Whoever has left them is not hurt; whoever stays is hurt twice and burnt by the ground, also on lower ground than hers.
     * WHY: SG-8, GB-3.
     * HOW: One husk stays, on ground a block lower than hers, another one is moved away four blocks as soon as each place is fixed. A player behind a shield stays as well and must be hurt. Much later a third
     * husk is put where the first pillar came down: by then nothing burns any more.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 250)
    public static void sigrunPillars_comeDownOnMarkedPlaces(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove pillars = SigrunMoves.PILLARS;
        for (int x = -12; x <= -6; x++) { // she stands higher
            for (int z = -11; z <= -5; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        TestPlayer shielded = strong(arena, "Shielded", -1, 4);
        shielded.hold(Items.SHIELD);
        shielded.rightClick();
        furious(arena, -1, -4).begin(pillars, shielded);
        Husk stays = arena.dummy(-9, 0, 0, 1000);
        Husk leaves = arena.dummy(6, 0, 0, 1000);
        stays.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        Sigrun sigrun = furious(arena, -9, -8);
        sigrun.setPos(arena.at(-9, 1, -8));
        sigrun.begin(pillars, stays);
        furious(arena, 6, -8).begin(pillars, leaves);
        arena.after(SigrunMoves.PILLAR_MARKS.get(0).locked() + 2, () -> leaves.setPos(arena.at(10, 0, 0)));
        arena.after(SigrunMoves.PILLAR_MARKS.get(1).locked() + 2, () -> leaves.setPos(arena.at(14, 0, 0)));
        Vec3[] place = new Vec3[1];
        arena.after(pillars.getHit(0) + 3, () -> {
            place[0] = sigrun.getAim(0);
            arena.expectNear(lost(stays), SigrunSettings.PILLAR_DAMAGE.get(), 0.1D, "damage of the first pillar");
            arena.expectNear(lost(shielded), SigrunSettings.PILLAR_DAMAGE.get(), 0.1D, "damage of the first pillar behind a shield");
        });
        arena.after(last(pillars) + 25, () -> {
            double both = 2.0D * SigrunSettings.PILLAR_DAMAGE.get();
            arena.expect(lost(stays) > both + 2.0D && lost(stays) < both + 8.0D * SigrunSettings.PILLAR_GROUND_DAMAGE.get(), "the pillars and the ground did " + lost(stays) + " damage");
            arena.expect(stays.isOnFire(), "the ground does not set anybody on fire");
            arena.expectNear(lost(leaves), 0.0D, 0.01D, "damage to whoever has left both places in time");
        });
        arena.after(last(pillars) + 70, () -> {
            Husk later = arena.dummy(arena.relative(place[0]).x, 0, arena.relative(place[0]).z, 1000);
            arena.after(25, () -> {
                arena.expectNear(lost(later), 0.0D, 0.01D, "damage of ground that should not burn any more");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The light of her hammer strikes the ground before her. A ring runs out from there and hurts when it arrives, but not to whoever jumps over it or was struck by the light already.
     * WHY: SG-10.
     * HOW: One husk stands where the light strikes, one six blocks and one twelve blocks from there, and a fourth one is held a block above the ground. The one six blocks away must be unhurt a quarter of a second
     * after the strike and hurt after three quarters.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunHammer_sendsOutARing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BossMove hammer = SigrunMoves.HAMMER;
        Husk struck = arena.dummy(0, 0, -6, 1000);
        Husk near = arena.dummy(-6, 0, -6, 1000);
        Husk far = arena.dummy(0, 0, 6, 1000);
        Husk jumps = arena.dummy(6, 1, -6, 1000);
        jumps.setNoGravity(true);
        furious(arena, 0, -8).begin(hammer, struck);
        arena.after(hammer.getHit(0) + 5, () -> {
            arena.expectNear(lost(struck), SigrunSettings.HAMMER_DAMAGE.get(), 0.1D, "damage where the light strikes");
            arena.expectNear(lost(near), 0.0D, 0.01D, "damage before the ring has arrived");
        });
        arena.after(hammer.getHit(0) + 14, () -> {
            arena.expectNear(lost(near), SigrunSettings.HAMMER_RING_DAMAGE.get(), 0.1D, "damage of the ring");
            arena.expectNear(lost(far), 0.0D, 0.01D, "damage twelve blocks away before the ring has arrived");
        });
        arena.after(hammer.getHit(0) + 25, () -> {
            arena.expectNear(lost(far), SigrunSettings.HAMMER_RING_DAMAGE.get(), 0.1D, "damage of the ring twelve blocks away");
            arena.expectNear(lost(jumps), 0.0D, 0.01D, "damage to whoever is above the ring");
            arena.expectNear(lost(struck), SigrunSettings.HAMMER_DAMAGE.get(), 0.1D, "damage to whoever was struck by the light, after the ring has gone out from under them");
            arena.succeed();
        });
    }

    /**
     * WHAT: Her blinding light blinds whoever looks at her for four seconds, also through a shield, on lower ground and right after another blow, and nobody who has turned away, stands behind a wall or too far away.
     * WHY: SG-11, MB-7.
     * HOW: Six players look at her: one of them has just been hurt by something else, one holds up a shield, one stands two blocks lower, one looks the other way, one stands behind a wall and one 18 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void sigrunLight_blindsWhoeverLooks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -8; x <= 8; x++) { // she and some of them stand two blocks higher than the others
            for (int z = -9; z <= 6; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
                arena.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        for (int y = 2; y <= 7; y++) {
            for (int z = -8; z <= 0; z++) {
                arena.setBlock(6, y, z, Blocks.STONE);
            }
        }
        Sigrun sigrun = furious(arena, 0, -4);
        sigrun.setPos(arena.at(0, 2, -4));
        TestPlayer looks = seer(arena, sigrun, "Looks", 0, 2, 4);
        TestPlayer shielded = seer(arena, sigrun, "Behind a shield", 3, 2, 3);
        TestPlayer lower = seer(arena, sigrun, "Two blocks lower", -2, 0, 9);
        TestPlayer away = seer(arena, sigrun, "Turned away", -3, 2, 3);
        TestPlayer walled = seer(arena, sigrun, "Behind a wall", 8, 2, -4);
        TestPlayer far = seer(arena, sigrun, "Too far away", 0, 0, 15);
        shielded.hold(Items.SHIELD);
        shielded.rightClick();
        away.look(0.0F, 0.0F);
        for (TestPlayer player : List.of(looks, shielded, lower)) { // all three are in the fight already
            sigrun.getFighters().fights(player.getUUID(), arena.level().getGameTime());
        }
        double harder = 1.0D + 2.0D * ProgressionSettings.TOGETHER_DAMAGE.get(); // for two more than one (WR-27)
        sigrun.begin(SigrunMoves.FLASH, looks);
        arena.after(SigrunMoves.FLASH.getHit(0) - 3, () -> looks.hurt(DamageSource.GENERIC, 5.0F));
        arena.after(SigrunMoves.FLASH.getHit(0) + 3, () -> {
            for (TestPlayer player : List.of(looks, shielded, lower)) {
                arena.expect(player.hasEffect(MobEffects.BLINDNESS) && player.getEffect(MobEffects.BLINDNESS).getDuration() > 70, player.getScoreboardName() + " still sees");
                arena.expectNear(lost(player), harder * SigrunSettings.FLASH_DAMAGE.get() + (player == looks ? 5.0D : 0.0D), 0.1D, "health lost by " + player.getScoreboardName());
            }
            for (TestPlayer player : List.of(away, walled, far)) {
                arena.expect(!player.hasEffect(MobEffects.BLINDNESS) && lost(player) < 0.01D, "the light blinds " + player.getScoreboardName());
            }
            arena.expect(sigrun.getBlinded().size() == 3, "the players' games are told about " + sigrun.getBlinded());
            arena.succeed();
        });
    }

    /** A player who stands somewhere and looks at her. */
    private static TestPlayer seer(Arena arena, Sigrun sigrun, String name, double x, double y, double z) {
        TestPlayer player = strong(arena, name, x, z);
        player.setPos(arena.at(x, y, z));
        player.face(sigrun.getEyePosition());
        return player;
    }

    // ---------------------------------------------------------------- her shield of wings

    /**
     * WHAT: Three blows in a row make her close her wings before her. Then nothing gets through from the front, but everything from behind, and at the end they burst open.
     * WHY: SG-13.
     * HOW: A player strikes her three times, 11 ticks apart, from as far away as a sword reaches, which pushes her back a little. She has to close her wings; a blow and a thrown axe from the front must not hurt her, and what the Motosignir does besides
     * must not push or stun her; a blow from behind has to hurt her. When the wings open, the player in
     * front loses 6 and is thrown back, the one behind her loses nothing.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunShield_closesAfterThreeBlows(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer front = strong(arena, "Front", 0, 3);
        TestPlayer behind = strong(arena, "Behind", 0, -2);
        Sigrun sigrun = sigrun(arena, 0, 0);
        sigrun.setTarget(front);
        for (int i = 0; i < 3; i++) {
            arena.after(1 + 11 * i, () -> sigrun.hurt(DamageSource.playerAttack(front), 5.0F));
        }
        arena.after(12, () -> arena.expect(sigrun.getMove() == null, "she closes her wings after two blows already"));
        arena.after(26, () -> arena.expect(sigrun.getMove() == SigrunMoves.GUARD, "after three blows she does " + sigrun.getMove()));
        arena.after(45, () -> {
            float health = sigrun.getHealth();
            sigrun.hurt(DamageSource.playerAttack(front), 5.0F);
            sigrun.hurt(new IndirectEntityDamageSource("thrown", new ThrownLeviathanAxe(DREntityTypes.THROWN_LEVIATHAN.get(), arena.level()) {
                @Override
                public Vec3 position() {
                    return front.position();
                }
            }, front), 20.0F);
            arena.expectNear(sigrun.getHealth(), health, 0.01D, "her health after two blows against her closed wings");
            arena.expect(sigrun.getStopped() == 2, "sparks for " + sigrun.getStopped() + " blows");
            Vec3 before = sigrun.getDeltaMovement();
            sigrun.knockback(2.0D, 0.0D, 1.0D);
            sigrun.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60));
            arena.expect(sigrun.getDeltaMovement().equals(before) && !sigrun.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a weapon that has not hurt her pushes or stuns her behind her closed wings");
            sigrun.hurt(DamageSource.playerAttack(behind), 5.0F);
            arena.expect(sigrun.getHealth() < health, "her closed wings also protect her back");
        });
        arena.when(() -> lost(front) > 0.0D, () -> {
            arena.expectNear(lost(front), (1.0D + ProgressionSettings.TOGETHER_DAMAGE.get()) * SigrunSettings.GUARD_DAMAGE.get(), 0.1D, "damage when the wings burst open, with two players in the fight (WR-27)");
            arena.expect(sigrun.getMove() == SigrunMoves.GUARD, "she did " + sigrun.getMove());
            arena.after(12, () -> {
                arena.expect(arena.relative(front.position()).z > 4.8D, "the burst threw them only to " + arena.relative(front.position()).z);
                arena.expectNear(lost(behind), 0.0D, 0.01D, "damage to whoever stands behind her");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: She closes her wings towards whoever strikes her, also when she is after somebody else.
     * WHY: SG-13.
     * HOW: Her enemy stands ten blocks before her, and another player strikes her three times from behind. As soon as her wings are closed one more blow of that one may not hurt her. At the end she has
     * to face them, and the burst has to hurt them and not her enemy.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void sigrunShield_closesTowardsWhoeverStrikes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer enemy = strong(arena, "Enemy", 0, 10);
        TestPlayer strikes = strong(arena, "Strikes", 0, -3);
        Sigrun sigrun = sigrun(arena, 0, 0);
        sigrun.setTarget(enemy);
        for (int i = 0; i < 3; i++) {
            arena.after(1 + 11 * i, () -> sigrun.hurt(DamageSource.playerAttack(strikes), 5.0F));
        }
        arena.when(() -> sigrun.getMove() == SigrunMoves.GUARD && sigrun.getMoveTick() == 8, () -> {
            float health = sigrun.getHealth();
            sigrun.invulnerableTime = 0;
            sigrun.hurt(DamageSource.playerAttack(strikes), 5.0F);
            arena.expectNear(sigrun.getHealth(), health, 0.01D, "her health when whoever has struck her from behind strikes her closed wings");
        });
        arena.when(() -> sigrun.getMove() == SigrunMoves.GUARD && sigrun.getMoveTick() == 42, () -> {
            Vec3 way = strikes.position().subtract(sigrun.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
            arena.expect(way.dot(sigrun.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize()) > 0.9D, "she does not face whoever has struck her");
            arena.after(8, () -> {
                arena.expectNear(lost(strikes), SigrunSettings.GUARD_DAMAGE.get(), 0.1D, "damage of the burst to whoever has struck her");
                arena.expectNear(lost(enemy), 0.0D, 0.01D, "damage of the burst to her enemy ten blocks away");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Her closed wings stop a light runic attack from the front, also what arrives long after it. From behind it hurts her, but she keeps her wings closed. A heavy one goes through them and brings her
     * down.
     * WHY: SG-13, MB-21.
     * HOW: Five of them close their wings before the blows of a player arrive: three bolts of Thunder's Drum from the front, the Helios Flare and its explosion from the front, the same from behind, and the
     * Nemean Crush from both sides. The first two may lose nothing and show the sparks of every blow. The third one has to be hurt and to go on, and the last two to be hurt and to lie there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunShield_yieldsOnlyToHeavyRunicAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = new int[1];
        strikeHerWings(arena, RunicAttack.THUNDERS_DRUM, -16, 4, 2, sigrun -> {
            arena.expectNear(sigrun.getHealth(), sigrun.getMaxHealth(), 0.01D, "her health after Thunder's Drum against her closed wings");
            arena.expect(sigrun.getStopped() == 3 && sigrun.getMove() == SigrunMoves.GUARD, "after three bolts " + sigrun.getStopped() + " have met her wings and she does " + sigrun.getMove());
            arena.expect(!sigrun.yieldsToRunes(false), "a light runic attack can open her closed wings");
            arena.after(6, () -> {
                arena.expect(sigrun.getMove() == SigrunMoves.GUARD && sigrun.yieldsToRunes(false), "after the wings have burst open no light runic attack can bring her down, she does " + sigrun.getMove());
                done[0]++;
            });
        });
        strikeHerWings(arena, RunicAttack.HELIOS_FLARE, -8, 4, 20, sigrun -> {
            arena.expectNear(sigrun.getHealth(), sigrun.getMaxHealth(), 0.01D, "her health after the Helios Flare against her closed wings");
            arena.expect(sigrun.getStopped() == 2 && sigrun.getMove() == SigrunMoves.GUARD, "after the flare and its explosion " + sigrun.getStopped() + " have met her wings and she does " + sigrun.getMove());
            done[0]++;
        });
        strikeHerWings(arena, RunicAttack.HELIOS_FLARE, 0, -4, 20, sigrun -> {
            arena.expect(sigrun.getHealth() < sigrun.getMaxHealth(), "her closed wings also stop a light runic attack from behind");
            arena.expect(sigrun.getMove() == SigrunMoves.GUARD, "struck by a light runic attack from behind she does " + sigrun.getMove());
            done[0]++;
        });
        for (int side : new int[]{1, -1}) {
            strikeHerWings(arena, RunicAttack.NEMEAN_CRUSH, 12 + 4 * side, 4 * side, 20, sigrun -> {
                String from = side > 0 ? "from the front" : "from behind";
                arena.expect(sigrun.getHealth() < sigrun.getMaxHealth(), "her closed wings stop a heavy runic attack " + from);
                arena.expect(sigrun.isDoing(BossMove.STAGGER), "struck by a heavy runic attack " + from + " she does " + sigrun.getMove());
                done[0]++;
            });
        }
        arena.when(() -> done[0] == 5, arena::succeed);
    }

    /** Somebody before her, or behind her if {@code z} is negative, uses a runic attack. When it is {@code closes} ticks old she closes her wings, and shortly before they burst open one looks at her. */
    private static void strikeHerWings(Arena arena, RunicAttack attack, double x, double z, int closes, Consumer<Sigrun> then) {
        Sigrun sigrun = sigrun(arena, x, 0);
        TestPlayer player = strong(arena, "Runes " + (int) x, x, z);
        player.look(z > 0.0D ? 180.0F : 0.0F, 0.0F);
        RunicPlayer runes = RunicPlayer.of(arena, player, attack);
        arena.after(10, () -> runes.perform(attack, () -> { }));
        arena.when(() -> runes.time() >= closes, () -> {
            sigrun.begin(SigrunMoves.GUARD, null);
            arena.after(43, () -> then.accept(sigrun));
        });
    }

    // ---------------------------------------------------------------- her fury

    /**
     * WHAT: At half of her health her fury comes, once: nothing gets at her until she bursts open, which hurts everybody within five blocks. Nothing stops that, neither a parry nor a
     * runic attack nor a thrown weapon. Then her second phase is on, also after her part of the world was loaded again.
     * WHY: SG-14, SG-15, MB-9, MB-22.
     * HOW: She loses a little more than half of her health and is struck again right afterwards, pushed and stunned as by the Motosignir, which must do nothing. Before the burst and after it she is parried
     * and struck by a runic attack, and then by a thrown axe while she still hangs in the air. She has to go on. A husk four blocks away has to lose 14, one seven blocks away nothing. Loaded
     * again she still has to be in her second phase and must not begin another fury when she is struck once more.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunFury_comesOnceAtHalfOfHerHealth(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = sigrun(arena, 0, 0);
        Husk near = arena.dummy(0, 0, 4, 1000);
        Husk far = arena.dummy(0, 0, -7, 1000);
        arena.after(2, () -> sigrun.hurt(DamageSource.OUT_OF_WORLD, 460.0F));
        arena.after(5, () -> {
            arena.expect(sigrun.getMove() == SigrunMoves.FURY && sigrun.getPhase() == 0, "with " + sigrun.getHealth() + " health she does " + sigrun.getMove());
            float health = sigrun.getHealth();
            sigrun.invulnerableTime = 0;
            sigrun.hurt(DamageSource.mobAttack(near), 50.0F);
            arena.expectNear(sigrun.getHealth(), health, 0.01D, "her health when she is struck while her wings close");
            Vec3 before = sigrun.getDeltaMovement();
            sigrun.knockback(2.0D, 0.0D, 1.0D);
            sigrun.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
            arena.expect(sigrun.getDeltaMovement().equals(before) && !sigrun.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the Motosignir pushes or stuns her while nothing gets at her");
        });
        for (int tick : new int[]{10, 3 + SigrunMoves.FURY.getHit(0) + 5}) {
            arena.after(tick, () -> {
                sigrun.whenParried();
                sigrun.whenStruckByRunes(new Object());
            });
        }
        arena.after(3 + SigrunMoves.FURY.getHit(0) + 6, () -> {
            arena.expect(sigrun.isAloft(), "she does not hang in the air any more after the burst, so the axe proves nothing");
            sigrun.invulnerableTime = 0;
            Entity axe = new ThrownLeviathanAxe(DREntityTypes.THROWN_LEVIATHAN.get(), arena.level());
            axe.onAddedToWorld();
            sigrun.hurt(new IndirectEntityDamageSource("thrown", axe, far), 10.0F);
        });
        arena.after(3 + SigrunMoves.FURY.getDuration() - 4, () -> arena.expect(sigrun.getMove() == SigrunMoves.FURY, "parried in the middle of her fury she does " + sigrun.getMove()));
        arena.after(3 + SigrunMoves.FURY.getHit(0) + 4, () -> {
            arena.expect(sigrun.getPhase() == 1, "her second phase has not begun with the burst");
            arena.expectNear(lost(near), SigrunSettings.FURY_DAMAGE.get(), 0.1D, "damage of the burst four blocks away");
            arena.expectNear(lost(far), 0.0D, 0.01D, "damage of the burst seven blocks away");
        });
        arena.after(3 + SigrunMoves.FURY.getHit(0) + 25, () -> arena.expectNear(arena.relative(near.position()).z, 9.0D, 1.3D, "how far from her the burst throws somebody who stood four blocks away"));
        arena.after(3 + SigrunMoves.FURY.getDuration() + 5, () -> {
            CompoundTag saved = new CompoundTag();
            sigrun.save(saved);
            sigrun.discard();
            Sigrun again = (Sigrun) EntityType.create(saved, arena.level()).orElseThrow();
            again.setUUID(UUID.randomUUID());
            arena.add(again);
            again.goalSelector.removeAllGoals();
            again.targetSelector.removeAllGoals();
            arena.expect(again.getPhase() == 1, "after loading she is in phase " + again.getPhase());
            again.hurt(DamageSource.OUT_OF_WORLD, 20.0F);
            arena.after(5, () -> {
                arena.expect(again.getMove() == null, "after loading she does " + again.getMove());
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When her fury begins in the middle of a blow, that blow strikes nobody twice, and her burst spares nobody whom it has struck.
     * WHY: GB-4, SG-14.
     * HOW: She swings her scythe at a husk. As soon as the blade has struck it, and while it still goes through it, her fury begins. The husk has to lose the damage of one stroke of the scythe, and then that of the burst.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 150)
    public static void sigrunFury_countsNoBlowTwice(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = sigrun(arena, 0, 0);
        Husk husk = arena.dummy(0, 0, 5, 1000);
        sigrun.begin(SigrunMoves.SCYTHE, husk);
        arena.when(() -> lost(husk) > 0.0D, () -> {
            arena.expect(sigrun.getMove() == SigrunMoves.SCYTHE && sigrun.getMoveTick() <= SigrunMoves.SCYTHE.getHit(0) + 1, "Set-up: the blade should still go through the husk, but it is tick " + sigrun.getMoveTick());
            sigrun.begin(SigrunMoves.FURY, null);
            arena.after(4, () -> arena.expectNear(lost(husk), SigrunSettings.SCYTHE_DAMAGE.get(), 0.1D, "damage of the scythe"));
            arena.after(SigrunMoves.FURY.getHit(0) + 4, () -> {
                arena.expectNear(lost(husk), SigrunSettings.SCYTHE_DAMAGE.get() + SigrunSettings.FURY_DAMAGE.get(), 0.1D, "damage of the scythe and the burst");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: If her fury is due while she is high in the air or lies on the ground, it comes as soon as she stands there again.
     * WHY: SG-14, MB-21.
     * HOW: One loses half of her health in the middle of a plunge: she has to finish it first. Another one loses it while she staggers: she has to get up first. Both have to begin their fury right after that.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrunFury_waitsUntilSheStands(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun flies = sigrun(arena, -8, -8);
        Sigrun lies = sigrun(arena, 8, 0);
        Husk husk = arena.dummy(-8, 0, -2, 1000);
        flies.begin(SigrunMoves.PLUNGE, husk);
        lies.stagger();
        arena.after(16, () -> {
            flies.hurt(DamageSource.OUT_OF_WORLD, 460.0F);
            lies.hurt(DamageSource.OUT_OF_WORLD, 460.0F);
        });
        arena.after(20, () -> {
            arena.expect(flies.getMove() == SigrunMoves.PLUNGE, "high in the air she begins " + flies.getMove());
            arena.expect(lies.getMove() == SigrunMoves.STAGGER, "while she lies there she begins " + lies.getMove());
        });
        arena.after(SigrunMoves.PLUNGE.getHit(0) + 4, () -> {
            arena.expect(lost(husk) >= SigrunSettings.PLUNGE_DAMAGE.get() - 0.1D, "her last plunge did not strike");
            arena.expect(flies.getMove() == SigrunMoves.FURY, "after she has landed she does " + flies.getMove());
        });
        arena.after(SigrunMoves.STAGGER.getDuration() + 3, () -> {
            arena.expect(lies.getMove() == SigrunMoves.FURY, "after she has got up she does " + lies.getMove());
            arena.succeed();
        });
    }

    /**
     * WHAT: What belongs to her second phase only comes then.
     * WHY: SG-15, SG-19.
     * HOW: One Sigrun of each phase fights an enemy that endures everything, for a minute each. The first one may do none of those attacks, the second one has to do at least three different ones.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1500)
    public static void sigrunFury_bringsNewAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<BossMove> calm = watch(arena, -10, 0);
        List<BossMove> angry = watch(arena, 10, 1);
        arena.after(1200, () -> {
            arena.expect(calm.stream().noneMatch(SigrunMoves.OF_HER_FURY::contains), "in her first phase she did " + calm);
            arena.expect(calm.stream().distinct().count() >= 4, "in a minute she only did " + calm);
            arena.expect(angry.stream().filter(SigrunMoves.OF_HER_FURY::contains).distinct().count() >= 3, "in her second phase she only did " + angry);
            arena.succeed();
        });
    }

    /**
     * WHAT: In her second phase her pauses between two attacks are half as long.
     * WHY: SG-15.
     * HOW: One Sigrun of each phase says 200 times how long she would rest now. That has to be 8 to 20 ticks in the first phase and 4 to 10 in the second one.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void sigrunFury_halvesHerPauses(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int phase = 0; phase < 2; phase++) {
            Resting sigrun = new Resting(arena.level());
            inPhase(sigrun, phase);
            int[] pauses = IntStream.range(0, 200).map(i -> sigrun.breathe()).sorted().toArray();
            int longest = phase == 0 ? 20 : 10;
            arena.expect(pauses[0] >= longest * 0.4D && pauses[199] <= longest && pauses[199] - pauses[0] >= longest * 0.3D, "in phase " + phase + " she rests " + pauses[0] + " to " + pauses[199] + " ticks");
        }
        arena.succeed();
    }

    /** One that says how long she rests. */
    private static final class Resting extends Sigrun {
        private Resting(Level level) {
            super(DREntityTypes.SIGRUN.get(), level);
        }

        @Override
        protected int breathe() {
            return super.breathe();
        }
    }

    private static void inPhase(Sigrun sigrun, int phase) {
        CompoundTag tag = sigrun.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putInt("Phase", phase);
        sigrun.load(tag);
    }

    private static List<BossMove> watch(Arena arena, double x, int phase) {
        Sigrun sigrun = arena.spawn(DREntityTypes.SIGRUN.get(), x, 0, -6);
        inPhase(sigrun, phase);
        sigrun.targetSelector.removeAllGoals();
        Husk enemy = arena.dummy(x, 0, 2, 100000);
        sigrun.setTarget(enemy);
        List<BossMove> done = new ArrayList<>();
        int[] begun = {sigrun.getMoveStart()};
        arena.everyTick(() -> {
            enemy.clearFire();
            if (arena.relative(enemy.position()).subtract(x, 0, 0).horizontalDistance() > 8.0D && enemy.isOnGround()) {
                enemy.setPos(arena.at(x, 0, arena.time() % 40 < 20 ? 7 : -3)); // back to its own half
            }
            if (sigrun.getMove() != null && sigrun.getMoveStart() != begun[0]) {
                begun[0] = sigrun.getMoveStart();
                done.add(sigrun.getMove());
            }
        });
        return done;
    }

    // ---------------------------------------------------------------- the rest

    /**
     * WHAT: Whoever hits her in the air with a thrown Leviathan Axe, Mjölnir or Draupnir Spear brings her down. On the ground that does not happen, and neither an arrow nor a spear that sticks in her and goes off does it.
     * WHY: SG-16.
     * HOW: Five of them hang in the air in their feathers and are struck by the axe, the hammer, the spear, an arrow and the explosion of a spear; a sixth one stands on the ground and is struck by the axe.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 100)
    public static void sigrun_isBroughtDownByAThrownWeapon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Entity axe = new ThrownLeviathanAxe(DREntityTypes.THROWN_LEVIATHAN.get(), arena.level());
        Entity hammer = new ThrownMjolnir(DREntityTypes.THROWN_MJOLNIR.get(), arena.level());
        Entity arrow = EntityType.ARROW.create(arena.level());
        Entity spear = new ThrownDraupnirSpear(DREntityTypes.THROWN_DRAUPNIR_SPEAR.get(), arena.level());
        Entity explosion = new ThrownDraupnirSpear(DREntityTypes.THROWN_DRAUPNIR_SPEAR.get(), arena.level()); // in whose name a spear that sticks somewhere goes off
        for (Entity thrown : List.of(axe, hammer, spear, arrow)) {
            thrown.onAddedToWorld(); // as if it flew
        }
        Entity[] weapons = {axe, hammer, spear, arrow, explosion, axe};
        for (int i = 0; i < weapons.length; i++) {
            Entity weapon = weapons[i];
            boolean aloft = i < 5;
            boolean falls = i < 3;
            Husk husk = arena.dummy(-15 + 6 * i, 0, 4, 1000);
            Sigrun sigrun = sigrun(arena, -15 + 6 * i, -6);
            sigrun.begin(aloft ? SigrunMoves.FEATHERS : SigrunMoves.WING_COMBO, husk);
            arena.after(18, () -> {
                arena.expect(sigrun.isAloft() == aloft, "she is not where this test needs her");
                sigrun.hurt(new IndirectEntityDamageSource("thrown", weapon, husk), 10.0F);
            });
            arena.after(20, () -> arena.expect(sigrun.isDoing(BossMove.STAGGER) == falls, "struck by " + weapon.getType() + (aloft ? " in the air" : " on the ground") + " she does " + sigrun.getMove()));
            arena.after(45, () -> arena.expectNear(arena.relative(sigrun.position()).y, 0.0D, 0.1D, "how high she is afterwards"));
        }
        arena.after(47, arena::succeed);
    }

    /**
     * WHAT: Whoever has just brought her down out of the air with a thrown weapon cannot do so again at once. The next one still hurts her.
     * WHY: SG-16, MB-23.
     * HOW: She throws her feathers and is struck by the axe. As soon as she is up again she does the same once more: she has to go on. A minute after that the axe brings her down again.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1600)
    public static void sigrun_isNotBroughtDownAgainAndAgain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = sigrun(arena, 0, -6);
        Husk husk = arena.dummy(0, 0, 4, 1000);
        Entity axe = new ThrownLeviathanAxe(DREntityTypes.THROWN_LEVIATHAN.get(), arena.level());
        axe.onAddedToWorld(); // as if it flew
        struckInTheAir(arena, sigrun, husk, axe, true, () -> arena.when(() -> !sigrun.isDoing(BossMove.STAGGER), () -> {
            struckInTheAir(arena, sigrun, husk, axe, false, () -> { });
            arena.after(20 * 61, () -> struckInTheAir(arena, sigrun, husk, axe, true, arena::succeed));
        }));
    }

    private static void struckInTheAir(Arena arena, Sigrun sigrun, Husk husk, Entity axe, boolean falls, Runnable then) {
        sigrun.begin(SigrunMoves.FEATHERS, husk);
        arena.after(18, () -> {
            float before = sigrun.getHealth();
            arena.expect(sigrun.isAloft(), "she is not where this test needs her");
            sigrun.invulnerableTime = 0;
            sigrun.hurt(new IndirectEntityDamageSource("thrown", axe, husk), 10.0F);
            arena.expect(sigrun.getHealth() < before, "the axe did not hurt her");
        });
        arena.after(20, () -> {
            arena.expect(sigrun.isDoing(BossMove.STAGGER) == falls, "struck by the axe in the air she does " + sigrun.getMove());
            then.run();
        });
    }

    /**
     * WHAT: She flies after somebody who is far away, much faster than she walks, and walks when they are near.
     * WHY: SG-17, MB-11.
     * HOW: Her enemy is 16 blocks away, behind her own back, and she may not attack. Within three seconds she has to be close to it. Near it she must not fly any more, and has to stop where her wings reach it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void sigrun_fliesAfterWhoeverIsFar(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = arena.spawn(DREntityTypes.SIGRUN.get(), 0, 0, -9);
        CompoundTag tag = sigrun.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        int[] pauses = new int[SigrunMoves.ALL.size()];
        java.util.Arrays.fill(pauses, 1000);
        tag.putIntArray("Pauses", pauses);
        sigrun.load(tag);
        sigrun.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 9, 1000);
        sigrun.setTarget(husk);
        arena.after(15, () -> arena.expect(sigrun.isFlying(), "she walks after somebody 18 blocks away"));
        arena.after(60, () -> {
            double left = sigrun.distanceBetweenBodies(husk);
            arena.expect(left < 4.5D, "after three seconds she is still " + left + " blocks away");
            arena.when(() -> sigrun.distanceBetweenBodies(husk) < 2.7D, () -> {
                arena.expect(!sigrun.isFlying(), "she still flies right beside her enemy");
                arena.after(40, () -> {
                    arena.expectNear(sigrun.distanceBetweenBodies(husk), 2.4D, 0.5D, "how far from her enemy she stops");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: After the scythe and after the third plunge she rests for a second, also when somebody strikes her or stands right in front of her.
     * WHY: SG-19.
     * HOW: Two of them do these two attacks at a husk that is held right in front of them afterwards, while a blow strikes them every eleven ticks. For a second they may not begin anything, but within three more
     * they have to.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void sigrun_restsAfterHerLongestAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] over = new int[1];
        int number = 0;
        for (BossMove move : List.of(SigrunMoves.SCYTHE, SigrunMoves.PLUNGE_THRICE)) {
            double x = -9 + 18 * number++;
            Sigrun sigrun = arena.spawn(DREntityTypes.SIGRUN.get(), x, 0, -6);
            MiniBossTests.introduced(sigrun);
            sigrun.targetSelector.removeAllGoals();
            Husk husk = arena.dummy(x, 0, -2, 100000);
            sigrun.setTarget(husk);
            int[] ended = {-1};
            boolean[] done = new boolean[1];
            arena.after(2, () -> sigrun.begin(move, husk));
            arena.everyTick(() -> {
                if (done[0] || arena.time() < 5) {
                    return;
                }
                if (ended[0] < 0) {
                    ended[0] = sigrun.getMove() == null ? arena.time() : -1;
                } else if (sigrun.getMove() == null) {
                    husk.setPos(sigrun.position().add(sigrun.forward().scale(1.4D)));
                    if (arena.time() % 11 == 0) {
                        sigrun.hurt(DamageSource.mobAttack(husk), 1.0F);
                    }
                    arena.expect(arena.time() - ended[0] < 80, "after her " + move + " she has done nothing for four seconds");
                } else {
                    arena.expect(arena.time() - ended[0] >= 18, "after her " + move + " she rested only " + (arena.time() - ended[0]) + " ticks");
                    done[0] = true;
                    over[0]++;
                }
            });
        }
        arena.when(() -> over[0] == 2, arena::succeed);
    }

    /**
     * WHAT: Nobody is safe right in front of her: she dodges back and attacks from there, or closes her wings.
     * WHY: SG-18.
     * HOW: Her enemy is held in place half a block in front of her wherever she goes, until she does something. That has to be the dodge or the shield of wings, within a second and a half, and four times in a row
     * something has to follow; at least one of the attacks has to be hers against somebody farther away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 1200)
    public static void sigrun_breaksAwayFromWhoeverStaysClose(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Sigrun sigrun = arena.spawn(DREntityTypes.SIGRUN.get(), 0, 0, 0);
        MiniBossTests.introduced(sigrun);
        sigrun.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 1.4D, 100000);
        sigrun.setTarget(husk);
        List<BossMove> done = new ArrayList<>();
        int[] waited = {0, Integer.MIN_VALUE};
        arena.everyTick(() -> {
            BossMove move = sigrun.getMove();
            if (move == null) {
                Vec3 there = arena.relative(sigrun.position().add(sigrun.forward().scale(1.4D)));
                husk.setPos(arena.at(Math.max(-12, Math.min(12, there.x)), 0, Math.max(-12, Math.min(12, there.z))));
                waited[0]++;
                arena.expect(waited[0] < 60, "for " + waited[0] + " ticks she has done nothing to somebody right in front of her, after " + done);
            } else if (sigrun.getMoveStart() != waited[1]) {
                waited[0] = 0;
                waited[1] = sigrun.getMoveStart();
                done.add(move);
            }
        });
        arena.when(() -> done.size() >= 8, () -> {
            arena.expect(done.contains(SigrunMoves.DODGE), "she never got out of the way: " + done);
            arena.expect(done.stream().anyMatch(BREAKS_OUT_WITH::contains), "she never attacked after that: " + done);
            arena.succeed();
        });
    }

    /**
     * WHAT: Her streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown.
     * WHY: SG-19, MB-16, MB-17.
     * HOW: One streak after the other is begun against a husk that endures everything and looks at her. The attacks have to come in the right order, each no later than 16 ticks after the one before
     * has let her go, and the husk has to lose health to every one of them but the dodge.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 3000)
    public static void sigrun_doesHerStreaks(GameTestHelper helper) {
        streak(Arena.of(helper), 0);
    }

    private static void streak(Arena arena, int number) {
        if (number >= SigrunMoves.STREAKS.size()) {
            arena.succeed();
            return;
        }
        BossStreak streak = SigrunMoves.STREAKS.get(number);
        List<BossMove> moves = streak.moves();
        Sigrun sigrun = arena.spawn(DREntityTypes.SIGRUN.get(), 0, 0, -10);
        CompoundTag tag = sigrun.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putInt("Phase", 1);
        sigrun.load(tag);
        sigrun.targetSelector.removeAllGoals();
        sigrun.setYRot(0.0F);
        double far = streak == SigrunMoves.DOORS ? 2.4D : Math.min(6.5D, (nearest(moves.get(0)) + farthest(moves.get(0))) / 2.0D);
        Husk husk = arena.dummy(0, 0, -10 + far, 100000);
        sigrun.setTarget(husk);
        List<BossMove> done = new ArrayList<>();
        List<Float> health = new ArrayList<>();
        int[] at = {Integer.MIN_VALUE, 0};
        boolean[] over = {false};
        arena.everyTick(() -> {
            if (over[0]) {
                return;
            }
            husk.setYHeadRot(180.0F);
            husk.setYRot(180.0F);
            if (done.isEmpty()) {
                sigrun.begin(streak, husk);
            }
            if (sigrun.getMove() != null && sigrun.getMoveStart() != at[0]) {
                if (!done.isEmpty() && done.size() < moves.size()) {
                    int waited = arena.time() - at[1] - done.get(done.size() - 1).getFreeFrom();
                    arena.expect(sigrun.getMove() == moves.get(done.size()), "in the streak " + moves + " she did " + sigrun.getMove() + " after " + done);
                    arena.expect(waited <= 16, "in the streak " + moves + " she waited " + waited + " ticks for " + sigrun.getMove());
                }
                at[0] = sigrun.getMoveStart();
                at[1] = arena.time();
                health.add(husk.getHealth());
                done.add(sigrun.getMove());
            }
            arena.expect(done.size() >= moves.size() || sigrun.getStreak().next() != null, "the streak " + moves + " broke off after " + done + ", " + sigrun.distanceBetweenBodies(husk) + " blocks away");
            if (done.size() > moves.size() || done.size() == moves.size() && sigrun.isFree()) {
                health.add(husk.getHealth());
                for (int i = 0; i < moves.size(); i++) {
                    arena.expect(health.get(i + 1) < health.get(i) || moves.get(i).getHits() == 0, moves.get(i) + " did not reach whoever stood there in the streak " + moves);
                }
                over[0] = true;
                sigrun.discard();
                husk.discard();
                arena.after(5, () -> streak(arena, number + 1));
            }
        });
    }
}
