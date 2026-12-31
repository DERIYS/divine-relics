package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.bounce.HammerBounce;
import com.deriys.divinerelics.core.networking.packets.HammerFlightS2CPacket;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.OwnGame;
import com.deriys.divinerelics.gametest.support.OwnGame.Line;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Mjölnir's pull as it is in multiplayer: the player's own game moves them, at the end of a line that may be slow and may stutter, and the server has to believe it. In
 * {@link MjolnirTests}, which has the other tests of the pull, the server moves its players itself, so the two can never disagree. See {@link OwnGame} and {@link HammerFlight}.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MjolnirPullTests {
    /** A little longer than the 13 ticks the hammer has to be charged. */
    private static final int FULL_CHARGE = 15;
    /** An answer needs about a tenth of a second. That was enough for whoever sneaked to get stuck. */
    private static final Line USUAL = new Line(1, 0, 1);
    /** Half a second there and back. */
    private static final Line SLOW = new Line(5, 5, 1);
    /** Nothing for half a second, and then everything at once; an answer needs up to one second. */
    private static final Line STUTTERING = new Line(5, 0, 10);
    private static final Line WORST = new Line(10, 0, 10);
    /** The longest pull in an arena takes 21 ticks over a perfect line. */
    private static final int IN_THE_ARENA = 25;
    /** After so many ticks without getting any farther the hammer lets go. */
    private static final int LONGEST_HANG = 40;

    /** Where the player stands and where the hammer lies: how far to the north or south, and how high. Whatever is in between is built once both are there. */
    private enum Ground {
        LEVEL(-14, 0, 15, 0), FAR(-18.5, 0, 15.5, 0), CLIFF(-9, 9, 10, 0), PIT(-8, 9, -5, 0), STEPS(-14, 8, 14, 0), HILL(-14, 0, 15, 0), WALL(-14, 0, 14, 9);

        private final double z;
        private final double y;
        private final double hammerZ;
        private final double hammerY;

        Ground(double z, double y, double hammerZ, double hammerY) {
            this.z = z;
            this.y = y;
            this.hammerZ = hammerZ;
            this.hammerY = hammerY;
        }

        private void build(Arena arena, int x) {
            switch (this) {
                case LEVEL, FAR -> { }
                case CLIFF, PIT -> fill(arena, x, -19, -8, 9, Blocks.DIRT);
                case STEPS -> {
                    for (int z = -19; z < 9; z++) {
                        fill(arena, x, z, z, (11 - z) / 3, Blocks.DIRT);
                    }
                }
                case HILL -> fill(arena, x, -6, 6, 8, Blocks.DIRT);
                case WALL -> fill(arena, x, 8, 18, 9, Blocks.STONE);
            }
        }
    }

    // ================================================================ arriving

    /**
     * WHAT: Whoever keeps the sneak key down is pulled to the hammer just like everybody else, off a cliff and down steps, whatever their connection is like.
     * WHY: MJ-28, MJ-32 (Decision).
     * HOW: Nine blocks up at the edge of a cliff, three players with a perfect, a usual and a slow connection sneak, click, and do not let go of the key. The hammer lies below them. They must
     * be there as fast as the connection allows, unhurt, and the server must never put them back. (It used to do so twenty times per second for ten seconds: Minecraft holds
     * whoever sneaks back at an edge, and the two games did not agree where that was.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_sneakingPlayerIsNotHeldAtACliff(GameTestHelper helper) {
        arrivesOver(helper, Ground.CLIFF, true, Line.NONE, USUAL, SLOW);
    }

    /**
     * WHAT: The same down a hillside: at every step the player would be held.
     * WHY: MJ-28, MJ-32 (Decision).
     * HOW: As above, from the top of a flight of steps nine blocks high.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_sneakingPlayerIsNotHeldOnSteps(GameTestHelper helper) {
        arrivesOver(helper, Ground.STEPS, true, Line.NONE, USUAL, SLOW);
    }

    /**
     * WHAT: With a slow or stuttering connection one arrives at the hammer as well, on open ground.
     * WHY: MJ-32 (Decision).
     * HOW: Three players are pulled over level ground. The answers of the first one take half a second. From the other two nothing is heard for half a second, and then everything at once,
     * and it is up to one second old. They must arrive without being put back once, and may only lose the time that the connection takes.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_arrivesOverASlowLine(GameTestHelper helper) {
        arrivesOver(helper, Ground.LEVEL, false, SLOW, STUTTERING, WORST);
    }

    /**
     * WHAT: The same right through a hill.
     * WHY: MJ-30, MJ-32 (Decision).
     * HOW: As above, with a hill of dirt 13 blocks thick in between. The blocks have to be gone on the server as well before the player is there.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_breaksThroughOverASlowLine(GameTestHelper helper) {
        arrivesOver(helper, Ground.HILL, false, SLOW, STUTTERING, WORST);
    }

    /**
     * WHAT: With a good connection nobody is put back in front of a hill or a wall either.
     * WHY: MJ-30, MJ-32 (Decision).
     * HOW: Three players are pulled through the hill and up through a wall. (In front of the hill the player's own game used to take away one block that the server left standing, and the server put
     * them back in front of it for a whole second.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_breaksThroughWithoutAHitch(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] arrived = {0};
        pull(arena, -12, Ground.HILL, Line.NONE, false, pull -> pull.arrives(() -> arrived[0]++));
        pull(arena, 0, Ground.HILL, USUAL, false, pull -> pull.arrives(() -> arrived[0]++));
        pull(arena, 12, Ground.WALL, USUAL, false, pull -> pull.arrives(() -> arrived[0]++));
        arena.when(() -> arrived[0] == 3, arena::succeed);
    }

    /**
     * WHAT: Cobwebs and powder snow in the way do not hold anybody: they are smashed like other blocks.
     * WHY: MJ-30, MJ-32 (Decision).
     * HOW: Two players are pulled through cobwebs, with a usual and a slow connection, and one through powder snow. (In cobwebs the server put them back again and again.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_cobwebsDoNotHoldAnybody(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] arrived = {0};
        Block[] webs = {Blocks.COBWEB, Blocks.COBWEB, Blocks.POWDER_SNOW};
        for (int i = 0; i < 3; i++) {
            int x = -12 + 12 * i;
            Block web = webs[i];
            ready(arena, x, Ground.LEVEL, owner -> {
                fill(arena, x, -3, 0, 5, web);
                click(arena, owner, i(x) == 1 ? SLOW : USUAL, false, pull -> pull.arrives(() -> arrived[0]++));
            });
        }
        arena.when(() -> arrived[0] == 3, arena::succeed);
    }

    /** Which lane this is, from 0 to 2. */
    private static int i(int x) {
        return (x + 12) / 12;
    }

    /**
     * WHAT: A hammer that still flies is caught in the air as well, however slow the connection is, and with it in the hand one lands unhurt.
     * WHY: MJ-28, MJ-6, MJ-32 (Decision).
     * HOW: Three players throw the hammer far up into the sky and are pulled after it, over a usual, a slow and a stuttering connection. They must catch it up there, without being put back, fall
     * down again and land unhurt. (On the server the hammer is always some blocks ahead of where a player with a slow connection sees it. They used to fly after it for up to ten seconds.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 500)
    public static void mjolnirPull_catchesTheFlyingHammerOverASlowLine(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {USUAL, SLOW, WORST};
        int[] landed = {0};
        for (int i = 0; i < 3; i++) {
            Line line = lines[i];
            throwUp(arena, -12 + 12 * i, owner -> click(arena, owner, line, false, pull -> arena.when(() -> hammersOf(owner) == 1, () -> {
                pull.endsForBoth();
                int took = arena.time() - pull.start;
                double height = arena.relative(owner.position()).y;
                arena.expect(took < 38 + 2 * delay(line), "The catch should not take much longer than the connection does, but took " + took + " ticks" + pull);
                arena.expect(owner.getMainHandItem().is(DRItems.MJOLNIR.get()) && height > 30, "The hammer should be caught high up in the air, but was at " + round(height) + pull);
                arena.when(() -> HammerFlight.of(owner) == null && owner.isOnGround(), () -> arena.after(3, () -> {
                    arena.expect(owner.getHealth() == 20, "Whoever holds the hammer should land unhurt, but health is " + owner.getHealth() + pull);
                    arena.expect(pull.game.setBacks() == 0, "The server should believe where the player is, but has put them back " + pull.game.setBacks() + " times" + pull);
                    landed[0]++;
                }));
            })));
        }
        arena.when(() -> landed[0] == 3, arena::succeed);
    }

    /**
     * WHAT: The second throw in the air and the pull after it only take longer by what the connection needs, however slow it is.
     * WHY: MJ-28, MJ-32 (Decision).
     * HOW: Three players are pulled up into the sky, throw the hammer once more before they land, and are pulled again, over a usual, a slow and a stuttering connection. The second pull may only take as long as over a
     * perfect line, and what the connection needs on top. (Half a second of delay used to
     * make 127 ticks out of 30: most of the time the players crept along behind the hammer.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 500)
    public static void mjolnirPull_secondPullOverASlowLine(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {USUAL, SLOW, STUTTERING};
        int[] caught = {0};
        for (int i = 0; i < 3; i++) {
            Line line = lines[i];
            throwUp(arena, -12 + 12 * i, owner -> click(arena, owner, line, false, first -> arena.when(() -> kindOf(first.game.body()) == HammerFlight.Kind.SAIL, () -> {
                first.game.look(0, -80);
                first.game.holdRightClickFor(20, () -> arena.when(() -> hammerOf(arena, owner) != null, () -> arena.after(6, () -> click(arena, first.game, owner, line, false, second -> {
                    arena.expect(!owner.isOnGround(), "Set-up: the second throw should be in the air" + second);
                    arena.when(() -> hammersOf(owner) == 1, () -> {
                        int took = arena.time() - second.start;
                        arena.expect(took < 45 + 2 * delay(line), "The second pull should not take much longer than the connection does, but took " + took + " ticks" + second);
                        arena.expect(owner.getMainHandItem().is(DRItems.MJOLNIR.get()), "The hammer should be in the hand" + second);
                        arena.expect(second.game.setBacks() == 0, "The server should believe where the player is, but has put them back " + second.game.setBacks() + " times" + second);
                        caught[0]++;
                    });
                }))));
            })));
        }
        arena.when(() -> caught[0] == 3, arena::succeed);
    }

    /**
     * WHAT: A hammer that flies away so far that the player's own game does not show it any more pulls them just as well.
     * WHY: MJ-28, MJ-32 (Decision).
     * HOW: From the top of a pillar three players throw the hammer straight ahead and wait until their own games have lost sight of it. Then they are pulled, over a perfect, a usual and a slow connection. They must be there
     * as fast as the connection allows. (They used to fly to where it was at the click, and wait there in the air.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPullFar", timeoutTicks = 900)
    public static void mjolnirPull_followsAHammerOutOfSight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {Line.NONE, USUAL, SLOW};
        int[] caught = {0};
        for (int i = 0; i < 3; i++) {
            Line line = lines[i];
            int x = -12 + 12 * i;
            arena.setBlock(x, 89, -14, Blocks.STONE);
            TestPlayer owner = arena.player("owner" + x, x, 0, -14);
            owner.moveTo(arena.at(x, 90, -14));
            owner.hold(DRItems.MJOLNIR.get());
            owner.look(0, -2);
            Vec3 start = owner.position();
            arena.loadWay(start, start.add(0, 0, 220));
            arena.when(() -> IntStream.rangeClosed(0, 25).allMatch(step -> arena.level().isPositionEntityTicking(new BlockPos(start.add(0, 0, 8 * step)))), () -> owner.holdRightClickFor(FULL_CHARGE, () -> {
                OwnGame game = OwnGame.start(arena, owner, line);
                arena.when(() -> !game.seesHammer(), () -> click(arena, game, owner, line, false, pull -> arena.when(() -> hammersOf(owner) == 1 || arena.time() - pull.start > 150, () -> {
                    int took = arena.time() - pull.start;
                    arena.expect(took < 45 + 2 * delay(line), "The player should follow the hammer although they do not see it, but " + (took > 150 ? "never got there" : "needed " + took + " ticks") + pull);
                    arena.expect(owner.getMainHandItem().is(DRItems.MJOLNIR.get()) && arena.relative(owner.position()).y > 60, "The hammer should be caught in the air, but the player is at " + arena.relative(owner.position()) + pull);
                    caught[0]++;
                })));
            }));
        }
        arena.when(() -> caught[0] == 3, arena::succeed);
    }

    private static void arrivesOver(GameTestHelper helper, Ground ground, boolean keepsSneaking, Line... lines) {
        Arena arena = Arena.of(helper);
        int[] arrived = {0};
        for (int i = 0; i < lines.length; i++) {
            pull(arena, -12 + 12 * i, ground, lines[i], keepsSneaking, pull -> pull.arrives(() -> arrived[0]++));
        }
        arena.when(() -> arrived[0] == lines.length, arena::succeed);
    }

    /**
     * WHAT: The same is true for a hammer that lies there, out of sight, and the ground around it stays whole.
     * WHY: MJ-28, MJ-30, MJ-32 (Decision).
     * HOW: The hammer lies 34 blocks away, two more than the test server tells anybody of. Three players are pulled there, over a perfect, a usual and a slow connection. They must arrive as fast as the connection allows, and
     * no block next to the hammer may be missing.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_findsAHammerThatLiesOutOfSight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {Line.NONE, USUAL, SLOW};
        int[] arrived = {0};
        for (int i = 0; i < 3; i++) {
            Line line = lines[i];
            ready(arena, -12 + 12 * i, Ground.FAR, owner -> {
                BlockPos hammer = hammerOf(arena, owner).blockPosition();
                Supplier<Long> ground = () -> BlockPos.betweenClosedStream(hammer.offset(-1, -1, -3), hammer.offset(1, -1, 1)).filter(pos -> !arena.level().getBlockState(pos).isAir()).count();
                long whole = ground.get();
                OwnGame game = OwnGame.start(arena, owner, line);
                arena.when(() -> !game.seesHammer(), () -> click(arena, game, owner, line, false, pull -> pull.arrives(() -> {
                    arena.expect(ground.get() == whole, "The ground around the hammer should stay whole, but " + (whole - ground.get()) + " blocks are gone" + pull);
                    arrived[0]++;
                })));
            });
        }
        arena.when(() -> arrived[0] == 3, arena::succeed);
    }

    // ================================================================ letting go

    /**
     * WHAT: Whatever holds a player up, nobody hangs in the pull: after two seconds in which they have not come any closer it is over for everybody who sees them, and the hammer comes to
     * them instead.
     * WHY: MJ-32 (Decision).
     * HOW: Three pulls lead nowhere: one player's line breaks down, a wall of chests is in the way of the second, and the third may not break the stone in front of them, as in a protected area. The server
     * must let go after two seconds, the hammer must come back into their hand, a bystander must hear that the pull has begun and that it is over, and the players' own games must be free again.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 400)
    public static void mjolnirPull_letsGoOfWhoeverItCannotBring(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer bystander = arena.player("bystander", 6, 0, -17);
        int[] free = {0};
        for (int i = 0; i < 3; i++) {
            int lane = i;
            int x = -12 + 12 * i;
            ready(arena, x, Ground.LEVEL, owner -> {
                if (lane > 0) {
                    fill(arena, x, 0, 2, 7, lane == 1 ? Blocks.CHEST : Blocks.STONE);
                }
                Consumer<BlockEvent.BreakEvent> protection = event -> event.setCanceled(event.isCanceled() || lane == 2 && event.getPlayer() == owner);
                MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.BreakEvent.class, protection);
                click(arena, owner, USUAL, false, pull -> {
                    if (lane == 0) {
                        arena.after(8, () -> pull.game.blockTheLine(1000));
                    }
                    arena.when(() -> !HammerFlight.isPulled(owner), () -> {
                        int took = arena.time() - pull.start;
                        arena.expect(took > LONGEST_HANG - 5 && took < LONGEST_HANG + 20, "The hammer should let go two seconds after the player got stuck, but that was after " + took + " ticks" + pull);
                        arena.expect(kinds(bystander, owner).equals(List.of(HammerFlight.Kind.PULL, HammerFlight.Kind.SAIL)), "Everybody should hear that the pull is over, but heard " + kinds(bystander, owner));
                        arena.when(() -> hammersOf(owner) == 1, () -> arena.after(15, () -> {
                            MinecraftForge.EVENT_BUS.unregister(protection);
                            arena.expect(owner.getMainHandItem().is(DRItems.MJOLNIR.get()), "The hammer should have come into the hand");
                            arena.expect(lane == 0 || HammerFlight.of(pull.game.body()) == null, "In the player's own game the pull should be over as well" + pull);
                            arena.expect(pull.game.setBacks() <= 2, "The player should not be thrown to and fro, but was put back " + pull.game.setBacks() + " times" + pull);
                            free[0]++;
                        }));
                    });
                });
            });
        }
        arena.when(() -> free[0] == 3, arena::succeed);
    }

    /**
     * WHAT: If something else ends the pull, everybody who sees the player hears of that at once.
     * WHY: MJ-32 (Decision).
     * HOW: A player in creative mode begins to fly in the middle of a pull. Others do not know that somebody flies, and used to see them hang on the hammer for ten more seconds.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 200)
    public static void mjolnirPull_othersHearWhenItEnds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer bystander = arena.player("bystander", 6, 0, -17);
        throwUp(arena, 0, owner -> {
            owner.setGameMode(GameType.CREATIVE);
            owner.setShiftKeyDown(true);
            owner.rightClickWithEmptyHand();
            arena.after(5, () -> {
                arena.expect(HammerFlight.isPulled(owner), "Set-up: the player should be on the way to the hammer");
                owner.getAbilities().flying = true;
                arena.after(2, () -> {
                    arena.expect(HammerFlight.of(owner) == null, "Whoever flies by themselves should not be pulled any more");
                    arena.expect(kinds(bystander, owner).equals(List.of(HammerFlight.Kind.PULL, HammerFlight.Kind.SAIL)), "The bystander should hear that the pull is over, but heard " + kinds(bystander, owner));
                    arena.succeed();
                });
            });
        });
    }

    // ================================================================ what the player's own game and the server agree on

    /**
     * WHAT: Over a slow line the flight is not over before the player has seen it end: the hammer in the hand still protects them when they land, and only then it has to rest.
     * WHY: MJ-6, MJ-28, MJ-32 (Decision).
     * HOW: Three players are pulled steeply down to a hammer nine blocks below them, over slow and stuttering connections. When the server says that they have caught it, their own games still pull them on for a
     * while, and bump into the ground. That is not their landing: as long as the flight goes on in their own game, it has to go on for the server. They must be unhurt at the end, and the
     * hammer must rest.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_isNotOverBeforeThePlayerSeesIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {SLOW, STUTTERING, WORST};
        int[] landed = {0};
        for (int i = 0; i < 3; i++) {
            pull(arena, -12 + 12 * i, Ground.PIT, lines[i], false, pull -> {
                pull.endsForBoth();
                arena.when(() -> hammersOf(pull.owner) == 1, () -> arena.when(() -> HammerFlight.of(pull.owner) == null, () -> arena.after(3, () -> {
                    arena.expect(pull.owner.getHealth() == 20, "Whoever holds the hammer should land unhurt, but health is " + pull.owner.getHealth() + pull);
                    arena.expect(pull.owner.getCooldowns().isOnCooldown(DRItems.MJOLNIR.get()), "After the landing the hammer should need its rest" + pull);
                    landed[0]++;
                })));
            });
        }
        arena.when(() -> landed[0] == 3, arena::succeed);
    }

    /**
     * WHAT: Whatever blocks a player smashes on the way over a slow line, they are gone for everybody, also those they smash after the server has already given them the hammer.
     * WHY: MJ-30, MJ-32 (Decision).
     * HOW: High up in the sky the hammer flies through a narrow shaft in a tower of dirt, close to its wall, and three players fly after it over slow and stuttering connections. They are wider than the hammer and dig on
     * until they hear that they have it. They must not be put back, and at the end the player's own game and the server must have the same blocks. (Only with the worst connection that may happen once,
     * after the catch: for a second one game has them upright and the other one still flat, as with everybody who crawls through a tunnel.)
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 500)
    public static void mjolnirPull_smashedBlocksAreGoneForEverybody(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Line[] lines = {SLOW, STUTTERING, WORST};
        int[] landed = {0};
        for (int i = 0; i < 3; i++) {
            Line line = lines[i];
            int x = -12 + 12 * i;
            throwUp(arena, x, owner -> {
                ThrownMjolnir hammer = hammerOf(arena, owner);
                hammer.setPos(arena.at(x + 0.4, arena.relative(hammer.position()).y, -13.6)); // a throw is never quite straight
                hammer.setDeltaMovement(0, 3.2, 0);
                hammer.hasImpulse = true;
                for (int y = 32; y < 130; y++) {
                    arena.setBlock(x + 1, y, -14, Blocks.DIRT);
                    arena.setBlock(x, y, -13, Blocks.DIRT);
                    arena.setBlock(x + 1, y, -13, Blocks.DIRT);
                }
                arena.after(2, () -> click(arena, owner, line, false, pull -> arena.when(() -> hammersOf(owner) == 1, () -> {
                    arena.expect(arena.relative(owner.position()).y > 40, "Set-up: the hammer should be caught in the tower" + pull);
                    arena.when(() -> HammerFlight.of(owner) == null, () -> arena.after(5 + 2 * delay(line), () -> {
                        arena.expect(pull.game.setBacks() <= (line == WORST ? 1 : 0), "The server should believe where the player is, but has put them back " + pull.game.setBacks() + " times" + pull);
                        arena.expect(pull.game.wrongBlocks().isEmpty(), "Everybody should see the same blocks, but not at " + pull.game.wrongBlocks() + pull);
                        landed[0]++;
                    }));
                })));
            });
        }
        arena.when(() -> landed[0] == 3, arena::succeed);
    }

    /**
     * WHAT: If the line breaks down for so long that the pull is over meanwhile, the player's own game puts back the blocks that it has smashed for nothing. Otherwise they would run into something they do not see.
     * WHY: MJ-32 (Decision).
     * HOW: Two players are pulled through a hill. In front of it nothing gets through any more, for two and a half and for five seconds. Meanwhile the hammer comes back to them, and their own games have dug right through the
     * hill. Once the line is there again, the hammer must be in the inventory, the flight must be over in both games, and both must have the same blocks.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 400)
    public static void mjolnirPull_brokenLineLeavesNoHoles(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] free = {0};
        for (int i = 0; i < 2; i++) {
            int pause = i == 0 ? 50 : 100;
            pull(arena, -8 + 16 * i, Ground.HILL, USUAL, false, pull -> arena.after(7, () -> {
                pull.game.blockTheLine(pause);
                arena.after(pause + 80, () -> {
                    arena.expect(hammersOf(pull.owner) == 1, "The hammer should have come back" + pull);
                    arena.expect(HammerFlight.of(pull.owner) == null && HammerFlight.of(pull.game.body()) == null, "The flight should be over in both games" + pull);
                    arena.expect(pull.owner.position().distanceTo(pull.game.body().position()) < 0.1, "Both games should have the player in the same place" + pull);
                    arena.expect(pull.game.wrongBlocks().isEmpty(), "Everybody should see the same blocks, but not at " + pull.game.wrongBlocks() + pull);
                    free[0]++;
                });
            }));
        }
        arena.when(() -> free[0] == 2, arena::succeed);
    }

    // ================================================================ the sneak key

    /**
     * WHAT: The sneak key that began the pull does nothing else as long as it is down: clicking on does not call the hammer back, and after the catch one does not dive. Pressed anew it begins a dive.
     * WHY: MJ-28 (Decision), MJ-3 (Guide).
     * HOW: A player holds both the sneak key and the right mouse button while the hammer pulls them up into the sky; the game then clicks every four ticks. They must catch the hammer up there, and
     * go on by inertia for as long as they hold the key. Then they let go of it and press it again. Now they must dive, on the server and in their own game.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 300)
    public static void mjolnirPull_heldSneakKeyOnlyPulls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        throwUp(arena, 0, owner -> click(arena, owner, USUAL, true, pull -> {
            ThrownMjolnir hammer = hammerOf(arena, owner);
            arena.everyTick(() -> {
                if (hammer.isAlive()) {
                    arena.expect(!hammer.isCalled(), "Clicking on should not call the hammer back" + pull);
                    if ((arena.time() - pull.start) % 4 == 0) {
                        pull.game.rightClickWithEmptyHand();
                    }
                }
            });
            arena.when(() -> hammersOf(owner) == 1, () -> arena.after(8, () -> {
                arena.expect(kindOf(owner) == HammerFlight.Kind.SAIL && kindOf(pull.game.body()) == HammerFlight.Kind.SAIL, "The key that is still down should not begin a dive, but server and own game say "
                        + kindOf(owner) + " and " + kindOf(pull.game.body()));
                pull.game.holdSneakKey(false);
                arena.after(4, () -> {
                    pull.game.holdSneakKey(true);
                    arena.after(5, () -> {
                        arena.expect(kindOf(owner) == HammerFlight.Kind.DIVE && kindOf(pull.game.body()) == HammerFlight.Kind.DIVE, "Pressed anew the key should begin a dive, but server and own game say "
                                + kindOf(owner) + " and " + kindOf(pull.game.body()));
                        arena.succeed();
                    });
                });
            }));
        }));
    }

    /**
     * WHAT: Whoever dives off an edge is not held there either, although they sneak.
     * WHY: MJ-32 (Decision).
     * HOW: After a catch in the air three players are put right above a platform twelve blocks high, still fast, and begin to dive, so that they come over its edge at different moments of the dive.
     * The server must not put them back, and they must land on the ground below, unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "mjolnirPull", timeoutTicks = 400)
    public static void mjolnirPull_diverIsNotHeldAtAnEdge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] landed = {0};
        for (int i = 0; i < 3; i++) {
            int x = -12 + 12 * i;
            double z = -9.3 + 0.2 * i;
            throwUp(arena, x, owner -> click(arena, owner, USUAL, false, pull -> arena.when(() -> hammersOf(owner) == 1, () -> arena.after(5, () -> {
                fill(arena, x, -13, -4, 12, Blocks.STONE);
                owner.look(0, 40);
                pull.game.putAt(arena.at(x, 12.2, z), new Vec3(0, 0, 1.5));
                pull.game.holdSneakKey(true);
                arena.when(() -> HammerFlight.of(owner) == null, () -> arena.after(3, () -> {
                    Vec3 place = arena.relative(owner.position());
                    arena.expect(pull.game.setBacks() == 0, "The server should not hold the diver at the edge, but has put them back " + pull.game.setBacks() + " times" + pull);
                    arena.expect(place.y < 1 && place.z > -3, "The dive should end on the ground below the platform, but ended at " + place);
                    arena.expect(owner.getHealth() == 20, "The diver should be unhurt, but health is " + owner.getHealth());
                    landed[0]++;
                }));
            }))));
        }
        arena.when(() -> landed[0] == 3, arena::succeed);
    }

    // ================================================================ helpers

    /** One pull, from the click on. */
    private record Pull(Arena arena, TestPlayer owner, OwnGame game, Line line, int start, List<String> way) {
        /** The player must get the hammer into the hand as fast as the connection allows, unhurt, and the server must believe their game all the time. */
        private void arrives(Runnable then) {
            this.arena.when(() -> hammersOf(this.owner) == 1 || this.arena.time() - this.start > 150, () -> {
                int took = this.arena.time() - this.start;
                int longest = IN_THE_ARENA + 2 * delay(this.line);
                this.arena.expect(took <= longest, "The player should be at the hammer after " + longest + " ticks at the most, but " + (took > 150 ? "never got there" : "needed " + took) + this);
                this.arena.expect(this.game.setBacks() == 0, "The server should believe where the player is, but has put them back " + this.game.setBacks() + " times" + this);
                this.arena.expect(this.owner.getMainHandItem().is(DRItems.MJOLNIR.get()), "The hammer should be in the hand" + this);
                this.arena.expect(this.owner.getHealth() == 20, "The player should be unhurt, but health is " + this.owner.getHealth() + this);
                then.run();
            });
        }

        /** From now on the server may not end the flight before the player's own game does. */
        private void endsForBoth() {
            this.arena.when(() -> HammerFlight.of(this.game.body()) != null, () -> this.arena.everyTick(() -> this.arena.expect(HammerFlight.of(this.owner) != null || HammerFlight.of(this.game.body()) == null,
                    "The server has ended the flight although the player still flies in their own game" + this)));
        }

        @Override
        public String toString() {
            return "; " + this.line + ", height and distance every four ticks: " + String.join(" ", this.way);
        }
    }

    /** A player with their own game sneaks and clicks, so that the hammer pulls them. */
    private static void pull(Arena arena, int x, Ground ground, Line line, boolean keepsSneaking, Consumer<Pull> afterClick) {
        ready(arena, x, ground, owner -> click(arena, owner, line, keepsSneaking, afterClick));
    }

    /** Throws the hammer, puts it and its owner to their places, and builds what is in between. */
    private static void ready(Arena arena, int x, Ground ground, Consumer<TestPlayer> then) {
        TestPlayer owner = arena.player("owner" + x, x, 0, -14);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        owner.getInventory().selected = 4; // whatever is only picked up gets into the first free slot, and not into this hand
        owner.hold(DRItems.MJOLNIR.get());
        owner.face(arena.at(x, 0, 10));
        owner.holdRightClickFor(FULL_CHARGE, () -> arena.when(() -> hammerOf(arena, owner) != null && hammerOf(arena, owner).isStuck(), () -> {
            fill(arena, x, -19, 18, -1, Blocks.STONE); // without the crater
            ground.build(arena, x);
            int below = (int) ground.hammerY - 1;
            fill(arena, x, (int) ground.hammerZ - 1, (int) ground.hammerZ + 1, below, below, Blocks.BEDROCK); // it does not dig itself in here
            owner.moveTo(arena.at(x, ground.y, ground.z));
            hammerOf(arena, owner).bounce().cancel(); // where it bounced to is random
            arena.after(3, () -> {
                hammerOf(arena, owner).setPos(arena.at(x, ground.hammerY + HammerBounce.STANDING, ground.hammerZ));
                arena.after(5, () -> {
                    owner.setHealth(20);
                    then.accept(owner);
                });
            });
        }));
    }

    /** Throws the hammer far up into the sky. */
    private static void throwUp(Arena arena, int x, Consumer<TestPlayer> whileItFlies) {
        TestPlayer owner = arena.player("owner" + x, x, 0, -14);
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000));
        owner.hold(DRItems.MJOLNIR.get());
        owner.face(owner.getEyePosition().add(0, 20, 9));
        owner.holdRightClickFor(FULL_CHARGE, () -> arena.after(5, () -> whileItFlies.accept(owner)));
    }

    private static void click(Arena arena, TestPlayer owner, Line line, boolean keepsSneaking, Consumer<Pull> afterClick) {
        click(arena, OwnGame.start(arena, owner, line), owner, line, keepsSneaking, afterClick);
    }

    private static void click(Arena arena, OwnGame game, TestPlayer owner, Line line, boolean keepsSneaking, Consumer<Pull> afterClick) {
        game.holdSneakKey(true);
        arena.after(2, () -> {
            game.rightClickWithEmptyHand();
            if (!keepsSneaking) {
                arena.after(3, () -> game.holdSneakKey(false));
            }
            Pull pull = new Pull(arena, owner, game, line, arena.time(), new ArrayList<>());
            arena.everyTick(() -> {
                if ((arena.time() - pull.start) % 4 == 0 && pull.way.size() < 30) {
                    Vec3 place = arena.relative(owner.position());
                    pull.way.add(round(place.y) + "/" + round(place.z));
                }
            });
            afterClick.accept(pull);
        });
    }

    /** How long an answer from the player takes at the most, in ticks. */
    private static int delay(Line line) {
        return line.down() + line.up() + (line.burst() > 1 ? line.burst() : 0);
    }

    /** Fills a lane five blocks wide up to this height. */
    private static void fill(Arena arena, int x, int fromZ, int toZ, int height, Block block) {
        fill(arena, x, fromZ, toZ, Math.min(0, height), Math.max(0, height) - 1, block);
    }

    private static void fill(Arena arena, int x, int fromZ, int toZ, int fromY, int toY, Block block) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int z = fromZ; z <= toZ; z++) {
                for (int y = fromY; y <= toY; y++) {
                    arena.setBlock(x + dx, y, z, block);
                }
            }
        }
    }

    /** What this viewer has heard about the flight of this player. */
    private static List<HammerFlight.Kind> kinds(TestPlayer viewer, Player flyer) {
        List<HammerFlight.Kind> kinds = new ArrayList<>();
        for (HammerFlightS2CPacket packet : viewer.messages(HammerFlightS2CPacket.class)) {
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
            packet.toBytes(data);
            if (data.readVarInt() == flyer.getId()) {
                kinds.add(HammerFlight.Kind.values()[data.readByte()]);
            }
        }
        return kinds;
    }

    private static HammerFlight.Kind kindOf(Player player) {
        HammerFlight flight = HammerFlight.of(player);
        return flight == null ? null : flight.kind();
    }

    private static int hammersOf(TestPlayer player) {
        return player.getInventory().countItem(DRItems.MJOLNIR.get());
    }

    private static ThrownMjolnir hammerOf(Arena arena, TestPlayer owner) {
        return arena.level().getEntitiesOfClass(ThrownMjolnir.class, arena.bounds().inflate(0, 150, 250)).stream().filter(hammer -> hammer.getOwner() == owner).findFirst().orElse(null);
    }

    private static String round(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
