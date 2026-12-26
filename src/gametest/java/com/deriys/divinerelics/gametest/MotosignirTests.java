package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Motosignir, the tuning fork: its sound wave hurts, stuns and pushes away everything alive within 10 blocks, but not its user.
 * <p>
 * The user always stands in the middle of the arena and right-clicks once. Distances are measured from there.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class MotosignirTests {
    private static final String BATCH = "motosignir";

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
        List<LivingEntity> far = new ArrayList<>();
        far.add(arena.dummy(11, 0, 0, 100));
        far.add(arena.dummy(0, 0, -11, 100));
        far.add(floating(arena.dummy(0, 11, 0, 100)));
        List<Vec3> places = new ArrayList<>();
        near.forEach(entity -> places.add(arena.relative(entity.position())));
        user.hold(DRItems.MOTOSIGNIR.get());
        arena.after(5, () -> {
            user.rightClick();
            for (int i = 0; i < near.size(); i++) {
                LivingEntity entity = near.get(i);
                String what = entity.getName().getString() + " at " + places.get(i) + " (" + String.format(java.util.Locale.ROOT, "%.1f", places.get(i).length()) + " blocks away) ";
                arena.expect(entity.getHealth() < entity.getMaxHealth(), what + "should be hurt");
                arena.expect(entity.isDeadOrDying() || stunEffects(entity) == 3, what + "should have slowness, weakness and nausea, but has " + entity.getActiveEffects());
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
        arena.after(5, () -> {
            user.rightClick();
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
        arena.after(5, () -> {
            user.rightClick();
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
     * WHAT: Enemies are knocked back, straight away from the user, and further than by an ordinary hit.
     * WHY: MO-3 (Setting).
     * HOW: Four dummies around the user, one of them behind, and another player. In Minecraft every hit pushes its victim a little, so
     * outside the wave a boxer hits one more dummy with the bare hand, for comparison. One second after the wave all enemies must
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
        arena.after(25, () -> {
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
        arena.after(20, () -> {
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
     * WHAT: Motosignir stays silent while its user is sneaking.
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
            user.rightClick();
            arena.expect(husk.getHealth() == 100, "While sneaking nothing should happen, but the husk lost " + (100 - husk.getHealth()) + " health");
            user.setShiftKeyDown(false);
            user.rightClick();
            arena.expect(husk.getHealth() < 100, "Standing up, it should work at once");
            arena.succeed();
        });
    }

    private static void cooldown(GameTestHelper helper, InteractionHand hand, int ticks) {
        Arena arena = Arena.of(helper);
        TestPlayer user = arena.player("user", 0, 0, 0);
        user.setItemInHand(hand, new ItemStack(DRItems.MOTOSIGNIR.get()));
        Husk first = arena.dummy(0, 0, 3, 100);
        arena.after(5, () -> {
            user.rightClick(hand);
            arena.expect(first.getHealth() < 100, "Set-up: the first use should work");
        });
        arena.after(5 + ticks - 10, () -> {
            Husk second = arena.dummy(3, 0, 0, 100);
            user.rightClick(hand);
            arena.expect(second.getHealth() == 100, "After " + (ticks - 10) + " ticks Motosignir should still be on cooldown, but it worked");
            arena.after(15, () -> {
                user.rightClick(hand);
                arena.expect(second.getHealth() < 100, "After " + (ticks + 5) + " ticks Motosignir should work again, but it did not");
                arena.succeed();
            });
        });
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
        return java.util.stream.Stream.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.CONFUSION).filter(entity::hasEffect).count();
    }
}
