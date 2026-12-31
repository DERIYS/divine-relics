package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.core.networking.packets.GuardBreakS2CPacket;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.ClientCopy;
import com.deriys.divinerelics.gametest.support.RunicPlayer;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossLegs;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.miniboss.MiniBossSettings;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.dreki.DrekiMoves;
import com.deriys.divinerelics.miniboss.dreki.DrekiSettings;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientSettings;
import com.deriys.divinerelics.miniboss.hateful.HatefulSettings;
import com.deriys.divinerelics.miniboss.hateful.HatefulMoves;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import com.deriys.divinerelics.miniboss.traveller.TravellerSettings;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib3.core.manager.AnimationData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** What all four mini bosses have in common. What only one of them does is in a class of its own. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MiniBossTests {
    private static List<EntityType<? extends MiniBoss>> kinds() {
        return List.of(DREntityTypes.HATEFUL.get(), DREntityTypes.TRAVELLER.get(), DREntityTypes.FROST_ANCIENT.get(), DREntityTypes.DREKI.get());
    }

    /** A boss that has introduced itself long ago and does nothing by itself. It looks south (+z), like the players of the arena. */
    static <B extends MiniBoss> B still(Arena arena, EntityType<B> type, double x, double z) {
        B boss = arena.passive(type, x, 0, z);
        introduced(boss);
        boss.setYRot(0.0F);
        boss.yBodyRot = 0.0F;
        boss.yHeadRot = 0.0F;
        return boss;
    }

    static void introduced(MiniBoss boss) {
        CompoundTag tag = boss.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        boss.load(tag);
    }

    /**
     * WHAT: A mini boss introduces itself first: it cannot be hurt and does not attack. Then it can be hurt, and it attacks a player it sees.
     * WHY: MB-2, MB-3.
     * HOW: Each kind stands 6 blocks from a player, one after the other. It is struck in the middle of its introduction, where it must lose nothing, and
     * right after it, where it must. Then it has to come for the player or attack them.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 1200)
    public static void miniBoss_introducesItselfFirst(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Enemy", 0, 0, 6);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        introduce(arena, player, 0);
    }

    private static void introduce(Arena arena, TestPlayer player, int number) {
        if (number >= kinds().size()) {
            arena.succeed();
            return;
        }
        player.setHealth(1000.0F);
        player.setPos(arena.at(0, 0, 6));
        MiniBoss boss = arena.spawn(kinds().get(number), 0, 0, 0);
        int lasts = boss.findMove(BossMove.INTRO).getDuration();
        String name = boss.getBossName();
        arena.after(lasts / 2, () -> {
            arena.expect(boss.isDoing(BossMove.INTRO) && !boss.isIntroduced(), name + " is not introducing itself");
            boss.hurt(DamageSource.GENERIC, 10.0F);
            arena.expectNear(boss.getHealth(), boss.getMaxHealth(), 0.01D, name + "'s health when struck during its introduction");
            boss.knockback(2.0D, 1.0D, 0.0D);
            arena.expectNear(boss.getDeltaMovement().horizontalDistance(), 0.0D, 0.01D, "how fast " + name + " is pushed during its introduction");
            arena.expect(!boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100)), name + " can be slowed down during its introduction");
        });
        arena.after(lasts + 5, () -> {
            arena.expect(boss.isIntroduced(), name + " has not finished its introduction in time");
            boss.hurt(DamageSource.GENERIC, 10.0F);
            arena.expect(boss.getHealth() < boss.getMaxHealth(), name + " cannot be hurt after its introduction");
            Vec3 place = boss.position();
            arena.when(() -> boss.getTarget() == player && (boss.getMove() != null || boss.position().distanceTo(place) > 0.5D), () -> {
                boss.discard();
                introduce(arena, player, number + 1);
            });
        });
    }

    /**
     * WHAT: It walks as fast as its feet do in the animation.
     * WHY: MB-11.
     * HOW: Each kind goes for a husk 24 blocks away, each on a lane of its own. Once it is on its way, two seconds must carry it as far as its speed promises,
     * or the time until it stops for its first attack.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBoss_walksAsFastAsItsFeet(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = arena.spawn(kind, x, 0, -12);
            introduced(boss);
            boss.targetSelector.removeAllGoals();
            boss.setTarget(arena.dummy(x, 0, 12, 100));
            Vec3[] place = new Vec3[2];
            double[] promised = new double[1];
            int[] ticks = new int[1];
            for (int tick = 20; tick <= 60; tick++) {
                boolean first = tick == 20;
                arena.after(tick, () -> {
                    if (first) {
                        place[0] = boss.position();
                    } else if (boss.getMove() == null && ticks[0] >= 0) {
                        place[1] = boss.position();
                        promised[0] += BossStats.walked(boss.getAttributeValue(Attributes.MOVEMENT_SPEED)) / 20.0D; // one that runs is faster than at first
                        ticks[0]++;
                    } else if (ticks[0] > 0) { // it stands still for an attack
                        ticks[0] = -ticks[0];
                    }
                });
            }
            arena.after(61, () -> {
                arena.expect(Math.abs(ticks[0]) >= 12, boss.getBossName() + " walked for only " + Math.abs(ticks[0]) + " ticks before it attacked");
                arena.expectNear(place[1].distanceTo(place[0]), promised[0], promised[0] * 0.12D, "how far " + boss.getBossName() + " walked in " + Math.abs(ticks[0]) + " ticks");
            });
            x += 8;
        }
        arena.after(65, arena::succeed);
    }

    /**
     * WHAT: It is too heavy to be pulled or frozen solid, whatever its health is set to. The Frost Ancient is a creature of ice as well.
     * WHY: MB-12.
     * HOW: Every kind gets only 20 health and no knockback resistance, and must count as heavy all the same. Of the four only the Frost Ancient may be icy.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 20)
    public static void miniBoss_isTooHeavyToPull(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = still(arena, kind, x, 0);
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D);
            boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0D);
            arena.expect(BladesTargets.isHeavy(boss), boss.getBossName() + " can be pulled");
            arena.expect(BladesTargets.isIcy(boss) == (kind == DREntityTypes.FROST_ANCIENT.get()), boss.getBossName() + " is icy or not, the wrong way round");
            x += 8;
        }
        arena.succeed();
    }

    /**
     * WHAT: A leap carries a mini boss ahead in step with its animation, also on the screen of a player, and it ends where the server has it.
     * WHY: MB-13.
     * HOW: The Traveller leaps while a player looks on. On this player's screen he must never be farther than a third of a block from where the animation
     * wants him, and a second later right where he is on the server.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossLeap_isInStepOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        BossMove slam = boss.findMove("slam_attack");
        double from = boss.getZ();
        double[] worst = new double[1];
        leapOnAScreen(arena, boss, null, 0.1D, (screen, i) -> {
            if (screen.getMove() == slam) {
                worst[0] = Math.max(worst[0], Math.abs(screen.getZ() - from - slam.ahead((int) screen.getMoveTick(0.0F) + 1)));
                arena.expect(worst[0] < 0.34D, "he was " + worst[0] + " blocks from his place in the leap on the screen of a player");
            }
        });
    }

    /**
     * WHAT: The game has stood still while a boss began to move: it still goes its whole way from where it stood, once, and is neither suddenly halfway nor farther than on the server.
     * WHY: MB-13 (the user: "sometime hateful just teleports to another spot instead of doing it with its animation").
     * HOW: The Hateful's dash and cleaves and the Traveller's charge, one after the other. The screen of a player stands still for 6 or 10 ticks when they begin, and then gets all the messages of the server at once.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 500)
    public static void miniBossWay_isGoneOnceAfterAStutter(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("Viewer", 12, 0, 0);
        List<Way> ways = List.of(new Way(DREntityTypes.HATEFUL.get(), "dash", 6), new Way(DREntityTypes.HATEFUL.get(), "cleave", 6), new Way(DREntityTypes.TRAVELLER.get(), "charge_attack", 6),
                new Way(DREntityTypes.TRAVELLER.get(), "charge_attack", 10));
        int[] done = {0};
        for (int i = 0; i < ways.size(); i++) {
            Way way = ways.get(i);
            MiniBoss boss = still(arena, way.kind, -9 + 6 * i, -10);
            arena.after(10, () -> arena.when(() -> ClientCopy.of(viewer, boss) != null, () -> {
                BossMove move = boss.findMove(way.move);
                ClientCopy<MiniBoss> screen = ClientCopy.of(viewer, boss);
                screen.tick();
                double start = boss.getZ();
                double fastest = IntStream.range(0, move.getDuration()).mapToDouble(tick -> move.ahead(tick + 1) - move.ahead(tick)).max().orElseThrow();
                StringBuilder path = new StringBuilder();
                double[] worst = {0.0D, 0.0D};
                boss.begin(move, null);
                for (int j = way.pause + 1; j <= move.getDuration() + 25; j++) {
                    arena.after(j, () -> {
                        double before = screen.entity().getZ();
                        screen.tick();
                        worst[0] = Math.max(worst[0], Math.abs(screen.entity().getZ() - before));
                        worst[1] = Math.max(worst[1], screen.entity().getZ() - start);
                        path.append(String.format(Locale.ROOT, " %.1f", screen.entity().getZ() - start));
                    });
                }
                arena.after(move.getDuration() + 26, () -> {
                    double whole = boss.getZ() - start;
                    String what = "after a stutter of " + way.pause + " ticks, in the " + move + ":" + path;
                    arena.expect(whole > 1.5D, "it only went " + whole + " blocks, so this tests nothing");
                    arena.expect(worst[0] < Math.max(fastest, 0.8D) + 0.1D, "it went " + worst[0] + " blocks in one tick " + what);
                    arena.expect(worst[1] < whole + 0.2D, "it went " + worst[1] + " blocks instead of " + whole + " " + what);
                    arena.expectNear(screen.entity().getZ(), boss.getZ(), 0.05D, "where it is in the end " + what);
                    if (++done[0] == ways.size()) {
                        arena.succeed();
                    }
                });
            }));
        }
    }

    private record Way(EntityType<? extends MiniBoss> kind, String move, int pause) {
    }

    /**
     * WHAT: When a boss that can climb a whole block leaps up a step, it climbs it on the screen of a player at the same time.
     * WHY: MB-13.
     * HOW: A ledge begins two blocks ahead of the Traveller. In the leap he may never be farther than a third of a block from where the animation wants him.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossLeap_climbsAStepOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -2; x <= 2; x++) {
            for (int z = -6; z <= 0; z++) {
                arena.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        boss.maxUpStep = 1.0F;
        BossMove slam = boss.findMove("slam_attack");
        double from = boss.getZ();
        leapOnAScreen(arena, boss, null, 0.34D, (screen, i) -> {
            screen.maxUpStep = 1.0F;
            if (screen.getMove() == slam) {
                arena.expectNear(screen.getZ() - from, slam.ahead((int) screen.getMoveTick(0.0F) + 1), 0.34D, "how far he has leapt up the step on the screen of a player");
            }
            if (i == 40) {
                arena.expectNear(arena.relative(boss.position()).y, 1.0D, 0.01D, "how high he stands on the server, or this tests nothing");
            }
        });
    }

    /**
     * WHAT: When it still turns shortly before it leaps, it leaps the right way on the screen of a player as well.
     * WHY: MB-13.
     * HOW: The husk he aims at is moved aside in every tick until he takes off. After the leap he may not slide more than a third of a block on the screen.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossLeap_followsALateTurnOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        Husk target = arena.dummy(0, 0, -3, 500);
        leapOnAScreen(arena, boss, target, 0.34D, (screen, i) -> {
            if (i < 21) {
                target.setPos(arena.at(0.3D * i, 0, -3));
            } else if (i == 40) {
                arena.expect(arena.relative(boss.position()).x > 1.0D, "he did not turn after the husk, so this tests nothing");
            }
        });
    }

    /**
     * WHAT: When it staggers in the middle of a leap, it stops on the screen of a player where it stops on the server.
     * WHY: MB-13.
     * HOW: The Traveller is staggered half a tick's way into his leap. On the screen he may go on for one step at most.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossLeap_canBeBrokenOffOnAScreen(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        leapOnAScreen(arena, boss, null, 0.8D, (screen, i) -> {
            if (i == 22) {
                boss.stagger();
            }
        });
    }

    /**
     * Lets it do the Traveller's leap while a player looks on, and tells about every tick on that player's screen.
     *
     * @param slides so far it may be moved on the screen after its leap, until it is where the server has it
     */
    private static void leapOnAScreen(Arena arena, MiniBoss boss, Husk target, double slides, BiConsumer<MiniBoss, Integer> each) {
        TestPlayer viewer = arena.player("Viewer", 8, 0, 0);
        BossMove slam = boss.findMove("slam_attack");
        // Not at once: when somebody else comes into sight in the same tick, such as a player from the next arena, Minecraft does not tell the first one what has just changed.
        arena.after(10, () -> arena.when(() -> ClientCopy.of(viewer, boss) != null, () -> {
            ClientCopy<MiniBoss> screen = ClientCopy.of(viewer, boss);
            Vec3[] landed = new Vec3[1];
            boss.begin(slam, target);
            for (int i = 1; i < 60; i++) {
                int tick = i;
                arena.after(i, () -> {
                    screen.tick();
                    each.accept(screen.entity(), tick);
                    if (tick <= 26 && (landed[0] == null || screen.entity().getMove() == slam)) {
                        landed[0] = screen.entity().position();
                    }
                });
            }
            arena.after(60, () -> {
                arena.expectNear(screen.entity().position().distanceTo(boss.position()), 0.0D, 0.05D, "how far apart it is on the screen and on the server after the leap");
                arena.expectNear(screen.entity().position().distanceTo(landed[0]), 0.0D, slides, "how far it slid on the screen after its leap");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: A mini boss that stands and turns after its enemy strikes the way one sees it standing.
     * WHY: MB-5.
     * HOW: A Traveller who may not attack yet stands right before a husk, which then goes round to his side. When he has turned after it, the direction of
     * his blows must be that of his body.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_strikesTheWayItStands(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = arena.spawn(DREntityTypes.TRAVELLER.get(), 0, 0, 0);
        CompoundTag tag = boss.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putIntArray("Pauses", IntStream.generate(() -> 400).limit(boss.getMoves().size()).toArray());
        boss.load(tag);
        boss.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 1.1, 100);
        boss.setTarget(husk);
        arena.after(10, () -> husk.moveTo(arena.at(1.1, 0, 0)));
        arena.after(60, () -> {
            arena.expect(boss.getMove() == null, "he attacks although he may not");
            arena.expectNear(Mth.wrapDegrees(boss.yBodyRot + 90.0F), 0.0D, 30.0D, "how far his body is from facing the husk");
            arena.expectNear(Mth.wrapDegrees(boss.getYRot() - boss.yBodyRot), 0.0D, 2.0D, "how far the way he strikes is from the way he stands");
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody who runs into it shoves it aside, and no cart carries it off. Two of them do not stay in one another.
     * WHY: MB-11, MB-12.
     * HOW: A husk is put half into a still boss of each kind, and a cart is told to pick it up. The boss must stay where it is. Then a second one appears in
     * the same place; two seconds later the two must be half a block apart.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_isNotShovedNorCarriedOff(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = still(arena, kind, x, 0);
            Husk husk = arena.dummy(x + 0.4, 0, 0, 100);
            arena.after(5, () -> {
                Vec3 place = boss.position();
                arena.expect(!boss.startRiding(arena.spawn(EntityType.MINECART, 0, 0, -12)), boss.getBossName() + " rides in a cart");
                arena.after(20, () -> {
                    arena.expectNear(boss.position().distanceTo(place), 0.0D, 0.02D, "how far " + boss.getBossName() + " was shoved");
                    husk.discard();
                    MiniBoss other = arena.passive(kind, 0, 0, 0);
                    introduced(other);
                    other.setPos(boss.position());
                    arena.after(40, () -> arena.expect(other.position().distanceTo(boss.position()) > 0.5D, "two of " + boss.getBossName() + " stand in one another"));
                });
            });
            x += 8;
        }
        arena.after(70, arena::succeed);
    }

    /**
     * WHAT: A stagger that comes after its death does not bring it back.
     * WHY: MB-8.
     * HOW: A blow that is parried can kill a boss, which then would stagger because of the parry. So each kind is killed and told to stagger.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 20)
    public static void miniBoss_doesNotStaggerOutOfItsDeath(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = still(arena, kind, x, 0);
            boss.hurt(DamageSource.GENERIC, 100000.0F);
            boss.stagger();
            arena.expect(boss.isDoing(BossMove.DEATH), boss.getBossName() + " staggers although it is dead");
            x += 8;
        }
        arena.succeed();
    }

    /**
     * WHAT: Each of them comes out of its spawn egg.
     * WHY: MB-1.
     * HOW: A player uses the four eggs on the ground.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 60)
    public static void miniBoss_comesOutOfItsEgg(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Hatcher", 0, 0, 0);
        List<Item> eggs = List.of(DRItems.HATEFUL_SPAWN_EGG.get(), DRItems.TRAVELLER_SPAWN_EGG.get(), DRItems.FROST_ANCIENT_SPAWN_EGG.get(), DRItems.DREKI_SPAWN_EGG.get());
        for (Item egg : eggs) {
            player.hold(egg);
            player.rightClickBlock(new BlockPos(arena.at(0, -1, 2)), Direction.UP);
        }
        arena.after(5, () -> {
            for (EntityType<? extends MiniBoss> kind : kinds()) {
                arena.expect(arena.find(MiniBoss.class).stream().filter(boss -> boss.getType() == kind).count() == 1, "not exactly one " + kind.getDescriptionId() + " came out of its egg");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Health, armor, knockback resistance and sight are those of the settings.
     * WHY: MB-10.
     * HOW: Every kind appears and is compared with its settings.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 20)
    public static void miniBoss_followsItsSettings(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<BossStats> settings = List.of(HatefulSettings.STATS, TravellerSettings.STATS, FrostAncientSettings.STATS, DrekiSettings.STATS);
        for (int i = 0; i < settings.size(); i++) {
            MiniBoss boss = still(arena, kinds().get(i), i * 8 - 12, 0);
            BossStats stats = settings.get(i);
            arena.expectNear(boss.getMaxHealth(), stats.health().get(), 0.01D, "health of " + boss.getBossName());
            arena.expectNear(boss.getAttributeBaseValue(Attributes.ARMOR), stats.armor().get(), 0.01D, "armor of " + boss.getBossName());
            arena.expectNear(boss.getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE), stats.knockbackResistance().get(), 0.01D, "knockback resistance of " + boss.getBossName());
            arena.expectNear(boss.getAttributeBaseValue(Attributes.FOLLOW_RANGE), stats.followRange().get(), 0.01D, "sight of " + boss.getBossName());
        }
        arena.succeed();
    }

    /**
     * WHAT: In the middle of a move it does not walk off, even if it has no enemy any more.
     * WHY: MB-3.
     * HOW: Each kind staggers without having an enemy, and in every tick it is told to take a stroll. It must stay where it is and look the same way.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossMove_isNotInterruptedByAStroll(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = arena.spawn(kind, x, 0, 0);
            introduced(boss);
            arena.after(5, () -> {
                boss.stagger();
                Vec3 place = boss.position();
                float yaw = boss.getYRot();
                for (int tick = 1; tick < 30; tick++) {
                    arena.after(tick, () -> boss.goalSelector.getAvailableGoals().forEach(goal -> {
                        if (goal.getGoal() instanceof RandomStrollGoal stroll) {
                            stroll.trigger();
                        }
                    }));
                }
                arena.after(31, () -> {
                    arena.expectNear(boss.position().distanceTo(place), 0.0D, 0.05D, "how far " + boss.getBossName() + " walked while it staggered");
                    arena.expectNear(Mth.wrapDegrees(boss.getYRot() - yaw), 0.0D, 1.0D, "how far " + boss.getBossName() + " turned while it staggered");
                });
            });
            x += 8;
        }
        arena.after(40, arena::succeed);
    }

    /**
     * WHAT: Mini bosses can hurt one another and get angry then. Whoever nothing pushes back is not thrown by another one either.
     * WHY: MB-14, TR-1.
     * HOW: The Hateful and the Traveller strike each other with the same blow, which throws four blocks. She must fly, he must not.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 60)
    public static void miniBosses_canFightOneAnother(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss traveller = still(arena, DREntityTypes.TRAVELLER.get(), 0, -4);
        MiniBoss hateful = still(arena, DREntityTypes.HATEFUL.get(), 0, -1.5);
        arena.after(5, () -> {
            Vec3 his = traveller.position();
            Vec3 hers = hateful.position();
            BossBlow.of(hateful, 10.0D).throwing(4.0D, 0.0D, 0.5D).one(traveller);
            BossBlow.of(traveller, 10.0D).throwing(4.0D, 0.0D, 0.5D).one(hateful);
            arena.after(20, () -> {
                arena.expect(hateful.getHealth() < hateful.getMaxHealth() && traveller.getHealth() < traveller.getMaxHealth(), "a mini boss did not hurt another one");
                arena.expect(hateful.getLastHurtByMob() == traveller, "she is not angry with the Traveller");
                arena.expect(hateful.position().distanceTo(hers) > 1.0D, "she was not thrown");
                arena.expectNear(traveller.position().distanceTo(his), 0.0D, 0.05D, "how far the Traveller was thrown");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever was killed by another mini boss leaves nothing behind, neither things nor experience, even if a player had struck them before.
     * WHY: MB-14.
     * HOW: A player strikes one of each kind. Then the Traveller deals the last blow to three of them, and the fourth one burns to death after his blow.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 60)
    public static void miniBossKilledByAnother_leavesNothing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Helper", 0, 0, 12);
        MiniBoss killer = still(arena, DREntityTypes.TRAVELLER.get(), 0, 8);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss victim = still(arena, kind, x, -10);
            victim.hurt(DamageSource.playerAttack(player), 2.0F);
            victim.invulnerableTime = 0;
            boolean burns = kind == DREntityTypes.DREKI.get();
            victim.hurt(DamageSource.mobAttack(killer), burns ? 60.0F : 100000.0F);
            if (burns) {
                victim.invulnerableTime = 0;
                victim.hurt(new DamageSource("test_fire").bypassArmor(), 100000.0F);
            }
            arena.expect(victim.isDeadOrDying(), victim.getBossName() + " survived");
            x += 8;
        }
        arena.after(20, () -> {
            arena.expect(arena.find(ItemEntity.class).isEmpty(), "a mini boss killed by another one dropped " + arena.find(ItemEntity.class).size() + " things");
            arena.expect(arena.find(ExperienceOrb.class).isEmpty(), "a mini boss killed by another one gave experience");
            arena.succeed();
        });
    }

    /**
     * WHAT: Each kind has its own colour, for its bar and for its name: the Hateful red, the Traveller green, the Frost Ancient blue and the Dreki yellow.
     * WHY: MB-15.
     * HOW: The bars on the screen of a player who sees all four are compared with these colours.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 60)
    public static void miniBossBar_hasTheColorOfItsBoss(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("Viewer", 0, 0, 8);
        Map<EntityType<?>, BossEvent.BossBarColor> promised = Map.of(DREntityTypes.HATEFUL.get(), BossEvent.BossBarColor.RED, DREntityTypes.TRAVELLER.get(), BossEvent.BossBarColor.GREEN,
                DREntityTypes.FROST_ANCIENT.get(), BossEvent.BossBarColor.BLUE, DREntityTypes.DREKI.get(), BossEvent.BossBarColor.YELLOW);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            still(arena, kind, x, -4);
            x += 8;
        }
        arena.after(10, () -> {
            Map<String, BossEvent.BossBarColor> bars = new HashMap<>();
            viewer.packets(ClientboundBossEventPacket.class).forEach(packet -> packet.dispatch(new ClientboundBossEventPacket.Handler() {
                @Override
                public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay, boolean dark, boolean music, boolean fog) {
                    arena.expect(name.getStyle().getColor() != null, "the name on the bar of " + name.getString() + " has no colour");
                    bars.put(name.getString(), color);
                }
            }));
            for (EntityType<? extends MiniBoss> kind : kinds()) {
                arena.expect(bars.get(kind.getDescription().getString()) == promised.get(kind), "the bar of " + kind.getDescription().getString() + " is " + bars.get(kind.getDescription().getString()));
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Each kind has its own fight music, and an ending for its death. So have Sigrun and King Hrolf.
     * WHY: MB-18.
     * HOW: The game must know both sounds of every kind by the name of the boss, and no two may be the same. What is heard when is checked by unit tests.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 60)
    public static void miniBoss_hasItsOwnMusic(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Set<SoundEvent> sounds = new HashSet<>();
        int x = -12;
        List<EntityType<? extends MiniBoss>> all = new ArrayList<>(kinds());
        all.add(DREntityTypes.SIGRUN.get());
        all.add(DREntityTypes.HROLF.get());
        for (EntityType<? extends MiniBoss> kind : all) {
            MiniBoss boss = still(arena, kind, x, 0);
            for (String name : List.of("fight_music", "fight_ending")) {
                SoundEvent sound = BossSounds.of(boss.getBossName(), name);
                arena.expect(sound != null && ForgeRegistries.SOUND_EVENTS.containsValue(sound), boss.getBossName() + " has no " + name);
                arena.expect(sounds.add(sound), boss.getBossName() + " shares its " + name);
            }
            x += 5;
        }
        arena.succeed();
    }

    /**
     * WHAT: One that is loaded again in the middle of its death shows no boss bar any more. A name tag changes the name on the bar at once.
     * WHY: MB-2, MB-9.
     * HOW: A player looks at the bar of a boss that gets a name. Then the boss is killed, saved and loaded again: no new bar may appear.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossBar_showsNameAndNoDead(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer viewer = arena.player("Viewer", 0, 0, 8);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, 0);
        arena.after(10, () -> {
            boss.setCustomName(Component.literal("Old Friend"));
            arena.after(5, () -> {
                arena.expect(barNames(viewer).contains("Old Friend"), "the boss bar does not show the new name, but " + barNames(viewer));
                boss.hurt(DamageSource.GENERIC, 100000.0F);
                arena.after(5, () -> {
                    CompoundTag saved = boss.saveWithoutId(new CompoundTag());
                    boss.discard();
                    viewer.clearMailbox();
                    MiniBoss after = DREntityTypes.TRAVELLER.get().create(arena.level());
                    after.load(saved);
                    after.setUUID(UUID.randomUUID());
                    arena.add(after);
                    arena.after(10, () -> {
                        arena.expect(barNames(viewer).isEmpty(), "a dying boss shows a bar again after loading");
                        arena.succeed();
                    });
                });
            });
        });
    }

    /** Every name that a boss bar on this player's screen has had since the mailbox was cleared. */
    private static List<String> barNames(TestPlayer viewer) {
        List<String> names = new ArrayList<>();
        viewer.packets(ClientboundBossEventPacket.class).forEach(packet -> packet.dispatch(new ClientboundBossEventPacket.Handler() {
            @Override
            public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay, boolean dark, boolean music, boolean fog) {
                names.add(name.getString());
            }

            @Override
            public void updateName(UUID id, Component name) {
                names.add(name.getString());
            }
        }));
        return names;
    }

    /**
     * WHAT: When it was too far away from every player to be simulated for a while, its animation goes on where the move goes on.
     * WHY: MB-3.
     * HOW: The Traveller stands still for 30 ticks in the middle of his slam. Afterwards the clients must be told a beginning of the move that fits.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossMove_goesOnAfterAPause(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, 0);
        boss.begin(boss.findMove("slam_attack"), null);
        arena.after(8, () -> arena.leavesSimulation(boss, 30));
        arena.after(45, () -> {
            arena.expect(boss.getMoveTick() > 8 && boss.getMoveTick() < 25, "the slam is at tick " + boss.getMoveTick() + ", so this tests nothing");
            arena.expectNear(arena.level().getGameTime() - boss.getMoveStart(), boss.getMoveTick(), 2.5D, "the tick of the slam that clients show");
            arena.succeed();
        });
    }

    /**
     * WHAT: A blow throws its victim along the way of the weapon, not simply away from the boss. A burst throws away from its middle.
     * WHY: MB-5.
     * HOW: A still boss looks south. Two husks stand right in front of it, one after the other: a blow to its right must send the first one west (its right
     * hand is there), a straight blow the second one south without going aside. A burst beside a third husk must send it away from that place.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossBlow_throwsAlongTheWeapon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, -8);
        Husk aside = arena.dummy(0, 0, -5.5, 200);
        BossBlow.of(boss, 4.0D).throwing(0.5D, 4.0D, 0.3D).swing(3.0D, -90.0D, 90.0D);
        arena.after(30, () -> {
            Vec3 now = arena.relative(aside.position());
            arena.expect(now.x < -2.5D, "a blow to its right threw to x " + now.x + ", but its right is west");
            aside.discard();
            Husk straight = arena.dummy(0, 0, -5.5, 200);
            BossBlow.of(boss, 4.0D).throwing(4.0D, 0.0D, 0.3D).swing(3.0D, -90.0D, 90.0D);
            Husk burst = arena.dummy(8, 0, 0, 200);
            BossBlow.of(boss, 4.0D).throwing(4.0D, 0.0D, 0.3D).burst(arena.at(7, 0, 0), 2.0D);
            arena.after(30, () -> {
                Vec3 ahead = arena.relative(straight.position());
                arena.expect(ahead.z > -3.0D, "a straight blow threw only to z " + ahead.z);
                arena.expectNear(ahead.x, 0.0D, 0.3D, "how far aside a straight blow throws");
                arena.expect(arena.relative(burst.position()).x > 10.5D, "a burst did not throw away from its middle");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A swing reaches only whom it passes, and nobody behind a wall.
     * WHY: MB-7.
     * HOW: One husk stands in front of the boss, one right behind it and one in front of it behind a wall. A half circle in front may only hurt the first.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossBlow_reachesOnlyWhatItPasses(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, 0);
        Husk front = arena.dummy(1.2, 0, 2.2, 100);
        Husk behind = arena.dummy(0, 0, -2.2, 100);
        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 5; z++) {
                arena.setBlock(-2, y, z, Blocks.STONE);
            }
        }
        Husk walled = arena.dummy(-3.2, 0, 1.0, 100);
        arena.after(2, () -> {
            BossBlow.of(boss, 10.0D).swing(3.5D, -100.0D, 100.0D);
            arena.expect(front.getHealth() < 100.0F, "a swing did not hurt the husk in front of it");
            arena.expectNear(behind.getHealth(), 100.0D, 0.01D, "health of the husk behind the boss");
            arena.expectNear(walled.getHealth(), 100.0D, 0.01D, "health of the husk behind a wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: A shield stops an ordinary blow, but not a red one.
     * WHY: MB-6.
     * HOW: A player holds up an ordinary shield towards the boss. An ordinary blow must take nothing, a red one must hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossBlow_redOnesGoThroughShields(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.TRAVELLER.get(), 0, 3);
        boss.setYRot(180.0F);
        TestPlayer player = arena.player("Shielded", 0, 0, 0.5);
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        arena.after(12, () -> {
            arena.expect(player.isBlocking(), "the player does not hold up the shield");
            float before = player.getHealth();
            BossBlow.of(boss, 6.0D).one(player);
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost to an ordinary blow against the shield");
            player.rightClick(InteractionHand.MAIN_HAND);
            arena.after(14, () -> {
                float then = player.getHealth();
                BossBlow.of(boss, 6.0D).red().one(player);
                arena.expect(TestPlayer.lost(player, then) > 3.0F, "a red blow was stopped by a shield");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The blows that force a shield down break the guard of a Guardian Shield and push it where the weapon goes: the Hateful's first cleave to her right, the sword of the Traveller and
     * the arm of the Frost Ancient down, and the Dreki's bite straight back.
     * WHY: GS-14, HA-4, TR-4, FA-9, DK-4 (Decision).
     * HOW: A player in front of each of them holds up a shield. They see the boss's right as their own left.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossBlow_pushesAShieldWhereItGoes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        record Blow(EntityType<? extends MiniBoss> kind, BossMove move, double far, BrokenGuard way) {
        }
        List<Blow> blows = List.of(new Blow(DREntityTypes.HATEFUL.get(), HatefulMoves.CLEAVE, 2.4D, BrokenGuard.LEFT), new Blow(DREntityTypes.TRAVELLER.get(), TravellerMoves.SLAM, 2.8D, BrokenGuard.DOWN),
                new Blow(DREntityTypes.FROST_ANCIENT.get(), FrostAncientMoves.ARM_SMASH, 2.4D, BrokenGuard.DOWN), new Blow(DREntityTypes.DREKI.get(), DrekiMoves.BITE, 3.8D, BrokenGuard.BACK));
        int[] done = {0};
        for (int i = 0; i < blows.size(); i++) {
            Blow blow = blows.get(i);
            double x = -15.0D + 10.0D * i;
            MiniBoss boss = still(arena, blow.kind, x, -8);
            TestPlayer player = arena.player("Blocks" + i, x, 0, -8 + blow.far);
            player.look(180.0F, 0.0F);
            player.hold(DRItems.GUARDIAN_SHIELD.get());
            player.rightClick(InteractionHand.MAIN_HAND);
            arena.after(10, () -> boss.begin(blow.move, player));
            arena.after(10 + blow.move.getHit(0) + 3, () -> {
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
     * WHAT: A swing pushes every shield it meets the way the weapon goes there, wherever around the boss somebody stands. Whoever turns their back to it lowers the shield, but nothing
     * is shown.
     * WHY: GS-14 (Decision).
     * HOW: Players all around a boss look at it and hold up a shield, and one looks away. The weapon goes all the way round, once an ordinary one and once a red one.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossBlow_pushesShieldsAllAround(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (boolean red : new boolean[]{false, true}) {
            double x = red ? 9 : -9;
            MiniBoss boss = still(arena, DREntityTypes.HATEFUL.get(), x, 0);
            List<TestPlayer> players = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                double angle = Math.toRadians(60.0D * i + 20.0D);
                TestPlayer player = arena.player((red ? "Red" : "Blow") + i, x + 2.2D * Math.sin(angle), 0, 2.2D * Math.cos(angle));
                player.look((float) (180.0D - Math.toDegrees(angle)) + (i == 5 ? 180.0F : 0.0F), 0.0F);
                player.hold(DRItems.GUARDIAN_SHIELD.get());
                player.rightClick(InteractionHand.MAIN_HAND);
                players.add(player);
            }
            arena.after(12, () -> {
                BossBlow blow = BossBlow.of(boss, 2.0D).from(red ? BossBlow.From.RIGHT : BossBlow.From.LEFT).throwing(0.5D, 0.0D, 0.0D);
                (red ? blow.red() : blow).swing(3.0D, -180.0D, 180.0D);
                for (TestPlayer player : players) {
                    boolean looksAway = player == players.get(5);
                    List<BrokenGuard> ways = player.messages(GuardBreakS2CPacket.class).stream().filter(message -> message.playerId() == player.getId()).map(GuardBreakS2CPacket::way).toList();
                    arena.expect(!player.isUsingItem(), player.getScoreboardName() + " still holds the shield up");
                    arena.expect(ways.equals(looksAway ? List.of() : List.of(red ? BrokenGuard.RIGHT : BrokenGuard.LEFT)), "The shield of " + player.getScoreboardName() + " was pushed " + ways);
                }
            });
        }
        arena.after(14, arena::succeed);
    }

    /**
     * WHAT: It keeps its wounds when it is loaded again, and does not introduce itself a second time.
     * WHY: MB-9.
     * HOW: Every kind is hurt, saved, and a new one is made from what was saved.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_keepsItsWoundsAfterReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss before = still(arena, kind, x, -10);
            before.hurt(DamageSource.GENERIC, 40.0F);
            CompoundTag saved = before.saveWithoutId(new CompoundTag());
            before.discard();
            MiniBoss after = kind.create(arena.level());
            after.load(saved);
            after.setUUID(UUID.randomUUID());
            arena.add(after);
            arena.expectNear(after.getHealth(), before.getHealth(), 0.01D, after.getBossName() + "'s health after loading");
            arena.after(5, () -> arena.expect(!after.isDoing(BossMove.INTRO), after.getBossName() + " introduces itself again"));
            x += 8;
        }
        arena.after(10, arena::succeed);
    }

    /**
     * WHAT: The attacks of a streak follow one another, and each of them reaches somebody who stands where the one before has thrown them.
     * WHY: MB-16 and the streaks of the four.
     * HOW: One streak after the other is begun against a husk that endures everything and does nothing by itself. The attacks have to come in the right order, each no later than 16 ticks after
     * the one before has let the boss go, and the husk has to lose health to every one of them, except to the dash, which only brings the Hateful to her enemy.
     */
    static void streaks(GameTestHelper helper, EntityType<? extends MiniBoss> kind) {
        Arena arena = Arena.of(helper);
        MiniBoss model = kind.create(arena.level());
        streak(arena, kind, model.getStreaks(), 0);
    }

    private static void streak(Arena arena, EntityType<? extends MiniBoss> kind, List<BossStreak> all, int number) {
        if (number >= all.size()) {
            arena.succeed();
            return;
        }
        BossStreak streak = all.get(number);
        BossMove first = streak.first();
        MiniBoss boss = arena.spawn(kind, 0, 0, -8);
        CompoundTag tag = boss.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putBoolean("Stormed", true); // or the Dreki would discharge at once with so little health
        tag.putByte("Roars", (byte) 1); // and the Hateful roar
        boss.load(tag);
        boss.targetSelector.removeAllGoals();
        boss.setHealth(boss.getMaxHealth() * (streak.below() < 1.0D ? 0.4F : 1.0F));
        double gap = Math.min(6.5D, (first.getNearest() + first.getFarthest()) / 2.0D);
        Husk husk = arena.dummy(0, 0, -8 + gap + (boss.getBbWidth() + 0.6D) / 2.0D, 100000);
        boss.setYRot(0.0F);
        boss.yBodyRot = 0.0F;
        boss.yHeadRot = 0.0F;
        boss.setTarget(husk);
        List<BossMove> done = new ArrayList<>();
        List<Float> health = new ArrayList<>();
        int[] at = {0, 0};
        boolean[] over = {false};
        arena.everyTick(() -> {
            if (over[0]) {
                return;
            }
            husk.clearFire();
            if (done.isEmpty()) {
                boss.begin(streak, husk);
            }
            if (boss.getMoveStart() != at[0]) {
                if (!done.isEmpty() && done.size() < streak.moves().size()) {
                    int waited = arena.time() - at[1] - done.get(done.size() - 1).getFreeFrom();
                    arena.expect(boss.getMove() == streak.moves().get(done.size()), "in the streak " + streak.moves() + " it did " + boss.getMove() + " after " + done);
                    arena.expect(waited <= 16, "in the streak " + streak.moves() + " it waited " + waited + " ticks for " + boss.getMove());
                }
                at[0] = boss.getMoveStart();
                at[1] = arena.time();
                health.add(husk.getHealth());
                done.add(boss.getMove());
            }
            arena.expect(done.size() >= streak.moves().size() || boss.getStreak().next() != null, "the streak " + streak.moves() + " broke off after " + done + ", " + Math.round(boss.distanceBetweenBodies(husk) * 10) / 10.0 + " blocks away");
            if (done.size() > streak.moves().size() || done.size() == streak.moves().size() && boss.isFree()) {
                health.add(husk.getHealth());
                for (int i = 0; i < streak.moves().size(); i++) {
                    arena.expect(health.get(i + 1) < health.get(i) || streak.moves().get(i) == HatefulMoves.DASH, streak.moves().get(i) + " did not reach whoever stood there in the streak " + streak.moves());
                }
                over[0] = true;
                boss.discard();
                husk.discard();
                arena.find(Entity.class).stream().filter(left -> !(left instanceof Player)).forEach(Entity::discard);
                arena.after(5, () -> streak(arena, kind, all, number + 1));
            }
        });
    }

    /**
     * WHAT: A mini boss uses its streaks by itself. When its enemy gets away in the middle of one, or when it staggers, the rest of the streak does not come.
     * WHY: MB-16, MB-17.
     * HOW: A Traveller fights a husk until he begins a streak, and only that one may be that is meant for somebody healthy. Four others are in the middle of one that ends with the charge: the enemy
     * of the first one is suddenly 25 blocks away, the second one is made to stagger, the enemy of the third one is held in place although the spin should have thrown them, and the enemy of the
     * fourth one is gone and somebody else stands there. None of them may charge.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 3000)
    public static void miniBossStreak_beginsAndBreaks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss fights = arena.spawn(DREntityTypes.TRAVELLER.get(), 0, 0, 0);
        introduced(fights);
        fights.targetSelector.removeAllGoals();
        Husk enemy = arena.dummy(0, 0, 2, 1000000);
        fights.setTarget(enemy);
        MiniBoss[] others = new MiniBoss[4];
        Husk[] enemies = new Husk[4];
        double[][] places = {{-14, -14}, {14, -14}, {-14, 6}, {14, 6}};
        BossStreak streak = BossStreak.of(TravellerMoves.SPIN, TravellerMoves.CHARGE);
        for (int i = 0; i < others.length; i++) {
            others[i] = arena.spawn(DREntityTypes.TRAVELLER.get(), places[i][0], 0, places[i][1]);
            introduced(others[i]);
            others[i].targetSelector.removeAllGoals();
            enemies[i] = arena.dummy(places[i][0], 0, places[i][1] + 2, 100000);
            others[i].setTarget(enemies[i]);
            int number = i;
            arena.after(1, () -> others[number].begin(streak, enemies[number]));
        }
        arena.after(1 + TravellerMoves.SPIN.getHit(0) + 2, () -> {
            enemies[0].setPos(arena.at(-14, 0, 17));
            others[1].stagger();
            enemies[3].discard();
            others[3].setTarget(arena.dummy(14, 0, 10.7, 100000)); // near enough for the rest of the streak, but too near for a charge of his own accord
        });
        boolean[] charged = {false};
        arena.everyTick(() -> {
            if (arena.time() < 54) { // later he may charge again of his own accord
                enemies[2].setPos(arena.at(-14, 0, 8));
                for (MiniBoss other : others) {
                    charged[0] |= other.getMove() == TravellerMoves.CHARGE;
                }
            }
        });
        arena.after(54, () -> {
            arena.expect(!charged[0], "he charged although the streak was broken");
            for (int i = 0; i < others.length; i++) {
                arena.expect(others[i].getStreak().get() != streak, "streak " + i + " still goes on"); // by now he may have begun another one of his own accord
                others[i].discard();
                enemies[i].discard();
            }
            arena.when(() -> fights.getStreak().get() != null, arena::succeed);
        });
    }

    /**
     * WHAT: What is more important comes before the rest of a streak: the Hateful's roar, the Dreki's first storm and the Frost Ancient's answer to somebody who stays close. The streaks for a
     * badly hurt boss are only for that one. After a streak it rests longer.
     * WHY: MB-16, HA-10, HA-15, DK-10, DK-14, FA-13.
     * HOW: The Hateful and the Dreki lose more than half of their health in the middle of the first attack of a streak: the next thing they do has to be the roar and the discharge. The Frost Ancient
     * has had somebody close to him for two seconds when he begins his. A Traveller does a whole streak: at least 12 ticks have to pass between its end and his next attack.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 600)
    public static void miniBossStreak_givesWay(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        record Case(MiniBoss boss, Husk enemy, String first, String then, int[] done) {
        }
        List<Case> cases = new ArrayList<>();
        cases.add(new Case(arena.spawn(DREntityTypes.HATEFUL.get(), -14, 0, -14), arena.dummy(-14, 0, -12, 100000), "cleave", "roar", new int[1]));
        cases.add(new Case(arena.spawn(DREntityTypes.DREKI.get(), 14, 0, -14), arena.dummy(14, 0, -11, 100000), "tail_sweep", "discharge", new int[1]));
        cases.add(new Case(arena.spawn(DREntityTypes.FROST_ANCIENT.get(), -14, 0, 10), arena.dummy(-14, 0, 12, 100000), "arm_smash", "core_burst", new int[1]));
        for (Case one : cases) {
            introduced(one.boss);
            one.boss.targetSelector.removeAllGoals();
            BossStreak streak = one.boss.getStreaks().stream().filter(some -> some.first().getName().equals(one.first) && some.below() >= 1.0D).findFirst().orElseThrow();
            BossStreak hurt = one.boss.getStreaks().stream().filter(some -> some.below() < 1.0D).findFirst().orElseThrow();
            arena.expect(!one.boss.isFit(hurt), one.boss.getBossName() + " would do " + hurt.moves() + " with all of its health");
            boolean ancient = one.then.equals("core_burst");
            arena.after(ancient ? 1 : 2, () -> {
                one.boss.setTarget(one.enemy);
                one.boss.begin(streak, one.enemy);
            });
            arena.after(2 + streak.first().getHit(0), () -> one.boss.setHealth(one.boss.getMaxHealth() * (ancient ? 1.0F : 0.45F)));
            Vec3 close = one.enemy.position();
            arena.everyTick(() -> {
                if (ancient && one.done[0] == 0) {
                    one.enemy.setPos(close);
                }
                BossMove move = one.boss.getMove();
                if (one.done[0] == 0 && arena.time() > 4 && move != null && move != streak.first()) {
                    arena.expect(move.getName().equals(one.then), one.boss.getBossName() + " did " + move + " after the " + one.first + " instead of the " + one.then);
                    one.done[0] = 1;
                }
            });
        }
        MiniBoss traveller = arena.spawn(DREntityTypes.TRAVELLER.get(), 14, 0, 6);
        introduced(traveller);
        traveller.targetSelector.removeAllGoals();
        Husk enemy = arena.dummy(14, 0, 8, 100000);
        traveller.setTarget(enemy);
        arena.after(2, () -> traveller.begin(BossStreak.of(TravellerMoves.SPIN, TravellerMoves.CHARGE), enemy));
        int[] ended = {-1, -1};
        arena.everyTick(() -> {
            if (traveller.getMove() == TravellerMoves.CHARGE) {
                ended[0] = arena.time();
            } else if (ended[0] >= 0 && ended[1] < 0 && traveller.getMove() != null) {
                ended[1] = arena.time();
                arena.expect(ended[1] - ended[0] >= 11, "after his streak he rested only " + (ended[1] - ended[0]) + " ticks");
            }
        });
        arena.when(() -> ended[1] >= 0 && cases.stream().allMatch(one -> one.done[0] == 1), arena::succeed);
    }

    /**
     * WHAT: Whoever parries the last blow of an attack with the Guardian Shield brings the boss down. It lies there for a moment and gets up sooner than when it is badly hurt.
     * WHY: MB-20.
     * HOW: The Hateful's fan of flames, the Traveller's spin, the Dreki's side bite and the Frost Ancient's arm smash, each by itself. Their enemy raises the Guardian Shield just before the blow
     * arrives. Right after it each of them has to stagger, and nothing else until it is up again: after the time in which it goes down and gets up, and the one from the settings. A second Traveller
     * is only blocked by an ordinary shield: he does not stagger.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 260)
    public static void miniBoss_isBroughtDownByAParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        broughtDown(arena, DREntityTypes.HATEFUL.get(), -16, 4.5D, "wave", 4, DRItems.GUARDIAN_SHIELD.get());
        broughtDown(arena, DREntityTypes.TRAVELLER.get(), -8, 2.2D, "spin_attack", 0, DRItems.GUARDIAN_SHIELD.get());
        broughtDown(arena, DREntityTypes.DREKI.get(), 0, 3.4D, "snap", 0, DRItems.GUARDIAN_SHIELD.get());
        broughtDown(arena, DREntityTypes.FROST_ANCIENT.get(), 8, 2.6D, "arm_smash", 0, DRItems.GUARDIAN_SHIELD.get());
        broughtDown(arena, DREntityTypes.TRAVELLER.get(), 16, 2.2D, "spin_attack", 0, Items.SHIELD);
        arena.after(160, arena::succeed);
    }

    /** @param arrives so many ticks after its moment the blow gets to somebody who stands so far away */
    private static void broughtDown(Arena arena, EntityType<? extends MiniBoss> kind, double x, double away, String attack, int arrives, Item shield) {
        MiniBoss boss = hunter(arena, kind, x);
        TestPlayer player = shielded(arena, x, away, shield);
        String name = boss.getBossName();
        BossMove move = boss.findMove(attack);
        boolean parries = shield == DRItems.GUARDIAN_SHIELD.get();
        int hit = 1 + move.getHit(0) + arrives;
        arena.after(1, () -> attacks(boss, player, () -> boss.begin(move, player)));
        arena.after(parries ? hit - 4 : 1, player::rightClick);
        arena.after(hit + 3, () -> {
            arena.expect(boss.isDoing(BossMove.STAGGER) == parries, name + " is doing " + boss.getMove() + " after its " + attack + " met " + shield);
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost by the player who held up " + shield + " against the " + attack);
        });
        if (parries) {
            BossMove stagger = boss.findMove(BossMove.STAGGER);
            int down = stagger.getLies()[0] + BossMove.ticks(MiniBossSettings.PARRY_STAGGER.get()) + stagger.getDuration() - stagger.getLies()[1];
            arena.after(hit + 3, () -> player.setPos(arena.at(x, 0, 16))); // out of reach, or it would be thrown into the next one
            arena.after(hit + down - 4, () -> arena.expect(boss.isDoing(BossMove.STAGGER), name + " was up again too soon, it is doing " + boss.getMove()));
            arena.after(hit + down + 4, () -> arena.expect(!boss.isDoing(BossMove.STAGGER), name + " still lies there " + down + " ticks after the parry"));
        }
    }

    /**
     * WHAT: Whoever parries any other blow is only safe from that one: the boss is hurt a little, but neither falls nor is pushed or stunned, and goes on with its attack and its streak.
     * WHY: MB-20.
     * HOW: The first of the Hateful's three blows, her fan of flames and the Dreki's side bite as the beginning of a streak, and the first of several slams of a badly hurt Traveller. Each is
     * parried. The attack has to go on from the same place, and then the next one of the streak has to begin.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_goesOnAfterAnEarlierParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        goesOn(arena, DREntityTypes.HATEFUL.get(), -16, 2.0D, 0, "flurry");
        goesOn(arena, DREntityTypes.HATEFUL.get(), -8, 4.5D, 4, "wave", "dash", "cleave");
        goesOn(arena, DREntityTypes.DREKI.get(), 8, 3.4D, 0, "snap", "lunge_bite");
        MiniBoss traveller = goesOn(arena, DREntityTypes.TRAVELLER.get(), 16, 3.0D, 0, "slam_attack");
        traveller.setHealth(60.0F);
        CompoundTag tag = traveller.saveWithoutId(new CompoundTag());
        tag.putInt("Staggers", 2); // his armor has broken already, or the parry would break it
        traveller.load(tag);
        arena.after(60, arena::succeed);
    }

    private static MiniBoss goesOn(Arena arena, EntityType<? extends MiniBoss> kind, double x, double away, int arrives, String... attacks) {
        MiniBoss boss = hunter(arena, kind, x);
        TestPlayer player = shielded(arena, x, away, DRItems.GUARDIAN_SHIELD.get());
        List<BossMove> moves = Arrays.stream(attacks).map(boss::findMove).toList();
        BossMove first = moves.get(0);
        String name = boss.getBossName() + " with " + List.of(attacks);
        int hit = 1 + first.getHit(0) + arrives;
        float[] health = new float[1];
        Vec3[] place = new Vec3[1];
        arena.after(1, () -> attacks(boss, player, () -> {
            if (moves.size() > 1) {
                boss.begin(new BossStreak(1.0D, moves), player);
            } else {
                boss.begin(first, player);
            }
            health[0] = boss.getHealth();
        }));
        arena.after(hit - 4, player::rightClick);
        arena.after(hit - 1, () -> place[0] = boss.position());
        arena.after(hit + 2, () -> {
            arena.expect(first.isCarried() || boss.position().distanceTo(place[0]) < 0.05D, name + " was pushed " + boss.position().subtract(place[0]));
            arena.expect(boss.getHealth() < health[0], name + " was not parried");
            arena.expect(boss.getMove() == first, name + " does " + boss.getMove() + " after a parry of its first blow");
            arena.expect(boss.getActiveEffects().isEmpty(), name + " is stunned by " + boss.getActiveEffects());
            arena.expect(moves.size() == 1 || boss.getStreak().next() == moves.get(1), name + " has forgotten the rest of its streak");
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost by the player who parried " + name);
            if (moves.size() == 1) {
                boss.discard();
            }
        });
        if (moves.size() > 1) {
            arena.when(() -> boss.getMove() != first, () -> {
                arena.expect(boss.getMove() == moves.get(1), name + " goes on with " + boss.getMove() + " after a parry of its first attack");
                boss.discard();
            });
        }
        return boss;
    }

    /**
     * WHAT: If the next attack of a streak does not come after a parry, because its enemy still stands too close for it, that was the last blow after all, and the boss falls as soon as this is clear.
     * WHY: MB-20.
     * HOW: The Traveller spins, and wants to charge at whom that has thrown. A player parries the spin and stays right in front of him: he may not fall at once, but has to when the spin is over.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_fallsIfNothingFollowsOnAParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss traveller = hunter(arena, DREntityTypes.TRAVELLER.get(), 0);
        TestPlayer player = shielded(arena, 0, 2.2D, DRItems.GUARDIAN_SHIELD.get());
        BossMove spin = TravellerMoves.SPIN;
        arena.after(1, () -> attacks(traveller, player, () -> traveller.begin(BossStreak.of(spin, TravellerMoves.CHARGE), player)));
        arena.after(1 + spin.getHit(0) - 4, player::rightClick);
        arena.after(1 + spin.getHit(0) + 2, () -> arena.expect(traveller.getMove() == spin && traveller.getStreak().next() == TravellerMoves.CHARGE, "right after the parry he does " + traveller.getMove()));
        arena.when(() -> traveller.getMove() != spin, () -> {
            arena.expect(traveller.isDoing(BossMove.STAGGER), "after a parried spin on which nothing follows he does " + traveller.getMove());
            arena.expect(arena.time() <= 1 + spin.getFreeFrom() + 3, "he only falls after " + arena.time() + " ticks");
            arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost by the player who parried");
            arena.succeed();
        });
    }

    /**
     * WHAT: The last blow of a streak is the one whose parry brings the boss down.
     * WHY: MB-20, DK-4.
     * HOW: The Dreki bites to the side and then bites hard. A player parries both: only after the second one it has to stagger.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBoss_fallsByTheLastBlowOfItsStreak(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss dreki = hunter(arena, DREntityTypes.DREKI.get(), 0);
        TestPlayer player = shielded(arena, 0, 3.4D, DRItems.GUARDIAN_SHIELD.get());
        Vec3 stands = player.position();
        arena.after(1, () -> attacks(dreki, player, () -> dreki.begin(BossStreak.of(DrekiMoves.SNAP, DrekiMoves.BITE), player)));
        arena.everyTick(() -> {
            player.setPos(stands);
            player.face(dreki.getEyePosition());
        });
        arena.after(1 + DrekiMoves.SNAP.getHit(0) - 4, player::rightClick);
        arena.after(1 + DrekiMoves.SNAP.getHit(0) + 3, () -> arena.expect(dreki.getMove() == DrekiMoves.SNAP, "after the parry of its first bite it does " + dreki.getMove()));
        arena.when(() -> dreki.getMove() == DrekiMoves.BITE && dreki.getMoveTick() == DrekiMoves.BITE.getHit(0) - 4, () -> {
            player.rightClick();
            arena.after(7, () -> {
                arena.expect(dreki.isDoing(BossMove.STAGGER), "after the parry of the last bite of its streak it does " + dreki.getMove());
                arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost by the player who parried both");
                arena.succeed();
            });
        });
    }

    /** One that goes after nobody but whom it is told to. */
    private static MiniBoss hunter(Arena arena, EntityType<? extends MiniBoss> kind, double x) {
        MiniBoss boss = arena.spawn(kind, x, 0, -4);
        introduced(boss);
        boss.targetSelector.removeAllGoals();
        return boss;
    }

    private static TestPlayer shielded(Arena arena, double x, double away, Item shield) {
        TestPlayer player = arena.player("Shield " + (int) x, x, 0, -4 + away);
        player.look(180.0F, 0.0F);
        player.hold(shield);
        return player;
    }

    private static void attacks(MiniBoss boss, TestPlayer player, Runnable begin) {
        boss.setYRot(0.0F);
        boss.setTarget(player);
        begin.run();
    }

    /**
     * WHAT: The first blow of a runic attack brings a mini boss down, whatever it is doing, and its further blows keep it there. So nobody is thrown out of a runic attack that has struck.
     * WHY: MB-21.
     * HOW: The Traveller and the Hateful are in the middle of an attack when a player beats Thunder's Drum in front of each of them, which strikes three times, and the Dreki when another one
     * calls the Eye of the Storm, which takes longer than it would lie there after one blow. From the first blow on until the last one they may do nothing but lie there, and the player must not
     * lose any more health. Afterwards they get up and fight on.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 400)
    public static void miniBoss_isBroughtDownByARunicAttack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        boolean[] done = new boolean[3];
        struckByRunes(arena, DREntityTypes.TRAVELLER.get(), -13, 5.0D, "slam_attack", RunicAttack.THUNDERS_DRUM, done, 0);
        struckByRunes(arena, DREntityTypes.HATEFUL.get(), 0, 5.0D, "spin", RunicAttack.THUNDERS_DRUM, done, 1);
        struckByRunes(arena, DREntityTypes.DREKI.get(), 13, 5.0D, "snap", RunicAttack.EYE_OF_THE_STORM, done, 2);
        arena.when(() -> done[0] && done[1] && done[2], arena::succeed);
    }

    private static void struckByRunes(Arena arena, EntityType<? extends MiniBoss> kind, double x, double away, String attack, RunicAttack rune, boolean[] done, int number) {
        MiniBoss boss = arena.spawn(kind, x, 0, -4);
        introduced(boss);
        boss.targetSelector.removeAllGoals();
        String name = boss.getBossName();
        TestPlayer player = arena.player("Runes " + (int) x, x, 0, -4 + away);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        player.setHealth(1000.0F);
        player.look(180.0F, 0.0F);
        RunicPlayer runes = RunicPlayer.of(arena, player, rune);
        boss.setTarget(player);
        float[] health = {boss.getHealth(), 0.0F};
        boolean[] struck = {false, false};
        arena.after(3, () -> runes.perform(rune, () -> {
            arena.expect(struck[0], name + " was not hit by " + rune + ", so this tests nothing");
            struck[1] = true;
            arena.when(() -> boss.getMove() != null && !boss.isDoing(BossMove.STAGGER), () -> done[number] = true);
        }));
        arena.everyTick(() -> {
            if (struck[1] || !boss.isAlive()) {
                return;
            }
            if (!struck[0]) {
                if (boss.getHealth() < health[0]) {
                    struck[0] = true;
                    arena.expect(boss.getLastDamageSource() instanceof RunicDamage, name + " cannot tell a blow of " + rune + " from an ordinary one");
                    health[1] = player.getHealth();
                    health[0] = arena.time();
                } else if (boss.getMove() == null) { // whenever it is struck, it has to be in the middle of something
                    boss.begin(boss.findMove(attack), player);
                }
            } else if (arena.time() > health[0] + 1) {
                arena.expect(boss.isDoing(BossMove.STAGGER), name + " does " + boss.getMove() + " in the middle of a runic attack that has struck it");
                arena.expectNear(player.getHealth(), health[1], 0.01D, "health of the player since the runic attack has struck " + name);
            }
        });
    }

    /**
     * WHAT: A mini boss that is struck by a runic attack while it is just getting up falls back. What that attack leaves behind does not bring it down again much later.
     * WHY: MB-21.
     * HOW: The Dreki and the Frost Ancient have been parried and are on their way up when an attack strikes them: they have to lie there again, and get up later. Six seconds after its first blow the
     * same attack strikes them once more, and they stay on their feet.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 300)
    public static void miniBoss_fallsBackWhileItGetsUp(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = new int[1];
        for (EntityType<? extends MiniBoss> kind : List.of(DREntityTypes.DREKI.get(), DREntityTypes.FROST_ANCIENT.get())) {
            MiniBoss boss = still(arena, kind, kind == DREntityTypes.DREKI.get() ? -8 : 8, 0);
            String name = boss.getBossName();
            int[] lies = boss.findMove(BossMove.STAGGER).getLies();
            Object attack = new Object();
            boss.whenParried();
            arena.after(2, () -> arena.expect(boss.isDoing(BossMove.STAGGER), name + " was not brought down by a parry"));
            arena.when(() -> boss.isDoing(BossMove.STAGGER) && boss.getMoveTick() > lies[1] + 5, () -> {
                boss.whenStruckByRunes(attack);
                arena.after(2, () -> arena.expect(boss.isDoing(BossMove.STAGGER) && boss.getMoveTick() <= lies[1], name + " went on getting up, it is at tick " + boss.getMoveTick()));
                arena.after(18, () -> arena.expect(boss.isDoing(BossMove.STAGGER) && boss.getMoveTick() <= lies[1], name + " was up again too soon, it is at tick " + boss.getMoveTick()));
                arena.after(120, () -> {
                    arena.expect(!boss.isDoing(BossMove.STAGGER), name + " still lies there six seconds later");
                    boss.whenStruckByRunes(attack);
                });
                arena.after(123, () -> {
                    arena.expect(!boss.isDoing(BossMove.STAGGER), name + " was brought down by what an old runic attack has left behind");
                    if (++done[0] == 2) {
                        arena.succeed();
                    }
                });
            });
        }
    }

    /**
     * WHAT: What has brought a boss down does so again only after a while, and shortly after it is up again nothing does. Another runic attack does not keep it down while it lies there.
     * WHY: MB-23.
     * HOW: The Traveller, the Dreki and the Hateful are parried and fall. Twice while they lie there another runic attack strikes them, the first of which may keep them down and the second may not. Three
     * seconds after they are up again they are parried and struck by a runic attack once more, and stay on their feet, and so they do 25 seconds later. After 30 seconds a parry brings them down, and
     * a runic attack does not. They are saved and loaded while they lie there. When they have got up and rested, neither may bring them down.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 1500)
    public static void miniBoss_fallsOnlyOnceInAWhile(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = new int[1];
        List<EntityType<? extends MiniBoss>> kinds = List.of(DREntityTypes.TRAVELLER.get(), DREntityTypes.DREKI.get(), DREntityTypes.HATEFUL.get());
        for (int i = 0; i < kinds.size(); i++) {
            MiniBoss boss = still(arena, kinds.get(i), -12 + 12 * i, 0);
            String name = boss.getBossName();
            BossMove stagger = boss.findMove(BossMove.STAGGER);
            boss.whenParried();
            arena.after(2, () -> arena.expect(boss.isDoing(BossMove.STAGGER), name + " was not brought down by a parry"));
            int strikes = stagger.getLies()[0] + 5;
            int runic = BossMove.ticks(MiniBossSettings.RUNIC_STAGGER.get());
            arena.after(strikes, () -> boss.whenStruckByRunes(new Object()));
            arena.after(strikes + runic - 2, () -> boss.whenStruckByRunes(new Object()));
            int up = strikes + runic + stagger.getDuration() - stagger.getLies()[1];
            arena.after(strikes + runic - 1, () -> arena.expect(boss.isDoing(BossMove.STAGGER) && boss.getMoveTick() <= stagger.getLies()[1], name + " was not kept down by a runic attack"));
            arena.after(up + 5, () -> arena.expect(!boss.isDoing(BossMove.STAGGER), name + " was kept down by a second runic attack"));
            for (int seconds : new int[]{3, 25}) {
                arena.after(up + 5 + 20 * seconds, () -> {
                    boss.whenParried();
                    boss.whenStruckByRunes(new Object());
                });
                arena.after(up + 8 + 20 * seconds, () -> arena.expect(!boss.isDoing(BossMove.STAGGER), name + " was brought down again after " + seconds + " seconds"));
            }
            arena.after(up + 5 + 20 * 31, () -> boss.whenStruckByRunes(new Object()));
            arena.after(up + 8 + 20 * 31, () -> {
                arena.expect(!boss.isDoing(BossMove.STAGGER), name + " was brought down by a runic attack again after half a minute");
                boss.whenParried();
            });
            arena.after(up + 11 + 20 * 31, () -> {
                arena.expect(boss.isDoing(BossMove.STAGGER), name + " is not brought down by a parry any more after half a minute");
                CompoundTag saved = new CompoundTag();
                boss.save(saved);
                boss.discard();
                MiniBoss again = (MiniBoss) EntityType.create(saved, arena.level()).orElseThrow();
                again.setUUID(UUID.randomUUID());
                again.goalSelector.removeAllGoals();
                again.targetSelector.removeAllGoals();
                arena.add(again);
                arena.when(() -> !again.isDoing(BossMove.STAGGER), () -> arena.after(BossMove.ticks(MiniBossSettings.STAGGER_REST.get()) + 20, () -> {
                    again.whenParried();
                    again.whenStruckByRunes(new Object());
                    arena.after(3, () -> {
                        arena.expect(!again.isDoing(BossMove.STAGGER), name + " has forgotten what brought it down because it was loaded again");
                        if (++done[0] == kinds.size()) {
                            arena.succeed();
                        }
                    });
                }));
            });
        }
    }

    /**
     * WHAT: Every boss stands on its own legs: each of them looks after the feet that its model has.
     * WHY: MB-24.
     * HOW: One of each kind says how it is animated, and which bones it stands on. FootingTest plays the animations with the same ones.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses")
    public static void miniBoss_standsOnItsLegs(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (EntityType<? extends MiniBoss> kind : List.of(DREntityTypes.HATEFUL.get(), DREntityTypes.TRAVELLER.get(), DREntityTypes.FROST_ANCIENT.get(), DREntityTypes.DREKI.get(),
                DREntityTypes.HROLF.get(), DREntityTypes.SIGRUN.get())) {
            MiniBoss boss = kind.create(arena.level());
            AnimationData data = new AnimationData();
            boss.registerControllers(data);
            Collection<String> legs = List.of();
            for (Object controller : data.getAnimationControllers().values()) {
                if (controller instanceof SyncedAnimationController<?> synced) {
                    legs = ObfuscationReflectionHelper.getPrivateValue(SyncedAnimationController.class, synced, "legs");
                }
            }
            arena.expect(legs.equals(kind == DREntityTypes.DREKI.get() ? BossLegs.FOUR : BossLegs.TWO), boss.getBossName() + " stands on " + legs);
        }
        arena.succeed();
    }

    /**
     * WHAT: A parry that cannot bring the boss down stops the blow and hurts the boss all the same, but neither pushes nor stuns it.
     * WHY: MB-23, MB-20.
     * HOW: The Traveller has just been brought down by a parry. When he is up again he spins, and a player parries that, although nothing follows on it.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBoss_goesOnAfterAParryTooSoon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss traveller = hunter(arena, DREntityTypes.TRAVELLER.get(), 0);
        TestPlayer player = shielded(arena, 0, 2.2D, DRItems.GUARDIAN_SHIELD.get());
        BossMove spin = TravellerMoves.SPIN;
        traveller.whenParried();
        arena.after(3, () -> arena.when(() -> !traveller.isDoing(BossMove.STAGGER), () -> {
            attacks(traveller, player, () -> traveller.begin(spin, player));
            float before = traveller.getHealth();
            Vec3 place = traveller.position();
            arena.after(spin.getHit(0) - 4, player::rightClick);
            arena.after(spin.getHit(0) + 3, () -> {
                arena.expect(traveller.getMove() == spin, "after a parry too soon he does " + traveller.getMove());
                arena.expect(traveller.getHealth() < before, "a parry too soon does not hurt him");
                arena.expect(traveller.getActiveEffects().isEmpty() && traveller.position().distanceTo(place) < 0.05D, "a parry too soon stuns or pushes him: " + traveller.getActiveEffects());
                arena.expectNear(TestPlayer.lost(player, 20.0F), 0.0D, 0.01D, "health lost by the player who parried");
                arena.succeed();
            });
        }));
    }

    /**
     * WHAT: When a boss is so badly hurt that it changes, nothing stops that: no parry and no runic attack brings it down in the middle of it. Afterwards they do again.
     * WHY: MB-22.
     * HOW: The Hateful roars, and the Dreki lets its first storm loose. Both are parried and struck by a runic attack in the middle of it, and have to go on. In their next attack a parry brings them
     * down, also when it is another storm.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossChange_cannotBeStopped(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] done = new int[1];
        for (String change : List.of("roar", "discharge")) {
            boolean roars = change.equals("roar");
            MiniBoss boss = roars ? still(arena, DREntityTypes.HATEFUL.get(), -8, 0) : still(arena, DREntityTypes.DREKI.get(), 8, 0);
            String name = boss.getBossName();
            BossMove move = boss.findMove(change);
            boss.begin(move, null);
            arena.after(3, () -> {
                boss.whenParried();
                boss.whenStruckByRunes(new Object());
            });
            arena.after(move.getHit(0) + 2, boss::whenParried); // also when its blow has fallen already
            for (int tick = 4; tick < move.getFreeFrom(); tick++) {
                arena.after(tick, () -> arena.expect(boss.getMove() == move, name + " was stopped in the middle of its " + change + ", it does " + boss.getMove()));
            }
            arena.after(move.getDuration() + 2, () -> {
                arena.expect(!boss.isDoing(BossMove.STAGGER), name + " fell after its " + change + " because of a parry in the middle of it");
                boss.begin(boss.findMove(roars ? "cleave" : change), null); // the next storm of the Dreki is an attack like any other
                boss.whenParried();
            });
            arena.after(move.getDuration() + 5, () -> {
                arena.expect(boss.isDoing(BossMove.STAGGER), "a parry after its " + change + " does not bring " + name + " down any more");
                if (++done[0] == 2) {
                    arena.succeed();
                }
            });
        }
    }

    /**
     * WHAT: The first storm of a Dreki cannot be stopped either when it was saved and loaded in the middle of it.
     * WHY: MB-22, MB-9.
     * HOW: After the first flash of its first storm it is saved and loaded, and then parried. It has to go on.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 100)
    public static void miniBossChange_goesOnAfterAReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        MiniBoss boss = still(arena, DREntityTypes.DREKI.get(), 0, 0);
        BossMove storm = boss.findMove("discharge");
        boss.begin(storm, null);
        arena.when(() -> boss.getMoveTick() > storm.getHit(0), () -> {
            CompoundTag saved = new CompoundTag();
            boss.save(saved);
            boss.discard();
            MiniBoss again = (MiniBoss) EntityType.create(saved, arena.level()).orElseThrow();
            again.setUUID(UUID.randomUUID());
            again.goalSelector.removeAllGoals();
            again.targetSelector.removeAllGoals();
            arena.add(again);
            arena.after(1, () -> {
                arena.expect(again.isDoing("discharge"), "Set-up: after loading it does " + again.getMove());
                again.whenParried();
            });
            arena.after(3, () -> {
                arena.expect(again.isDoing("discharge"), "a parry stopped its first storm after loading, it does " + again.getMove());
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Killed by a player it dies with its own movement, drops steel, Hacksilver and experience, and is gone when that is over and it has dissolved.
     * WHY: MB-8.
     * HOW: A player strikes the last blow at each kind. Right before the end of its death it must still be there, and a second after the end it must be gone.
     */
    @GameTest(template = Arena.LARGE, batch = "mini_bosses", timeoutTicks = 200)
    public static void miniBossDeath_dropsSteelAndHacksilver(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("Slayer", 0, 0, 12);
        int x = -12;
        for (EntityType<? extends MiniBoss> kind : kinds()) {
            MiniBoss boss = still(arena, kind, x, -10);
            int lasts = boss.getDeathTime();
            boolean dissolvesLater = boss instanceof Dreki || boss instanceof FrostAncient;
            arena.expect(lasts >= boss.findMove(BossMove.DEATH).getDuration() + (dissolvesLater ? 20 : 0), boss.getBossName() + " is gone after " + lasts + " ticks, before it can have dissolved");
            boss.hurt(DamageSource.playerAttack(player), 100000.0F);
            arena.expect(boss.isDeadOrDying(), boss.getBossName() + " survived");
            arena.after(lasts - 3, () -> arena.expect(!boss.isRemoved(), boss.getBossName() + " was gone before its death was over"));
            arena.after(lasts + 20, () -> arena.expect(boss.isRemoved(), boss.getBossName() + " is still there after its death"));
            x += 8;
        }
        arena.after(2, () -> { // orbs of the same size may join, so not all of it can be counted
            int experience = arena.find(ExperienceOrb.class).stream().mapToInt(ExperienceOrb::getValue).sum();
            arena.expect(experience >= 1200 && experience <= 2100, "four bosses gave " + experience + " experience, their settings say 2100");
        });
        arena.after(100, () -> {
            int steel = arena.itemsOnGround(DRItems.SVARTALFHEIM_STEEL_INGOT.get());
            int silver = arena.itemsOnGround(DRItems.HACKSILVER_INGOT.get());
            arena.expect(steel >= 8 && steel <= 16, "four bosses dropped " + steel + " Svartalfheim Steel Ingots, promised are 2 to 4 each");
            arena.expect(silver >= 16 && silver <= 32, "four bosses dropped " + silver + " Hacksilver Ingots, promised are 4 to 8 each");
            arena.succeed();
        });
    }
}
