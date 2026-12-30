package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.core.networking.packets.ThorPlayMusicS2CPacket;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThorShockwave;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.thor.ThorDefeat;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** What Thor does when he is beaten: TH-15 and TH-31 to TH-36 in INTENDED_BEHAVIOUR.md. How he looks at whoever has beaten him, as one sees it, is measured by DefeatPoseTest. */
@GameTestHolder(DivineRelics.MODID)
@PrefixGameTestTemplate(false)
public class ThorDefeatTests {
    /** In these ticks after the last blow he says "Consider your blood debt paid" and "Be seeing ya". */
    private static final int[][] LINES = {{130, 165}, {205, 220}};

    /**
     * WHAT: The last blow does not kill Thor at once: he stays for his last words, and is gone after 13 seconds. What he owes only lies there once he shoots up into the sky, right where he does.
     * WHY: TH-15, TH-32 (Decision).
     * HOW: A player strikes down a nearly dead Thor. In every tick until he leaves he must be there and nothing may lie around. Then ingots and experience must lie within a block and a half of the
     * place from which he jumps off, which is not the one where he was struck, and a moment later he must be gone.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 400)
    public static void thorDefeat_leavesHisThingsWhereHeShootsUp(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity thor = puppet(arena, 0, 0);
        thor.setYBodyRot(180.0F); // he looks at the player
        arena.after(3, () -> beat(arena, player, thor));
        for (int tick = 10; tick < ThorDefeat.LEAVES; tick += 10) {
            int now = tick;
            arena.after(3 + now, () -> {
                arena.expect(!thor.isRemoved() && thor.isDeadOrDying(), "Thor should still be there " + now + " ticks after the last blow");
                arena.expect(arena.itemsOnGround(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) == 0 && arena.find(ExperienceOrb.class).isEmpty(), "Thor should not leave anything behind yet, " + now + " ticks after the last blow");
            });
        }
        arena.when(() -> !arena.find(ExperienceOrb.class).isEmpty(), () -> {
            int ticks = arena.time() - 3;
            arena.expect(!thor.isRemoved(), "Thor should be on his way up when his things lie there");
            arena.expectNear(ticks, ThorDefeat.LEAVES, 3, "Ticks until Thor leaves his things behind");
            Vec3 jumpsOff = thor.defeat().takeOff();
            double walked = jumpsOff.subtract(thor.position()).horizontalDistance();
            arena.expect(walked > 0.6D, "Test set-up: he should have walked away from where he was struck, but only did for " + walked + " blocks");
            List<ItemEntity> ingots = arena.find(ItemEntity.class);
            arena.expect(ingots.stream().anyMatch(item -> item.getItem().is(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get())), "Thor should leave ingots behind");
            for (Entity thing : ingots) {
                arena.expect(thing.distanceToSqr(jumpsOff) < 0.7D * 0.7D, "This should lie where Thor shoots up, but is " + Math.sqrt(thing.distanceToSqr(jumpsOff)) + " blocks away: " + thing);
            }
            for (Entity orb : arena.find(ExperienceOrb.class)) {
                arena.expect(orb.distanceToSqr(jumpsOff) < 1.5D * 1.5D, "The experience should be where Thor shoots up, but is " + Math.sqrt(orb.distanceToSqr(jumpsOff)) + " blocks away");
            }
            arena.after(40, () -> {
                arena.expect(thor.isRemoved() && arena.find(ThorEntity.class).isEmpty(), "Thor should be gone 14 seconds after the last blow");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When Thor talks he looks at whoever has beaten him, also while they walk around him.
     * WHY: TH-33 (Decision).
     * HOW: One player stands behind Thor when they strike him down, another one walks around him all the time. In all ticks in which he speaks he may not look farther than 25 degrees past them. A third Thor is
     * beaten by a player who leaves the game: he must look at the one who is left.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 400)
    public static void thorDefeat_looksAtWhoeverHasBeatenHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer stands = victor(arena, -12, -13);
        ThorEntity first = puppet(arena, -12, -10);
        first.setYBodyRot(0.0F); // away from the player
        TestPlayer walks = victor(arena, 12, -13);
        ThorEntity second = puppet(arena, 12, -10);
        second.setYBodyRot(180.0F);
        TestPlayer leaves = victor(arena, 0, 9);
        TestPlayer stays = victor(arena, 5, 14);
        ThorEntity third = puppet(arena, 0, 12);
        arena.after(3, () -> {
            beat(arena, stands, first);
            beat(arena, walks, second);
            beat(arena, leaves, third);
            arena.after(5, leaves::leave);
            arena.everyTick(() -> {
                int tick = arena.time() - 3;
                double angle = -Math.PI / 2.0D + 0.043D * tick; // 4.3 blocks a second, 5 blocks away
                Vec3 place = arena.at(12.0D + 5.0D * Math.cos(angle), 0, -10.0D + 5.0D * Math.sin(angle));
                walks.setPos(place.x, place.y, place.z);
                for (int[] line : LINES) {
                    if (tick >= line[0] && tick <= line[1]) {
                        expectLooksAt(arena, first, stands, 10.0D, tick);
                        expectLooksAt(arena, second, walks, 25.0D, tick);
                        expectLooksAt(arena, third, stays, 10.0D, tick);
                    }
                }
            });
            arena.after(LINES[1][1] + 1, arena::succeed);
        });
    }

    private static void expectLooksAt(Arena arena, ThorEntity thor, TestPlayer player, double degrees, int tick) {
        double seconds = thor.defeat().seconds(0.0F);
        Vec3 way = player.getEyePosition().subtract(thor.defeat().stance().eyes(seconds, thor.position()));
        double looks = thor.defeat().stance().yaw() + thor.defeat().stance().gaze(seconds, 1.0F);
        double off = Math.abs(Mth.wrapDegrees(looks - (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG - 90.0D)));
        arena.expect(off < degrees, "Thor should look at " + player.getScoreboardName() + " when he talks, but looks " + off + " degrees past them " + tick + " ticks after the last blow");
    }

    /**
     * WHAT: Once Thor is beaten nobody can strike, push or stop him any more, and he hurts nobody, although he was beaten in the middle of a blow.
     * WHY: TH-29, TH-35 (Decision).
     * HOW: Thor is about to smash the ground next to a husk when he is beaten. Then a player keeps striking him and walking into him, an arrow is shot at him, and something explodes at his feet. He must
     * stay where he is and leave on time, and the husk must not lose any health.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 400)
    public static void thorDefeat_nobodyCanTouchHimAnyMore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity thor = puppet(arena, 0, 0);
        Husk bystander = arena.dummy(2.5, 0, 0, 500);
        thor.startAttack(ThorAttackState.GROUND_ATTACK, bystander);
        arena.after(15, () -> {
            beat(arena, player, thor);
            Vec3 place = thor.position();
            arena.everyTick(() -> {
                if (!thor.isRemoved()) {
                    arena.expect(!thor.isPickable() && !thor.isPushable(), "A beaten Thor should not be in the way of anybody");
                    arena.expect(thor.position().subtract(place).horizontalDistance() < 0.05D, "Nothing should move a beaten Thor, but he is " + thor.position().subtract(place).horizontalDistance() + " blocks away from where he was struck");
                }
            });
            arena.after(20, () -> {
                arena.expect(!thor.hurt(DamageSource.playerAttack(player), 50.0F), "A beaten Thor should not be hurt any more");
                Arrow arrow = new Arrow(arena.level(), place.x, place.y + 1.5D, place.z - 4.0D);
                arrow.shoot(0.0D, 0.0D, 1.0D, 2.0F, 0.0F);
                arena.level().addFreshEntity(arrow);
                arena.after(12, () -> arena.expect(arrow.isRemoved() || arrow.getZ() > place.z + 2.0D, "An arrow should fly past a beaten Thor, but it is at " + arena.relative(arrow.position())));
            });
            arena.after(40, () -> {
                bystander.setPos(arena.at(12, 0, 0)); // only the blow of Thor counts
                arena.expect(bystander.getHealth() == 500, "A beaten Thor should not hurt anybody, but the husk lost " + TestPlayer.lost(bystander, 500) + " health");
                arena.level().explode(null, place.x + 1.0D, place.y, place.z, 3.0F, Explosion.BlockInteraction.NONE);
            });
            arena.after(ThorDefeat.GONE + 15, () -> {
                arena.expect(thor.isRemoved(), "Thor should have left on time");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: If Mjölnir is flying when Thor is beaten, it falls down and hurts nobody any more. He calls it once more, with a snap that is heard before it sets off, and has it in his hand three and a half
     * seconds after the last blow. It breaks no blocks on its way.
     * WHY: TH-32, TH-35, SO-21 (Decision).
     * HOW: Thor throws at a husk 24 blocks away and is beaten at once. A wall of glass is put between him and the hammer, and a second husk in its way. The husks must stay unhurt, the glass whole, and the hammer must
     * be in his hand after 70 ticks, and gone with him in the end. The snap must be heard once, a fifth of a second before the hammer sets off.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 500)
    public static void thorDefeat_callsHisHammerOnceMore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 3, -14);
        ThorEntity thor = puppet(arena, 0, -14);
        Husk target = arena.dummy(0, 0, 12, 1000);
        thor.startAttack(ThorAttackState.MJOLNIR_THROW, target);
        arena.when(() -> !arena.find(ThrownMjolnir.class).isEmpty(), () -> {
            ThrownMjolnir hammer = arena.find(ThrownMjolnir.class).get(0);
            arena.when(() -> hammer.distanceTo(thor) > 8, () -> {
                beat(arena, player, thor);
                int beaten = arena.time();
                int[] snapped = {0};
                int[] setOff = {0};
                arena.everyTick(() -> {
                    snapped[0] = snapped[0] == 0 && snaps(player, thor) > 0 ? arena.time() : snapped[0];
                    setOff[0] = setOff[0] == 0 && hammer.isReturning() ? arena.time() : setOff[0];
                });
                Husk inTheWay = arena.dummy(0, 0, -10, 1000);
                for (int x = -6; x <= 6; x++) {
                    for (int y = 0; y < 5; y++) {
                        arena.setBlock(x, y, -8, Blocks.GLASS);
                    }
                }
                arena.after(50, () -> {
                    arena.expect(!hammer.isRemoved() && !hammer.isReturning(), "The hammer should wait until Thor calls it");
                    arena.expect(hammer.getDeltaMovement().length() < 0.1D, "The hammer should lie on the ground by now");
                    arena.expect(!thor.hasMjolnirInHands(), "Thor should not have his hammer yet");
                });
                arena.when(thor::hasMjolnirInHands, () -> arena.expectNear(arena.time() - beaten, 70, 3, "Ticks until Thor has his hammer back"));
                arena.after(100, () -> {
                    arena.expect(thor.hasMjolnirInHands() && hammer.isRemoved(), "Thor should have caught his hammer");
                    arena.expect(snaps(player, thor) == 1, "Thor's snap should be heard once, not " + snaps(player, thor) + " times");
                    arena.expectNear(setOff[0] - snapped[0], 4, 1, "Ticks between his snap and the moment at which the hammer sets off");
                    arena.expect(target.getHealth() == 1000 && inTheWay.getHealth() == 1000, "The hammer of a beaten Thor should not hurt anybody");
                    for (int x = -6; x <= 6; x++) {
                        for (int y = 0; y < 5; y++) {
                            arena.expect(arena.level().getBlockState(arena.block(x, y, -8)).is(Blocks.GLASS), "The hammer of a beaten Thor should not break anything");
                        }
                    }
                });
                arena.after(ThorDefeat.GONE + 15, () -> {
                    arena.expect(thor.isRemoved() && arena.find(ThrownMjolnir.class).isEmpty() && arena.itemsOnGround(DRItems.MJOLNIR.get()) == 0, "Thor should be gone, and his hammer with him");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: Struck in the air, Thor first comes down, and only then his last words begin.
     * WHY: TH-32 (Decision).
     * HOW: Thor is beaten twelve blocks above the ground. As long as he falls his defeat must not go on; from his landing on it takes as long as always.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 500)
    public static void thorDefeat_comesDownFirst(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity thor = puppet(arena, 0, 0);
        arena.after(3, () -> {
            Vec3 high = arena.at(0, 12, 0);
            thor.setPos(high.x, high.y, high.z);
            thor.setOnGround(false);
            beat(arena, player, thor);
            arena.after(5, () -> arena.expect(thor.defeat().wayAt(0.0F) == ThorDefeat.Way.FALLING, "Thor should still fall"));
            arena.when(() -> thor.defeat().wayAt(0.0F) == ThorDefeat.Way.LANDED, () -> {
                int landed = arena.time();
                arena.expect(arena.relative(thor.position()).y < 0.6D, "Thor should have landed, but is " + arena.relative(thor.position()).y + " blocks high");
                arena.when(() -> !arena.find(ExperienceOrb.class).isEmpty(), () -> {
                    arena.expectNear(arena.time() - landed, ThorDefeat.LEAVES, 3, "Ticks from his landing until he leaves");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: If Thor is removed before he has left, or his part of the world is not loaded any more, what he owes is not lost, and it is not there twice.
     * WHY: TH-36 (Decision).
     * HOW: Two Thors are beaten. Four seconds later one is saved, removed and loaded again, the other one is simply removed. Both must be gone, and at each place there must be at least the four ingots he always leaves
     * and 2000 experience, not more.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 300)
    public static void thorDefeat_owesNothingWhenHeIsInterrupted(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -13);
        ThorEntity unloaded = puppet(arena, -10, -10);
        ThorEntity removed = puppet(arena, 10, 10);
        arena.after(3, () -> {
            beat(arena, player, unloaded);
            beat(arena, player, removed);
            arena.after(80, () -> {
                ThorSummoningTests.reload(arena, unloaded);
                removed.discard();
            });
            arena.after(90, () -> {
                arena.expect(arena.find(ThorEntity.class).isEmpty(), "Both Thors should be gone");
                for (Vec3 place : List.of(arena.at(-10, 0, -10), arena.at(10, 0, 10))) {
                    int ingots = arena.find(ItemEntity.class).stream().filter(item -> item.distanceToSqr(place) < 36 && item.getItem().is(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get())).mapToInt(item -> item.getItem().getCount()).sum();
                    int experience = arena.find(ExperienceOrb.class).stream().filter(orb -> orb.distanceToSqr(place) < 36).mapToInt(ThorDefeatTests::worth).sum();
                    arena.expect(ingots == 4, "There should be four ingots at " + arena.relative(place) + ", but there are " + ingots);
                    arena.expectNear(experience, 2000, 0, "Experience at " + arena.relative(place));
                }
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: If the game rule "doMobLoot" is switched off, Thor leaves nothing behind: no steel, no music disc and no experience.
     * WHY: TH-15 (Minecraft: with this rule no creature drops anything).
     * HOW: A player beats a Thor. He owes his things until he leaves, so he is removed, with which he leaves at once, while the rule is off. Nothing may lie there.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 100)
    public static void thorDefeat_leavesNothingWithoutMobLoot(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -13);
        ThorEntity thor = puppet(arena, 0, 0);
        arena.after(3, () -> {
            beat(arena, player, thor);
            arena.after(10, () -> {
                arena.withoutMobLoot(thor::discard);
                arena.expect(thor.isRemoved() && !thor.defeat().owesLoot(), "Set-up: Thor should be gone and owe nothing any more");
                List<ItemEntity> left = arena.find(ItemEntity.class);
                arena.expect(left.isEmpty(), "Thor should leave nothing behind, but there is " + left.stream().map(ItemEntity::getItem).toList());
                arena.expect(arena.find(ExperienceOrb.class).isEmpty(), "Thor should leave no experience behind");
                arena.succeed();
            });
        });
    }

    /** Orbs of the same worth that lie together become one that counts several times. */
    private static int worth(ExperienceOrb orb) {
        CompoundTag tag = new CompoundTag();
        orb.addAdditionalSaveData(tag);
        return tag.getShort("Value") * tag.getInt("Count");
    }

    /**
     * WHAT: Everybody up to 64 blocks away is told about Thor's defeat at once. Their own game lets his voice begin then and carries it along with him; the server sends no sound of its own, which would stay behind.
     * WHY: TH-31, TH-34 (Decision).
     * HOW: One player strikes Thor down, another one stands 27 blocks away (the test server shows nobody anything beyond 32 blocks). Both must get the news in the next tick, no recording of his voice may be sent, and he must be known to players farther away than that voice is heard.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 100)
    public static void thorDefeat_everybodyHearsItFromHim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -17);
        TestPlayer farAway = victor(arena, 8, 12);
        ThorEntity thor = puppet(arena, 0, -14);
        arena.after(5, () -> {
            player.clearMailbox();
            farAway.clearMailbox();
            beat(arena, player, thor);
        });
        arena.after(7, () -> {
            for (TestPlayer listener : List.of(player, farAway)) {
                boolean told = listener.packets(ClientboundSetEntityDataPacket.class).stream().filter(packet -> packet.getId() == thor.getId() && packet.getUnpackedData() != null)
                        .flatMap(packet -> packet.getUnpackedData().stream()).anyMatch(item -> item.getValue() instanceof CompoundTag tag && tag.contains("Start"));
                arena.expect(told, listener.getScoreboardName() + " should hear of Thor's defeat at once");
                arena.expect(listener.packets(ClientboundSoundPacket.class).stream().noneMatch(packet -> packet.getSound() == DRSounds.THOR_DEATH_SOUND.get()), "The server should not send his voice: it would stay where he was struck");
            }
            arena.expect(DREntityTypes.THOR.get().clientTrackingRange() * 16 >= 64, "Whoever could hear Thor has to know where he is");
            arena.succeed();
        });
    }

    /**
     * WHAT: A shockwave that is on its way when Thor is beaten dies away: it hurts nobody and breaks nothing any more.
     * WHY: TH-29, TH-35 (Decision).
     * HOW: Thor sends a wave down the arena. When it has run four blocks he is beaten. Farther on it would run over a husk and into a wall of earth. Neither may notice anything.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 200)
    public static void thorDefeat_endsHisShockwave(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 3, -16);
        ThorEntity thor = puppet(arena, 0, -16);
        Husk inTheWay = arena.dummy(0, 0, 0, 1000);
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y < 4; y++) {
                arena.setBlock(x, y, 5, Blocks.DIRT);
            }
        }
        thor.startAttack(ThorAttackState.SHOCKWAVE, inTheWay);
        arena.when(() -> arena.find(ThorShockwave.class).stream().anyMatch(wave -> arena.relative(wave.position()).z > -11), () -> {
            beat(arena, player, thor);
            arena.after(40, () -> {
                arena.expect(arena.find(ThorShockwave.class).isEmpty(), "The wave should have died away");
                arena.expect(inTheWay.getHealth() == 1000, "The wave of a beaten Thor should not hurt anybody, but the husk lost " + TestPlayer.lost(inTheWay, 1000) + " health");
                for (int x = -4; x <= 4; x++) {
                    for (int y = 0; y < 4; y++) {
                        arena.expect(arena.level().getBlockState(arena.block(x, y, 5)).is(Blocks.DIRT), "The wave of a beaten Thor should not break anything");
                    }
                }
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Whoever only comes when Thor is beaten already does not hear his fight music.
     * WHY: TH-16 (Changes, Decision).
     * HOW: Thor is long in the fight, so whoever sees him for the first time gets the music at once. One player is there before he is beaten, another one comes two seconds after. Only the first one may be told to play it.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 200)
    public static void thorDefeat_newcomersHearNoFightMusic(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = puppet(arena, 0, 0);
        thor.tickCount = 1000;
        TestPlayer player = victor(arena, 0, -3);
        arena.after(20, () -> {
            arena.expect(!player.messages(ThorPlayMusicS2CPacket.class).isEmpty(), "Test set-up: whoever comes to the fight should hear its music");
            beat(arena, player, thor);
        });
        arena.after(60, () -> {
            TestPlayer newcomer = victor(arena, 6, 6);
            arena.after(40, () -> {
                arena.expect(!thor.isRemoved(), "Test set-up: Thor should still be there");
                arena.expect(newcomer.messages(ThorPlayMusicS2CPacket.class).isEmpty(), "Nobody should hear the fight music any more when Thor is beaten");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Beaten in shallow water Thor stands on its ground, not on its surface.
     * WHY: TH-32 (Decision).
     * HOW: Thor stands in a pool one block deep when he is beaten. Four seconds later he must still be drawn at its bottom.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 200)
    public static void thorDefeat_standsOnTheGroundOfAPool(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                boolean isEdge = Math.abs(x) == 4 || Math.abs(z) == 4;
                arena.setBlock(x, 0, z, isEdge ? Blocks.STONE : Blocks.WATER);
            }
        }
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity thor = puppet(arena, 0, 0);
        arena.after(20, () -> beat(arena, player, thor));
        arena.after(100, () -> {
            arena.expect(thor.isInWater(), "Test set-up: Thor should be in the water");
            arena.expectNear(thor.defeat().stance().shift(1.0F).y, 0, 0.05, "How high above the ground of the pool Thor is drawn");
            arena.succeed();
        });
    }

    /**
     * WHAT: Beaten while he is still down on his knee from his arrival, Thor stays there, and then goes on as always.
     * WHY: TH-32 (Decision).
     * HOW: Thor is beaten half a second after he has struck the ground. He must not begin with stumbling, and leave after the same time as always.
     */
    @GameTest(template = Arena.LARGE, batch = "thorDefeat", timeoutTicks = 400)
    public static void thorDefeat_staysDownOnHisKnee(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity thor = puppet(arena, 0, 0);
        thor.startAttack(ThorAttackState.ARRIVAL, null);
        arena.after(ThorAttackState.ARRIVAL.getImpactTick() + 10, () -> {
            beat(arena, player, thor);
            int beaten = arena.time();
            arena.expect(thor.defeat().wayAt(0.0F) == ThorDefeat.Way.KNEELING, "Thor should stay on his knee, but it is " + thor.defeat().wayAt(0.0F));
            arena.when(() -> !arena.find(ExperienceOrb.class).isEmpty(), () -> {
                arena.expectNear(arena.time() - beaten, ThorDefeat.LEAVES, 3, "Ticks until he leaves");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When Thor leaves he takes his storm with him, but not that of another Thor who is still there. If he is removed before he has left, the storm ends all the same.
     * WHY: TH-3, TH-16, TH-36 (Decision).
     * HOW: A storm rages and two Thors are there. The first one is beaten and leaves: the storm must go on. Then the second one is beaten and removed two seconds later: it must end.
     */
    @GameTest(template = Arena.LARGE, batch = "thorStorms", timeoutTicks = 500)
    public static void thorDefeat_leavesTheStormOfAnotherThor(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        arena.level().setWeatherParameters(0, 60000, true, true);
        TestPlayer player = victor(arena, 0, -3);
        ThorEntity first = puppet(arena, 0, 0);
        ThorEntity second = puppet(arena, 12, 12);
        arena.after(3, () -> beat(arena, player, first));
        arena.when(first::isRemoved, () -> {
            arena.expect(arena.level().getLevelData().isThundering(), "The storm of the second Thor should go on when the first one leaves");
            beat(arena, player, second);
            arena.after(40, () -> {
                arena.expect(arena.level().getLevelData().isThundering(), "The storm should rage until he leaves");
                second.discard();
                arena.expect(!arena.level().getLevelData().isThundering() && !arena.level().getLevelData().isRaining(), "The storm should end when he is removed");
                arena.succeed();
            });
        });
    }

    // ---------------------------------------------------------------- helpers

    @AfterBatch(batch = "thorDefeat")
    public static void calmAfterDefeat(ServerLevel level) {
        ThorSummoningTests.calm(level);
    }

    @AfterBatch(batch = "thorStorms")
    public static void calmAfterStorms(ServerLevel level) {
        ThorSummoningTests.calm(level);
    }

    private static TestPlayer victor(Arena arena, double x, double z) {
        TestPlayer player = arena.player("victor" + (int) x + "_" + (int) z, x, 0, z);
        ThorSummoningTests.tough(player);
        player.hold(Items.DIAMOND_SWORD);
        return player;
    }

    /** How often the player has heard this Thor snap his fingers. */
    private static long snaps(TestPlayer player, ThorEntity thor) {
        return player.packets(ClientboundSoundEntityPacket.class).stream().filter(packet -> packet.getSound() == RelicSound.MJOLNIR_CALL.get() && packet.getId() == thor.getId()).count();
    }

    /** A Thor who does nothing by himself. */
    private static ThorEntity puppet(Arena arena, double x, double z) {
        EntityType<ThorEntity> type = DREntityTypes.THOR.get();
        ThorEntity thor = arena.passive(type, x, 0, z);
        thor.setSummoningComplete(true);
        thor.setNoAi(false);
        return thor;
    }

    private static void beat(Arena arena, TestPlayer player, ThorEntity thor) {
        thor.setHealth(1);
        player.leftClick(thor);
        arena.expect(thor.isDeadOrDying() && thor.defeat().isOn(), "Test set-up: the last blow should beat Thor");
    }
}
