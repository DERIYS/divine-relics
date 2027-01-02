package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncientMoves;
import com.deriys.divinerelics.miniboss.frostancient.FrostBeam;
import com.deriys.divinerelics.miniboss.frostancient.IceMissile;
import com.deriys.divinerelics.miniboss.frostancient.IcyGround;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import java.util.stream.IntStream;

/** The Frost Ancient's attacks and his weak spot. What he shares with the other mini bosses is in {@link MiniBossTests}. */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class FrostAncientTests {
    /** What 20 damage leave of themselves on stone: a quarter, and of that what 14 armor let through. */
    private static final double ON_STONE = 2.7D;

    /** He stands at (0, -8) and looks south, so his right is west. */
    private static FrostAncient ancient(Arena arena) {
        return MiniBossTests.still(arena, DREntityTypes.FROST_ANCIENT.get(), 0, -8);
    }

    /** A player strikes him with 20 damage from where they stand. */
    private static double struck(FrostAncient ancient, TestPlayer player) {
        float before = ancient.getHealth();
        ancient.invulnerableTime = 0;
        ancient.hurt(DamageSource.playerAttack(player), 20.0F);
        return before - ancient.getHealth();
    }

    private static void shoot(Arena arena, TestPlayer player, FrostAncient ancient) {
        Arrow arrow = new Arrow(arena.level(), player);
        Vec3 from = arena.at(0, 2.0D, -3);
        arrow.moveTo(from.x, from.y, from.z);
        arrow.setBaseDamage(4.0D);
        arrow.setDeltaMovement(0.0D, 0.05D, -2.5D);
        ancient.invulnerableTime = 0;
        arena.add(arrow);
    }

    // ---------------------------------------------------------------- his weak spot

    /**
     * WHAT: Only his open core can really be hurt: blows on stone do little, and his core is only met from in front.
     * WHY: FA-1, FA-2, FA-3.
     * HOW: A player strikes him with 20 damage while he stands, then from in front and from behind while his chest hangs open. Lightning, which nobody
     * strikes with, meets stone too.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientCore_onlyOpenItCanBeHurt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer front = arena.player("Front", 0, 0, -5.5);
        TestPlayer behind = arena.player("Behind", 0, 0, -10.5);
        arena.after(2, () -> {
            arena.expectNear(ancient.getHealth(), 300.0D, 0.01D, "his health");
            arena.expectNear(ancient.getArmorValue(), 14.0D, 0.01D, "his armor");
            arena.expectNear(ancient.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 1.0D, 0.01D, "his knockback resistance");
            arena.expectNear(struck(ancient, front), ON_STONE, 0.2D, "damage of a blow on his closed chest");
            float before = ancient.getHealth();
            ancient.invulnerableTime = 0;
            ancient.hurt(DamageSource.LIGHTNING_BOLT, 20.0F);
            arena.expectNear(before - ancient.getHealth(), ON_STONE, 0.2D, "damage of lightning on his closed chest");
            ancient.begin(ancient.findMove(BossMove.STAGGER), null);
        });
        arena.after(20, () -> {
            arena.expectNear(struck(ancient, front), 20.0D, 0.1D, "damage of a blow into his open core");
            arena.expectNear(struck(ancient, behind), ON_STONE / 2.0D, 0.1D, "damage of a blow on his back, now that two fight him (WR-27)");
            arena.succeed();
        });
    }

    /**
     * WHAT: His open core is met from the side to which one sees him turned, also when he has only turned on the spot before.
     * WHY: FA-3.
     * HOW: He may not attack yet. A husk right before him goes round to his back, and he turns after it. Then he staggers: a blow from where the husk is now
     * must meet the core, one from where he looked before must meet stone.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientCore_isWhereHeIsTurnedTo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = arena.spawn(DREntityTypes.FROST_ANCIENT.get(), 0, 0, 0);
        CompoundTag tag = ancient.saveWithoutId(new CompoundTag());
        tag.putBoolean("Introduced", true);
        tag.putIntArray("Pauses", IntStream.generate(() -> 400).limit(ancient.getMoves().size()).toArray());
        ancient.load(tag);
        ancient.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, 1.5, 100);
        TestPlayer before = arena.player("Before", 0, 0, 3.2);
        TestPlayer now = arena.player("Now", 0, 0, -3.2);
        ancient.setTarget(husk);
        arena.after(10, () -> husk.moveTo(arena.at(0, 0, -1.5)));
        arena.after(100, () -> {
            arena.expect(ancient.getMove() == null, "he attacks although he may not");
            ancient.begin(FrostAncientMoves.STAGGER, null);
        });
        arena.after(110, () -> {
            arena.expectNear(struck(ancient, now), 20.0D, 0.1D, "damage of a blow into his open core from where he has turned to");
            arena.expectNear(struck(ancient, before), ON_STONE / 2.0D, 0.1D, "damage of a blow on his back, where he looked before, now that two fight him (WR-27)");
            arena.succeed();
        });
    }

    /**
     * WHAT: Arrows bounce off stone, but not off his open core.
     * WHY: FA-2, FA-3.
     * HOW: A real arrow flies at his chest while he stands, and one while it hangs open.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientCore_arrowsBounceOffStone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Archer", 4, 0, 4);
        arena.after(2, () -> shoot(arena, player, ancient));
        arena.after(14, () -> {
            arena.expectNear(ancient.getHealth(), 300.0D, 0.01D, "his health after an arrow against stone");
            arena.find(Arrow.class).forEach(Arrow::discard);
            ancient.begin(ancient.findMove(BossMove.STAGGER), null);
        });
        arena.after(26, () -> shoot(arena, player, ancient));
        arena.after(40, () -> {
            arena.expect(ancient.getHealth() < 295.0F, "an arrow into his open core took only " + (300.0F - ancient.getHealth()));
            arena.succeed();
        });
    }

    /**
     * WHAT: When his core has lost 60 health he staggers. Blows on stone do not count, nor do those while he staggers. The count is saved with him.
     * WHY: FA-4.
     * HOW: He is struck in the middle of his beam: twice, then he is saved and loaded again, and the third blow must throw him out of the beam. Four more
     * while he staggers must not begin it again.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientCore_staggersWhenItHasLostEnough(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Fighter", 0, 0, -5.8);
        arena.after(1, () -> {
            for (int i = 0; i < 20; i++) {
                struck(ancient, player);
            }
            arena.expect(ancient.getMove() == null, "blows on stone made him stagger");
            ancient.begin(FrostAncientMoves.BEAM, null);
        });
        arena.after(20, () -> {
            struck(ancient, player);
            struck(ancient, player);
            arena.expect(ancient.isDoing("beam"), "he staggers after two blows into his core");
            CompoundTag saved = ancient.saveWithoutId(new CompoundTag());
            ancient.discard();
            FrostAncient again = DREntityTypes.FROST_ANCIENT.get().create(arena.level());
            again.load(saved);
            again.setUUID(UUID.randomUUID());
            again.goalSelector.removeAllGoals();
            again.targetSelector.removeAllGoals();
            arena.add(again);
            arena.after(2, () -> {
                arena.expect(again.isDoing("beam"), "loaded again he does not go on with his beam");
                struck(again, player);
                arena.expect(again.isDoing(BossMove.STAGGER), "he does not stagger after three blows into his core");
            });
            arena.after(12, () -> {
                int start = again.getMoveStart();
                for (int i = 0; i < 4; i++) {
                    struck(again, player);
                }
                arena.expect(again.getMoveStart() == start, "he staggers again while he staggers");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- core burst

    /**
     * WHAT: The core burst hurts everybody within 4 blocks, throws them away and freezes them solid, also behind a shield.
     * WHY: FA-5, MB-5, MB-6.
     * HOW: A player holds a shield up towards him 2.5 blocks away, a husk stands at his side and one 7 blocks away. The player and the first husk must be
     * hurt and thrown away from the burst, the player frozen, the other husk unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientBurst_throwsAwayAndFreezes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Shielded", 0, 0, -5.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0D); // or the burst would kill them
        player.setHealth(40.0F);
        player.look(180.0F, 0.0F);
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        Husk beside = arena.dummy(2.5, 0, -6.5, 100);
        Husk far = arena.dummy(0, 0, 0, 100);
        int burst = FrostAncientMoves.CORE_BURST.getHit(0);
        arena.after(12, () -> {
            float before = player.getHealth();
            ancient.begin(FrostAncientMoves.CORE_BURST, player);
            arena.after(burst - 1, () -> arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost before the burst"));
            arena.after(burst + 3, () -> {
                arena.expect(TestPlayer.lost(player, before) > 15.0F, "the core burst took only " + TestPlayer.lost(player, before) + " health behind a shield");
                arena.expect(Frozen.isFrozen(player), "the core burst did not freeze the player solid");
            });
            arena.after(burst + 40, () -> {
                arena.expectNear(100.0D - beside.getHealth(), 20.0D, 0.1D, "damage of the core burst");
                arena.expect(arena.relative(beside.position()).x > 5.5D, "the core burst threw the husk beside him only to x " + arena.relative(beside.position()).x);
                arena.expect(arena.relative(player.position()).z > -3.0D, "the core burst threw the player only to z " + arena.relative(player.position()).z);
                arena.expect(!Frozen.isFrozen(player), "the player is still frozen after two seconds");
                arena.expectNear(far.getHealth(), 100.0D, 0.01D, "health of the husk 6.5 blocks away from the burst");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: The core burst is his answer to somebody who stays close, and to nobody else.
     * WHY: FA-5.
     * HOW: He fights a husk that is put back in front of him in every tick. He may burst only after two seconds, but must within fifteen.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient_fight", timeoutTicks = 500)
    public static void frostAncientBurst_answersWhoStaysClose(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = arena.spawn(DREntityTypes.FROST_ANCIENT.get(), 0, 0, -8);
        MiniBossTests.introduced(ancient);
        ancient.targetSelector.removeAllGoals();
        Husk husk = arena.dummy(0, 0, -5.5, 1000);
        ancient.setTarget(husk);
        int[] ticks = {0};
        boolean[] done = {false};
        arena.everyTick(() -> {
            if (done[0]) {
                return;
            }
            ticks[0]++;
            Vec3 close = ancient.position().add(ancient.forward().scale(2.4D));
            husk.teleportTo(close.x, close.y, close.z);
            ancient.setTarget(husk);
            arena.expect(ticks[0] < 300, "he let somebody stay close for fifteen seconds");
            if (ancient.isDoing("core_burst")) {
                arena.expect(ticks[0] >= 40, "he burst after " + ticks[0] + " ticks already");
                done[0] = true;
                arena.succeed();
            }
        });
    }

    /**
     * WHAT: Whoever is frozen solid can neither walk nor strike, but is not hit again before they are free and have had a moment to move.
     * WHY: FA-12.
     * HOW: A player stays close to him in a real fight until he bursts. While they are frozen their speed must be 0 and their blow at a husk must do nothing,
     * and they may lose no health until 12 ticks after the ice has broken. Then they must be able to walk and strike again.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient_fight", timeoutTicks = 500)
    public static void frostAncientFreezing_isNoDeathSentence(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = arena.spawn(DREntityTypes.FROST_ANCIENT.get(), 0, 0, -8);
        MiniBossTests.introduced(ancient);
        ancient.targetSelector.removeAllGoals();
        TestPlayer player = arena.player("Frozen", 0, 0, -5.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        player.setHealth(1000.0F);
        Husk husk = arena.dummy(14, 0, 14, 100);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        float[] health = {-1.0F};
        int[] free = {0};
        arena.everyTick(() -> {
            if (free[0] < 0) {
                return;
            }
            ancient.setTarget(player);
            if (Frozen.isFrozen(player)) {
                health[0] = health[0] < 0.0F ? player.getHealth() : health[0];
                arena.expectNear(player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0D, 1.0E-6D, "speed of a frozen player");
                husk.invulnerableTime = 0;
                player.leftClick(husk);
                arena.expectNear(husk.getHealth(), 100.0D, 0.01D, "health of a husk that a frozen player strikes");
            } else if (health[0] < 0.0F) {
                Vec3 close = ancient.position().add(ancient.forward().scale(2.4D));
                player.moveTo(close.x, close.y, close.z, player.getYRot(), 0.0F);
                return;
            } else if (++free[0] > 12) {
                free[0] = -1;
                player.leftClick(husk);
                arena.expect(husk.getHealth() < 100.0F, "a player cannot strike after the ice has broken");
                arena.expect(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 0.4D, "a player cannot walk after the ice has broken");
                arena.succeed();
            }
            // Players heal a little by themselves meanwhile.
            arena.expect(player.getHealth() >= health[0] - 0.01F, "a player who is frozen solid, or was a moment ago, lost " + (health[0] - player.getHealth()) + " health");
            health[0] = player.getHealth();
        });
    }

    // ---------------------------------------------------------------- beam

    /** Somebody so many degrees to his left, 6 blocks from the middle of him. */
    private static Husk around(Arena arena, double left) {
        return arena.dummy(6.0D * Math.sin(Math.toRadians(left)), 0, -8.0D + 6.0D * Math.cos(Math.toRadians(left)), 100);
    }

    /**
     * WHAT: The beam runs from his right to his left where his chest points and hurts whoever it passes, one after the other.
     * WHY: FA-6, MB-3.
     * HOW: Husks stand to his right, in front of him, to his left, and far aside. The first three must be hurt in this order while the beam burns, by 5 to
     * 15 damage, the last one not at all.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientBeam_runsFromHisRightToHisLeft(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        Husk[] husks = {around(arena, -23.0D), around(arena, 0.0D), around(arena, 23.0D)};
        Husk aside = around(arena, 60.0D);
        int[] when = new int[3];
        int[] tick = {-1};
        arena.after(1, () -> ancient.begin(FrostAncientMoves.BEAM, null));
        arena.everyTick(() -> {
            if (ancient.getMove() == null) {
                return;
            }
            tick[0] = ancient.getMoveTick();
            for (int i = 0; i < 3; i++) {
                if (when[i] == 0 && husks[i].getHealth() < 100.0F) {
                    when[i] = tick[0];
                }
            }
        });
        arena.after(75, () -> {
            arena.expect(when[0] >= FrostBeam.BEGINS && when[1] > when[0] && when[2] > when[1] && when[2] <= FrostBeam.ENDS + 1,
                    "the beam met the husks at the ticks " + when[0] + ", " + when[1] + " and " + when[2]);
            for (int i = 0; i < 3; i++) {
                double lost = 100.0D - husks[i].getHealth();
                arena.expect(lost >= 5.0D && lost <= 15.0D, "the beam took " + lost + " health from husk " + i);
            }
            arena.expectNear(aside.getHealth(), 100.0D, 0.01D, "health of the husk far aside");
            arena.succeed();
        });
    }

    /**
     * WHAT: The beam also meets an enemy who stands lower or higher than he does.
     * WHY: FA-6.
     * HOW: Before one of them the ground falls by one block, before another one it rises by one. Each has to hurt the husk that stands there.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientBeam_goesUpAndDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Husk[] husks = new Husk[2];
        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? -9 : 9;
            int up = i == 0 ? -1 : 1;
            for (int aside = -3; aside <= 3; aside++) {
                for (int z = -6; z <= 6; z++) {
                    arena.setBlock(x + aside, up < 0 ? -1 : 0, z, up < 0 ? Blocks.AIR : Blocks.STONE);
                    arena.setBlock(x + aside, -2, z, Blocks.STONE);
                }
            }
            FrostAncient ancient = MiniBossTests.still(arena, DREntityTypes.FROST_ANCIENT.get(), x, -9);
            husks[i] = arena.dummy(x, up, -4.4D, 200);
            Husk enemy = husks[i];
            arena.after(2, () -> ancient.begin(FrostAncientMoves.BEAM, enemy));
        }
        arena.after(75, () -> {
            arena.expect(husks[0].getHealth() < 195.1F, "the beam went over the husk one block lower");
            arena.expect(husks[1].getHealth() < 195.1F, "the beam went under the husk one block higher");
            arena.succeed();
        });
    }

    /**
     * WHAT: The beam ends at a wall. Whoever stays in it takes three hits, and the third freezes them solid.
     * WHY: FA-6, MB-7.
     * HOW: A player stands to his right, where the beam burns longest, and a husk in front of him behind a wall. The player must lose 15 health and be frozen,
     * the husk nothing.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientBeam_endsAtAWallAndFreezes(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        double right = Math.toRadians(24.0D);
        TestPlayer player = arena.player("Frozen", -4.0D * Math.sin(right), 0, -8.0D + 4.0D * Math.cos(right));
        for (int x = 0; x <= 3; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, -5, Blocks.STONE);
            }
        }
        Husk walled = arena.dummy(1.6, 0, -3.4, 100);
        boolean[] frozen = {false};
        float[] lowest = {20.0F}; // players heal a little by themselves afterwards
        arena.after(1, () -> ancient.begin(FrostAncientMoves.BEAM, null));
        arena.everyTick(() -> {
            frozen[0] |= Frozen.isFrozen(player);
            lowest[0] = Math.min(lowest[0], player.getHealth());
        });
        arena.after(75, () -> {
            arena.expectNear(20.0D - lowest[0], 15.0D, 0.1D, "health lost by a player who stays in the beam");
            arena.expect(frozen[0], "three hits of the beam did not freeze the player solid");
            arena.expect(!Frozen.isFrozen(player), "the player is still frozen a second after the beam");
            arena.expectNear(walled.getHealth(), 100.0D, 0.01D, "health of the husk behind the wall");
            arena.succeed();
        });
    }

    /**
     * WHAT: The beam follows its enemy more slowly than one walks. A shield holds it but is pushed back.
     * WHY: FA-6.
     * HOW: The player with a shield stands 5 blocks ahead: no damage, but pushed back. While the beam burns his enemy is put beside him: he may turn only
     * a little.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientBeam_isHeldByAShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Shielded", 0, 0, -3);
        player.look(180.0F, 0.0F);
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        Husk enemy = arena.dummy(0, 0, 10, 100);
        float before = player.getHealth();
        arena.after(1, () -> ancient.begin(FrostAncientMoves.BEAM, enemy));
        arena.after(FrostBeam.BEGINS, () -> enemy.teleportTo(arena.at(12, 0, -8).x, arena.at(12, 0, -8).y, arena.at(12, 0, -8).z));
        arena.after(70, () -> {
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost to the beam behind a shield");
            arena.expect(arena.relative(player.position()).z > -2.5D, "the beam did not push the shield back, the player is at z " + arena.relative(player.position()).z);
            arena.expect(ancient.getYRot() < -5.0F && ancient.getYRot() > -14.0F, "while his beam burned he turned to " + ancient.getYRot() + " degrees");
            arena.succeed();
        });
    }

    /**
     * WHAT: His ice makes whoever stands on it slow. It melts and changes no block.
     * WHY: FA-10, FA-11.
     * HOW: After the beam a husk is put where it ended, and one far away from it. The floor must be the same as before, and he himself must stay warm even if
     * somebody chills him. High above the ground there must be no ice at all.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 400)
    public static void frostAncientIce_chillsAndMelts(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        BlockState floor = arena.level().getBlockState(arena.block(0, -1, 1));
        arena.after(1, () -> ancient.begin(FrostAncientMoves.BEAM, null));
        arena.after(70, () -> {
            Husk onIce = arena.dummy(0, 0, 1.2, 100);
            Husk beside = arena.dummy(-10, 0, 10, 100);
            arena.after(10, () -> {
                arena.expect(onIce.getTicksFrozen() > 0, "his ice does not chill");
                arena.expect(beside.getTicksFrozen() == 0, "somebody far away from his ice is cold");
                Frozen.slow(ancient, 40);
                arena.expect(ancient.getTicksFrozen() == 0, "he can be chilled himself");
                arena.expect(IcyGround.below(arena.level(), arena.at(0, 3, 0)) == null, "his ice hangs in the air");
                arena.expect(arena.level().getBlockState(arena.block(0, -1, 1)) == floor && arena.level().getBlockState(arena.block(0, 0, 1)).isAir(), "his ice has changed a block");
            });
        });
        arena.after(200, () -> {
            Husk late = arena.dummy(0, 0, 1.2, 100);
            arena.after(10, () -> {
                arena.expect(late.getTicksFrozen() == 0, "his ice has not melted after seven seconds");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- ice missiles

    /**
     * WHAT: Both lumps of ice fly to where their enemy was when they left him. Whoever stands still takes both, whoever steps aside none.
     * WHY: FA-7.
     * HOW: First a husk stands still 8 blocks away: 22 damage. Then the same again, but it is put 4 blocks aside right after the second lump has left.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 300)
    public static void frostAncientMissiles_flyToWhereOneWas(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        Husk still = arena.dummy(0, 0, 0, 100);
        arena.after(1, () -> ancient.begin(FrostAncientMoves.ICE_MISSILES, still));
        arena.after(45, () -> {
            arena.expectNear(100.0D - still.getHealth(), 22.0D, 0.1D, "damage of the two lumps of ice");
            arena.expect(still.getTicksFrozen() > 0, "the lumps of ice did not chill");
            still.discard();
        });
        arena.after(60, () -> {
            Husk quick = arena.dummy(0, 0, 0, 100);
            ancient.begin(FrostAncientMoves.ICE_MISSILES, quick);
            arena.after(FrostAncientMoves.ICE_MISSILES.getHit(0) + 1, () -> aside(arena, quick, 4));
            arena.after(FrostAncientMoves.ICE_MISSILES.getHit(1) + 1, () -> aside(arena, quick, -4));
            arena.after(45, () -> {
                arena.expectNear(quick.getHealth(), 100.0D, 0.01D, "health of the husk that stepped aside");
                arena.expect(arena.find(IceMissile.class).isEmpty(), "a lump of ice is left over");
                arena.succeed();
            });
        });
    }

    private static void aside(Arena arena, LivingEntity victim, double x) {
        Vec3 place = arena.at(x, 0, 0);
        victim.teleportTo(place.x, place.y, place.z);
    }

    /**
     * WHAT: The lumps of another Frost Ancient meet stone like anything else.
     * WHY: FA-2, FA-8.
     * HOW: One throws his two lumps at another one who stands in his way. What was not struck back must not break through to the core.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientMissiles_ofAnotherOneMeetStone(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        FrostAncient other = MiniBossTests.still(arena, DREntityTypes.FROST_ANCIENT.get(), 0, 0);
        arena.after(1, () -> ancient.begin(FrostAncientMoves.ICE_MISSILES, other));
        arena.after(45, () -> {
            double lost = 300.0D - other.getHealth();
            arena.expect(lost > 1.0D && lost < 4.0D, "two lumps of ice against the stone of another Frost Ancient took " + lost + " health");
            arena.succeed();
        });
    }

    /**
     * WHAT: A shield stops the lumps of ice.
     * WHY: FA-7, MB-6.
     * HOW: A player holds up a shield 8 blocks away.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientMissiles_areStoppedByAShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Shielded", 0, 0, 0);
        player.look(180.0F, 0.0F);
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        float before = player.getHealth();
        arena.after(1, () -> ancient.begin(FrostAncientMoves.ICE_MISSILES, player));
        arena.after(45, () -> {
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost to the lumps of ice behind a shield");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever strikes a lump of ice sends it back into his core.
     * WHY: FA-8.
     * HOW: A player strikes the first lump when it is 3 blocks away, and only swings when the second arrives. Both must hurt him by 20, open or not, and
     * the player must be unhurt. Then arrows meet the lumps right when they leave his chest: they must fly back into him too.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 300)
    public static void frostAncientMissiles_canBeStruckBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Batter", 0, 0, 2);
        player.look(180.0F, 0.0F);
        player.hold(Items.DIAMOND_SWORD);
        float before = player.getHealth();
        boolean[] struck = {false};
        boolean[] shot = {false};
        arena.after(1, () -> ancient.begin(FrostAncientMoves.ICE_MISSILES, player));
        arena.everyTick(() -> {
            for (IceMissile missile : arena.find(IceMissile.class)) {
                double far = missile.distanceTo(player);
                if (missile.hasBurst() || missile.getDeltaMovement().z < 0.0D) {
                    continue;
                }
                if (shot[0]) {
                    missile.hurt(DamageSource.arrow(new Arrow(arena.level(), player), player), 4.0F);
                } else if (!struck[0] && far < 4.0D) {
                    struck[0] = true;
                    player.leftClick(missile);
                } else if (struck[0] && far < 4.0D) {
                    player.swing(InteractionHand.MAIN_HAND);
                }
            }
        });
        arena.after(50, () -> {
            arena.expectNear(300.0D - ancient.getHealth(), 40.0D, 0.1D, "damage of two lumps of ice that were struck back");
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost by whoever struck them back");
            shot[0] = true;
            ancient.setHealth(300.0F);
            ancient.begin(FrostAncientMoves.ICE_MISSILES, player);
        });
        arena.after(100, () -> {
            arena.expect(ancient.getHealth() <= 280.0F, "a lump of ice that was shot did not fly back into him");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- arm smash

    /**
     * WHAT: The arm smash strikes whoever the arm comes down on or beside. A shock runs through the ground from there and hurts everybody around less. A moment later cold bursts out between
     * his arms.
     * WHY: FA-9, MB-3, MB-5.
     * HOW: One husk stands in front of him, one on the outer side of his left arm, right beside it. Both must lose 18. One on his right and one 3.5 blocks away from
     * the fist lose 11, one 6 blocks away and one that hangs in the air nothing. The burst costs those who are still near 10 more and throws them away.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientSmash_thenColdBurstsOut(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena); // he looks south, so his left is east
        Husk front = arena.dummy(0, 0, -5.6, 100);
        Husk besideArm = arena.dummy(2.2, 0, -6.4, 100);
        Husk right = arena.dummy(-2.6, 0, -6.4, 100);
        Husk near = arena.dummy(2.5, 0, -2.9, 100);
        Husk far = arena.dummy(1, 0, 0.2, 100);
        int blow = FrostAncientMoves.ARM_SMASH.getHit(0);
        int burst = FrostAncientMoves.ARM_SMASH.getHit(1);
        Husk jumps = arena.dummy(3.4, 1.2, -5, 100);
        jumps.setNoGravity(true);
        arena.after(1, () -> ancient.begin(FrostAncientMoves.ARM_SMASH, front));
        arena.after(blow - 1, () -> arena.expectNear(front.getHealth(), 100.0D, 0.01D, "health of the husk just before the blow"));
        arena.after(burst - 1, () -> {
            arena.expectNear(100.0D - front.getHealth(), 18.0D, 0.1D, "damage of the arm");
            arena.expectNear(100.0D - besideArm.getHealth(), 18.0D, 0.1D, "damage right beside his arm");
            arena.expectNear(100.0D - right.getHealth(), 11.0D, 0.1D, "damage of the shock on his other side");
            arena.expectNear(100.0D - near.getHealth(), 11.0D, 0.1D, "damage of the shock 3.5 blocks away from his fist");
            arena.expectNear(100.0D - far.getHealth(), 0.0D, 0.01D, "damage 6 blocks away from his fist");
            arena.expectNear(100.0D - jumps.getHealth(), 0.0D, 0.01D, "damage to whoever is in the air above the shock");
        });
        arena.after(burst + 40, () -> {
            arena.expectNear(100.0D - front.getHealth(), 28.0D, 0.1D, "damage of the arm and the burst");
            arena.expect(arena.relative(front.position()).z > -2.5D, "the burst threw the husk in front of him only to z " + arena.relative(front.position()).z);
            arena.succeed();
        });
    }

    /**
     * WHAT: A shield stops his arm but is forced down, holds the shock, and does not help against the burst.
     * WHY: FA-9, MB-6.
     * HOW: A player holds up a shield right in front of him: nothing lost with the blow, but the shield is down; then the burst hurts. Another one
     * stands where only the shock gets to and keeps holding theirs.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 200)
    public static void frostAncientSmash_forcesAShieldDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        FrostAncient ancient = ancient(arena);
        TestPlayer player = arena.player("Shielded", 0, 0, -5.6);
        player.look(180.0F, 0.0F);
        player.hold(Items.SHIELD);
        player.rightClick(InteractionHand.MAIN_HAND);
        TestPlayer farther = arena.player("Farther", 1, 0, -2.6);
        farther.look(180.0F, 0.0F);
        farther.hold(Items.SHIELD);
        farther.rightClick(InteractionHand.MAIN_HAND);
        float before = player.getHealth();
        arena.after(8, () -> ancient.begin(FrostAncientMoves.ARM_SMASH, player));
        arena.after(8 + FrostAncientMoves.ARM_SMASH.getHit(0) + 2, () -> {
            arena.expectNear(TestPlayer.lost(player, before), 0.0D, 0.01D, "health lost to the arm behind a shield");
            arena.expect(!player.isBlocking(), "the arm did not force the shield down");
            arena.expectNear(TestPlayer.lost(farther, before), 0.0D, 0.01D, "health lost to the shock behind a shield");
            arena.expect(farther.isBlocking(), "the shock forced a shield down");
            player.rightClick(InteractionHand.MAIN_HAND);
        });
        arena.after(8 + FrostAncientMoves.ARM_SMASH.getHit(1) + 2, () -> {
            arena.expect(TestPlayer.lost(player, before) > 7.0F, "a shield stopped the burst of cold after the arm smash");
            arena.succeed();
        });
    }

    /**
     * WHAT: His streaks: the attacks follow one another in the right order, and each reaches whoever the one before has thrown.
     * WHY: FA-13, MB-16.
     * HOW: See {@link MiniBossTests#streaks}.
     */
    @GameTest(template = Arena.LARGE, batch = "frost_ancient", timeoutTicks = 2400)
    public static void frostAncient_doesHisStreaks(GameTestHelper helper) {
        MiniBossTests.streaks(helper, DREntityTypes.FROST_ANCIENT.get());
    }
}
