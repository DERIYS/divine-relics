package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.packets.MotosignirStrikeS2CPacket;
import com.deriys.divinerelics.core.networking.packets.MotosignirStunS2CPacket;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Motosignir, the tuning fork: its sound wave hurts, stuns and pushes away everything alive within 10 blocks, but not its user.
 * <p>
 * The user always stands in the middle of the arena and right-clicks once. Distances are measured from there. The fork is struck 5 ticks after the click, and its
 * wave needs 9 more to get to the edge.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MotosignirTests {
    private static final String BATCH = "motosignir";
    /** So many ticks after the click the fork is struck, and a moment later the wave has been everywhere. */
    private static final int STRIKES = 5;
    private static final int OVER = 16;

    /**
     * WHAT: The wave hurts and stuns (slowness, weakness, nausea) everything alive within 10 blocks: monsters, animals and
     * other players, in every direction, also in the air and behind the user. Nobody further away notices anything.
     * WHY: MO-1 (Guide, Setting).
     * HOW: Creatures at 2 to 9 blocks around the user, and three more 11 blocks to the east, north and above. The first group
     * must lose health and have all three effects, the second group neither.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_hurtsAndStunsEverythingWithin10Blocks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        List<LivingEntity> near = new ArrayList<>();
        near.add(arena.dummy(0, 0, 2, 100));
        near.add(arena.dummy(5, 0, 0, 100));
        near.add(arena.dummy(-9, 0, 0, 100));
        near.add(arena.dummy(-4, 0, -4, 100));
        near.add(floating(arena.dummy(3, 6, -3, 100)));
        Cow cow = arena.passive(EntityType.COW, 0, 0, -8);
        near.add(cow);
        near.add(arena.player("other", 4, 0, 4));
        near.forEach(entity -> { // the dead are not stunned
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            entity.setHealth(100);
        });
        List<LivingEntity> far = new ArrayList<>();
        far.add(arena.dummy(11, 0, 0, 100));
        far.add(arena.dummy(0, 0, -11, 100));
        far.add(floating(arena.dummy(0, 11, 0, 100)));
        List<Vec3> places = new ArrayList<>();
        near.forEach(entity -> places.add(arena.relative(entity.position())));
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, user::rightClick);
        arena.after(5 + OVER, () -> {
            for (int i = 0; i < near.size(); i++) {
                LivingEntity entity = near.get(i);
                String what = entity.getName().getString() + " at " + places.get(i) + " (" + String.format(java.util.Locale.ROOT, "%.1f", places.get(i).length()) + " blocks away) ";
                arena.expect(entity.getHealth() < entity.getMaxHealth(), what + "should be hurt");
                arena.expect(stunEffects(entity) == 3, what + "should have slowness, weakness and nausea, but has " + entity.getActiveEffects());
            }
            far.forEach(entity -> expectUntouched(arena, entity));
            arena.succeed();
        });
    }

    /**
     * WHAT: "Within a 10 block radius" also counts diagonally: whoever stands further away than 10 blocks is safe there too.
     * WHY: MO-1 (Guide). "Within a 10-block radius".
     * HOW: A dummy and a player stand 8 blocks east or west and 8 blocks south, which is 11.3 blocks away. Neither may be hurt or
     * stunned; a dummy in the same direction, but only 8.5 blocks away, must be.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_reaches10BlocksDiagonallyToo(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        Husk near = arena.dummy(6, 0, 6, 100);
        Husk far = arena.dummy(8, 0, 8, 100);
        TestPlayer spectator = arena.player("spectator", -8, 0, 8);
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, user::rightClick);
        arena.after(5 + OVER, () -> {
            arena.expect(near.getHealth() < 100, "Set-up: the dummy 8.5 blocks away should be hurt");
            expectUntouched(arena, far);
            expectUntouched(arena, spectator);
            arena.succeed();
        });
    }

    /**
     * WHAT: The closer the enemy, the greater the damage.
     * WHY: MO-2 (Guide).
     * HOW: Equal dummies at 2, 4, 6 and 8 blocks, once south and once east of the user. Each must lose more health than the
     * next one further out, and the direction must not matter.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_hurtsCloserEnemiesMore(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        List<Husk> south = new ArrayList<>();
        List<Husk> east = new ArrayList<>();
        for (int distance = 2; distance <= 8; distance += 2) {
            south.add(arena.dummy(0, 0, distance, 200));
            east.add(arena.dummy(distance, 0, 0, 200));
        }
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, user::rightClick);
        arena.after(5 + OVER, () -> {
            float previous = Float.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                int distance = 2 + 2 * i;
                float damage = TestPlayer.lost(south.get(i), 200);
                arena.expect(damage > 0, "The dummy at " + distance + " blocks should be hurt");
                arena.expect(damage < previous, "The dummy at " + distance + " blocks lost " + damage + " health, but the closer one only " + previous);
                arena.expectNear(TestPlayer.lost(east.get(i), 200), damage, 0.5, "Damage at " + distance + " blocks to the east, compared with the south,");
                previous = damage;
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: From close by, the wave takes 2 to 4 of the 10 hearts from a player in full netherite armour with Protection IV.
     * WHY: MO-12 (Decision).
     * HOW: Three players in that armour stand 1.5, 2.5 and 9 blocks away. The first two must lose 4 to 8 health, which is 2 to 4 hearts, the one far away less than that.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_takes2To4HeartsThroughTheBestArmour(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        List<TestPlayer> victims = List.of(arena.player("beside", 0, 0, 1.5), arena.player("close", 2.5, 0, 0), arena.player("far", -9, 0, 0));
        float[] lost = new float[victims.size()];
        for (TestPlayer victim : victims) {
            for (Item piece : List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS)) {
                ItemStack armour = new ItemStack(piece);
                armour.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
                victim.setItemSlot(LivingEntity.getEquipmentSlotForItem(armour), armour);
            }
        }
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            victims.forEach(victim -> arena.expect(victim.getArmorValue() == 20 && victim.getHealth() == 20, "Set-up: " + victim.getName().getString() + " should wear full netherite and be unhurt"));
            user.rightClick();
            arena.everyTick(() -> { // well-fed players soon get some of it back
                for (int i = 0; i < lost.length; i++) {
                    lost[i] = Math.max(lost[i], TestPlayer.lost(victims.get(i), 20));
                }
            });
        });
        arena.after(5 + OVER, () -> {
            String setting = " (with the setting Motosignir Damage at " + DivineRelicsCommonConfig.MOTOSIGNIR_DAMAGE.get() + ")";
            arena.expect(lost[0] >= 4 && lost[0] <= 8, "The player 1.5 blocks away should lose 4 to 8 health, but lost " + lost[0] + setting);
            arena.expect(lost[1] >= 4 && lost[1] <= 8, "The player 2.5 blocks away should lose 4 to 8 health, but lost " + lost[1] + setting);
            arena.expect(lost[2] > 0 && lost[2] < 4, "The player 9 blocks away should be hurt, but lose less than 4 health, and lost " + lost[2] + setting);
            arena.succeed();
        });
    }

    /**
     * WHAT: Enemies are knocked back, straight away from the user, and further than by an ordinary hit.
     * WHY: MO-3 (Setting).
     * HOW: Four dummies around the user, one of them behind, and another player. In Minecraft every hit pushes its victim a little, so
     * outside the wave a boxer hits one more dummy with the bare hand, for comparison. One second after the wave has gone all enemies must
     * be further away in the same direction, and must have come clearly further than the dummy of the boxer.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_pushesEnemiesAway(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        LivingEntity[] enemies = {arena.dummy(0, 0, 3, 100), arena.dummy(5, 0, 0, 100), arena.dummy(-5, 0, -5, 100), arena.dummy(0, 0, -4, 100), arena.player("other", 6, 0, -6)};
        Vec3[] before = new Vec3[enemies.length];
        Husk boxed = arena.dummy(14, 0, 14, 100);
        TestPlayer boxer = arena.player("boxer", 14, 0, 12);
        boxer.face(boxed.getEyePosition());
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            for (int i = 0; i < enemies.length; i++) {
                before[i] = arena.relative(enemies[i].position());
            }
            user.rightClick();
            boxer.leftClick(boxed);
        });
        arena.after(25 + OVER, () -> {
            double ordinary = arena.relative(boxed.position()).distanceTo(new Vec3(14, 0, 14));
            arena.expect(ordinary > 0.5, "Set-up: the ordinary hit should push its victim a little, but it moved only " + ordinary + " blocks");
            for (int i = 0; i < enemies.length; i++) {
                Vec3 now = arena.relative(enemies[i].position()).multiply(1, 0, 1);
                arena.expect(now.length() > before[i].length() + ordinary + 0.5, enemies[i].getName().getString() + " at " + before[i] + " should be pushed away further than by an ordinary hit (" + ordinary + " blocks), but is now at " + now);
                arena.expect(now.normalize().dot(before[i].normalize()) > 0.95, enemies[i].getName().getString() + " at " + before[i] + " should be pushed straight away from the user, but is now at " + now);
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The user feels nothing of the own wave: no damage, no effects, no push.
     * WHY: MO-4 (Minecraft: your own weapon does not turn on you).
     * HOW: The user stands next to a dummy. The dummy must be hurt; the user must keep health and place, and have no effects.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_doesNotAffectItsUser(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        Husk dummy = arena.dummy(2, 0, 0, 100);
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, user::rightClick);
        arena.after(5 + OVER, () -> {
            Vec3 place = arena.relative(user.position());
            arena.expect(dummy.getHealth() < 100, "Set-up: the dummy should be hurt");
            arena.expect(user.getHealth() == 20, "The user lost " + (20 - user.getHealth()) + " health to the own wave");
            arena.expect(user.getActiveEffects().isEmpty(), "The user should have no effects, but has " + user.getActiveEffects());
            arena.expect(place.length() < 0.1, "The user should not be pushed, but is now at " + place);
            arena.succeed();
        });
    }

    /**
     * WHAT: After use, Motosignir cannot be used again for 200 ticks (ten seconds).
     * WHY: MO-5 (Setting).
     * HOW: Uses it, then right-clicks again after 190 and after 205 ticks. Only the last click may hurt a dummy.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 300)
    public static void motosignir_hasACooldownOf200Ticks(GameTestHelper helper) {
        cooldown(helper, InteractionHand.MAIN_HAND, 200);
    }

    /**
     * WHAT: Used from the off hand, Motosignir needs twice as long until it works again. A hidden rule against overusing it.
     * WHY: MO-6 (Decision). Deliberately not mentioned anywhere in the game.
     * HOW: The same as in the test above, with Motosignir in the off hand and 400 ticks instead of 200.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 500)
    public static void motosignir_needsLongerInTheOffHand(GameTestHelper helper) {
        cooldown(helper, InteractionHand.OFF_HAND, 400);
    }

    /**
     * WHAT: Motosignir stays silent while its user is sneaking, and their arm still.
     * WHY: MO-7 (Decision).
     * HOW: The user sneaks and right-clicks: the husk beside him must not be hurt. Then he stands up and right-clicks: now it must be.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_doesNothingWhileSneaking(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        user.hold(DRItems.MOTOSIGNIR.get());
        Husk husk = arena.dummy(0, 0, 3, 100);
        user.setShiftKeyDown(true);
        arena.after(5, () -> {
            arena.expect(!user.rightClick().consumesAction(), "While sneaking the right-click should be left to the other hand, and the arm should not wave");
            arena.after(OVER, () -> {
                arena.expect(husk.getHealth() == 100, "While sneaking nothing should happen, but the husk lost " + (100 - husk.getHealth()) + " health");
                user.setShiftKeyDown(false);
                user.rightClick();
                arena.after(OVER, () -> {
                    arena.expect(husk.getHealth() < 100, "Standing up, it should work at once");
                    arena.succeed();
                });
            });
        });
    }

    /**
     * WHAT: The fork is struck a quarter of a second after the click. Its wave starts there and then, and hurts everybody at the moment it reaches them.
     * WHY: MO-8 (Decision).
     * HOW: Dummies stand 2 and 9 blocks away from the place to which the user is taken 3 ticks after the click, and one right beside where they clicked, 13 blocks away. The
     * test writes down when each of them is hurt, and when the blow can be heard: nobody before the strike, the close one within 3 ticks after it, the far one
     * 5 to 9 ticks after it, and the one at the old place never.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_hurtsWhenTheWaveArrives(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 12);
        Husk close = arena.dummy(2, 0, 0, 100);
        Husk far = arena.dummy(-9, 0, 0, 100);
        Husk left = arena.dummy(1, 0, 13, 100);
        user.hold(DRItems.MOTOSIGNIR.get());
        int[] hurt = {-1, -1, -1};
        arena.after(5, () -> {
            user.clearMailbox();
            user.rightClick();
            int click = arena.time();
            arena.after(3, () -> user.moveTo(arena.at(0, 0, 0).x, user.getY(), arena.at(0, 0, 0).z, 0.0F, 0.0F));
            arena.everyTick(() -> {
                int now = arena.time() - click;
                hurt[0] = hurt[0] < 0 && close.getHealth() < 100 ? now : hurt[0];
                hurt[1] = hurt[1] < 0 && far.getHealth() < 100 ? now : hurt[1];
                hurt[2] = hurt[2] < 0 && heardBlowAt(user, arena.at(0, 0, 0)) ? now : hurt[2];
            });
        });
        arena.after(5 + OVER, () -> {
            arena.expectNear(hurt[2], STRIKES - 0.5, 1, "Ticks from the click until the blow can be heard");
            arena.expect(hurt[0] >= STRIKES && hurt[0] <= STRIKES + 3, "The dummy 2 blocks away should be hurt right after the strike, but it was " + hurt[0] + " ticks after the click");
            arena.expect(hurt[1] >= STRIKES + 5 && hurt[1] <= STRIKES + 9, "The dummy 9 blocks away should be hurt when the wave is almost at its edge, but it was " + hurt[1] + " ticks after the click");
            arena.expect(left.getHealth() == 100, "The wave starts where the user stands when they strike the fork, so nobody at the old place should be hurt");
            arena.succeed();
        });
    }

    /**
     * WHAT: Everybody nearby sees the strike and the wave, just as far as it reaches, and who is stunned for how long.
     * WHY: MO-9 (Decision).
     * HOW: An onlooker stands 15 blocks away, somebody else 200 blocks. The test reads what their games and the user's were told: at the click one strike by the user, with the
     * radius and the cooldown from the settings; then exactly one creature stunned for 20 ticks, the dummy, but neither the user nor
     * the players beside them, one in creative mode and one with Bifrost protection.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_everybodySeesStrikeAndStun(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        TestPlayer onlooker = arena.player("onlooker", 0, 0, 15);
        TestPlayer creator = arena.player("creator", -3, 0, 0);
        creator.setGameMode(GameType.CREATIVE);
        TestPlayer safe = arena.player("protected", 0, 0, -4);
        safe.addEffect(new MobEffectInstance(DREffects.BIFROST_PROTECTION.get(), 200));
        TestPlayer traveller = arena.player("traveller", 0, 30, -200);
        traveller.setNoGravity(true); // hovers far away
        Husk dummy = arena.dummy(3, 0, 0, 100);
        List<Integer> here = Stream.of(user, onlooker, creator, safe, dummy).map(LivingEntity::getId).toList(); // the next arenas can be seen from here
        user.holdOffhand(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            user.rightClick(InteractionHand.OFF_HAND);
            for (TestPlayer player : List.of(user, onlooker)) {
                List<MotosignirStrikeS2CPacket> strikes = player.messages(MotosignirStrikeS2CPacket.class).stream().filter(strike -> strike.playerId() == user.getId()).toList();
                arena.expect(strikes.equals(List.of(new MotosignirStrikeS2CPacket(user.getId(), true, 10.0F, 400))),
                        player.getName().getString() + " should see one strike with the off hand, 10 blocks far, but was told about " + strikes);
            }
        });
        arena.after(5 + OVER, () -> {
            for (TestPlayer player : List.of(user, onlooker)) {
                List<MotosignirStunS2CPacket> stuns = player.messages(MotosignirStunS2CPacket.class).stream().filter(stun -> here.contains(stun.entityId())).toList();
                arena.expect(stuns.equals(List.of(new MotosignirStunS2CPacket(dummy.getId(), 20))), player.getName().getString() + " should see only the dummy stunned, for 20 ticks, but was told about " + stuns);
            }
            arena.expect(traveller.messages(MotosignirStrikeS2CPacket.class).isEmpty() && traveller.messages(MotosignirStunS2CPacket.class).isEmpty(), "Nobody 200 blocks away needs to know");
            arena.succeed();
        });
    }

    /**
     * WHAT: Whatever the user does after the click, damage and push come from the strike: neither a better weapon in the hand nor running after the wave helps.
     * WHY: MO-2, MO-8 (Decision).
     * HOW: Two users far away from each other strike with a dummy 8 blocks in front of each. The second one takes a sword with Smite V right after the click, and is taken to the other
     * side of the dummy right after the strike. Both dummies must lose the same health and be pushed the same way.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_strikeCountsNotWhatFollows(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer calm = arena.player("calm", -14, 0, -6);
        TestPlayer busy = arena.player("busy", 14, 0, -6);
        Husk first = arena.dummy(-14, 0, 2, 200);
        Husk second = arena.dummy(14, 0, 2, 200);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(Enchantments.SMITE, 5);
        calm.hold(DRItems.MOTOSIGNIR.get());
        busy.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            calm.rightClick();
            busy.rightClick();
            arena.after(1, () -> busy.hold(sword));
            arena.after(STRIKES + 1, () -> busy.moveTo(arena.at(14, 0, 4).x, busy.getY(), arena.at(14, 0, 4).z, 0.0F, 0.0F));
        });
        arena.after(5 + 2 * OVER, () -> {
            arena.expect(TestPlayer.lost(first, 200) > 0, "Set-up: the dummy of the calm user should be hurt");
            arena.expectNear(TestPlayer.lost(second, 200), TestPlayer.lost(first, 200), 0.1, "Damage to the dummy of the busy user");
            arena.expect(arena.relative(second.position()).z > 2.5, "The dummy should be pushed away from the strike, but is now at " + arena.relative(second.position()));
            arena.succeed();
        });
    }

    /**
     * WHAT: A user who dies between the click and the strike does not strike the fork any more.
     * WHY: MO-8 (Decision).
     * HOW: The user dies 2 ticks after the click. The dummy beside them must not be hurt, and nobody may hear the blow.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void motosignir_deadUsersDoNotStrike(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        TestPlayer onlooker = arena.player("onlooker", 0, 0, 13);
        Husk dummy = arena.dummy(2, 0, 0, 100);
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            user.rightClick();
            arena.after(2, () -> user.hurt(DamageSource.OUT_OF_WORLD, 1000));
        });
        arena.after(5 + OVER, () -> {
            arena.expect(user.isDeadOrDying(), "Set-up: the user should be dead");
            arena.expect(dummy.getHealth() == 100, "The fork was struck by somebody who is dead: the dummy lost " + (100 - dummy.getHealth()) + " health");
            arena.expect(!heardBlowAt(onlooker, arena.at(0, 0, 0)), "The fork could be heard although its user was dead");
            arena.succeed();
        });
    }

    private static void cooldown(GameTestHelper helper, InteractionHand hand, int ticks) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        user.setItemInHand(hand, new ItemStack(DRItems.MOTOSIGNIR.get()));
        Husk first = arena.dummy(0, 0, 3, 100);
        arena.after(5, () -> user.rightClick(hand));
        arena.after(5 + OVER, () -> arena.expect(first.getHealth() < 100, "Set-up: the first use should work"));
        arena.after(5 + ticks - 10, () -> {
            Husk second = arena.dummy(3, 0, 0, 100);
            user.rightClick(hand);
            arena.after(15, () -> {
                user.rightClick(hand); // the wave of a click that came too early would have arrived by now
                arena.expect(second.getHealth() == 100, "After " + (ticks - 10) + " ticks Motosignir should still be on cooldown, but it worked");
                arena.after(OVER, () -> {
                    arena.expect(second.getHealth() < 100, "After " + (ticks + 5) + " ticks Motosignir should work again, but it did not");
                    arena.succeed();
                });
            });
        });
    }

    /** Whether this player was sent the sound of a blow right there. The fork can be heard as far as the next arenas, where others use it at the same time. */
    private static boolean heardBlowAt(TestPlayer player, Vec3 place) {
        return player.packets(ClientboundSoundPacket.class).stream().anyMatch(sound -> sound.getSound() == DRSounds.MOTOSIGNIR_SOUND_WAVE.get() && place.closerThan(new Vec3(sound.getX(), sound.getY(), sound.getZ()), 4.0D));
    }

    private static void expectUntouched(Arena arena, LivingEntity entity) {
        Vec3 place = arena.relative(entity.position());
        String what = String.format(java.util.Locale.ROOT, "%s at %s is %.1f blocks away from the user and ", entity.getName().getString(), place, place.length());
        arena.expect(entity.getHealth() == entity.getMaxHealth(), what + "should not be hurt, but lost " + (entity.getMaxHealth() - entity.getHealth()) + " health");
        arena.expect(entity.getActiveEffects().isEmpty(), what + "should not be stunned, but has " + entity.getActiveEffects());
    }

    /** Holds a dummy in the air. */
    private static Husk floating(Husk dummy) {
        dummy.setNoGravity(true);
        return dummy;
    }

    private static long stunEffects(LivingEntity entity) {
        return Stream.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.CONFUSION).filter(entity::hasEffect).count();
    }
}
