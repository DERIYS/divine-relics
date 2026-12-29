package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.core.networking.packets.GuardBreakS2CPacket;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.util.GroundSurface;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThorLightningTrap;
import com.deriys.divinerelics.entities.entity.ThorShockwave;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.deriys.divinerelics.util.GroundRun;
import net.minecraft.advancements.Advancement;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.CLAP_ATTACK;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.GROUND_ATTACK;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.LEG_ATTACK;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.LIGHTNING_ATTACK;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.MELEE_ATTACK;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.MELEE_ATTACK_LEFT;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.MELEE_ATTACK_RIGHT;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.MJOLNIR_THROW;
import static com.deriys.divinerelics.entities.ai.thor.ThorAttackState.SHOCKWAVE;

/**
 * How Thor fights: his nine attacks, shields against them, his hammer, whom he attacks, and what the winner gets.
 * How he arrives is checked in {@link ThorSummoningTests}.
 * <p>
 * Two kinds of Thor are used here: {@link #thor} thinks for himself, {@link #puppet} only makes the attacks the test asks for.
 * The invisible walls between the arenas keep the Thors from seeing the victims of other tests.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ThorFightTests {

    // ---------------------------------------------------------------- his attacks

    /**
     * WHAT: Thor has nine attacks and uses all of them: three with the hammer (from the left, from the right, both in a row), kick, thunder
     * clap, thunder quake, hammer throw, shockwave and lightning.
     * WHY: TH-5 (Guide).
     * HOW: A player with very much health fights him and changes his distance every three seconds: 2.5, 7, 2.5, 11 blocks.
     * Within five minutes he must have started every attack.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 6200)
    public static void thor_usesAllHisAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = toughPlayer(arena, "sparring", 0, 8);
        ThorEntity thor = thor(arena, 0, -4);
        Set<ThorAttackState> missing = EnumSet.allOf(ThorAttackState.class);
        missing.remove(ThorAttackState.NONE);
        missing.remove(ThorAttackState.ARRIVAL); // only when his fight begins
        arena.everyTick(() -> {
            player.setHealth(1000);
            if (thor.isAttacking()) {
                missing.remove(thor.getAttackState());
            }
            if (arena.time() % 60 == 0) {
                double distance = new double[]{2.5, 7, 2.5, 11}[arena.time() / 60 % 4];
                Vec3 toMiddle = arena.at(0, 0, 0).subtract(thor.position()).multiply(1, 0, 1).add(0.01, 0, 0).normalize();
                Vec3 place = thor.position().add(toMiddle.scale(distance));
                player.teleportTo(place.x, thor.getY(), place.z);
            }
        });
        arena.when(missing::isEmpty, arena::succeed);
        arena.after(6000, () -> arena.expect(false, "In five minutes Thor never used: " + missing));
    }

    /**
     * WHAT: One of his hammer attacks is two blows in a row, and both hurt.
     * WHY: TH-5 (Decision).
     * HOW: Thor attacks a dummy that is put back in front of him after each blow. It must be hurt at the two ticks at which the hammer
     * comes down in the animation, and at no others.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 200)
    public static void thorHammer_strikesTwiceInARow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = puppet(arena, 0, 0);
        Husk dummy = arena.dummy(0, 0, 2.2, 500);
        List<Integer> hurtAt = new ArrayList<>();
        int[] start = {0};
        arena.after(10, () -> {
            thor.startAttack(MELEE_ATTACK, dummy);
            start[0] = arena.time();
            float[] health = {500};
            arena.everyTick(() -> {
                if (dummy.getHealth() < health[0]) {
                    hurtAt.add(arena.time() - start[0]);
                    health[0] = dummy.getHealth();
                }
                dummy.moveTo(arena.at(0, 0, 2.2));
                dummy.setDeltaMovement(Vec3.ZERO);
            });
        });
        arena.after(80, () -> {
            arena.expect(hurtAt.size() == 2, "The dummy should be hurt twice, but was at the ticks " + hurtAt);
            arena.expectNear(hurtAt.get(0), 17, 1, "Tick of the first blow");
            arena.expectNear(hurtAt.get(1), 33, 1, "Tick of the second blow");
            arena.succeed();
        });
    }

    /**
     * WHAT: The kick sends its victim flying about 5.5 blocks, clearly further than a hammer strike (about 3 blocks).
     * WHY: TH-6 (Guide, Setting).
     * HOW: Two Thors hit one player each, one with the hammer, one with the kick. Measured is how far the players slide.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 200)
    public static void thorKick_throwsFurtherThanHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Duel hammer = new Duel(arena, "hammered", -11, MELEE_ATTACK_RIGHT, Items.AIR, 0);
        Duel kick = new Duel(arena, "kicked", 11, LEG_ATTACK, Items.AIR, 0);
        arena.after(120, () -> {
            arena.expect(hammer.lost() > 0 && kick.lost() > 0, "Both attacks should hurt, but took " + hammer.lost() + " and " + kick.lost() + " health");
            arena.expectNear(hammer.thrown(), 3, 1, "The hammer's knockback in blocks");
            arena.expectNear(kick.thrown(), 5.5, 1, "The kick's knockback in blocks");
            arena.expect(kick.thrown() > hammer.thrown() + 1, "The kick should throw clearly further than the hammer");
            arena.succeed();
        });
    }

    /**
     * WHAT: Clap and quake hurt every creature within reach, on all sides of Thor: 6 blocks for the clap, 8 for the quake.
     * The quake hits harder. Neither calls lightning from the sky.
     * WHY: TH-7 (Guide, Setting, Decision).
     * HOW: Around Thor stand four dummies and a cow 5 blocks away, one dummy 7.6 blocks away (only the quake should reach it)
     * and one 10 blocks away (neither should). First he claps, then he quakes with fresh dummies.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 300)
    public static void thorClapAndQuake_hitEverythingWithinReach(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        double[] damage = new double[2];
        forEachAttack(arena, 100, attack -> {
            boolean quake = attack == GROUND_ATTACK;
            List<LivingEntity> close = new ArrayList<>(List.of(arena.dummy(5, 0, 0, 500), arena.dummy(-5, 0, 0, 500), arena.dummy(0, 0, 5, 500), arena.dummy(0, 0, -5, 500)));
            Cow cow = arena.passive(EntityType.COW, 3.5, 0, 3.5);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            cow.setHealth(500);
            close.add(cow);
            Husk middle = arena.dummy(5.4, 0, -5.4, 500);
            Husk outside = arena.dummy(-7.1, 0, 7.1, 500);
            puppet(arena, 0, 0).startAttack(attack, close.get(0));
            arena.after(attack.getImpactTick() + 3, () -> {
                String name = quake ? "The quake" : "The clap";
                arena.expect(arena.find(LightningBolt.class).isEmpty(), name + " should not call lightning from the sky");
                long hurt = close.stream().filter(victim -> victim.getHealth() < 500).count();
                arena.expect(hurt == 5, name + " should hurt all five creatures 5 blocks around Thor, but hurt " + hurt);
                arena.expect(middle.getHealth() < 500 == quake, name + (quake ? " should" : " should not") + " reach a creature 7.6 blocks away");
                arena.expect(outside.getHealth() == 500, name + " should not reach a creature 10 blocks away");
                damage[quake ? 1 : 0] = TestPlayer.lost(close.get(0), 500);
                arena.expect(!quake || damage[1] > damage[0], "The quake should hit harder than the clap, but took " + damage[1] + " against " + damage[0]);
            });
        }, CLAP_ATTACK, GROUND_ATTACK);
    }

    /**
     * WHAT: Clap and quake hurt most right next to Thor (27 and 37 damage), and 70 % of that at the edge of their reach.
     * WHY: TH-7 (Setting).
     * HOW: One dummy touches Thor, another one stands just inside the reach: the free space between the two is 5.9 of 6 and 7.9 of 8
     * blocks (the setting says that it counts from Thor's surface, not from his middle). Compares their damage.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 300)
    public static void thorClapAndQuake_areWeakerAtTheEdge(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forEachAttack(arena, 100, attack -> {
            boolean quake = attack == GROUND_ATTACK;
            Husk beside = arena.dummy(0.85, 0, 0, 500);
            Husk edge = arena.dummy(-0.8 - (quake ? 7.9 : 5.9), 0, 0, 500); // 0.8 = half of Thor and half of the husk
            puppet(arena, 0, 0).startAttack(attack, beside);
            arena.after(attack.getImpactTick() + 3, () -> {
                float full = TestPlayer.lost(beside, 500);
                arena.expectNear(full, quake ? 37 : 27, 1, "Damage right next to Thor by the " + (quake ? "quake" : "clap"));
                arena.expectNear(TestPlayer.lost(edge, 500) / full, 0.7, 0.02, "Share of the damage at the edge of the " + (quake ? "quake" : "clap"));
            });
        }, CLAP_ATTACK, GROUND_ATTACK);
    }

    // ---------------------------------------------------------------- shields

    /**
     * WHAT: A raised shield prevents all damage of Thor's blows, but the player is thrown back anyway.
     * WHY: TH-8 (Changes).
     * HOW: For hammer, kick, clap and quake: one player holds up an ordinary shield, another one has none. The first must
     * keep all health and still be thrown at least one block, the second must be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 700)
    public static void thorBlows_throwBackThroughShieldWithoutDamage(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forEachAttack(arena, 130, attack -> {
            Duel shield = new Duel(arena, "shield", -11, attack, Items.SHIELD, 25);
            Duel none = new Duel(arena, "noshield", 11, attack, Items.AIR, 0);
            arena.after(120, () -> {
                arena.expect(none.lost() > 5, "Without a shield " + attack + " should hurt, but took only " + none.lost() + " health");
                arena.expect(shield.lost() == 0, "With a raised shield " + attack + " should not hurt, but took " + shield.lost() + " health");
                arena.expect(shield.thrown() >= 1, "With a raised shield " + attack + " should still throw the player back, but only by " + shield.thrown() + " blocks");
                shield.end();
                none.end();
            });
        }, MELEE_ATTACK_LEFT, LEG_ATTACK, CLAP_ATTACK, GROUND_ATTACK);
    }

    /**
     * WHAT: A blocked hammer strike, kick or clap forces the shield down, but it can be raised again at once.
     * WHY: TH-9 (Changes).
     * HOW: One player blocks with an ordinary shield, one with a Guardian Shield (raised long ago, so it is no parry). Just
     * before the blow the shield must be up, just after it down; then the player raises it again, which must work.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 500)
    public static void thorBlows_lowerBlockingShieldWithoutCooldown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forEachAttack(arena, 130, attack -> {
            for (Duel duel : List.of(new Duel(arena, "ordinary", -11, attack, Items.SHIELD, 25), new Duel(arena, "guardian", 11, attack, DRItems.GUARDIAN_SHIELD.get(), 25))) {
                String which = duel.player.getScoreboardName() + " shield after " + attack;
                arena.after(duel.impact - 1, () -> arena.expect(duel.player.isBlocking(), "Test set-up: the shield should be up before the blow"));
                arena.after(duel.impact + 3, () -> {
                    arena.expect(duel.lost() == 0, "Test set-up: the blow should be blocked");
                    arena.expect(!duel.player.isUsingItem(), "The " + which + " should be forced down");
                    arena.expect(!duel.onCooldown(), "The " + which + " should not get a cooldown");
                    duel.player.rightClick();
                    arena.expect(duel.player.isUsingItem(), "It should be possible to raise the " + which + " at once");
                });
                arena.after(120, duel::end);
            }
        }, MELEE_ATTACK_RIGHT, LEG_ATTACK, CLAP_ATTACK);
    }

    /**
     * WHAT: Thor's blows break the guard of a Guardian Shield, and push it where his weapon goes: his hammer to the left or to the right, everything else straight back.
     * WHY: GS-14, TH-9 (Decision).
     * HOW: One player blocks with a shield raised long ago, a second one parries the same blow. Only the guard of the first one is broken, once, and in the right direction.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 600)
    public static void thorBlows_pushTheShieldWhereTheyGo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forEachAttack(arena, 80, attack -> {
            Duel block = new Duel(arena, "blocks", -11, attack, DRItems.GUARDIAN_SHIELD.get(), 25);
            Duel parry = new Duel(arena, "parries", 11, attack, DRItems.GUARDIAN_SHIELD.get(), 6);
            BrokenGuard way = attack == MELEE_ATTACK_LEFT || attack == MELEE_ATTACK ? BrokenGuard.LEFT : attack == MELEE_ATTACK_RIGHT ? BrokenGuard.RIGHT : BrokenGuard.BACK;
            arena.after(block.impact + 3, () -> {
                List<BrokenGuard> ways = block.player.messages(GuardBreakS2CPacket.class).stream().filter(message -> message.playerId() == block.player.getId()).map(GuardBreakS2CPacket::way).toList();
                arena.expect(ways.equals(List.of(way)), attack + " should push the shield " + way + ", but did " + ways);
                arena.expect(parry.player.messages(GuardBreakS2CPacket.class).stream().noneMatch(message -> message.playerId() == parry.player.getId()), attack + " broke the guard of somebody who parried it");
                block.end();
                parry.end();
            });
        }, MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT, LEG_ATTACK, CLAP_ATTACK, GROUND_ATTACK);
    }

    /**
     * WHAT: Who blocks the ground slam (quake) cannot use the shield for five seconds.
     * WHY: TH-9 (Changes).
     * HOW: One player blocks the quake with an ordinary shield, one with a Guardian Shield (no parry). Raising it again must
     * fail 90 ticks after the blow and work after 110 ticks.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 300)
    public static void thorQuake_disablesBlockingShieldForFiveSeconds(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (Duel duel : List.of(new Duel(arena, "ordinary", -11, GROUND_ATTACK, Items.SHIELD, 25), new Duel(arena, "guardian", 11, GROUND_ATTACK, DRItems.GUARDIAN_SHIELD.get(), 25))) {
            String which = "The " + duel.player.getScoreboardName() + " shield";
            arena.after(duel.impact - 1, () -> arena.expect(duel.player.isBlocking(), "Test set-up: the shield should be up before the slam"));
            arena.after(duel.impact + 3, () -> {
                arena.expect(duel.lost() == 0, "Test set-up: the slam should be blocked, but the player with the " + duel.player.getScoreboardName() + " shield lost " + duel.lost() + " health");
                arena.expect(!duel.player.isUsingItem(), which + " should be forced down by the slam");
            });
            arena.after(duel.impact + 90, () -> {
                duel.player.rightClick();
                arena.expect(!duel.player.isUsingItem(), which + " should still be disabled 4.5 seconds after the slam");
            });
            arena.after(duel.impact + 110, () -> {
                duel.player.rightClick();
                arena.expect(duel.player.isUsingItem(), which + " should work again 5.5 seconds after the slam");
            });
        }
        arena.after(200, arena::succeed);
    }

    /**
     * WHAT: Parrying with the Guardian Shield halves the throw, costs no health, and the shield is ready again at once,
     * even after the ground slam.
     * WHY: TH-10 (Changes, Setting).
     * HOW: For hammer, kick, clap and quake: one player raised the Guardian Shield long before the blow (a normal block), the
     * other one 6 ticks before it (a parry). Compares the speed at which they are thrown, because the setting halves the speed.
     * QUESTION to the author: with half the speed a player flies only about 40 % as far (hammer 0.6 instead of 1.5 blocks, kick 2.0 instead of
     * 5.0, clap 3.9 instead of 10.1, quake 6.2 instead of 15.3). If "halves the throw" means the distance, that is too short. The
     * test does not decide this: the distance only has to be shorter.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 700)
    public static void thorBlows_parryHalvesThrow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        forEachAttack(arena, 130, attack -> {
            Duel block = new Duel(arena, "blocks", -11, attack, DRItems.GUARDIAN_SHIELD.get(), 25);
            Duel parry = new Duel(arena, "parries", 11, attack, DRItems.GUARDIAN_SHIELD.get(), 6);
            arena.after(parry.impact + 3, () -> {
                arena.expect(!parry.onCooldown(), "After parrying " + attack + " the shield should not be disabled");
                parry.player.rightClick();
                arena.expect(parry.player.isUsingItem(), "After parrying " + attack + " the shield should be ready again");
            });
            arena.after(120, () -> {
                arena.expect(parry.lost() == 0, "Parrying " + attack + " should cost no health, but cost " + parry.lost());
                arena.expectNear(parry.topSpeed / block.topSpeed, 0.5, 0.1, "Throw after parrying " + attack + ", compared to only blocking it,");
                arena.expect(parry.thrown() < block.thrown(), "Parrying " + attack + " should shorten the throw, but it was " + parry.thrown() + " against " + block.thrown() + " blocks");
                block.end();
                parry.end();
            });
        }, MELEE_ATTACK_LEFT, LEG_ATTACK, CLAP_ATTACK, GROUND_ATTACK);
    }

    /**
     * WHAT: Hammer throw, shockwave and lightning each begin with a sound of their own, which always plays at the same speed. No other of his sounds plays over it.
     * They are heard far away as well, because he uses these attacks from afar.
     * WHY: TH-27 (Decision): launch and strikes are part of these sounds, at the moment at which they happen.
     * HOW: Thor starts each of the three attacks once. A player nearby and one 35 blocks away must hear its sound within three ticks, with the normal pitch, and until the blow none of his other attack sounds.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 500)
    public static void thorAttacks_beginWithTheirWholeSound(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer listener = toughPlayer(arena, "listener", 6, -14);
        TestPlayer farAway = toughPlayer(arena, "faraway", 16, 17);
        forEachAttack(arena, 140, attack -> {
            SoundEvent sound = attack == MJOLNIR_THROW ? DRSounds.THOR_MJOLNIR_THROW_ATTACK.get() : attack == SHOCKWAVE ? DRSounds.THOR_SHOCKWAVE_ATTACK.get() : DRSounds.THOR_LIGHTNING_ATTACK.get();
            ThorEntity thor = puppet(arena, 0, -14);
            Husk target = arena.dummy(0, 0, 0, 1000);
            arena.after(2, () -> {
                listener.clearMailbox();
                farAway.clearMailbox();
                thor.startAttack(attack, target);
            });
            arena.after(5, () -> {
                arena.expect(heardHere(arena, listener, sound), attack + " should begin with its sound");
                arena.expect(heardHere(arena, farAway, sound), "The sound of " + attack + " should also be heard 35 blocks away");
                arena.expect(listener.packets(ClientboundSoundPacket.class).stream().filter(packet -> packet.getSound() == sound).allMatch(packet -> packet.getPitch() == 1.0F),
                        "The sound of " + attack + " should play at its normal speed, or it does not fit the attack any more");
            });
            arena.after(2 + attack.getImpactTick() + 1, () -> {
                for (SoundEvent other : attackSounds()) {
                    arena.expect(other == sound || !heardHere(arena, listener, other), "Nothing else should play over the sound of " + attack + ", but this was heard: " + other.getLocation().getPath());
                }
            });
        }, MJOLNIR_THROW, SHOCKWAVE, LIGHTNING_ATTACK);
    }

    /**
     * WHAT: What Thor says is also heard far away in the fight.
     * WHY: TH-31 (Decision).
     * HOW: A player stands 35 blocks away from Thor. They must hear what he says, once on his own and once because his hammer has hit somebody. (His last words: ThorDefeatTests.)
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 100)
    public static void thorVoice_isHeardFarAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer farAway = toughPlayer(arena, "faraway", 16, 17);
        TestPlayer victim = toughPlayer(arena, "victim", 6, -14);
        ThorEntity thor = puppet(arena, 0, -14);
        arena.after(5, () -> {
            thor.onReturningMjolnirHitPlayer(victim);
            thor.setAggressive(true);
            thor.ambientSoundInterval = 1000; // he says something in the next tick
        });
        arena.after(10, () -> {
            arena.expect(heardHere(arena, farAway, DRSounds.THOR_AMBIENT_DUMBASS.get()), "His mockery should be heard 35 blocks away");
            arena.expect(Stream.of(ThorEntity.AMBIENT_SOUNDS).anyMatch(line -> heardHere(arena, farAway, line)), "What he says in the fight should be heard 35 blocks away");
            for (ClientboundSoundPacket packet : farAway.packets(ClientboundSoundPacket.class)) {
                if (arena.bounds().contains(packet.getX(), packet.getY(), packet.getZ())) {
                    boolean says = packet.getSound() == DRSounds.THOR_AMBIENT_DUMBASS.get() || List.of(ThorEntity.AMBIENT_SOUNDS).contains(packet.getSound());
                    arena.expect(!says || 1.0F - 50.0F / (16.0F * packet.getVolume()) > 0.59F, "What he says should keep 60 percent of its loudness over 50 blocks, but it is heard for only " + 16 * packet.getVolume());
                }
            }
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- shockwave and lightning

    /**
     * WHAT: The shockwave costs much health and throws its victim far away. No shield helps against it, not even a parry with the
     * Guardian Shield.
     * WHY: TH-22 (Decision).
     * HOW: Thor sends a wave at each of three players 8 blocks away: one without a shield, one who holds up an ordinary shield, and one who
     * raises the Guardian Shield at the last moment. All three must lose the same health, more than by the hammer, and fly more than 8 blocks.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 300)
    public static void thorShockwave_goesThroughEveryShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        List<TestPlayer> players = List.of(toughPlayer(arena, "none", -12, -9), toughPlayer(arena, "shield", 0, -9), toughPlayer(arena, "parry", 12, -9));
        players.get(1).hold(Items.SHIELD);
        players.get(2).hold(DRItems.GUARDIAN_SHIELD.get());
        float[] lost = new float[3];
        double[] farthest = new double[3];
        boolean[] raised = {false, false, false};
        for (int i = 0; i < 3; i++) {
            int number = i;
            TestPlayer player = players.get(i);
            player.look(180, 0);
            ThorEntity thor = puppet(arena, player.getX() - arena.at(0, 0, 0).x, -17);
            arena.after(20, () -> thor.startAttack(SHOCKWAVE, player));
            arena.everyTick(() -> {
                lost[number] = Math.max(lost[number], TestPlayer.lost(player, 1000));
                farthest[number] = Math.max(farthest[number], arena.relative(player.position()).z + 9);
                // The Guardian Shield goes up when the wave is right in front of the player: that would be a parry.
                boolean near = arena.find(ThorShockwave.class).stream().anyMatch(wave -> wave.distanceToSqr(player) < 16);
                if (!raised[number] && (number == 1 && arena.time() > 25 || number == 2 && near)) {
                    raised[number] = true;
                    player.rightClick();
                }
            });
        }
        arena.after(150, () -> {
            arena.expect(raised[1] && raised[2], "Test set-up: both shields should have been raised");
            for (int i = 0; i < 3; i++) {
                String who = players.get(i).getScoreboardName();
                arena.expect(lost[i] > 25, "The shockwave should cost the player '" + who + "' much health, but took only " + lost[i]);
                arena.expectNear(lost[i], lost[0], 0.5, "Damage to the player '" + who + "', compared to one without a shield,");
                arena.expect(farthest[i] > 8, "The shockwave should throw the player '" + who + "' far away, but only threw " + farthest[i] + " blocks");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The shockwave runs up and down over the terrain, one block at a time, and over ditches. Whoever steps aside is not hit.
     * WHY: TH-22, TH-23 (Decision).
     * HOW: In its way lie three steps up, three steps down and a ditch two blocks wide and three deep. Dummies stand on the top, behind the steps and behind
     * the ditch: all must be hit, each exactly once. Three blocks beside its way stands another one, which must stay unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 300)
    public static void thorShockwave_followsTheTerrain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] heights = {1, 2, 3, 3, 3, 2, 1};
        for (int x = -3; x <= 3; x++) {
            for (int i = 0; i < heights.length; i++) {
                for (int y = 0; y < heights[i]; y++) {
                    arena.setBlock(x, y, -8 + i, Blocks.STONE);
                }
            }
            for (int y = -3; y <= -1; y++) {
                arena.setBlock(x, y, 3, Blocks.AIR);
                arena.setBlock(x, y, 4, Blocks.AIR);
            }
        }
        List<Husk> inTheWay = List.of(arena.dummy(0, 3, -5, 500), arena.dummy(0, 0, 1, 500), arena.dummy(0, 0, 6.5, 500));
        Husk aside = arena.dummy(4.5, 0, 1, 500);
        Map<Husk, Integer> hits = new HashMap<>();
        Map<Husk, Float> health = new HashMap<>();
        arena.everyTick(() -> {
            for (Husk dummy : inTheWay) {
                if (dummy.getHealth() < health.getOrDefault(dummy, 500.0F) - 20) { // not the fall afterwards
                    hits.merge(dummy, 1, Integer::sum);
                }
                health.put(dummy, dummy.getHealth());
            }
        });
        ThorEntity thor = puppet(arena, 0, -14);
        arena.after(20, () -> thor.startAttack(SHOCKWAVE, inTheWay.get(2)));
        arena.after(120, () -> {
            String[] names = {"on the top", "behind the steps", "behind the ditch"};
            for (int i = 0; i < 3; i++) {
                arena.expect(hits.getOrDefault(inTheWay.get(i), 0) == 1, "The shockwave should hit the dummy " + names[i] + " once, but hit it " + hits.getOrDefault(inTheWay.get(i), 0) + " times");
            }
            arena.expect(aside.getHealth() == 500, "Three blocks beside the shockwave nobody should be hurt");
            arena.expect(arena.find(ThorShockwave.class).isEmpty(), "The shockwave should be over by now");
            arena.succeed();
        });
    }

    /**
     * WHAT: A wave of lightning crosses a ditch at any angle, as long as its way over it is not longer than two and a half blocks.
     * WHY: TH-22 (Decision).
     * HOW: The run over the ground alone, without Thor: from the same place towards every angle up to 36 degrees, over a ditch two blocks wide and three deep.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 40)
    public static void thorShockwave_crossesDitchesAtAnyAngle(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -8; x <= 8; x++) {
            for (int y = -3; y <= -1; y++) {
                arena.setBlock(x, y, 3, Blocks.AIR);
                arena.setBlock(x, y, 4, Blocks.AIR);
            }
        }
        for (float yaw = -36.0F; yaw <= 36.0F; yaw += 0.5F) {
            GroundRun run = new GroundRun();
            Vec3 way = Vec3.directionFromRotation(0.0F, yaw).scale(0.5D);
            Vec3 start = arena.at(0, 0, 0);
            Vec3 place = start;
            for (int step = 0; step < 16 && place != null; step++) {
                place = run.step(arena.level(), place, way);
            }
            arena.expect(place != null, "The wave should cross the ditch at " + yaw + " degrees, but went out");
            arena.expectNear(place.y, start.y, 0.01, "Its height behind the ditch, at " + yaw + " degrees");
        }
        arena.succeed();
    }

    /**
     * WHAT: At a wall the shockwave bursts and breaks a hole into it, but not when the game rule mobGriefing is off. It never gets to the other side.
     * WHY: TH-23 (Decision), TH-12.
     * HOW: Thor sends a wave at a dummy far behind a wall of stone, two blocks thick, first with and then without mobGriefing. Afterwards the
     * wall must have a hole or be whole, and the dummy and Thor must be unhurt both times.
     */
    @GameTest(template = Arena.LARGE, batch = "thorGriefing", timeoutTicks = 500)
    public static void thorShockwave_breaksWalls(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        waveAtWall(arena, true, holes -> {
            arena.expect(holes >= 4, "With mobGriefing the shockwave should break a hole into the wall, but broke only " + holes + " blocks");
            waveAtWall(arena, false, holesWithout -> {
                arena.expect(holesWithout == 0, "Without mobGriefing the wall should stay whole, but " + holesWithout + " blocks are missing");
                arena.succeed();
            });
        });
    }

    private static void waveAtWall(Arena arena, boolean mobGriefing, Consumer<Integer> result) {
        arena.level().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing, arena.level().getServer());
        arena.find(ThorEntity.class).forEach(Entity::discard);
        arena.find(Husk.class).forEach(Entity::discard);
        for (int x = -8; x <= 8; x++) {
            for (int y = 0; y < 6; y++) {
                arena.setBlock(x, y, 0, Blocks.STONE);
                arena.setBlock(x, y, 1, Blocks.STONE);
            }
        }
        ThorEntity thor = puppet(arena, 0, -10);
        Husk behind = arena.dummy(0, 0, 10, 500);
        arena.after(5, () -> thor.startAttack(SHOCKWAVE, behind));
        arena.after(80, () -> {
            int holes = 0;
            for (int x = -8; x <= 8; x++) {
                for (int y = 0; y < 6; y++) {
                    for (int z = 0; z <= 1; z++) {
                        holes += arena.level().getBlockState(arena.block(x, y, z)).is(Blocks.STONE) ? 0 : 1;
                    }
                }
            }
            arena.expect(behind.getHealth() == 500, "The shockwave should not get through the wall, but the dummy behind it lost " + TestPlayer.lost(behind, 500) + " health");
            arena.expect(thor.getHealth() == thor.getMaxHealth(), "Thor should not be hurt by his own shockwave");
            result.accept(holes);
        });
    }

    /**
     * WHAT: Thor uses his lightning attack against enemies who are far away, like the hammer throw and the shockwave, and never against somebody close to him.
     * WHY: TH-24 (Decision).
     * HOW: A player is kept 2.5 or 6 blocks away from him for a minute; he must not start the attack. Then the player is kept 14 blocks away, and he must start it within two minutes.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFar", timeoutTicks = 3800)
    public static void thorLightning_isForFarEnemies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = toughPlayer(arena, "wanted", 0, 8);
        ThorEntity thor = thor(arena, 0, 5);
        arena.everyTick(() -> {
            player.setHealth(1000);
            boolean close = arena.time() < 1200;
            boolean lightning = thor.isAttacking() && thor.getAttackState() == LIGHTNING_ATTACK;
            arena.expect(!close || !lightning, "Thor should not call lightning on somebody close to him, but did after " + arena.time() + " ticks");
            if (!close && lightning) {
                arena.succeed();
                return;
            }
            Vec3 toMiddle = arena.at(0, 0, 0).subtract(thor.position()).multiply(1, 0, 1).add(0.01, 0, 0).normalize();
            Vec3 place = thor.position().add(toMiddle.scale(!close ? 14 : arena.time() / 100 % 2 == 0 ? 2.5 : 6));
            player.setPos(place.x, thor.getY(), place.z);
        });
        arena.after(3700, () -> arena.expect(false, "In two minutes Thor never called lightning on a player 14 blocks away"));
    }

    /**
     * WHAT: When Thor is beaten in the middle of his lightning attack, no more lightning strikes, the red circles are gone, and the sound of the attack stops.
     * WHY: TH-29 (Decision).
     * HOW: Thor attacks a player who stands still. As soon as the first red circle is there he is killed. The player must not be hurt after that and must be told to stop the sound.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 200)
    public static void thorDeath_endsHisLightning(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = puppet(arena, 0, -10);
        TestPlayer player = toughPlayer(arena, "survivor", 0, 4);
        arena.after(5, () -> thor.startAttack(LIGHTNING_ATTACK, player));
        arena.when(() -> !arena.find(ThorLightningTrap.class).isEmpty(), () -> {
            player.clearMailbox();
            thor.kill();
            arena.after(2, () -> {
                arena.expect(arena.find(ThorLightningTrap.class).isEmpty(), "The red circle should vanish with Thor");
                arena.expect(player.packets(ClientboundStopSoundPacket.class).stream().anyMatch(packet -> DRSounds.THOR_LIGHTNING_ATTACK.get().getLocation().equals(packet.getName())),
                        "The sound of the attack should stop when Thor is beaten");
            });
            arena.after(90, () -> {
                arena.expect(player.getHealth() == 1000, "No lightning should strike after Thor's death, but the player lost " + TestPlayer.lost(player, 1000) + " health");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: In his lightning attack Thor puts four red circles on the ground, one after the other, and lightning strikes them one at a time. Each lies where a walking player will be if they
     * just walk on, and can be seen for at least 13 ticks before lightning strikes it.
     * WHY: TH-24 (Decision).
     * HOW: One player walks past Thor in a straight line and never stops; another one, with a Thor of their own, walks as fast but turns around whenever a circle
     * appears. The first must be struck by every circle that is meant for a walking player, the second by none.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 300)
    public static void thorLightning_blocksThePlayersWay(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        double speed = 0.216; // walking, in blocks per tick
        TestPlayer straight = toughPlayer(arena, "straight", -18, -8);
        TestPlayer careful = toughPlayer(arena, "careful", -4, 9);
        ThorEntity first = puppet(arena, -8, -14);
        ThorEntity second = puppet(arena, 0, 15);
        Map<ThorLightningTrap, Integer> seen = new HashMap<>();
        Set<ThorLightningTrap> struck = new HashSet<>();
        int[] direction = {1};
        int[] atOnce = {0};
        int[] shortest = {1000};
        float[] healthOfStraight = {1000};
        int[] hits = {0};
        arena.after(10, () -> {
            first.startAttack(LIGHTNING_ATTACK, straight);
            second.startAttack(LIGHTNING_ATTACK, careful);
        });
        arena.everyTick(() -> {
            straight.setPos(straight.position().add(Zapped.holds(straight) ? 0 : speed, 0, 0));
            List<ThorLightningTrap> traps = arena.find(ThorLightningTrap.class);
            for (ThorLightningTrap trap : traps) {
                if (seen.putIfAbsent(trap, arena.time()) == null && arena.relative(trap.position()).z > 0) {
                    direction[0] = -direction[0]; // the careful player turns around at once
                }
                if (trap.progress(0) >= 1 && struck.add(trap)) {
                    if (arena.relative(trap.position()).z > 0) { // the other player is zapped, and then the circle comes to them
                        shortest[0] = Math.min(shortest[0], arena.time() - seen.get(trap));
                    }
                }
            }
            careful.setPos(careful.position().add(speed * direction[0], 0, 0));
            atOnce[0] = Math.max(atOnce[0], (int) traps.stream().filter(trap -> trap.progress(0) == 1 && arena.relative(trap.position()).z < 0).count());
            if (straight.getHealth() < healthOfStraight[0] - 5) {
                hits[0]++;
            }
            healthOfStraight[0] = straight.getHealth();
        });
        arena.after(130, () -> {
            arena.expect(struck.size() == 8, "Lightning should strike four circles for each Thor, together eight, but struck " + struck.size());
            arena.expect(atOnce[0] == 1, "Lightning should strike one circle at a time, but struck " + atOnce[0]);
            arena.expect(shortest[0] >= 13, "A red circle should be there for 13 ticks before lightning strikes, but one was there for only " + shortest[0]);
            arena.expect(hits[0] >= 2, "Whoever walks straight on should run into the circles, but was only struck " + hits[0] + " times");
            arena.expect(careful.getHealth() == 1000, "Whoever turns around in time should not be struck, but lost " + TestPlayer.lost(careful, 1000) + " health");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whoever stands still gets the red circles right below their feet. Whoever is struck cannot move for one and a half seconds, so the next circle strikes them again,
     * but only with a third of the damage. A shield does not help, and somebody beside the circle is unhurt.
     * WHY: TH-24 (Decision, Setting).
     * HOW: A player walks until a moment before the first circle appears, then stands still with a raised shield; a dummy that is told to jump all the time stands close to them, another
     * one 2.8 blocks beside them. All four circles must lie at the player's feet and strike. From the first strike until 30 ticks after the last one neither player nor dummy may be able to walk or jump.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 300)
    public static void thorLightning_holdsItsVictim(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = puppet(arena, 0, -4);
        TestPlayer player = toughPlayer(arena, "stubborn", -3, 2);
        player.look(180, 0);
        player.hold(Items.SHIELD);
        Husk inside = arena.dummy(0.9, 0, 2, 500);
        Husk beside = arena.dummy(2.8, 0, 2, 500);
        Set<ThorLightningTrap> circles = new HashSet<>();
        int[] zapped = {0};
        List<Float> strikes = new ArrayList<>();
        double[] farthest = {0};
        double[] walked = {0};
        float[] health = {1000};
        arena.after(5, () -> thor.startAttack(LIGHTNING_ATTACK, player));
        arena.everyTick(() -> {
            int tick = arena.time() - 5;
            if (tick <= 9) { // the first circle appears at tick 12 of the attack
                player.setPos(arena.at(-3 + 3 * Math.max(0, tick) / 9.0, 0, 2));
                if (tick == 9) {
                    player.rightClick();
                }
            }
            for (ThorLightningTrap circle : arena.find(ThorLightningTrap.class)) {
                if (circles.add(circle)) {
                    farthest[0] = Math.max(farthest[0], circle.position().subtract(player.position()).horizontalDistance());
                }
            }
            if (player.getHealth() < health[0] - 5) {
                strikes.add(health[0] - player.getHealth());
            }
            health[0] = player.getHealth();
            if (Zapped.holds(player)) {
                zapped[0]++;
                inside.getJumpControl().jump();
                walked[0] = Math.max(walked[0], Math.max(arena.relative(inside.position()).y, player.getAttributeValue(Attributes.MOVEMENT_SPEED)));
                walked[0] = Math.max(walked[0], inside.getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
        });
        arena.after(130, () -> {
            arena.expect(heardHere(arena, player, DRSounds.THOR_LIGHTNING_ATTACK.get()), "The attack should have its own sound");
            arena.expect(circles.size() == 4, "There should be four red circles, but there were " + circles.size());
            arena.expect(farthest[0] < 0.3, "The circles for somebody who stands still should lie at their feet, but one was " + farthest[0] + " blocks away");
            arena.expect(strikes.size() == 4, "Whoever stays where they are should be struck by all four circles, also through a shield, but the strikes were " + strikes);
            arena.expectNear(strikes.get(0), 24, 1, "Damage of the first strike");
            for (float again : strikes.subList(1, 4)) {
                arena.expectNear(again, 8, 1, "Damage of a strike on somebody who still cannot move");
            }
            arena.expectNear(zapped[0], 58 - 27 + 30, 2, "Ticks for which the player cannot move, from the first strike until 1.5 seconds after the last one");
            arena.expect(walked[0] < 0.001, "Whoever is zapped should not be able to walk or jump, but the walking speed or the height of a jump was " + walked[0]);
            arena.expect(beside.getHealth() == 500, "Beside the circle nobody should be hurt");
            arena.succeed();
        });
    }

    /** A kind of ground: what covers it, whether that replaces the floor, and how high its visible top is above the floor. */
    private record Cover(BlockState block, boolean instead, double top) {
    }

    /**
     * WHAT: The red circles lie on top of whatever covers the ground, above all of snow, so everybody can see them. Their lightning strikes there as well.
     * Snow on a step does not stop the shockwave.
     * WHY: TH-24, TH-23 (Decision).
     * HOW: Eight dummies stand on thin, deep and full snow, on powder snow, soul sand, mud, a carpet and in tall grass. Each gets a red circle. No part of
     * it may be lower than the top of the block that one sees there, or much higher, and each dummy must be struck. Then the ground is measured
     * for somebody who comes to one and to two blocks of stone with snow on them: they can climb the first, the second is a wall.
     */
    @GameTest(template = Arena.LARGE, batch = "thorWave", timeoutTicks = 200)
    public static void thorLightning_circlesLieOnTopOfSnow(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        BlockState snow = Blocks.SNOW.defaultBlockState();
        List<Cover> covers = List.of(new Cover(snow, false, 0.125), new Cover(snow.setValue(SnowLayerBlock.LAYERS, 3), false, 0.375),
                new Cover(snow.setValue(SnowLayerBlock.LAYERS, 8), false, 1), new Cover(Blocks.POWDER_SNOW.defaultBlockState(), true, 0),
                new Cover(Blocks.SOUL_SAND.defaultBlockState(), true, 0), new Cover(Blocks.MUD.defaultBlockState(), true, 0),
                new Cover(Blocks.RED_CARPET.defaultBlockState(), false, 0.0625), new Cover(Blocks.GRASS.defaultBlockState(), false, 0));
        ThorEntity thor = puppet(arena, 0, 18);
        List<Husk> dummies = new ArrayList<>();
        for (int i = 0; i < covers.size(); i++) {
            Cover cover = covers.get(i);
            int middleX = -12 + i % 4 * 8;
            int middleZ = -10 + i / 4 * 8;
            for (int x = middleX - 3; x <= middleX + 3; x++) {
                for (int z = middleZ - 3; z <= middleZ + 3; z++) {
                    arena.setBlock(x, -2, z, Blocks.STONE);
                    arena.setBlock(x, -1, z, cover.instead ? cover.block : Blocks.GRASS_BLOCK.defaultBlockState());
                    if (!cover.instead) {
                        arena.setBlock(x, 0, z, cover.block);
                    }
                }
            }
            dummies.add(arena.dummy(middleX, 1.1, middleZ, 500));
        }
        arena.setBlock(14, 0, 10, Blocks.STONE);
        arena.setBlock(14, 1, 10, snow);
        arena.setBlock(16, 0, 10, Blocks.STONE);
        arena.setBlock(16, 1, 10, Blocks.STONE);
        arena.setBlock(16, 2, 10, snow);
        arena.after(20, () -> {
            for (int i = 0; i < covers.size(); i++) {
                Cover cover = covers.get(i);
                ThorLightningTrap circle = ThorLightningTrap.place(thor, dummies.get(i).position(), Vec3.ZERO, 16);
                arena.expect(circle != null, "There should be a red circle on " + cover.block);
                double middle = arena.relative(circle.position()).y;
                for (float height : circle.heights()) {
                    arena.expectNear(middle + height, cover.top, 0.01, "Height of the red circle on " + cover.block);
                }
            }
            Vec3 step = arena.at(14, 0, 10);
            arena.expectNear(GroundSurface.at(arena.level(), step.x, step.z, step.y, 1, 4) - step.y, 1.125, 0.01, "Height of a step with snow on it");
            Vec3 wall = arena.at(16, 0, 10);
            arena.expect(GroundSurface.at(arena.level(), wall.x, wall.z, wall.y, 1, 4) == GroundSurface.WALL, "Two blocks with snow on them should be a wall");
        });
        arena.after(45, () -> {
            for (int i = 0; i < covers.size(); i++) {
                arena.expectNear(500 - dummies.get(i).getHealth(), 24, 2, "Damage of the lightning on " + covers.get(i).block);
            }
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- his hammer

    /**
     * WHAT: Mjölnir hangs on Thor's belt and is only in his hand when he fights with it. When he has thrown it, it is in neither place.
     * WHY: TH-25 (Decision).
     * HOW: Thor makes every attack once. When the blow lands, the hammer must be in his hand for attacks with the hammer, and on his belt for
     * kick, clap and quake. Before and after each attack it must be on his belt. While it flies, he must know that it is gone.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1500)
    public static void thorHammer_hangsOnHisBeltUntilHeNeedsIt(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorAttackState[] attacks = Arrays.stream(ThorAttackState.values()).filter(attack -> attack != ThorAttackState.NONE && attack != ThorAttackState.ARRIVAL).toArray(ThorAttackState[]::new);
        Set<ThorAttackState> withHammer = EnumSet.of(MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT, SHOCKWAVE, LIGHTNING_ATTACK);
        forEachAttack(arena, 150, attack -> {
            ThorEntity thor = puppet(arena, 0, -14);
            Husk target = arena.dummy(0, 0, attack == MJOLNIR_THROW ? 0 : -11.8, 1000);
            arena.after(3, () -> {
                arena.expect(thor.hasMjolnir() && !thor.hasMjolnirInHands(), "Before " + attack + " the hammer should hang on his belt");
                thor.startAttack(attack, target);
            });
            arena.after(3 + attack.getImpactTick() - 1, () -> arena.expect(thor.hasMjolnirInHands() == (withHammer.contains(attack) || attack == MJOLNIR_THROW),
                    "Right before the blow of " + attack + " the hammer is " + (thor.hasMjolnirInHands() ? "in his hand" : "not in his hand")));
            if (attack == MJOLNIR_THROW) {
                arena.after(3 + attack.getImpactTick() + 3, () -> arena.expect(thor.waitsForMjolnir() && !thor.hasMjolnirInHands() && !thor.hasMjolnir(),
                        "Right after the throw he should not have the hammer any more"));
            }
            arena.after(145, () -> arena.expect(thor.hasMjolnir() && !thor.hasMjolnirInHands(), "After " + attack + " the hammer should hang on his belt again"));
        }, attacks);
    }

    /**
     * WHAT: While his hammer is flying, Thor does not use any attack that needs it: he kicks, claps and smashes the ground with his fists.
     * WHY: TH-25 (Decision).
     * HOW: Thor's hammer is thrown and kept from coming back for 15 seconds. All the time a player stands close to him. None of
     * the attacks he starts may need the hammer, and he must start at least three. Being told to use it must not work either.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 700)
    public static void thor_fightsWithoutHammerWhileItFlies(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = thor(arena, 0, -14);
        TestPlayer player = toughPlayer(arena, "close", 0, 0);
        thor.startAttack(MJOLNIR_THROW, player);
        whenThrown(arena, hammer -> {
            int thrown = arena.time();
            List<ThorAttackState> used = new ArrayList<>();
            int[] lastStart = {thor.getAttackStartTime()};
            arena.everyTick(() -> {
                if (arena.time() - thrown < 300) {
                    hammer.setPos(arena.at(15, 4, 15)); // too far away to be caught
                    hammer.setDeltaMovement(Vec3.ZERO);
                    player.setHealth(1000);
                    player.setPos(thor.position().add(arena.relative(thor.position()).x > 0 ? -2.3 : 2.3, 0, 0));
                    if (thor.isAttacking() && thor.getAttackStartTime() != lastStart[0]) {
                        lastStart[0] = thor.getAttackStartTime();
                        used.add(thor.getAttackState());
                    }
                }
            });
            arena.after(290, () -> {
                arena.expect(thor.waitsForMjolnir(), "Test set-up: the hammer should still be gone");
                arena.expect(used.size() >= 3, "Thor should go on fighting without his hammer, but only used " + used);
                arena.expect(used.stream().noneMatch(ThorAttackState::needsMjolnir), "Without his hammer Thor should not use attacks that need it, but used " + used);
                int start = thor.getAttackStartTime();
                thor.startAttack(SHOCKWAVE, player);
                arena.expect(thor.getAttackStartTime() == start && thor.getAttackState() != SHOCKWAVE, "Without his hammer he cannot send a shockwave");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: When Thor has caught his hammer after a throw and the enemy is still far away, he mostly sends a shockwave next.
     * WHY: TH-26 (Decision).
     * HOW: Thor fights a dummy that is always kept far away. Of the first attacks after eight catches at least half must be shockwaves.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFar", timeoutTicks = 5000)
    public static void thor_sendsShockwaveAfterCatchingHisHammer(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = thor(arena, 0, -16);
        Husk target = arena.dummy(0, 0, 14, 1000);
        keepAway(arena, () -> thor, target);
        List<ThorAttackState> next = new ArrayList<>();
        boolean[] was = {false, false}; // without the hammer; waiting for the next attack
        int[] lastStart = {0};
        arena.everyTick(() -> {
            if (was[0] && thor.hasMjolnir()) {
                was[1] = true;
                lastStart[0] = thor.getAttackStartTime();
            }
            was[0] = !thor.hasMjolnir();
            if (was[1] && thor.isAttacking() && thor.getAttackStartTime() != lastStart[0]) {
                was[1] = false;
                next.add(thor.getAttackState());
            }
        });
        arena.when(() -> next.size() >= 8, () -> {
            long waves = next.stream().filter(attack -> attack == SHOCKWAVE).count();
            arena.expect(waves >= 4, "After catching his hammer Thor should mostly send a shockwave, but he did " + next);
            arena.succeed();
        });
        arena.after(4900, () -> arena.expect(false, "Thor should have caught his hammer eight times by now, but only did " + next.size() + " times"));
    }

    /**
     * WHAT: Thor's thrown hammer hits far targets and comes back to him, and he can throw it again and again.
     * WHY: TH-11 (Guide, Changes).
     * HOW: Thor fights a dummy that is moved to the other side of the arena whenever he gets close. He must throw at least
     * three times, there must never be two hammers in the air, and the throws must hurt the dummy.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFar", timeoutTicks = 3100)
    public static void thorHammer_returnsAndIsThrownAgain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        ThorEntity thor = thor(arena, 0, -16);
        Husk target = arena.dummy(0, 0, 14, 1000);
        Set<ThrownMjolnir> hammers = new HashSet<>();
        int[] hits = {0};
        arena.everyTick(() -> {
            hammers.addAll(arena.find(ThrownMjolnir.class));
            long flying = hammers.stream().filter(hammer -> !hammer.isRemoved()).count();
            arena.expect(flying <= 1, "Thor has only one hammer, but " + flying + " are flying");
            if (flying == 1 && target.getHealth() < 1000) {
                hits[0]++;
            }
        });
        keepAway(arena, () -> thor, target);
        arena.when(() -> hammers.size() >= 3 && hammers.stream().allMatch(Entity::isRemoved), () -> {
            arena.expect(hits[0] >= 1, "None of " + hammers.size() + " hammer throws hurt the target");
            arena.succeed();
        });
        arena.after(3000, () -> arena.expect(false, "In 150 seconds against a far target Thor threw his hammer only " + hammers.size() + " times"));
    }

    /**
     * WHAT: Thor is left-handed: his hammer comes back in a curve on his left side, right into his left hand.
     * WHY: TH-28 (Decision).
     * HOW: One Thor looks south and one north, and each throws his hammer at a dummy 28 blocks in front of him. On its whole way back it must
     * stay on Thor's left, swing out clearly farther than his hand, and end within a third of a block of the place where his model has the left hand.
     * He must hold his hammer before the flying one is gone, or there would be none on the screen for a moment.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFar", timeoutTicks = 300)
    public static void thorHammer_comesBackIntoHisLeftHand(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] caught = {0};
        for (int way : new int[]{1, -1}) {
            ThorEntity thor = puppet(arena, 10 * way, -14 * way);
            Husk target = arena.dummy(10 * way, 0, 14 * way, 1000);
            List<Vec3> places = new ArrayList<>(); // seen by Thor: to his left, up, ahead
            boolean[] done = {false};
            arena.after(5, () -> thor.startAttack(MJOLNIR_THROW, target));
            arena.everyTick(() -> {
                for (ThrownMjolnir hammer : arena.find(ThrownMjolnir.class)) {
                    if (hammer.getOwner() == thor && hammer.isReturning()) {
                        Vec3 forward = Vec3.directionFromRotation(0, thor.yBodyRot);
                        Vec3 from = hammer.position().subtract(thor.position());
                        places.add(new Vec3(from.dot(new Vec3(forward.z, 0, -forward.x)), from.y, from.dot(forward)));
                    }
                }
                if (!done[0] && !places.isEmpty() && thor.hasMjolnir()) {
                    done[0] = true;
                    arena.expect(thor.hasMjolnirInHands() && arena.find(ThrownMjolnir.class).stream().anyMatch(hammer -> hammer.getOwner() == thor), "Thor should hold his hammer before the flying one is gone");
                    caught[0]++;
                    double farthest = places.stream().mapToDouble(place -> place.x).max().orElse(0);
                    double least = places.stream().mapToDouble(place -> place.x).min().orElse(0);
                    Vec3 last = places.get(places.size() - 1);
                    arena.expect(least > -0.5, "The hammer should not come from Thor's right, but was " + -least + " blocks to his right");
                    arena.expect(farthest > 1.5, "The hammer should swing out to Thor's left, but only by " + farthest + " blocks");
                    arena.expect(last.distanceTo(new Vec3(0.9, 1.25, 0.3)) < 0.34, "The hammer should end in Thor's left hand, but was last seen (left, up, ahead) at " + last);
                }
            });
        }
        arena.when(() -> caught[0] == 2, arena::succeed);
    }

    /**
     * WHAT: Thor's hammer does not bounce off like a player's: at a wall as well it turns back to him at once.
     * WHY: MJ-31 (Decision), TH-11 (Guide).
     * HOW: Thor throws at a dummy that stands far behind a wall of bedrock. The hammer must hit the wall, never begin to bounce, and be back with him.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 300)
    public static void thorHammer_doesNotBounceOff(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x = -6; x <= 6; x++) {
            for (int y = 0; y < 8; y++) {
                arena.setBlock(x, y, 4, Blocks.BEDROCK);
            }
        }
        ThorEntity thor = puppet(arena, 0, -10);
        Husk target = arena.dummy(0, 0, 13, 1000); // out of reach of the strike at the wall
        boolean[] hit = {false};
        arena.after(5, () -> thor.startAttack(MJOLNIR_THROW, target));
        arena.everyTick(() -> arena.find(ThrownMjolnir.class).forEach(hammer -> {
            hit[0] |= hammer.hasHit();
            arena.expect(hammer.bounce().path() == null, "Thor's hammer should not bounce off");
        }));
        arena.when(() -> hit[0] && thor.hasMjolnir(), () -> {
            arena.expect(target.getHealth() == 1000, "Set-up: the wall should have stopped the hammer, but the dummy lost " + TestPlayer.lost(target, 1000));
            arena.succeed();
        });
    }

    /**
     * WHAT: Nobody can take Thor's hammer: not by touching it, not by calling it, not even in creative mode.
     * WHY: TH-11 (Changes).
     * HOW: Thor throws at a dummy. Two thieves with empty hands, one in survival and one in creative mode, are put onto the
     * hammer in every moment of its flight and keep calling it. It must return to Thor and neither may have it.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 500)
    public static void thorHammer_cannotBeTaken(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer survival = toughPlayer(arena, "thief", 8, -10);
        TestPlayer creative = toughPlayer(arena, "creativethief", -8, -10);
        creative.setGameMode(GameType.CREATIVE);
        ThorEntity thor = puppet(arena, 0, -14);
        thor.startAttack(MJOLNIR_THROW, arena.dummy(0, 0, 0, 1000));
        int[] touched = {0};
        whenThrown(arena, hammer -> {
            arena.everyTick(() -> {
                if (!hammer.isRemoved()) {
                    touched[0]++;
                    for (TestPlayer thief : List.of(survival, creative)) {
                        thief.setPos(hammer.position());
                        thief.rightClickWithEmptyHand();
                    }
                }
            });
            arena.when(hammer::isRemoved, () -> arena.after(10, () -> {
                ItemStack loot = new ItemStack(DRItems.MJOLNIR.get());
                arena.expect(touched[0] >= 5, "Test set-up: the thieves should have had some time to grab the hammer");
                arena.expect(survival.isAlive(), "Test set-up: the thief should survive");
                arena.expect(!survival.getInventory().contains(loot), "A survival player could take Thor's hammer");
                arena.expect(!creative.getInventory().contains(loot), "A creative player could take Thor's hammer");
                arena.expect(arena.itemsOnGround(DRItems.MJOLNIR.get()) == 0, "Thor's hammer should not drop as an item");
                thor.startAttack(MJOLNIR_THROW, survival);
                whenThrown(arena, again -> arena.succeed());
            }));
        });
    }

    /**
     * WHAT: Nobody gets Thor's hammer either when he is beaten while it is flying.
     * WHY: TH-11 ("nobody can take it").
     * HOW: Thor throws at a dummy and is struck down by a player at once. Until he has left, the player is put onto the hammer wherever
     * it is and keeps calling it. Afterwards he must not have it, and it must not lie around as an item.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 500)
    public static void thorHammer_cannotBeTakenAfterHisDeath(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = toughPlayer(arena, "heir", 3, -14);
        player.hold(Items.DIAMOND_SWORD);
        ThorEntity thor = puppet(arena, 0, -14);
        thor.startAttack(MJOLNIR_THROW, arena.dummy(0, 0, 12, 1000));
        whenThrown(arena, hammer -> {
            thor.setHealth(1);
            player.leftClick(thor);
            arena.expect(thor.isDeadOrDying() && !hammer.isRemoved(), "Test set-up: Thor should be dead while his hammer is flying");
            player.getInventory().clearContent();
            arena.everyTick(() -> {
                if (!hammer.isRemoved()) {
                    player.setPos(hammer.position());
                    player.rightClickWithEmptyHand();
                }
            });
            arena.after(280, () -> {
                arena.expect(!player.getInventory().contains(new ItemStack(DRItems.MJOLNIR.get())), "The player got the beaten Thor's hammer");
                arena.expect(arena.itemsOnGround(DRItems.MJOLNIR.get()) == 0, "The beaten Thor's hammer should not drop as an item");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: Thor's hammer smashes blocks on its way back, but not when the game rule mobGriefing is off.
     * WHY: TH-12 (Changes).
     * HOW: Thor throws at a dummy. As soon as the hammer has passed the middle of the arena, a wall of earth is put up
     * behind it. With mobGriefing the wall must have a hole afterwards; without, it must be whole, and the hammer must
     * still get back to Thor. At last he throws at that whole wall: the hammer must stop in front of it and come back.
     */
    @GameTest(template = Arena.LARGE, batch = "thorGriefing", timeoutTicks = 900)
    public static void thorHammer_respectsMobGriefing(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        throwThroughWall(arena, true, holes -> {
            arena.expect(holes > 0, "With mobGriefing the returning hammer should smash the wall");
            throwThroughWall(arena, false, holesWithout -> {
                arena.expect(holesWithout == 0, "Without mobGriefing the wall should stay whole, but " + holesWithout + " blocks are missing");
                arena.find(ThorEntity.class).forEach(Entity::discard);
                arena.find(Husk.class).forEach(Entity::discard);
                puppet(arena, 0, -14).startAttack(MJOLNIR_THROW, arena.dummy(0, 0, 12, 1000));
                double[] furthest = {-100.0D};
                whenThrown(arena, hammer -> {
                    arena.everyTick(() -> furthest[0] = Math.max(furthest[0], arena.relative(hammer.position()).z));
                    arena.when(hammer::isRemoved, () -> {
                        arena.expect(furthest[0] > -1.0D && furthest[0] < -0.5D, "Without mobGriefing the hammer should stop at the wall (z = -0.5), but got to z = " + furthest[0]);
                        arena.expect(holes(arena) == 0, "Without mobGriefing the hammer should not harm the wall it hits, but " + holes(arena) + " blocks are missing");
                        arena.succeed();
                    });
                });
            });
        });
    }

    /** Lets Thor throw his hammer, puts a wall into its way back and reports how many blocks of the wall are gone in the end. */
    private static void throwThroughWall(Arena arena, boolean mobGriefing, Consumer<Integer> result) {
        arena.level().getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(mobGriefing, arena.level().getServer());
        arena.find(ThorEntity.class).forEach(Entity::discard);
        arena.find(Husk.class).forEach(Entity::discard);
        wall(arena, Blocks.AIR);
        puppet(arena, 0, -14).startAttack(MJOLNIR_THROW, arena.dummy(0, 0, 12, 1000));
        whenThrown(arena, hammer -> arena.when(() -> arena.relative(hammer.position()).z > 2, () -> {
            wall(arena, Blocks.DIRT);
            int thrown = arena.time();
            arena.when(hammer::isRemoved, () -> {
                int ticks = arena.time() - thrown;
                arena.expect(ticks < 300, "The hammer should be back with Thor after a few seconds, but it took " + ticks + " ticks");
                result.accept(holes(arena));
            });
        }));
    }

    private static void wall(Arena arena, Block block) {
        for (int x = -8; x <= 8; x++) {
            for (int y = 0; y < 6; y++) {
                arena.setBlock(x, y, 0, block);
            }
        }
    }

    private static int holes(Arena arena) {
        int holes = 0;
        for (int x = -8; x <= 8; x++) {
            for (int y = 0; y < 6; y++) {
                holes += arena.level().getBlockState(arena.block(x, y, 0)).is(Blocks.DIRT) ? 0 : 1;
            }
        }
        return holes;
    }

    /** Runs {@code action} with Thor's hammer as soon as he has thrown it. */
    private static void whenThrown(Arena arena, Consumer<ThrownMjolnir> action) {
        arena.when(() -> !arena.find(ThrownMjolnir.class).isEmpty(), () -> action.accept(arena.find(ThrownMjolnir.class).get(0)));
    }

    // ---------------------------------------------------------------- whom he fights

    /**
     * WHAT: Thor does not lose interest in a living player he fights, also when he cannot see the player for a long time.
     * WHY: TH-13 (Guide: "relentless").
     * HOW: When Thor has seen the player, two long walls are put up between them. The only way leads around the east end of the first
     * wall and the west end of the second one, about 45 blocks in all. Ordinary monsters forget a player they have not seen for
     * three seconds; Thor needs about ten seconds until he can see this one again. He must come around both walls and hit the player,
     * from close by or from afar.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1100)
    public static void thor_followsPlayerOutOfSight(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        // Three lanes from west to east, each three blocks wide: Thor's (z = -5), an empty one (z = -1) and the player's (z = 3).
        for (int x = -8; x <= 8; x++) {
            bedrock(arena, x, -7);
            bedrock(arena, x, 5);
        }
        for (int z = -7; z <= 5; z++) {
            bedrock(arena, -9, z);
            bedrock(arena, 9, z);
        }
        ThorEntity thor = thor(arena, -4, -5);
        TestPlayer player = toughPlayer(arena, "hiding", 6, 3);
        arena.everyTick(() -> player.setPos(arena.at(6, 0, 3))); // his shockwaves go through walls and would push the player around
        arena.when(() -> thor.getTarget() == player, () -> {
            for (int x = -8; x <= 8; x++) {
                if (x < 5) {
                    bedrock(arena, x, -3);
                }
                if (x > -5) {
                    bedrock(arena, x, 1);
                }
            }
            // In the player's lane he is around both walls. He may fight from there with his hammer and his shockwave: he does not have to come close.
            arena.when(() -> arena.relative(thor.position()).z > 1 && thor.canSeeTarget(player), () -> {
                player.setHealth(1000);
                arena.when(() -> player.getHealth() < 1000, arena::succeed);
            });
        });
        arena.after(1000, () -> arena.expect(false, "Thor should find the hidden player within 50 seconds, but he is at " + arena.relative(thor.position())));
    }

    /** A piece of wall, five blocks high, that not even Thor's hammer can break. */
    private static void bedrock(Arena arena, int x, int z) {
        for (int y = 0; y < 5; y++) {
            arena.setBlock(x, y, z, Blocks.BEDROCK);
        }
    }

    /**
     * WHAT: Thor leaves creative players and spectators alone from the start.
     * WHY: TH-14 (Minecraft).
     * HOW: Both stand 5 blocks from him for ten seconds; none of his attack sounds may be heard. When the creative player
     * changes to survival, he must attack.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 600)
    public static void thor_ignoresCreativePlayersAndSpectators(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer creative = toughPlayer(arena, "creative", 3, 2);
        TestPlayer spectator = toughPlayer(arena, "spectator", -3, 2);
        creative.setGameMode(GameType.CREATIVE);
        spectator.setGameMode(GameType.SPECTATOR);
        thor(arena, 0, -2);
        arena.after(200, () -> {
            for (SoundEvent sound : attackSounds()) {
                arena.expect(!heardHere(arena, creative, sound), "Thor should not attack creative players or spectators, but this was heard: " + sound.getLocation().getPath());
            }
            creative.setGameMode(GameType.SURVIVAL);
            arena.when(() -> creative.getHealth() < 1000, arena::succeed);
        });
    }

    /**
     * WHAT: Thor lets go of a player who has died and turns to the next enemy.
     * WHY: TH-14 (Minecraft).
     * HOW: When Thor has hurt the player, the player is killed. After that Thor must not attack for ten seconds, and then
     * he must attack a monster that appears (details at {@link #losesInterest}).
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1200)
    public static void thor_leavesDeadPlayerAlone(GameTestHelper helper) {
        losesInterest(helper, "dies", player -> player.hurt(DamageSource.OUT_OF_WORLD, 100000));
    }

    /**
     * WHAT: Thor lets go of a player who became a spectator and turns to the next enemy.
     * WHY: TH-14 (Minecraft).
     * HOW: When Thor has hurt the player, the player becomes a spectator. After that Thor must not attack for ten seconds, and then
     * he must attack a monster that appears (details at {@link #losesInterest}).
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1200)
    public static void thor_leavesNewSpectatorAlone(GameTestHelper helper) {
        losesInterest(helper, "becomes a spectator", player -> player.setGameMode(GameType.SPECTATOR));
    }

    /**
     * WHAT: Thor lets go of a player who changed to creative mode and turns to the next enemy.
     * WHY: TH-14 (Minecraft).
     * HOW: When Thor has hurt the player, the player changes to creative mode. After that Thor must not attack for ten seconds, and then
     * he must attack a monster that appears (details at {@link #losesInterest}).
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1200)
    public static void thor_leavesNewCreativePlayerAlone(GameTestHelper helper) {
        losesInterest(helper, "changes to creative mode", player -> player.setGameMode(GameType.CREATIVE));
    }

    /**
     * WHAT: Thor lets go of a player who left through a portal and turns to the next enemy.
     * WHY: TH-14 (Decision).
     * HOW: When Thor has hurt the player, the player goes to the Nether. After that Thor must not attack for ten seconds, and then
     * he must attack a monster that appears (details at {@link #losesInterest}).
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 1200)
    public static void thor_leavesPlayerInOtherDimensionAlone(GameTestHelper helper) {
        losesInterest(helper, "leaves for the Nether", player -> {
            player.setNoGravity(true);
            player.travelTo(player.getServer().getLevel(Level.NETHER), player.position());
        });
    }

    /**
     * Thor fights a player until the player was hurt. Then the player leaves the fight in the given way. Whatever Thor has already
     * started may still end in the next five and a half seconds (his lightning attack is that long).
     * After that the player is always right next to Thor (whoever is in the Nether by now, at the same place there). A Thor who cannot let go
     * would go on fighting him, but for ten seconds none of his attacks may be heard; a creative player who floats above him listens.
     * Then a monster appears far away from the player. Within 20 seconds Thor must have hurt it: he did not just fall asleep.
     */
    private static void losesInterest(GameTestHelper helper, String how, Consumer<TestPlayer> leave) {
        Arena arena = Arena.of(helper);
        TestPlayer player = toughPlayer(arena, "leaver", 0, -10);
        ThorEntity thor = thor(arena, 0, -15);
        TestPlayer listener = arena.player("listener", 0, 5, -15);
        listener.setGameMode(GameType.CREATIVE);
        listener.setNoGravity(true);
        arena.everyTick(() -> listener.setPos(thor.position().add(0, 5, 0)));
        boolean[] beside = {false};
        arena.everyTick(() -> {
            if (beside[0]) {
                player.setPos(thor.position().add(arena.relative(thor.position()).x > 0 ? -2.5 : 2.5, 0, 0));
            }
        });
        arena.when(() -> player.getHealth() < 1000, () -> {
            leave.accept(player);
            arena.after(110, () -> {
                beside[0] = true;
                listener.clearMailbox();
            });
            arena.after(110 + 200, () -> {
                for (SoundEvent sound : attackSounds()) {
                    arena.expect(!heardHere(arena, listener, sound), "When a player " + how + ", Thor should leave him alone, but this was heard: " + sound.getLocation().getPath());
                }
                beside[0] = false;
                double side = arena.relative(thor.position()).z > 0 ? 1 : -1;
                player.setPos(arena.at(-17, 0, side * 17));
                Husk next = arena.dummy(17, 0, side * -17, 1000);
                arena.when(() -> next.getHealth() < 1000, arena::succeed);
                arena.after(400, () -> arena.expect(false, "When a player " + how + ", Thor should turn to the next enemy, but he did not touch it for 20 seconds and is at " + arena.relative(thor.position())));
            });
        });
        arena.after(400, () -> arena.expect(player.getHealth() < 1000 || player.isDeadOrDying(), "Test set-up: Thor should have fought the player"));
    }

    /** The sounds of his attacks. */
    private static List<SoundEvent> attackSounds() {
        return List.of(DRSounds.THOR_MELEE_ATTACK.get(), DRSounds.THOR_LEG_ATTACK.get(), DRSounds.THOR_CLAP_ATTACK.get(), DRSounds.THOR_GROUND_ATTACK.get(), DRSounds.THOR_MJOLNIR_THROW_ATTACK.get(), DRSounds.THOR_LIGHTNING_ATTACK.get(), DRSounds.THOR_SHOCKWAVE_ATTACK.get(), DRSounds.MJOLNIR_IMPACT.get());
    }

    // ---------------------------------------------------------------- nature and end

    /**
     * WHAT: Neither fire (lava) nor lightning hurts the God of Thunder.
     * WHY: TH-17 (Guide).
     * HOW: One Thor and one husk stand in a small lava pool each, another pair is struck by lightning. Only the husks may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 200)
    public static void thor_isNotHurtByFireOrLightning(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        for (int x : new int[]{-12, -4}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    arena.setBlock(x + dx, -1, dz, Blocks.LAVA);
                }
            }
        }
        ThorEntity inLava = puppet(arena, -12, 0);
        Husk huskInLava = arena.dummy(-4, 0, 0, 500);
        ThorEntity struck = puppet(arena, 6, 0);
        Husk huskStruck = arena.dummy(14, 0, 0, 500);
        arena.after(20, () -> {
            for (LivingEntity victim : List.of(struck, huskStruck)) {
                var bolt = EntityType.LIGHTNING_BOLT.create(arena.level());
                bolt.moveTo(victim.position());
                arena.add(bolt);
            }
        });
        arena.after(100, () -> {
            arena.expect(huskInLava.getHealth() < 500 && huskStruck.getHealth() < 500, "Test set-up: lava and lightning should hurt the husks");
            arena.expect(inLava.isInLava(), "Test set-up: Thor should stand in the lava");
            arena.expect(inLava.getHealth() == inLava.getMaxHealth(), "Fire and lava should not hurt Thor, but he lost " + TestPlayer.lost(inLava, inLava.getMaxHealth()) + " health");
            arena.expect(struck.getHealth() == struck.getMaxHealth(), "Lightning should not hurt Thor, but he lost " + TestPlayer.lost(struck, struck.getMaxHealth()) + " health");
            arena.succeed();
        });
    }

    /**
     * WHAT: Killed by a player, Thor drops Perfect Asgardian Steel Ingots and gives 2000 experience.
     * WHY: TH-15 (Guide, Setting).
     * HOW: A player gives a dying Thor the last blow and picks up everything that lies around. Then the player must own at
     * least two ingots ("ingots") and have exactly 2000 experience points.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 500)
    public static void thorDeath_dropsSteelAndExperience(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        collectReward(arena, lastBlow(arena));
    }

    /**
     * WHAT: The reward is the same when a thrown Mjölnir deals the last blow.
     * WHY: TH-15 (Guide, Setting).
     * HOW: A player throws Mjölnir at a dying Thor from 8 blocks away. After that everything is as in the test before.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight", timeoutTicks = 500)
    public static void thorDeath_byThrownMjolnirGivesSameReward(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = toughPlayer(arena, "thrower", 0, -8);
        ThorEntity thor = puppet(arena, 0, 0);
        thor.setHealth(1);
        player.hold(DRItems.MJOLNIR.get());
        player.face(thor.getEyePosition());
        player.holdRightClickFor(20, () -> arena.after(20, () -> {
            arena.expect(thor.isDeadOrDying(), "Test set-up: the thrown hammer should kill Thor");
            collectReward(arena, player);
        }));
    }

    /** Waits until Thor has left, then the player walks over everything that was dropped and must own the promised reward. */
    private static void collectReward(Arena arena, TestPlayer player) {
        arena.after(ThorDefeat.LEAVES + 10, () -> arena.everyTick(() -> arena.find(ExperienceOrb.class).stream().findFirst().ifPresent(orb -> player.setPos(orb.position()))));
        arena.after(ThorDefeat.LEAVES + 15, () -> arena.when(() -> arena.find(ExperienceOrb.class).isEmpty(), () -> {
            int ingots = arena.itemsOnGround(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get()) + player.getInventory().countItem(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get());
            arena.expect(ingots >= 2, "Thor should drop Perfect Asgardian Steel Ingots, but there are " + ingots);
            arena.expectNear(player.totalExperience, 2000, 0, "Experience for killing Thor");
            arena.succeed();
        }));
    }

    /**
     * WHAT: Beating Thor grants the advancement "God-Killer".
     * WHY: TH-21 (Text).
     * HOW: The player must not have it before the last blow, and have it right after.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFight")
    public static void thorDeath_grantsGodKiller(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Advancement godKiller = arena.level().getServer().getAdvancements().getAdvancement(new ResourceLocation("divinerelics", "god_killer"));
        arena.expect(godKiller != null && godKiller.getDisplay().getTitle().getString().equals("God-Killer"), "There should be an advancement called God-Killer");
        TestPlayer bystander = arena.player("bystander", 10, 0, 0);
        TestPlayer player = lastBlow(arena);
        arena.expect(!player.getAdvancements().getOrStartProgress(godKiller).isDone(), "The player should not have God-Killer before Thor is dead");
        arena.after(10, () -> {
            arena.expect(player.getAdvancements().getOrStartProgress(godKiller).isDone(), "The player who beat Thor should get God-Killer");
            arena.expect(!bystander.getAdvancements().getOrStartProgress(godKiller).isDone(), "Somebody who only watched should not get God-Killer");
            arena.succeed();
        });
    }

    /** A player who strikes down a nearly dead Thor three ticks from now. */
    private static TestPlayer lastBlow(Arena arena) {
        TestPlayer player = toughPlayer(arena, "godkiller", 0, 0);
        player.hold(Items.DIAMOND_SWORD);
        ThorEntity thor = puppet(arena, 0, 2);
        thor.setHealth(1);
        arena.after(3, () -> {
            player.leftClick(thor);
            arena.expect(thor.isDeadOrDying(), "Test set-up: the last blow should kill Thor");
        });
        return player;
    }

    /**
     * WHAT: Thor survives being unloaded in the middle of a fight, even while his hammer is flying: he keeps his wounds, gets
     * the hammer back and throws it again.
     * WHY: TH-18 (Changes).
     * HOW: Thor has 300 of 600 health and fights a dummy that is always kept far away. While his hammer is in the air, both are saved, removed and
     * loaded again. Then his health must be the same, the hammer must return, and he must throw again.
     */
    @GameTest(template = Arena.LARGE, batch = "thorFar", timeoutTicks = 2600)
    public static void thor_keepsWoundsAndHammerAfterReload(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        String[] waitingFor = {"his first hammer throw"};
        arena.after(2550, () -> arena.expect(false, "Thor's fight got stuck while waiting for " + waitingFor[0]));
        ThorEntity[] thor = {thor(arena, 0, -16)};
        thor[0].setHealth(300);
        Husk target = arena.dummy(0, 0, 14, 1000);
        keepAway(arena, () -> thor[0], target);
        whenThrown(arena, flying -> arena.when(() -> flying.distanceTo(thor[0]) > 6, () -> {
            thor[0] = ThorSummoningTests.reload(arena, thor[0]);
            ThrownMjolnir hammer = ThorSummoningTests.reload(arena, flying);
            int reloaded = arena.time();
            waitingFor[0] = "the hammer to return after the reload";
            arena.after(2, () -> {
                arena.expectNear(thor[0].getHealth(), 300, 0.01, "Thor's health after the reload");
                arena.expect(arena.find(ThorEntity.class).size() == 1, "There should still be exactly one Thor");
            });
            arena.when(hammer::isRemoved, () -> {
                int ticks = arena.time() - reloaded;
                arena.expect(ticks < 300, "The hammer should return to Thor within 15 seconds after the reload, but it took " + ticks + " ticks");
                arena.expect(arena.itemsOnGround(DRItems.MJOLNIR.get()) == 0, "The hammer should not drop as an item");
                waitingFor[0] = "him to throw again after the reload";
                whenThrown(arena, again -> arena.succeed());
            });
        }));
    }

    /** From now on moves the target to the other side of the arena whenever Thor gets close, so he has reason to throw. */
    private static void keepAway(Arena arena, Supplier<ThorEntity> thor, Husk target) {
        arena.everyTick(() -> {
            target.setHealth(1000);
            if (thor.get().distanceTo(target) < 12) {
                Vec3 away = arena.at(0, 0, arena.relative(thor.get().position()).z > 0 ? -14 : 14);
                target.teleportTo(away.x, away.y, away.z);
            }
        });
    }

    // ---------------------------------------------------------------- calm after the storm

    @AfterBatch(batch = "thorFight")
    public static void calmAfterFight(ServerLevel level) {
        ThorSummoningTests.calm(level);
    }

    /** His shockwaves would dig so many holes into the edges of the arena in these long fights that he could fall into them. */
    @BeforeBatch(batch = "thorFar")
    public static void keepArenaWhole(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
    }

    @AfterBatch(batch = "thorFar")
    public static void calmAfterFarFights(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
        ThorSummoningTests.calm(level);
    }

    @AfterBatch(batch = "thorWave")
    public static void calmAfterWave(ServerLevel level) {
        ThorSummoningTests.calm(level);
    }

    @AfterBatch(batch = "thorGriefing")
    public static void calmAfterGriefing(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
        ThorSummoningTests.calm(level);
    }

    // ---------------------------------------------------------------- helpers

    /** Thor as he is after his arrival (until then he sleeps: "NoAi"), fighting everybody he sees. */
    private static ThorEntity thor(Arena arena, double x, double z) {
        ThorEntity thor = arena.spawn(DREntityTypes.THOR.get(), x, 0, z);
        thor.setSummoningComplete(true);
        thor.setNoAi(false);
        return thor;
    }

    /** A Thor who does nothing by himself; the test starts his attacks. */
    private static ThorEntity puppet(Arena arena, double x, double z) {
        ThorEntity thor = arena.passive(DREntityTypes.THOR.get(), x, 0, z);
        thor.setSummoningComplete(true);
        thor.setNoAi(false);
        return thor;
    }

    private static TestPlayer toughPlayer(Arena arena, String name, double x, double z) {
        TestPlayer player = arena.player(name, x, 0, z);
        ThorSummoningTests.tough(player);
        return player;
    }

    /** Runs a round for every attack, one after the other. Each round gets an arena without the Thors and dummies of the last one. */
    private static void forEachAttack(Arena arena, int ticksPerRound, Consumer<ThorAttackState> round, ThorAttackState... attacks) {
        for (int i = 0; i < attacks.length; i++) {
            ThorAttackState attack = attacks[i];
            arena.after(1 + i * ticksPerRound, () -> {
                arena.find(ThorEntity.class).forEach(Entity::discard);
                arena.find(Husk.class).forEach(Entity::discard);
                arena.find(Cow.class).forEach(Entity::discard);
                round.accept(attack);
            });
        }
        arena.after(1 + attacks.length * ticksPerRound, arena::succeed);
    }

    /** Whether the player heard this sound from somewhere in this arena (neighbours fight, too). */
    private static boolean heardHere(Arena arena, TestPlayer player, SoundEvent sound) {
        return player.packets(ClientboundSoundPacket.class).stream().anyMatch(packet -> packet.getSound() == sound && arena.bounds().contains(packet.getX(), packet.getY(), packet.getZ()))
                || player.packets(ClientboundSoundEntityPacket.class).stream().anyMatch(packet -> packet.getSound() == sound
                && arena.level().getEntity(packet.getId()) != null && arena.bounds().contains(arena.level().getEntity(packet.getId()).position()));
    }

    /** One Thor and one player in front of him, for one attack. The player is thrown south (+z), where there is room. */
    private static final class Duel {
        /** Ticks from now until the blow lands: the attack starts after 30 ticks and hits when its animation does. */
        final int impact;
        final TestPlayer player;
        private final Vec3 start;
        private Vec3 last;
        /** The highest horizontal speed of the player, in blocks per tick. */
        double topSpeed;
        private float lost;

        /** @param raiseBefore how many ticks before the blow the player raises the shield */
        Duel(Arena arena, String name, double x, ThorAttackState attack, Item shield, int raiseBefore) {
            this.impact = 30 + attack.getImpactTick();
            this.player = toughPlayer(arena, name, x, -13.8);
            this.player.look(180, 0); // north, towards Thor
            this.player.hold(shield);
            this.start = this.last = this.player.position();
            ThorEntity thor = puppet(arena, x, -16);
            arena.after(30, () -> thor.startAttack(attack, this.player));
            if (raiseBefore > 0) {
                arena.after(this.impact - raiseBefore, this.player::rightClick);
            }
            arena.everyTick(() -> {
                if (!this.player.isRemoved()) {
                    this.topSpeed = Math.max(this.topSpeed, this.player.position().subtract(this.last).horizontalDistance());
                    this.last = this.player.position();
                    this.lost = Math.max(this.lost, TestPlayer.lost(this.player, 1000));
                }
            });
        }

        /** Health lost to the blow. (The player's hunger bar is full, so health comes back slowly.) */
        float lost() {
            return this.lost;
        }

        double thrown() {
            return this.player.position().subtract(this.start).horizontalDistance();
        }

        boolean onCooldown() {
            return this.player.getCooldowns().isOnCooldown(this.player.getItemInHand(InteractionHand.MAIN_HAND).getItem());
        }

        void end() {
            this.player.leave();
        }
    }
}
