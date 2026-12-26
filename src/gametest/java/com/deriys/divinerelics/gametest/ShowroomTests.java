package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownLeviathanAxe;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DREntitiyTypes;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Things only a person can judge: animations, flights, models. Start one inside the game with {@code /test run <name>} and
 * watch it; each lasts about half a minute, and floating text in the arena says what you should see. Watch in creative mode:
 * the attacks are real and also hurt survival players who come too close.
 * <p>
 * The tests themselves only check that nothing crashed and that the things on show really were there.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class ShowroomTests {

    /**
     * WHAT: Thor shows his nine attacks one after the other: hammer (three ways), kick, thunder clap, thunder quake, hammer throw, shockwave, lightning.
     * WHY: SH-1. Look at: does the blow land when the animation strikes, does the hammer return into his hand?
     * HOW: A Thor without a will of his own attacks a strong dummy; the text above him says which attack is on. The dummy is put
     *      back before each attack. Every attack must hurt it, and in the end the hammer must be back in his hand.
     */
    @GameTest(template = Arena.LARGE, batch = "showroomThor", timeoutTicks = 1400)
    public static void showroom_thorAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        caption(arena, 0, 5.5, -2, "SHOWROOM: Thor's nine attacks");
        caption(arena, 0, 5.2, -2, "Damage, sound and lightning should come exactly when the animation strikes");
        ArmorStand current = caption(arena, 0, 4.7, -2, "Watch in creative mode, his blows hurt everybody nearby");
        ThorEntity thor = calmThor(arena, 0, 0, 0);
        Husk dummy = arena.dummy(0, 0, 3, 1000);
        List<ThorAttackState> attacks = List.of(ThorAttackState.MELEE_ATTACK, ThorAttackState.MELEE_ATTACK_LEFT, ThorAttackState.MELEE_ATTACK_RIGHT,
                ThorAttackState.LEG_ATTACK, ThorAttackState.CLAP_ATTACK, ThorAttackState.GROUND_ATTACK, ThorAttackState.MJOLNIR_THROW,
                ThorAttackState.SHOCKWAVE, ThorAttackState.LIGHTNING_ATTACK);
        List<String> names = List.of("Hammer, two blows", "Hammer from the left", "Hammer from the right", "Kick", "Thunder clap", "Thunder quake",
                "Hammer throw (and return)", "Shockwave", "Lightning into the red circles");
        for (int i = 0; i < attacks.size(); i++) {
            int number = i;
            arena.after(20 + 110 * i, () -> {
                // The hammer throw and the shockwave are for distant enemies.
                double distance = attacks.get(number) == ThorAttackState.MJOLNIR_THROW || attacks.get(number) == ThorAttackState.SHOCKWAVE ? 12 : 2.5;
                dummy.setHealth(1000);
                dummy.setDeltaMovement(Vec3.ZERO);
                place(arena, dummy, 0, 0, distance);
                place(arena, thor, 0, 0, 0);
                current.setCustomName(Component.literal((number + 1) + ". " + names.get(number)));
                thor.startAttack(attacks.get(number), dummy);
            });
            arena.after(20 + 110 * i + 105, () -> arena.expect(dummy.getHealth() < 1000, "Thor's " + names.get(number) + " should have hurt the dummy"));
        }
        arena.after(20 + 110 * attacks.size(), () -> {
            arena.expect(thor.isAlive(), "Thor should still be there");
            arena.expect(arena.find(ThrownMjolnir.class).isEmpty(), "Thor's hammer should have come back to him");
            arena.succeed();
        });
    }

    /**
     * WHAT: Mjolnir and the Leviathan Axe fly out, hit a dummy and come back into the hand.
     * WHY: SH-2. Look at: spin of the weapons in both directions, no jumps, trail and lightning, smooth catch.
     * HOW: Two players throw their weapon twice and call it back three seconds later. Mjolnir flies on through the dummy into the
     *      wall behind it, the axe drops where it hit. There are 13 seconds between the throws, because Mjolnir needs a rest of 141
     *      ticks after a hit. Each weapon must be seen in the air and be back with its owner every time.
     */
    @GameTest(template = Arena.LARGE, batch = "showroomFlight", timeoutTicks = 1000)
    public static void showroom_weaponsFlyingOutAndBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        caption(arena, 0, 4.0, -8, "SHOWROOM: Mjolnir and the Leviathan Axe flying out and back");
        caption(arena, 0, 3.7, -8, "Smooth flight, no jumps; after the recall they spin back into the hand");
        caption(arena, -9, 3.0, -8, "Mjolnir");
        caption(arena, 9, 3.0, -8, "Leviathan Axe");
        TestPlayer thrower = arena.player("Thrower1", -9, 0, -8);
        TestPlayer lumberjack = arena.player("Thrower2", 9, 0, -8);
        thrower.hold(DRItems.MJOLNIR.get());
        lumberjack.hold(DRItems.LEVIATHAN_AXE.get());
        Husk left = arena.dummy(-9, 0, 9, 1000);
        Husk right = arena.dummy(9, 0, 9, 1000);
        for (int y = 0; y < 3; y++) { // Mjolnir flies on after the hit; without a wall it would seem to hang in the air
            for (int x = -11; x <= -7; x++) {
                arena.setBlock(x, y, 14, Blocks.STONE_BRICKS);
            }
        }
        Set<Class<?>> flown = new HashSet<>();
        arena.everyTick(() -> arena.find(Entity.class).forEach(entity -> flown.add(entity.getClass())));
        int rounds = 2;
        for (int round = 0; round < rounds; round++) {
            arena.after(20 + 260 * round, () -> {
                flown.clear();
                for (TestPlayer player : List.of(thrower, lumberjack)) {
                    Husk dummy = player == thrower ? left : right;
                    dummy.setHealth(1000);
                    place(arena, dummy, player == thrower ? -9 : 9, 0, 9);
                    player.face(dummy.position().add(0, 1.2, 0));
                    player.holdRightClickFor(20, () -> { });
                }
            });
            arena.after(20 + 260 * round + 80, () -> {
                arena.expect(flown.contains(ThrownMjolnir.class) && flown.contains(ThrownLeviathanAxe.class), "Both weapons should have been in the air");
                arena.expect(thrower.getMainHandItem().isEmpty() && lumberjack.getMainHandItem().isEmpty(), "Both weapons should still be out there before they are called");
                thrower.rightClickWithEmptyHand();
                lumberjack.rightClickWithEmptyHand();
            });
            arena.after(20 + 260 * round + 190, () -> arena.expect(thrower.getInventory().contains(DRItems.MJOLNIR.get().getDefaultInstance())
                    && lumberjack.getInventory().contains(DRItems.LEVIATHAN_AXE.get().getDefaultInstance()), "Both weapons should be back with their owners"));
        }
        arena.after(20 + 260 * rounds, arena::succeed);
    }

    /**
     * WHAT: Draupnir spears stick in a husk, a cow, a Draugr, Thor and a wooden wall, and then explode.
     * WHY: SH-3. Look at: spears stick in the body (not beside it) at the place of the hit, move along with it, and all of them
     *      explode.
     * HOW: A player throws one spear at each target and detonates all of them after a pause to look at them; twice. The spears
     *      must have hurt every creature, and the explosions as well.
     */
    @GameTest(template = Arena.LARGE, batch = "showroomSpears", timeoutTicks = 1000)
    public static void showroom_stuckSpears(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        caption(arena, 0, 6.0, 8, "SHOWROOM: spears stuck in creatures and in a wall, then exploding");
        caption(arena, 0, 5.7, 8, "They should sit where they hit, inside the body, and all explode together");
        TestPlayer thrower = arena.player("Draupnir", 0, 0, -4);
        thrower.hold(DRItems.DRAUPNIR_SPEAR.get());
        List<Mob> targets = new ArrayList<>(List.of(
                arena.passive(EntityType.HUSK, -9, 0, 3), arena.passive(EntityType.COW, -4.5, 0, 3),
                arena.passive(DREntitiyTypes.DRAUGR.get(), 4.5, 0, 3), calmThor(arena, 9, 0, 3)));
        for (int y = 0; y < 3; y++) {
            for (int x = -1; x <= 1; x++) {
                arena.setBlock(x, y, 5, Blocks.OAK_PLANKS);
            }
        }
        for (Mob target : targets) {
            strengthen(target);
        }
        arena.after(20, () -> spearRound(arena, thrower, targets, 2));
    }

    /** Five throws, a pause to look at the spears, the explosions; then again as soon as the spear can be used again. */
    private static void spearRound(Arena arena, TestPlayer thrower, List<Mob> targets, int rounds) {
        for (int i = 0; i < 5; i++) {
            int number = i;
            arena.after(1 + 22 * i, () -> {
                // The last one goes into the wall. A little above the target, because spears drop while they fly.
                Vec3 aim = number == 4 ? arena.at(0, 2, 4.5) : targets.get(number).getBoundingBox().getCenter().add(0, 0.6, 0);
                thrower.face(aim);
                thrower.holdRightClickFor(12, () -> { });
            });
        }
        float[] stuck = new float[targets.size()];
        arena.after(180, () -> {
            for (int i = 0; i < stuck.length; i++) {
                stuck[i] = targets.get(i).getHealth();
                arena.expect(stuck[i] < targets.get(i).getMaxHealth(), "The spear should have hit the " + targets.get(i).getName().getString());
            }
            thrower.setShiftKeyDown(true);
            thrower.rightClick();
            thrower.setShiftKeyDown(false);
        });
        arena.after(260, () -> {
            for (int i = 0; i < stuck.length; i++) {
                arena.expect(targets.get(i).getHealth() < stuck[i], "The spear in the " + targets.get(i).getName().getString() + " should have exploded");
                targets.get(i).setHealth(targets.get(i).getMaxHealth());
            }
            arena.expect(arena.find(ThrownDraupnirSpear.class).isEmpty(), "No spear should be left after the explosion");
            if (rounds == 1) {
                arena.succeed();
            } else {
                arena.when(() -> !thrower.getCooldowns().isOnCooldown(DRItems.DRAUPNIR_SPEAR.get()), () -> spearRound(arena, thrower, targets, rounds - 1));
            }
        });
    }

    /**
     * WHAT: A Draugr and a Hel Walker hit a dummy again and again.
     * WHY: SH-4. Look at: the weapon should reach the dummy in the moment it turns red. The Draugr's victim catches fire. (The Hel
     *      Walker's victim freezes, but Minecraft shows frost only to players who are hit themselves.)
     * HOW: Every 60 ticks both start an attack on the dummy in front of them. Both dummies must be hurt every time.
     */
    @GameTest(template = Arena.LARGE, batch = "showroomUndead", timeoutTicks = 1000)
    public static void showroom_draugrAndHelWalkerAttacks(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        caption(arena, 0, 3.6, 0, "SHOWROOM: Draugr and Hel Walker attacks");
        caption(arena, 0, 3.3, 0, "The dummy should turn red in the moment the weapon reaches it");
        caption(arena, -4, 2.6, 0, "Draugr");
        caption(arena, 4, 2.6, 0, "Hel Walker");
        DraugrEntity draugr = arena.passive(DREntitiyTypes.DRAUGR.get(), -4, 0, 0);
        HelWalkerEntity helWalker = arena.passive(DREntitiyTypes.HEL_WALKER.get(), 4, 0, 0);
        Husk left = arena.dummy(-4, 0, 1.8, 1000);
        Husk right = arena.dummy(4, 0, 1.8, 1000);
        for (int i = 0; i < 9; i++) {
            arena.after(20 + 60 * i, () -> {
                for (Husk dummy : List.of(left, right)) {
                    dummy.setHealth(1000);
                    dummy.clearFire();
                    place(arena, dummy, dummy == left ? -4 : 4, 0, 1.8);
                }
                place(arena, draugr, -4, 0, 0);
                place(arena, helWalker, 4, 0, 0);
                draugr.startAttack(left);
                helWalker.startAttack(right);
            });
            arena.after(20 + 60 * i + 50, () -> arena.expect(left.getHealth() < 1000 && right.getHealth() < 1000,
                    "Both should have hit their dummy, damage: Draugr " + (1000 - left.getHealth()) + ", Hel Walker " + (1000 - right.getHealth())));
        }
        arena.after(20 + 60 * 9, arena::succeed);
    }

    /**
     * WHAT: Brok and Sindri stand next to each other and look at you when you come close.
     * WHY: SH-5. Look at: idle animation, no flickering, heads turning towards you. They never walk. Right-click them to trade.
     * HOW: Both are left alone for 30 seconds. They must still stand where they were, unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = "showroomBrothers", timeoutTicks = 1000)
    public static void showroom_brokAndSindri(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        caption(arena, 0, 3.6, 0, "SHOWROOM: Brok and Sindri, idle");
        caption(arena, 0, 3.3, 0, "They breathe and look at you when you come close; a right-click opens their offers");
        Map<LivingEntity, Double> brothers = Map.of(arena.spawn(DREntitiyTypes.BROK.get(), -2, 0, 0), -2.0, arena.spawn(DREntitiyTypes.SINDRI.get(), 2, 0, 0), 2.0);
        arena.after(600, () -> {
            brothers.forEach((brother, x) -> {
                String name = brother.getName().getString();
                arena.expect(brother.isAlive() && !brother.isRemoved() && brother.getHealth() == brother.getMaxHealth(), name + " should still be there, unhurt");
                arena.expect(brother.position().distanceTo(arena.at(x, 0, 0)) < 1, name + " should still stand in his place, but is at " + arena.relative(brother.position()));
            });
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- helpers

    /** Text floating in the arena: an invisible, tiny armor stand with a name. */
    private static ArmorStand caption(Arena arena, double x, double y, double z, String text) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, arena.level());
        CompoundTag look = new CompoundTag();
        stand.addAdditionalSaveData(look);
        look.putBoolean("Marker", true);
        look.putBoolean("Invisible", true);
        stand.readAdditionalSaveData(look);
        stand.setNoGravity(true);
        stand.setCustomName(Component.literal(text));
        stand.setCustomNameVisible(true);
        Vec3 pos = arena.at(x, y, z);
        stand.moveTo(pos.x, pos.y, pos.z);
        return arena.add(stand);
    }

    /**
     * A Thor who does nothing by himself. He is made without the scene of his arrival, which would bring a thunderstorm for the
     * whole world, music, and half a minute of waiting.
     */
    private static ThorEntity calmThor(Arena arena, double x, double y, double z) {
        ThorEntity thor = new ThorEntity(DREntitiyTypes.THOR.get(), arena.level());
        thor.setSummoningComplete(true);
        thor.setPersistenceRequired();
        thor.goalSelector.removeAllGoals();
        thor.targetSelector.removeAllGoals();
        Vec3 pos = arena.at(x, y, z);
        thor.moveTo(pos.x, pos.y, pos.z);
        return arena.add(thor);
    }

    /** Puts a creature back to its place, standing still. */
    private static void place(Arena arena, Mob mob, double x, double y, double z) {
        Vec3 pos = arena.at(x, y, z);
        mob.moveTo(pos.x, pos.y, pos.z);
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** Lots of health, no armor, and cannot be pushed away: a target that lasts for the whole show. */
    private static void strengthen(Mob mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        if (mob.getAttribute(Attributes.ARMOR) != null) {
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        }
        mob.setHealth(1000);
        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20000, 0, false, false));
    }
}
