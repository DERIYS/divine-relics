package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.capabilities.teammates.TeammatesProvider;
import com.deriys.divinerelics.core.networking.packets.BladesActionS2CPacket;
import com.deriys.divinerelics.core.networking.packets.BladesChargeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.FireWheelS2CPacket;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.BladesPlayer;
import com.deriys.divinerelics.gametest.support.OwnGame;
import com.deriys.divinerelics.gametest.support.OwnGame.Line;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRTags;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.Locale;
import java.util.List;

/**
 * The Blades of Chaos: five cuts, hook and pull, the flight to heavy targets, the fire wheel, and the charge (promises BC-1 to BC-17). The tests play with the buttons
 * of a real client, see {@link BladesPlayer}.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class BladesOfChaosTests {
    private static final String BATCH = "bladesOfChaos";
    private static final int READY = 5;

    /** A Draugr or Hel Walker with the health and armor of the settings that only stands there. */
    private static <M extends Mob> M standing(Arena arena, EntityType<M> type, double x, double z) {
        M mob = arena.passive(type, x, 0, z);
        mob.setNoAi(false);
        return mob;
    }

    private static String health(LivingEntity target) {
        return target.isAlive() ? String.format(Locale.ROOT, "%.1f health left", target.getHealth()) : "dead";
    }

    // ---------------------------------------------------------------- damage

    /**
     * WHAT: Five cuts kill a Draugr, four do not.
     * WHY: BC-1, BC-2 (Decision: "make one five cuts combination kill one draugr").
     * HOW: Two players in front of one Draugr each. One clicks four times, the other one five times.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_fiveCutsKillADraugr(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob first = standing(arena, DREntityTypes.DRAUGR.get(), -8, 2);
        Mob second = standing(arena, DREntityTypes.DRAUGR.get(), 8, 2);
        BladesPlayer four = BladesPlayer.of(arena, arena.player("four", -8, 0, 0));
        BladesPlayer five = BladesPlayer.of(arena, arena.player("five", 8, 0, 0));
        boolean[] done = new boolean[2];
        arena.after(READY, () -> {
            four.cut(4, () -> {
                arena.expect(first.isAlive() && first.getHealth() < 10, "After four cuts a Draugr should be badly hurt but alive, but has " + health(first));
                done[0] = true;
            });
            five.cut(5, () -> {
                arena.expect(!second.isAlive(), "After five cuts a Draugr should be dead, but has " + health(second));
                done[1] = true;
            });
        });
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: The cuts do 7, 7, 7, 7 and 14 damage, all of it although they follow each other quickly.
     * WHY: BC-1 (Setting). Minecraft protects everybody for half a second after a hit; that would swallow most cuts.
     * HOW: Five cuts against a husk without armor. Every loss of health is written down.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_everyCutDoesItsFullDamage(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2, 200);
        BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos", 0, 0, 0));
        StringBuilder losses = new StringBuilder();
        float[] last = {200};
        arena.everyTick(() -> {
            if (husk.getHealth() < last[0]) {
                losses.append(Math.round(last[0] - husk.getHealth())).append(' ');
                last[0] = husk.getHealth();
            }
        });
        arena.after(READY, () -> blades.cut(5, () -> {
            arena.expect(losses.toString().equals("7 7 7 7 14 "), "The cuts should do 7 7 7 7 14 damage, but did " + losses);
            arena.succeed();
        }));
    }

    /**
     * WHAT: A cut reaches less far than Minecraft's own hits (3 blocks), also with the step ahead that belongs to it.
     * WHY: BC-18 (Decision: "the reach of the five cuts is too big").
     * HOW: One cut at a husk whose nearest side is 2.3 blocks away hits, one at 3 blocks does not. All five do not reach a husk at 4 blocks.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_cutsReachLessThanUsualHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        double side = 0.3;
        Husk close = arena.dummy(-12, 0, 2.3 + side, 100);
        Husk far = arena.dummy(0, 0, 3 + side, 100);
        Husk farther = arena.dummy(12, 0, 4 + side, 100);
        BladesPlayer first = BladesPlayer.of(arena, arena.player("close", -12, 0, 0));
        BladesPlayer second = BladesPlayer.of(arena, arena.player("far", 0, 0, 0));
        BladesPlayer third = BladesPlayer.of(arena, arena.player("farther", 12, 0, 0));
        int[] done = {0};
        arena.after(READY, () -> {
            first.cut(1, () -> done[0]++);
            second.cut(1, () -> done[0]++);
            third.cut(5, () -> done[0]++);
        });
        arena.when(() -> done[0] == 3, () -> {
            arena.expect(close.getHealth() < 100, "A husk 2.3 blocks away should be hit");
            arena.expect(far.getHealth() == 100, "A husk 3 blocks away should not be hit by one cut");
            arena.expect(farther.getHealth() == 100, "A husk 4 blocks away should not be hit by five cuts, but lost " + (100 - farther.getHealth()));
            arena.succeed();
        });
    }

    /**
     * WHAT: Without new hits the fire on the blades stays for five seconds and is out after five more. A new hit begins the time anew. Cuts into the air do not.
     * WHY: BC-19 (Decision: "make the charge go away if the player doesnt make any new hits to living entities", "make it 5, the fire goes out completely after another 5 seconds").
     * HOW: Five cuts into a husk, one more after 80 ticks. Then the player turns around and goes on cutting. After 80 ticks the charge must be the same, after 150 less, after 205 gone, and it must stay gone until the player hits the husk again.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 500)
    public static void bladesOfChaos_theFireGoesOutWithoutHits(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2, 1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        float[] health = {1000};
        int[] lastHit = {0};
        arena.everyTick(() -> {
            if (husk.getHealth() < health[0]) {
                health[0] = husk.getHealth();
                lastHit[0] = arena.time();
            }
        });
        arena.after(READY, () -> blades.cut(5, () -> arena.when(() -> arena.time() >= lastHit[0] + 80, () -> {
            arena.expect(blades.onServer().charge() > 0.45F, "The charge should stay for five seconds, but after 80 ticks it is " + blades.onServer().charge());
            blades.cut(1, () -> {
                int hit = lastHit[0];
                float charge = blades.onServer().charge();
                player.look(180, 0);
                arena.after(5, () -> blades.cut(5, () -> { }));
                arena.when(() -> arena.time() >= hit + 80, () -> arena.expect(Math.abs(blades.onServer().charge() - charge) < 0.01F, "The new hit should have kept it at " + charge + ", but it is " + blades.onServer().charge()));
                arena.when(() -> arena.time() >= hit + 150, () -> arena.expect(blades.onServer().charge() < 0.8F * charge && blades.onServer().charge() > 0, "It should be going out, but it is " + blades.onServer().charge()));
                arena.when(() -> arena.time() >= hit + 205, () -> arena.expect(blades.onServer().charge() == 0, "Without hits nothing should be left, but it is " + blades.onServer().charge()));
                arena.when(() -> arena.time() >= hit + 260, () -> {
                    arena.expect(blades.onServer().charge() == 0, "It should stay out, but it is " + blades.onServer().charge());
                    var told = player.messages(BladesChargeS2CPacket.class);
                    arena.expect(told.get(told.size() - 1).charge() == 0, "The client should be told");
                    player.look(0, 0);
                    blades.cut(5, () -> {
                        arena.expect(blades.onServer().charge() > 0.45F, "Later the blades should gather fire again, but it is " + blades.onServer().charge());
                        arena.succeed();
                    });
                });
            });
        })));
    }

    /**
     * WHAT: After hook and pull a Draugr is still alive, and one normal cut kills it.
     * WHY: BC-4 (Decision).
     * HOW: The Draugr stands 8 blocks away. The player holds the right button until it is over, then clicks once.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_aPullLeavesADraugrOneCut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob draugr = standing(arena, DREntityTypes.DRAUGR.get(), 0, 8);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        double[] nearest = {99};
        double[] atTheCut = {99};
        arena.everyTick(() -> {
            nearest[0] = Math.min(nearest[0], draugr.distanceTo(player));
            if (atTheCut[0] == 99 && draugr.getHealth() < 12) {
                atTheCut[0] = draugr.distanceTo(player);
            }
        });
        arena.after(READY, () -> blades.hook(() -> {
            arena.expect(atTheCut[0] < 3.2D, "The second blade should only cut when the Draugr stands in front of the player, but it was still " + atTheCut[0] + " blocks away");
            arena.expect(nearest[0] < 3.2D, "The chain should pull the Draugr in front of the player, but it never came closer than " + nearest[0] + " blocks");
            arena.expect(draugr.isAlive() && draugr.getHealth() < 7, "After a pull a Draugr should have one cut left, but has " + health(draugr));
            Vec3 place = arena.at(0, 0, 2);
            draugr.moveTo(place.x, place.y, place.z);
            draugr.setDeltaMovement(Vec3.ZERO);
            blades.cut(1, () -> {
                arena.expect(!draugr.isAlive(), "One cut should finish it, but it has " + health(draugr));
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: Right after the last blow of hook and flight the next cuts hit, without waiting for the blades to come back.
     * WHY: BC-20 (Decision: "they must be able to attack instantly after the final hit").
     * HOW: One player pulls a husk past another one, one flies to a golem. Both click as soon as the second blade has cut.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theNextCutFollowsAtOnce(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk pulled = arena.dummy(-8, 0, 8, 100);
        Husk beside = arena.dummy(-6.6, 0, 1.6, 100);
        Mob golem = arena.passive(EntityType.IRON_GOLEM, 8, 0, 9);
        boolean[] done = new boolean[2];
        LivingEntity[] hooked = {pulled, golem};
        LivingEntity[] next = {beside, golem};
        float[] without = {100, 77}; // the golem has taken both blades of the hook before
        for (int i = 0; i < 2; i++) {
            int index = i;
            BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos" + i, -8 + 16 * i, 0, 0));
            arena.after(READY, () -> {
                blades.hook(() -> { });
                arena.when(() -> blades.fight().act() != null && blades.fight().act().isFree(), () -> {
                    int began = arena.time();
                    blades.click();
                    arena.when(() -> next[index].getHealth() < without[index] - 2, () -> {
                        arena.expect(hooked[index].getHealth() < 78, "The second blade should have cut into " + hooked[index].getName().getString() + ", but it has " + health(hooked[index]));
                        arena.expect(arena.time() - began <= 9, "The first cut should hit right after the hook, but it took " + (arena.time() - began) + " ticks");
                        arena.expect(blades.onServer().act() != null && blades.onServer().act().kind == BladesFight.Kind.CUTS && blades.onServer().hookWait() > 20, "The server should be at the cuts, with the hook resting");
                        done[index] = true;
                    });
                });
            });
        }
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: If the server is a moment behind when the player goes on after a hook, the second blade still cuts there and kicks the target away.
     * WHY: BC-4, BC-20 (Decision).
     * HOW: The message for the cuts comes three ticks before the second blade is due on the server, for a husk and for a golem.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_goingOnAtOnceLosesNoSecondCut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        LivingEntity[] targets = {arena.dummy(-8, 0, 8, 100), arena.passive(EntityType.IRON_GOLEM, 8, 0, 9)};
        boolean[] done = new boolean[2];
        for (int i = 0; i < 2; i++) {
            int index = i;
            LivingEntity target = targets[i];
            BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos" + i, -8 + 16 * i, 0, 0));
            arena.after(READY, () -> {
                blades.hook(() -> { });
                arena.when(() -> blades.onServer() != null && blades.onServer().act() != null && blades.onServer().act().isHook()
                        && blades.onServer().act().time() >= Timing.secondCuts(index == 1, blades.onServer().act().far()) - 3.0D, () -> {
                    arena.expect(target.getHealth() > 90, "The second blade should not have cut yet, but there is " + health(target) + " left");
                    blades.cheat(BladesAction.of(BladesAction.Type.CUTS));
                    arena.expect(blades.onServer().act().kind == BladesFight.Kind.CUTS, "The server should allow the cuts");
                    arena.after(4, () -> {
                        arena.expect(target.getHealth() < 78, "The second blade should cut into " + target.getName().getString() + " all the same, but it has " + health(target));
                        done[index] = true;
                    });
                });
            });
        }
        arena.when(() -> done[0] && done[1], () -> arena.after(10, () -> {
            arena.expect(arena.relative(targets[0].position()).z > 3.2, "The kick should throw the husk away, but it is at " + arena.relative(targets[0].position()));
            arena.succeed();
        }));
    }

    /**
     * WHAT: Whoever lets go of the button before the target arrives only does the damage of the hook: the second blade does not cut.
     * WHY: BC-5 (Decision).
     * HOW: Two husks, 10 blocks away. One player lets go in the middle of the pull, the other one holds on.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_lettingGoEarlySavesTheTargetFromTheSecondBlade(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk lucky = arena.dummy(-8, 0, 10, 100);
        Husk pulled = arena.dummy(8, 0, 10, 100);
        BladesPlayer early = BladesPlayer.of(arena, arena.player("early", -8, 0, 0));
        BladesPlayer whole = BladesPlayer.of(arena, arena.player("whole", 8, 0, 0));
        boolean[] done = new boolean[2];
        arena.after(READY, () -> {
            early.holdRight(15, false, () -> {
                arena.expectNear(100 - lucky.getHealth(), 6, 0.1, "Damage of the hook alone");
                arena.expect(!lucky.isOnFire(), "Only the second blade sets on fire");
                done[0] = true;
            });
            whole.hook(() -> {
                arena.expect(100 - pulled.getHealth() >= 23 && 100 - pulled.getHealth() <= 25.5F, "Hook and second blade should do 23 damage, and a little by fire, but did " + (100 - pulled.getHealth()));
                done[1] = true;
            });
        });
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: The second blade kicks whoever was pulled away from the player again, from every distance.
     * WHY: BC-4 (Decision: "why does hit after hook and pull actually pulls the mob to the player and not kicks?"). What was left of the pull used to take the force out of it.
     * HOW: Husks 5, 9 and 13 blocks away. Twelve ticks after the cut each must be at least 1.5 blocks farther away, and about where the player's own game shows it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theSecondBladeKicksTheTargetAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = {0};
        for (int i = 0; i < 3; i++) {
            double far = 5 + 4 * i;
            double x = -11 + 11 * i;
            Husk husk = arena.dummy(x, 0, far - 6, 100);
            BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos" + i, x, 0, -6));
            Vec3[] cut = {null};
            arena.after(READY, () -> blades.hook(() -> { }));
            arena.when(() -> husk.getHealth() < 80, () -> {
                cut[0] = arena.relative(husk.position());
                arena.after(12, () -> {
                    double kicked = arena.relative(husk.position()).z - cut[0].z;
                    arena.expect(kicked > 1.5D, "The kick should send a husk from " + far + " blocks away flying, but it moved " + kicked + " blocks");
                    arena.expectNear(kicked, BladesTargets.flown(new Vec3(0, 0.36, 0.6), 12).z, 0.5, "Way of the husk against what the player's own game shows");
                    if (++done[0] == 3) {
                        arena.succeed();
                    }
                });
            });
        }
    }

    /**
     * WHAT: A player who runs is pulled right in front of whoever has hooked them, whichever way they run: never past them, and not beyond that place. There the second blade cuts, throws them away, and
     * they stay there.
     * WHY: BC-21 (the user: "sometimes hook pulls the player when they run and then they end up not in front of me but they go further with high speed").
     * HOW: Three players on their own computers run away, to the side and towards the one who hooks them. Once on the same computer, once over a slow line, once over one that stutters.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aRunningPlayerIsPulledRightInFront(GameTestHelper helper) {
        runningPlayersArePulled(helper, Line.NONE);
    }

    /** WHAT, WHY: see {@link #bladesOfChaos_aRunningPlayerIsPulledRightInFront}. HOW: An answer needs 0.3 seconds. */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aRunningPlayerIsPulledOverASlowLine(GameTestHelper helper) {
        runningPlayersArePulled(helper, new Line(3, 3, 1));
    }

    /** WHAT, WHY: see {@link #bladesOfChaos_aRunningPlayerIsPulledRightInFront}. HOW: Only every 0.3 seconds something gets through, and then all of it at once. */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aRunningPlayerIsPulledOverAStutteringLine(GameTestHelper helper) {
        runningPlayersArePulled(helper, new Line(1, 1, 6));
    }

    private static void runningPlayersArePulled(GameTestHelper helper, Line line) {
        Arena arena = Arena.of(helper);
        float[] ways = {0.0F, 90.0F, 180.0F};
        int[] done = {0};
        for (int i = 0; i < ways.length; i++) {
            double x = -14 + 14 * i;
            float way = ways[i];
            String who = "whoever ran " + (int) way + " degrees aside, over " + line;
            TestPlayer kratos = arena.player("kratos" + i, x, 0, -9);
            TestPlayer runner = arena.player("runner" + i, x, 0, way == 180.0F ? 2 : -2);
            runner.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
            runner.setHealth(200.0F);
            OwnGame game = OwnGame.start(arena, runner, line);
            game.look(way, 0.0F);
            BladesPlayer blades = BladesPlayer.of(arena, kratos);
            StringBuilder path = new StringBuilder();
            double[] nearest = {99.0D};
            int[] arrived = {-1};
            int[] kicked = {-1};
            double[] atKick = {0.0D};
            arena.after(READY, () -> {
                game.run(true);
                arena.after(3, () -> {
                    kratos.face(game.body().getEyePosition());
                    blades.hook(() -> { });
                });
            });
            arena.everyTick(() -> {
                Vec3 there = game.body().position().subtract(kratos.position());
                double far = there.horizontalDistance();
                path.append(String.format(Locale.ROOT, " %.1f/%.1f/%.1f", there.x, there.y, there.z));
                nearest[0] = Math.min(nearest[0], far);
                if (runner.getHealth() < 195.0F && arrived[0] < 0 && far < 2.7D) {
                    arrived[0] = arena.time();
                    game.run(false); // or their own steps would count for the kick
                }
                if (runner.getHealth() < 185.0F && kicked[0] < 0) { // the kick takes a while to get there
                    kicked[0] = arena.time() + line.down() + line.burst() + 1;
                }
                if (arrived[0] >= 0 && (kicked[0] < 0 || arena.time() <= kicked[0] - line.burst() - 1)) {
                    arena.expect(far < 3.2D, who + " did not stay in front of the other player: " + path);
                }
                if (kicked[0] == arena.time()) {
                    atKick[0] = far;
                }
                if (kicked[0] >= 0 && arena.time() == kicked[0] + 12) {
                    arena.expect(nearest[0] > 1.5D, who + " came as near as " + nearest[0] + ": " + path);
                    double thrown = BladesTargets.flown(new Vec3(0, 0.36, 0.6), 12).z;
                    arena.expect(far > atKick[0] - 0.1D, who + " came back after the kick: " + path);
                    arena.expectNear(far - nearest[0], thrown, 0.7D, "how far the kick has thrown " + who + ":" + path);
                    arena.expect(game.setBacks() == 0, who + " was put back " + game.setBacks() + " times: " + path);
                    if (++done[0] == ways.length) {
                        arena.succeed();
                    }
                }
            });
            arena.after(100, () -> arena.expect(kicked[0] >= 0, "the second blade never cut " + who + ": " + path));
        }
    }

    /**
     * WHAT: The hook takes a player off whatever they ride and pulls them close.
     * WHY: BC-4, BC-21.
     * HOW: A player sits on a pig, 8 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aRiderIsPulledOffTheirMount(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer kratos = arena.player("kratos", 0, 0, 0);
        TestPlayer rider = arena.player("rider", 0, 0, 8);
        rider.startRiding(arena.passive(EntityType.PIG, 0, 0, 8), true);
        BladesPlayer blades = BladesPlayer.of(arena, kratos);
        double[] nearest = {99.0D};
        arena.everyTick(() -> nearest[0] = Math.min(nearest[0], rider.distanceTo(kratos)));
        arena.after(READY, () -> {
            arena.expect(rider.isPassenger(), "nobody rides, so this tests nothing");
            blades.hook(() -> {
                arena.expect(!rider.isPassenger() && nearest[0] < 3.0D, "the rider should be pulled off, but came only as near as " + nearest[0]);
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever is let go of in the middle of the pull does not fly on past the player.
     * WHY: BC-21.
     * HOW: The same player as above over a slow line, but the button is let go when they are on their way.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aPlayerWhoIsLetGoOfDoesNotFlyPast(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer kratos = arena.player("kratos", 0, 0, -9);
        TestPlayer runner = arena.player("runner", 0, 0, 1);
        OwnGame game = OwnGame.start(arena, runner, new Line(3, 3, 1));
        BladesPlayer blades = BladesPlayer.of(arena, kratos);
        StringBuilder path = new StringBuilder();
        double[] nearest = {99.0D};
        arena.everyTick(() -> {
            double ahead = game.body().position().z - kratos.getZ();
            path.append(String.format(Locale.ROOT, " %.1f", ahead));
            nearest[0] = Math.min(nearest[0], ahead);
        });
        arena.after(READY, () -> blades.holdRight(Timing.dragUntil(10.0D) - 3, false, () -> { }));
        arena.after(READY + 60, () -> {
            arena.expect(nearest[0] < 8.0D, "the player was not pulled at all, so this tests nothing: " + path);
            arena.expect(nearest[0] > 1.5D, "the player flew on, as near as " + nearest[0] + ": " + path);
            arena.expect(runner.getHealth() > 13.0F, "the second blade cut all the same");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever does not get to the player, because something is in the way, is not hit by the second blade.
     * WHY: BC-4 (Decision: "it should only hit a mob when it's pulled to the player completely").
     * HOW: A husk 8 blocks away. Halfway there is a wall that is one block high: the blade flies over it, but the husk gets stuck there.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theSecondBladeOnlyHitsWhoHasArrived(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -6; x <= 6; x++) {
            arena.setBlock(x, 0, 4, Blocks.STONE);
        }
        Husk husk = arena.dummy(0, 0, 8, 100);
        BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos", 0, 0, 0));
        arena.after(READY, () -> blades.hook(() -> {
            arena.expect(arena.relative(husk.position()).z > 4.5, "The wall should hold the husk up, but it is at " + arena.relative(husk.position()));
            arena.expectNear(100 - husk.getHealth(), 6, 0.1, "Damage of the hook alone");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Iron golems and Thor are too heavy: the chain pulls the player to them instead, and the second blade cuts there.
     * WHY: BC-6 (Decision: "if its thor or any large and heavy mob the player should use fly to heavy ones").
     * HOW: One player hooks a golem 11 blocks away, another one Thor.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theChainPullsThePlayerToHeavyTargets(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob golem = arena.passive(EntityType.IRON_GOLEM, -9, 0, 6);
        ThorEntity thor = arena.calmThor(9, 0, 6);
        thor.setNoAi(true);
        boolean[] done = new boolean[2];
        Mob[] targets = {golem, thor};
        for (int i = 0; i < 2; i++) {
            int index = i;
            Mob target = targets[i];
            TestPlayer player = arena.player(i == 0 ? "atGolem" : "atThor", i == 0 ? -9 : 9, 0, -5);
            BladesPlayer blades = BladesPlayer.of(arena, player);
            Vec3 stood = target.position();
            double[] nearest = {99};
            double[] highest = {0};
            arena.everyTick(() -> {
                nearest[0] = Math.min(nearest[0], player.distanceTo(target));
                highest[0] = Math.max(highest[0], arena.relative(player.position()).y);
            });
            float[] health = {0};
            arena.after(READY, () -> {
                health[0] = target.getHealth();
                blades.hook(() -> {
                    arena.expect(nearest[0] < 3.2D, "The player should fly to " + target.getName().getString() + ", but never came closer than " + nearest[0] + " blocks");
                    arena.expect(target.position().distanceTo(stood) < 1.0D, target.getName().getString() + " should stay where it is, but moved " + target.position().distanceTo(stood) + " blocks");
                    arena.expect(health[0] - target.getHealth() > (index == 0 ? 20 : 5), "Both blades should hurt " + target.getName().getString() + ", but it only lost " + (health[0] - target.getHealth()));
                    arena.expect(highest[0] > 0.3 && highest[0] < 1.2, "The player should fly there in a low hop, but was " + highest[0] + " blocks high");
                    done[index] = true;
                });
            });
        }
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: A step in the ground does not stop the player on the way to a heavy target.
     * WHY: BC-6 (Decision: the chain pulls the player to them).
     * HOW: The golem stands on a floor that begins halfway and is one block higher.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theChainPullsThePlayerOverAStep(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -3; x <= 3; x++) {
            for (int z = 1; z <= 10; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        Mob golem = arena.passive(EntityType.IRON_GOLEM, 0, 1, 6);
        TestPlayer player = arena.player("kratos", 0, 0, -5);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        double[] nearest = {99};
        double[] highest = {0};
        arena.everyTick(() -> {
            nearest[0] = Math.min(nearest[0], player.distanceTo(golem));
            highest[0] = Math.max(highest[0], arena.relative(player.position()).y);
        });
        arena.after(READY, () -> blades.hook(() -> {
            arena.expect(nearest[0] < 3.2D, "The player should get to the golem, but never came closer than " + nearest[0] + " blocks");
            arena.expect(highest[0] < 2.2D, "The hop should stay low, but the player was " + highest[0] + " blocks high");
            arena.expect(golem.getMaxHealth() - golem.getHealth() > 20, "Both blades should hurt the golem, but it only lost " + (golem.getMaxHealth() - golem.getHealth()));
            arena.succeed();
        }));
    }

    /**
     * WHAT: Nobody jumps in the five cuts, and the player goes a little ahead with them.
     * WHY: BC-16 (Decision: "steve jumps in the last hit in fives cuts, remove the jumping").
     * HOW: Five cuts into the air. The height of the player is looked at in every tick.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_nobodyJumpsInTheFiveCuts(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, -3);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        double[] highest = {0};
        arena.everyTick(() -> highest[0] = Math.max(highest[0], arena.relative(player.position()).y));
        arena.after(READY, () -> blades.cut(5, () -> {
            arena.expect(highest[0] < 0.01, "The player should stay on the ground, but was " + highest[0] + " blocks above it");
            arena.expectNear(arena.relative(player.position()).z + 3, 1.0, 0.15, "Way of the player with five cuts");
            arena.succeed();
        }));
    }

    // ---------------------------------------------------------------- the fire wheel

    /**
     * WHAT: The big explosion does exactly the damage of a pull and leaves a Draugr one cut, a small one leaves it two. Nobody is hit twice by one wheel.
     * WHY: BC-7, BC-8 (Decision).
     * HOW: One wheel against a row: a husk and a Draugr where the big explosion is, a husk and a Draugr three blocks behind it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_explosionsOfTheWheel(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk near = arena.dummy(-1.2, 0, 3, 100);
        Husk far = arena.dummy(-0.8, 0, 6, 100);
        Mob nearDraugr = standing(arena, DREntityTypes.DRAUGR.get(), 1.2, 3);
        Mob farDraugr = standing(arena, DREntityTypes.DRAUGR.get(), 0.8, 6);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        float[] most = new float[2];
        arena.everyTick(() -> {
            // The fire on them does a little more later on; the explosion itself comes in one tick.
            most[0] = Math.max(most[0], near.hurtTime == near.hurtDuration - 1 && most[0] == 0 ? 100 - near.getHealth() : 0);
            most[1] = Math.max(most[1], far.hurtTime == far.hurtDuration - 1 && most[1] == 0 ? 100 - far.getHealth() : 0);
        });
        arena.after(READY, () -> blades.holdRight(20, true, () -> {
            arena.expectNear(most[0], 23, 0.1, "Damage of the big explosion");
            arena.expectNear(most[1], 17, 0.1, "Damage of a small explosion");
            arena.expect(100 - near.getHealth() < 26 && 100 - far.getHealth() < 20, "Everybody should be hit only once, but the husks lost " + (100 - near.getHealth()) + " and " + (100 - far.getHealth()));
            arena.expect(nearDraugr.isAlive() && farDraugr.isAlive(), "Both Draugr should survive: " + health(nearDraugr) + ", " + health(farDraugr));
            double cut = 25 - 19.72; // what is left of 7 damage behind a Draugr's armor, see bladesOfChaos_fiveCutsKillADraugr
            arena.expect(nearDraugr.getHealth() <= cut + 0.05, "The big explosion should leave one cut, but there are " + health(nearDraugr));
            arena.expect(farDraugr.getHealth() > cut && farDraugr.getHealth() <= 2 * cut + 0.1, "A small one should leave two cuts, but there are " + health(farDraugr));
            arena.expect(player.getHealth() == player.getMaxHealth(), "The wheel must not hurt its owner");
            arena.succeed();
        }));
    }

    /**
     * WHAT: With somebody right in front the big explosion happens at them, and the small ones run on for five blocks from there. Without anybody it happens two blocks ahead.
     * WHY: BC-7 (Decision).
     * HOW: The places are read from the message that every client gets.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theBigExplosionHappensAtWhoeverStandsInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.dummy(-8, 0, 1.2, 200);
        boolean[] done = new boolean[2];
        for (int i = 0; i < 2; i++) {
            int index = i;
            double x = i == 0 ? -8 : 8;
            TestPlayer player = arena.player(i == 0 ? "close" : "alone", x, 0, 0);
            BladesPlayer blades = BladesPlayer.of(arena, player);
            arena.after(READY, () -> blades.holdRight(15, true, () -> {
                FireWheelS2CPacket message = player.messages(FireWheelS2CPacket.class).stream().filter(wheel -> arena.relative(wheel.places().get(0)).x * x > 0).findFirst().orElse(null);
                arena.expect(message != null, "The client should hear of the fire wheel");
                Vec3 big = arena.relative(message.places().get(0));
                arena.expectNear(big.z, index == 0 ? 1.2 : 2.15, 0.35, "Place of the big explosion");
                arena.expect(message.places().size() == 6 && !message.isCharged(), "There should be five small explosions, but there are " + (message.places().size() - 1));
                arena.expectNear(arena.relative(message.places().get(5)).z - big.z, 5, 0.05, "Distance of the last one");
                done[index] = true;
            }));
        }
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: Explosions do not go through walls, neither the damage nor the row of small ones.
     * WHY: BC-7 (Minecraft: walls protect against explosions).
     * HOW: A wall of obsidian stands 4 blocks ahead, a husk behind it.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_wallsStopTheExplosions(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, 4, Blocks.OBSIDIAN);
            }
        }
        Husk husk = arena.dummy(0, 0, 5.3, 100);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.holdRight(15, true, () -> {
            arena.expect(husk.getHealth() == 100, "The husk behind the wall should be safe, but has " + health(husk));
            arena.expect(wheels(arena, player).get(0).places().size() <= 2, "The small explosions should stop at the wall");
            arena.succeed();
        }));
    }

    /**
     * WHAT: The explosions melt ice and snow next to them: ice becomes water, snow is gone, packed ice leaves nothing. Everything else stays, and what is farther away as well.
     * WHY: BC-10 (Decision).
     * HOW: Different blocks beside the way of the explosions and one row far away from it. Afterwards each of them is looked at.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theWheelMeltsIceAndSnow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.setBlock(1, -1, 2, Blocks.ICE);
        arena.setBlock(-1, -1, 2, Blocks.PACKED_ICE);
        arena.setBlock(1, 0, 4, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
        arena.setBlock(-1, 0, 6, Blocks.SNOW_BLOCK);
        arena.setBlock(1, 0, 6, Blocks.GLASS);
        arena.setBlock(-1, 0, 4, Blocks.OAK_PLANKS);
        arena.setBlock(6, -1, 2, Blocks.ICE);
        arena.setBlock(6, 0, 4, Blocks.SNOW);
        BladesPlayer blades = BladesPlayer.of(arena, arena.player("kratos", 0, 0, 0));
        arena.after(READY, () -> blades.holdRight(15, true, () -> {
            Object[][] wanted = {{1, -1, 2, Blocks.WATER}, {-1, -1, 2, Blocks.AIR}, {1, 0, 4, Blocks.AIR}, {-1, 0, 6, Blocks.AIR}, {1, 0, 6, Blocks.GLASS}, {-1, 0, 4, Blocks.OAK_PLANKS}, {6, -1, 2, Blocks.ICE}, {6, 0, 4, Blocks.SNOW}};
            for (Object[] each : wanted) {
                Block found = arena.level().getBlockState(arena.block((int) each[0], (int) each[1], (int) each[2])).getBlock();
                boolean flowed = found == Blocks.WATER && each[3] == Blocks.AIR; // the molten ice may flow there
                arena.expect(found == each[3] || flowed, "At " + Arrays.toString(Arrays.copyOf(each, 3)) + " there should be " + each[3] + ", but there is " + found);
            }
            arena.succeed();
        }));
    }

    /**
     * WHAT: Let go within half a second, the wheel only stops.
     * WHY: BC-7 (Decision: a wheel that is let go too early does nothing).
     * HOW: The button is held for 5 ticks with a husk in front.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_aShortWheelDoesNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2, 100);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.holdRight(5, true, () -> {
            arena.expect(husk.getHealth() == 100 && wheels(arena, player).isEmpty(), "Nothing should have exploded");
            arena.succeed();
        }));
    }

    /** The wheels that have exploded in this arena, as the player's game was told. One also hears of those in the arena next door. */
    private static List<FireWheelS2CPacket> wheels(Arena arena, TestPlayer player) {
        return player.messages(FireWheelS2CPacket.class).stream().filter(wheel -> !wheel.places().isEmpty() && arena.bounds().contains(wheel.places().get(0))).toList();
    }

    // ---------------------------------------------------------------- charged blades

    /**
     * WHAT: Two times five cuts that hit charge the blades. Then every cut does one and a half times the damage, and the next wheel is bigger, longer and stronger and uses the charge up.
     * WHY: BC-11, BC-12, BC-13 (Decision).
     * HOW: Ten cuts into a husk, one more to measure it, then a wheel with husks close by and nine blocks behind.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void bladesOfChaos_twoStreaksChargeTheBlades(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, -7.5, 1000);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Husk last = arena.dummy(0, 0, 1.2, 1000);
        TestPlayer player = arena.player("kratos", 0, 0, -10);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.cut(5, () -> {
            arena.expect(!blades.onServer().isCharged() && blades.onServer().charge() > 0.45F, "After five cuts the blades should be half charged, but it is " + blades.onServer().charge());
            blades.cut(5, () -> {
                arena.expect(blades.onServer().isCharged(), "After ten cuts they should be charged, but it is " + blades.onServer().charge());
                arena.expect(player.messages(BladesChargeS2CPacket.class).stream().anyMatch(BladesChargeS2CPacket::isFull), "The client should be told");
                float before = husk.getHealth();
                blades.cut(1, () -> {
                    arena.expectNear(before - husk.getHealth(), 10.5, 0.1, "Damage of a cut with charged blades");
                    float again = husk.getHealth();
                    blades.holdRight(15, true, () -> {
                        FireWheelS2CPacket wheel = wheels(arena, player).get(0);
                        arena.expect(wheel.isCharged() && wheel.places().size() == 10, "A charged wheel should have nine small explosions, but has " + (wheel.places().size() - 1));
                        arena.expect(again - husk.getHealth() >= 37.4F && again - husk.getHealth() < 41, "The big explosion should do 37.5 damage and a little fire, but did " + (again - husk.getHealth()));
                        arena.expect(1000 - last.getHealth() >= 31.2F && 1000 - last.getHealth() < 35, "A small one should do 31.25, but did " + (1000 - last.getHealth()));
                        arena.expect(blades.onServer().charge() == 0, "The wheel should use the charge up");
                        arena.succeed();
                    });
                });
            });
        }));
    }

    /**
     * WHAT: One hit against the player takes the whole charge, a hit that a shield stops or a fall does not.
     * WHY: BC-11 (Decision: "without getting hit").
     * HOW: After five cuts the player falls, then a husk hits them.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_aHitTakesTheCharge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2, 200);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.cut(5, () -> {
            float charge = blades.onServer().charge();
            arena.expect(charge > 0.45F, "Five cuts should charge the blades by half, but it is " + charge);
            player.hurt(DamageSource.FALL, 2);
            arena.after(12, () -> {
                arena.expect(blades.onServer().charge() == charge, "A fall is no hit");
                player.hurt(DamageSource.mobAttack(husk), 2);
                arena.after(2, () -> {
                    arena.expect(blades.onServer().charge() == 0, "After a hit nothing should be left, but it is " + blades.onServer().charge());
                    arena.succeed();
                });
            });
        }));
    }

    /**
     * WHAT: Creatures of ice suffer one and a half times as much: a Hel Walker dies with the third cut.
     * WHY: BC-9 (Decision: "greater damage should be dealt to hel walkers and icy creatures of the game, since its fire").
     * HOW: Three cuts against a Hel Walker and against a Draugr, who has the same health and armor. One cut against a stray and a skeleton.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_fireHurtsCreaturesOfIceMore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Mob walker = standing(arena, DREntityTypes.HEL_WALKER.get(), -12, 2);
        Mob draugr = standing(arena, DREntityTypes.DRAUGR.get(), -4, 2);
        Mob stray = standing(arena, EntityType.STRAY, 4, 2);
        Mob skeleton = standing(arena, EntityType.SKELETON, 12, 2);
        Mob[] targets = {walker, draugr, stray, skeleton};
        int[] done = {0};
        for (int i = 0; i < 4; i++) {
            targets[i].setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON)); // against the sun
            BladesPlayer blades = BladesPlayer.of(arena, arena.player("player" + i, -12 + 8 * i, 0, 0));
            int cuts = i < 2 ? 3 : 1;
            arena.after(READY, () -> blades.cut(cuts, () -> done[0]++));
        }
        arena.when(() -> done[0] == 4, () -> {
            arena.expect(!walker.isAlive() && draugr.isAlive(), "After three cuts the Hel Walker should be dead and the Draugr alive: " + health(walker) + ", " + health(draugr));
            arena.expectNear((stray.getMaxHealth() - stray.getHealth()) / (skeleton.getMaxHealth() - skeleton.getHealth()), 1.5, 0.05, "Damage to a stray compared with a skeleton");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- what must not happen

    /**
     * WHAT: Hook and fire wheel have to wait after they were used, each only for itself, and the server does not believe a client that ignores that.
     * WHY: BC-14 (Setting: 40 and 60 ticks; Decision).
     * HOW: After a hook into the air the client asks for another one at once. The server refuses it. A fire wheel is allowed.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_theServerChecksTheWaitingTimes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("cheater", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.holdRight(2, false, () -> {
            arena.expect(blades.onServer().act() == null && blades.onServer().hookWait() > 20, "The hook should have to wait now");
            blades.cheat(new BladesAction(BladesAction.Type.MISS, 0, -1, 0, player.position(), 0));
            arena.expect(blades.onServer().act() == null, "The server should not allow another hook yet");
            arena.expect(player.messages(BladesActionS2CPacket.class).stream().anyMatch(message -> message.action().type() == BladesAction.Type.RESET), "It should tell the client");
            blades.cheat(BladesAction.of(BladesAction.Type.WHEEL));
            arena.expect(blades.onServer().act() != null && blades.onServer().act().kind == BladesFight.Kind.WHEEL, "The fire wheel should not have to wait for the hook");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Teammates are safe from all attacks.
     * WHY: BC-15 (Guide on the Yggdrasil Branch: relics do not hurt teammates).
     * HOW: A teammate stands right in front of the player, who cuts five times and lets a fire wheel explode.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_teammatesAreSafe(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        TestPlayer friend = arena.player("atreus", 0, 0, 2);
        player.getCapability(TeammatesProvider.TEAMMATES).ifPresent(team -> team.addTeammate(friend.getUUID().toString()));
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.cut(5, () -> blades.holdRight(15, true, () -> {
            arena.expect(friend.getHealth() == friend.getMaxHealth() && !friend.isOnFire(), "The teammate should be unharmed, but has " + health(friend));
            arena.succeed();
        })));
    }

    /**
     * WHAT: A raised shield stops the hook: no damage and no pull. The same player without a shield is pulled.
     * WHY: BC-4 (Minecraft: shields block attacks from the front).
     * HOW: Two players, 7 blocks away and facing the attacker, one behind a shield.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void bladesOfChaos_aShieldStopsTheHook(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        boolean[] done = new boolean[2];
        for (int i = 0; i < 2; i++) {
            int index = i;
            double x = i == 0 ? -8 : 8;
            TestPlayer target = arena.player(i == 0 ? "shielded" : "open", x, 0, 7);
            target.look(180, 0);
            if (i == 0) {
                target.holdOffhand(Items.SHIELD);
                arena.after(1, () -> target.rightClick(InteractionHand.OFF_HAND));
            }
            TestPlayer player = arena.player(i == 0 ? "first" : "second", x, 0, 0);
            BladesPlayer blades = BladesPlayer.of(arena, player);
            double[] nearest = {99};
            arena.everyTick(() -> nearest[0] = Math.min(nearest[0], target.distanceTo(player)));
            arena.after(READY + 5, () -> blades.hook(() -> {
                if (index == 0) {
                    arena.expect(target.getHealth() == target.getMaxHealth() && nearest[0] > 6, "The shield should stop the hook, but its owner has " + health(target) + " and came as close as " + nearest[0]);
                } else {
                    arena.expect(target.getHealth() < target.getMaxHealth() && nearest[0] < 4, "Without a shield the player should be hurt and pulled, but has " + health(target) + " and only came as close as " + nearest[0]);
                }
                done[index] = true;
            }));
        }
        arena.when(() -> done[0] && done[1], arena::succeed);
    }

    /**
     * WHAT: Next to the blades only the Guardian Shield can be raised, no ordinary shield, no matter which hand holds what. Other weapons still allow every shield.
     * WHY: BC-17 (Decision: "the player cant wear a normal shield when with blades in either hand but only the guardian shield").
     * HOW: One player after the other tries to raise a shield. In the end somebody with a raised shield takes the blades into the other hand.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_onlyTheGuardianShieldFitsNextToThem(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        Item blades = DRItems.BLADES_OF_CHAOS.get();
        Item guardian = DRItems.GUARDIAN_SHIELD.get();
        arena.after(2, () -> {
            arena.expect(!raises(player, blades, Items.SHIELD, InteractionHand.OFF_HAND), "An ordinary shield in the other hand should not go up");
            arena.expect(!raises(player, Items.SHIELD, blades, InteractionHand.MAIN_HAND), "Neither should it in the main hand with the blades in the other one");
            arena.expect(raises(player, blades, guardian, InteractionHand.OFF_HAND), "The Guardian Shield should go up next to the blades");
            arena.expect(raises(player, guardian, blades, InteractionHand.MAIN_HAND), "Also the other way round");
            arena.expect(raises(player, Items.IRON_SWORD, Items.SHIELD, InteractionHand.OFF_HAND), "Next to a sword an ordinary shield should work as always");
            player.holdOffhand(blades);
            player.hold(Items.AIR);
            player.stopUsingItem();
            player.holdOffhand(Items.SHIELD);
            player.rightClick(InteractionHand.OFF_HAND);
            arena.expect(player.isUsingItem(), "With an empty hand the shield should go up");
            player.hold(blades);
            arena.after(3, () -> {
                arena.expect(!player.isUsingItem(), "With the blades in the hand the raised shield should go down");
                arena.succeed();
            });
        });
    }

    private static boolean raises(TestPlayer player, Item mainHand, Item offHand, InteractionHand shieldHand) {
        player.stopUsingItem();
        player.hold(mainHand);
        player.holdOffhand(offHand);
        player.rightClick(shieldHand);
        return player.isUsingItem() && player.getUsedItemHand() == shieldHand;
    }

    /**
     * WHAT: Taking another item into the hand ends the attack at once.
     * WHY: BC-3 (Minecraft: only what is in the hand can hit).
     * HOW: In the first cut, before it hits, the player switches to a stick.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void bladesOfChaos_switchingTheItemEndsTheAttack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk husk = arena.dummy(0, 0, 2, 100);
        TestPlayer player = arena.player("kratos", 0, 0, 0);
        BladesPlayer blades = BladesPlayer.of(arena, player);
        arena.after(READY, () -> blades.cut(1, () -> {
        }));
        arena.after(READY + 3, () -> player.hold(Items.STICK));
        arena.after(READY + 25, () -> {
            arena.expect(husk.getHealth() == 100 && blades.onServer().act() == null, "The cut should not have happened, but the husk has " + health(husk));
            arena.succeed();
        });
    }

    /**
     * WHAT: As a dropped item the blades survive lightning, fire and lava.
     * WHY: MJ-16 (Text: relics are fire resistant).
     * HOW: The item type is asked whether fire and lightning can destroy it.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void bladesOfChaos_theItemSurvivesFire(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ItemStack stack = new ItemStack(DRItems.BLADES_OF_CHAOS.get());
        arena.after(1, () -> {
            arena.expect(DRItems.BLADES_OF_CHAOS.get().isFireResistant(), "Fire and lava should not destroy them");
            arena.expect(stack.is(DRTags.Items.CANT_BE_DESTROYED_BY_LIGHTNING), "Lightning should not destroy them");
            arena.succeed();
        });
    }
}
