package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.core.networking.packets.GuardBreakS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ShieldParryS2CPacket;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.ShieldReactions;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.items.BrokenGuard;
import com.deriys.divinerelics.thor.RedAttackDamage;

import java.util.List;
import java.util.stream.Stream;

/**
 * The Guardian Shield: blocking, protection against magic, parrying, soft landings, and raising a shield from the off hand
 * next to a relic weapon.
 * <p>
 * Players in these tests look south (+z) unless the test says otherwise, so "in front" means a larger z. A parry is
 * possible up to 6 ticks after raising the shield; tests about plain blocking therefore wait 20 ticks first.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class GuardianShieldTests {
    private static final String BATCH = "guardianShield";
    /** Raised this long, the shield is fully open and the time for a parry is over. */
    private static final int ONLY_BLOCKING = 20;
    /** Raised so shortly before a hit, it parries. */
    private static final int JUST_IN_TIME = 4;

    // ---------------------------------------------------------------- blocking

    /**
     * WHAT: Behind the raised shield a player is safe from a zombie that keeps hitting from the front.
     * WHY: GS-1 (Guide). Blocks like any shield.
     * HOW: A real, hunting husk attacks for eight seconds while the player keeps looking at it. The player must hear blocked hits
     * but lose no health. Then the shield is lowered, and the same husk must hurt the player.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 400)
    public static void guardianShield_stopsAZombieInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("blocker", 0, 0, -3);
        player.hold(DRItems.GUARDIAN_SHIELD.get());
        player.rightClick();
        Husk husk = arena.spawn(EntityType.HUSK, 0, 0, 2);
        husk.setBaby(false);
        husk.setTarget(player);
        boolean[] lowered = {false};
        arena.everyTick(() -> {
            player.face(husk.getEyePosition());
            arena.expect(lowered[0] || player.getHealth() == 20, "The raised shield let a hit from the front through, health is " + player.getHealth());
        });
        arena.after(160, () -> {
            arena.expect(blockedHits(player) >= 2, "The husk should have hit the shield several times, but only did so " + blockedHits(player) + " times");
            lowered[0] = true;
            player.release();
            arena.when(() -> player.getHealth() < 20, arena::succeed);
        });
    }

    /**
     * WHAT: The raised shield does not protect the back.
     * WHY: GS-1 (Guide, Minecraft). "From the front like any shield".
     * HOW: The same mob hit once from the front and once from behind.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_doesNotProtectTheBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("blocker", 0, 0, 0);
        Husk front = arena.dummy(0, 0, 1.5, 40);
        Husk behind = arena.dummy(0, 0, -1.5, 40);
        raise(player, DRItems.GUARDIAN_SHIELD.get());
        arena.after(ONLY_BLOCKING, () -> {
            front.doHurtTarget(player);
            arena.expect(player.getHealth() == 20, "A hit from the front should be blocked, health is " + player.getHealth());
            behind.doHurtTarget(player);
            arena.expect(player.getHealth() < 20, "A hit from behind should hurt");
            arena.succeed();
        });
    }

    /**
     * WHAT: Arrows and creeper explosions from the front do no damage, exactly as with an ordinary shield.
     * WHY: GS-1 (Guide). Blocks like any shield.
     * HOW: Three players side by side: no shield, ordinary shield, Guardian Shield. An arrow flies at each of them, later a
     * creeper explodes in front of each. Only the one without a shield may be hurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void guardianShield_blocksArrowsAndExplosionsLikeAnyShield(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer bare = arena.player("bare", -14, 0, 0);
        TestPlayer ordinary = arena.player("ordinary", 0, 0, 0);
        TestPlayer guardian = arena.player("guardian", 14, 0, 0);
        raise(ordinary, Items.SHIELD);
        raise(guardian, DRItems.GUARDIAN_SHIELD.get());
        Runnable check = () -> {
            arena.expect(bare.getHealth() < 20, "Set-up: the attack should hurt a player without a shield");
            arena.expect(ordinary.getHealth() == 20, "Set-up: an ordinary shield should block this attack");
            arena.expect(guardian.getHealth() == 20, "The Guardian Shield should block it as well, health is " + guardian.getHealth());
        };
        arena.after(ONLY_BLOCKING, () -> {
            for (TestPlayer player : new TestPlayer[]{bare, ordinary, guardian}) {
                shootArrow(arena, arena.relative(player.position()).x, 6);
            }
        });
        arena.after(35, () -> {
            check.run();
            bare.setHealth(20);
            for (TestPlayer player : new TestPlayer[]{bare, ordinary, guardian}) {
                Creeper creeper = arena.passive(EntityType.CREEPER, arena.relative(player.position()).x, 0, arena.relative(player.position()).z + 2.5);
                creeper.ignite();
            }
        });
        arena.after(80, () -> {
            check.run();
            arena.succeed();
        });
    }

    /**
     * WHAT: The Guardian Shield stops a thrown Mjölnir, an ordinary shield does not.
     * WHY: GS-1 (Changes). "Including thrown Mjölnirs".
     * HOW: Two players behind raised shields, two others throw a hammer at them from the front, eight blocks away. A moment after the
     * impact the one with the ordinary shield must have lost health, the other one nothing. (Only a moment, because a blocked hammer
     * flies on, and its lightning can set fire to the ground far behind the player. That is not the hit the shield has to stop.)
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void guardianShield_stopsThrownMjolnir(GameTestHelper helper) {
        thrownRelicAgainstShields(helper, DRItems.MJOLNIR.get(), 25);
    }

    /**
     * WHAT: The Guardian Shield stops a thrown Draupnir spear, an ordinary shield does not.
     * WHY: GS-1 (Changes). "Including Draupnir spears".
     * HOW: Two players behind raised shields, two others throw a spear at them from the front, eight blocks away. A moment after the
     * impact the one with the ordinary shield must have lost health, the other one nothing.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH, timeoutTicks = 200)
    public static void guardianShield_stopsThrownDraupnirSpear(GameTestHelper helper) {
        thrownRelicAgainstShields(helper, DRItems.DRAUPNIR_SPEAR.get(), 15);
    }

    private static void thrownRelicAgainstShields(GameTestHelper helper, Item relic, int chargeTicks) {
        Arena arena = Arena.of(helper);
        TestPlayer ordinary = arena.player("ordinary", -12, 0, 0);
        TestPlayer guardian = arena.player("guardian", 12, 0, 0);
        raise(ordinary, Items.SHIELD);
        raise(guardian, DRItems.GUARDIAN_SHIELD.get());
        float[] lowest = {20, 20};
        arena.everyTick(() -> {
            lowest[0] = Math.min(lowest[0], ordinary.getHealth());
            lowest[1] = Math.min(lowest[1], guardian.getHealth());
        });
        for (TestPlayer victim : new TestPlayer[]{ordinary, guardian}) {
            TestPlayer thrower = arena.player("thrower", arena.relative(victim.position()).x, 0, 8);
            thrower.hold(relic);
            thrower.face(victim.getEyePosition().subtract(0, 0.4, 0));
            arena.after(3, () -> thrower.holdRightClickFor(chargeTicks, () -> {
            }));
        }
        // It takes three ticks to fly there.
        arena.after(3 + chargeTicks + 6, () -> {
            arena.expect(blockedHits(guardian) > 0, "Set-up: the throw should have hit the Guardian Shield");
            arena.expect(lowest[0] < 20, "The ordinary shield should not stop the throw");
            arena.expect(lowest[1] == 20, "The Guardian Shield should stop the throw, but the player's health went down to " + lowest[1]);
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- magic

    /**
     * WHAT: A witch's potion of harming that breaks on the raised shield does no damage.
     * WHY: GS-2 (Guide). "Any threat, be it magical or physical".
     * HOW: Potions fly at three players: Guardian Shield in front, Guardian Shield but thrown at the back, ordinary shield in
     * front. Only the first may stay unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_stopsHarmingPotionsInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        magicAgainstShields(arena, (x, side) -> throwPotion(arena, x, side, Potions.HARMING), 15);
    }

    /**
     * WHAT: The fangs of an evoker snapping right in front of the raised shield do no damage.
     * WHY: GS-2 (Guide). "Any threat, be it magical or physical".
     * HOW: Fangs come out of the ground next to three players: in front of a Guardian Shield, behind a Guardian Shield, in front
     * of an ordinary shield. Only the first player may stay unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_stopsEvokerFangsInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        magicAgainstShields(arena, (x, side) -> {
            Vec3 pos = arena.at(x, 0, side * 0.6);
            arena.add(new EvokerFangs(arena.level(), pos.x, pos.y, pos.z, 0, 0, arena.passive(EntityType.EVOKER, x, 0, side * 8)));
        }, 20);
    }

    /**
     * WHAT: The sonic boom of a warden from the front does no damage.
     * WHY: GS-2 (Guide). "Any threat, be it magical or physical". Ordinary shields cannot stop it.
     * HOW: The boom's damage comes from in front of a Guardian Shield, from behind one, and from in front of an ordinary shield.
     * Only the first player may stay unhurt.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_stopsSonicBoomInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        magicAgainstShields(arena, (x, side) -> {
            Husk source = arena.dummy(x, 0, side * 5, 20);
            arena.find(TestPlayer.class).stream().filter(player -> Math.abs(arena.relative(player.position()).x - x) < 2)
                    .forEach(player -> player.hurt(DamageSource.sonicBoom(source), 10));
        }, 2);
    }

    /**
     * WHAT: The bad effects of a splash potion do not get through either: a poison potion that breaks on the shield does not poison.
     * WHY: GS-2 (Guide, Decision).
     * HOW: Poison potions fly at three players: Guardian Shield in front, Guardian Shield but thrown at the back, ordinary shield in
     * front. Only the first may stay without poison. A good potion (healing over time) that breaks on the Guardian Shield must still work.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_stopsPoisonPotionsInFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer front = arena.player("front", -12, 0, 0);
        TestPlayer behind = arena.player("behind", -4, 0, 0);
        TestPlayer ordinary = arena.player("ordinary", 4, 0, 0);
        TestPlayer friend = arena.player("friend", 12, 0, 0);
        for (TestPlayer player : new TestPlayer[]{front, behind, friend}) {
            raise(player, DRItems.GUARDIAN_SHIELD.get());
        }
        raise(ordinary, Items.SHIELD);
        arena.after(ONLY_BLOCKING, () -> {
            throwPotion(arena, -12, 1, Potions.POISON);
            throwPotion(arena, -4, -1, Potions.POISON);
            throwPotion(arena, 4, 1, Potions.POISON);
            throwPotion(arena, 12, 1, Potions.REGENERATION);
        });
        arena.after(ONLY_BLOCKING + 15, () -> {
            arena.expect(ordinary.hasEffect(MobEffects.POISON), "Set-up: the potion should poison through an ordinary shield");
            arena.expect(behind.hasEffect(MobEffects.POISON), "A potion from behind should poison");
            arena.expect(!front.hasEffect(MobEffects.POISON), "The Guardian Shield should stop the poison from the front");
            arena.expect(friend.hasEffect(MobEffects.REGENERATION), "Good potions should still work through the Guardian Shield");
            arena.succeed();
        });
    }

    /** A witch 8 blocks away throws this potion at the player at this x; side 1 = from the front, -1 = from behind. */
    private static void throwPotion(Arena arena, double x, int side, Potion kind) {
        ThrownPotion potion = new ThrownPotion(arena.level(), arena.passive(EntityType.WITCH, x, 0, side * 8));
        potion.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), kind));
        potion.setPos(arena.at(x, 1.3, side * 4));
        potion.shoot(0, 0, -side, 1.0F, 0);
        arena.add(potion);
    }

    private interface Spell {
        /** Attacks the player at this x; side 1 = from the front, -1 = from behind. */
        void cast(double x, int side);
    }

    private static void magicAgainstShields(Arena arena, Spell spell, int duration) {
        TestPlayer front = arena.player("front", -12, 0, 0);
        TestPlayer behind = arena.player("behind", 0, 0, 0);
        TestPlayer ordinary = arena.player("ordinary", 12, 0, 0);
        raise(front, DRItems.GUARDIAN_SHIELD.get());
        raise(behind, DRItems.GUARDIAN_SHIELD.get());
        raise(ordinary, Items.SHIELD);
        float[] lowest = {20};
        arena.everyTick(() -> lowest[0] = Math.min(lowest[0], front.getHealth()));
        arena.after(ONLY_BLOCKING, () -> {
            spell.cast(-12, 1);
            spell.cast(0, -1);
            spell.cast(12, 1);
        });
        arena.after(ONLY_BLOCKING + duration, () -> {
            arena.expect(ordinary.getHealth() < 20, "Set-up: this magic should go through an ordinary shield");
            arena.expect(behind.getHealth() < 20, "Magic from behind should hurt");
            arena.expect(lowest[0] == 20, "The Guardian Shield should stop magic from the front, but the player lost " + (20 - lowest[0]) + " health");
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- parrying

    /**
     * WHAT: A shield raised at most 6 ticks before a hit parries it, even in the very moment of the hit: no damage, and the attacker is hurt and stunned (slowness,
     * weakness and nausea). Raised earlier than that it only blocks: no damage, but nothing happens to the attacker.
     * WHY: GS-3, GS-5 (Guide, Decision, Setting).
     * HOW: Seven players raise the shield and are hit by a mob at once, after 1, 3, 5, 6, 7 and 40 ticks. (Minecraft itself lets a shield protect only after 5.)
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_parriesUntilTheMomentOfTheHit(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] delays = {0, 1, 3, 5, 6, 7, 40};
        for (int i = 0; i < delays.length; i++) {
            int delay = delays[i];
            double x = -15 + 5 * i;
            TestPlayer player = arena.player("raised" + delay, x, 0, 0);
            Husk attacker = arena.dummy(x, 0, 1.5, 40);
            arena.after(3, () -> raise(player, DRItems.GUARDIAN_SHIELD.get()));
            Runnable hit = () -> {
                attacker.doHurtTarget(player);
                String when = "Hit " + delay + " ticks after raising the shield: ";
                arena.expect(player.getHealth() == 20, when + "the player should not lose health, but has " + player.getHealth());
                if (delay <= 6) {
                    arena.expect(attacker.getHealth() < 40, when + "the attacker should be hurt by the parry");
                    arena.expect(isStunned(attacker), when + "the attacker should be stunned, but only has " + attacker.getActiveEffects());
                } else {
                    arena.expect(attacker.getHealth() == 40, when + "too late for a parry, but the attacker lost " + (40 - attacker.getHealth()) + " health");
                    arena.expect(attacker.getActiveEffects().isEmpty(), when + "too late for a parry, but the attacker has " + attacker.getActiveEffects());
                }
            };
            arena.after(3 + delay, hit);
        }
        arena.after(50, arena::succeed);
    }

    /**
     * WHAT: A shield raised again before it could fold only blocks. Once it was folded, or if a blow has forced it down, it parries again.
     * WHY: GS-5 (Decision). Otherwise clicking quickly would parry everything.
     * HOW: Four players hold the shield up. Three let go of it for 1, 5 and 6 ticks, raise it again and are hit 2 ticks later. With the fourth one the server takes it down, as a
     * heavy blow does, and it is raised again in the next tick. All must stay unhurt, but only the last two may parry.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_quickClickingIsNoEndlessParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] down = {1, 5, 6, 1};
        for (int i = 0; i < down.length; i++) {
            boolean forced = i == 3;
            boolean parries = down[i] >= 6 || forced;
            double x = -9 + 6 * i;
            String what = "Down for " + down[i] + " ticks" + (forced ? ", because a blow forced it down: " : ": ");
            TestPlayer player = arena.player("clicker" + i, x, 0, 0);
            Husk attacker = arena.dummy(x, 0, 1.5, 40);
            raise(player, DRItems.GUARDIAN_SHIELD.get());
            arena.after(ONLY_BLOCKING, () -> {
                if (forced) {
                    ShieldReactions.interruptBlocking(player);
                } else {
                    player.release();
                }
                arena.expect(!player.isUsingItem(), "Set-up: the shield should be down");
            });
            arena.after(ONLY_BLOCKING + down[i], player::rightClick);
            arena.after(ONLY_BLOCKING + down[i] + 2, () -> {
                attacker.doHurtTarget(player);
                arena.expect(player.getHealth() == 20, what + "the player should not lose health, but has " + player.getHealth());
                arena.expect(attacker.getHealth() < 40 == parries, what + "the shield should " + (parries ? "parry" : "only block") + ", but the attacker lost " + (40 - attacker.getHealth()) + " health");
            });
        }
        arena.after(ONLY_BLOCKING + 15, arena::succeed);
    }

    /**
     * WHAT: Whoever died with the shield raised parries with the first raise of the new life already.
     * WHY: GS-3 (Guide). The new player has the number of the old one, so the shield of the old one could be mistaken for a shield that is still folding.
     * HOW: A player dies while holding the shield up, comes back 10 ticks later, raises a shield again and is hit 2 ticks after that.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_parriesRightAfterARespawn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("mortal", 0, 0, -3);
        raise(player, DRItems.GUARDIAN_SHIELD.get());
        arena.after(30, () -> {
            arena.expect(player.isBlocking(), "Set-up: the shield should be up");
            player.kill();
        });
        arena.after(40, () -> {
            TestPlayer reborn = player.respawn(arena.at(0, 0, 0));
            Husk attacker = arena.dummy(0, 0, 1.5, 40);
            arena.after(2, () -> raise(reborn, DRItems.GUARDIAN_SHIELD.get()));
            arena.after(4, () -> {
                attacker.doHurtTarget(reborn);
                arena.expect(reborn.getHealth() == 20, "The player should not lose health, but has " + reborn.getHealth());
                arena.expect(attacker.getHealth() < 40, "The first raise after a death should parry, but it only blocked");
                arena.succeed();
            });
        });
    }

    /**
     * WHAT: A sword hit of another player is parried too, and even a blow that would kill does no damage.
     * WHY: GS-3 (Guide). "Block an attack just before impact, redirecting the enemy's force back upon them".
     * HOW: One player is hit with a netherite sword, another by a mob for 1000 damage, both 4 ticks after raising the shield.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_parriesPlayersAndDeadlyBlows(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer duellist = arena.player("duellist", -3, 0, 0);
        TestPlayer attacker = arena.player("attacker", -3, 0, 2);
        attacker.hold(Items.NETHERITE_SWORD);
        attacker.face(duellist.getEyePosition());
        TestPlayer hero = arena.player("hero", 3, 0, 0);
        Husk giant = arena.dummy(3, 0, 1.5, 40);
        raise(duellist, DRItems.GUARDIAN_SHIELD.get());
        raise(hero, DRItems.GUARDIAN_SHIELD.get());
        arena.after(JUST_IN_TIME, () -> {
            attacker.leftClick(duellist);
            hero.hurt(DamageSource.mobAttack(giant), 1000);
            arena.expect(duellist.getHealth() == 20, "The parried sword hit should do no damage, health is " + duellist.getHealth());
            arena.expect(attacker.getHealth() < 20 && isStunned(attacker), "The attacking player should be hurt and stunned, has health " + attacker.getHealth() + " and effects " + attacker.getActiveEffects());
            arena.expect(hero.getHealth() == 20, "Even a deadly blow should be parried, health is " + hero.getHealth());
            arena.expect(giant.getHealth() < 40, "The attacker of the deadly blow should be hurt");
            arena.succeed();
        });
    }

    /**
     * WHAT: An attack from behind cannot be parried: it hurts the player and does nothing to the attacker.
     * WHY: GS-4 (Decision). Parry only from the front.
     * HOW: Two players raise the shield at the same time and are hit 4 ticks later, one from the front, one from behind.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_parriesOnlyFromTheFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer facing = arena.player("facing", -3, 0, 0);
        TestPlayer surprised = arena.player("surprised", 3, 0, 0);
        Husk front = arena.dummy(-3, 0, 1.5, 40);
        Husk behind = arena.dummy(3, 0, -1.5, 40);
        raise(facing, DRItems.GUARDIAN_SHIELD.get());
        raise(surprised, DRItems.GUARDIAN_SHIELD.get());
        arena.after(JUST_IN_TIME, () -> {
            front.doHurtTarget(facing);
            behind.doHurtTarget(surprised);
            arena.expect(facing.getHealth() == 20 && front.getHealth() < 40, "Set-up: the hit from the front should be parried");
            arena.expect(behind.getHealth() == 40 && behind.getActiveEffects().isEmpty(), "The attacker from behind was parried: it lost " + (40 - behind.getHealth()) + " health, effects " + behind.getActiveEffects());
            arena.expect(surprised.getHealth() < 20, "The hit from behind should hurt the player");
            arena.succeed();
        });
    }

    /**
     * WHAT: Magic can be parried too: raised just before evoker fangs bite, the shield saves the player and strikes back at an evoker close by.
     * WHY: GS-2, GS-3 (Guide, Decision).
     * HOW: Fangs snap in front of a player who has just raised the shield, with the evoker standing 4 blocks away. The player must stay
     * unhurt, the evoker must be hurt and stunned.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_parriesMagic(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("player", 0, 0, -2);
        Mob evoker = arena.passive(EntityType.EVOKER, 0, 0, 2);
        float before = evoker.getHealth();
        Vec3 pos = arena.at(0, 0, -1.4);
        arena.add(new EvokerFangs(arena.level(), pos.x, pos.y, pos.z, 0, 0, evoker));
        float[] lowest = {20};
        arena.everyTick(() -> lowest[0] = Math.min(lowest[0], player.getHealth()));
        arena.after(4, () -> raise(player, DRItems.GUARDIAN_SHIELD.get())); // the fangs bite 8 ticks after they appeared
        arena.after(20, () -> {
            arena.expect(evoker.getHealth() < before && isStunned(evoker), "The evoker should be hurt and stunned by the parry");
            arena.expect(lowest[0] == 20, "The parry should protect the player, but they lost " + (20 - lowest[0]) + " health");
            arena.succeed();
        });
    }

    /**
     * WHAT: Parrying an arrow protects the player, but only an archer close by feels the parry. One far away is left alone.
     * WHY: GS-10 (Decision).
     * HOW: Two players parry an arrow each, one shot from 4 blocks away, one from 15. Both must stay unhurt. The near archer must be hurt
     * and stunned, the far one must not.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_parryDoesNotReachFarArchers(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer nearTarget = arena.player("nearTarget", -8, 0, 0);
        TestPlayer farTarget = arena.player("farTarget", 8, 0, 0);
        Mob nearArcher = arena.passive(EntityType.PILLAGER, -8, 0, 4); // a skeleton would burn in the sun
        Mob farArcher = arena.passive(EntityType.PILLAGER, 8, 0, 15);
        arena.after(5, () -> {
            raise(nearTarget, DRItems.GUARDIAN_SHIELD.get());
            raise(farTarget, DRItems.GUARDIAN_SHIELD.get());
            shootArrow(arena, nearArcher, -8, 2.5);
            shootArrow(arena, farArcher, 8, 2.5); // as if it had been on its way for a while
        });
        arena.after(20, () -> {
            arena.expect(nearTarget.getHealth() == 20 && farTarget.getHealth() == 20, "Both arrows should be blocked, health is " + nearTarget.getHealth() + " and " + farTarget.getHealth());
            arena.expect(nearTarget.heard(DRSounds.GUARDIAN_SHIELD_PARRY.get()) && farTarget.heard(DRSounds.GUARDIAN_SHIELD_PARRY.get()), "Set-up: both players should hear a parry");
            arena.expect(nearArcher.getHealth() < nearArcher.getMaxHealth() && isStunned(nearArcher), "The archer 4 blocks away should be hurt and stunned");
            arena.expect(farArcher.getHealth() == farArcher.getMaxHealth() && farArcher.getActiveEffects().isEmpty(), "The archer 15 blocks away should be left alone, but lost "
                    + (farArcher.getMaxHealth() - farArcher.getHealth()) + " health and has the effects " + farArcher.getActiveEffects());
            arena.succeed();
        });
    }

    /**
     * WHAT: After a parry the shield goes down by itself, and can be raised again right away, even for a second parry. A normal
     * block does not lower it.
     * WHY: GS-7 (Changes).
     * HOW: Parries a hit, checks that the shield is down, right-clicks at once and parries the next hit. A second player who only
     * blocks must still hold the shield up.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_isLoweredByAParryAndReadyAgain(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer parrying = arena.player("parrying", -3, 0, 0);
        TestPlayer blocking = arena.player("blocking", 3, 0, 0);
        Husk first = arena.dummy(-3, 0, 1.5, 40);
        Husk second = arena.dummy(-2, 0, 1.5, 40);
        Husk other = arena.dummy(3, 0, 1.5, 40);
        raise(blocking, DRItems.GUARDIAN_SHIELD.get());
        arena.after(ONLY_BLOCKING, () -> {
            other.doHurtTarget(blocking);
            raise(parrying, DRItems.GUARDIAN_SHIELD.get());
        });
        arena.after(ONLY_BLOCKING + JUST_IN_TIME, () -> {
            arena.expect(blocking.isBlocking(), "A normal block should not lower the shield");
            first.doHurtTarget(parrying);
            arena.expect(first.getHealth() < 40, "Set-up: the first hit should be parried");
        });
        arena.after(ONLY_BLOCKING + JUST_IN_TIME + 1, () -> {
            arena.expect(!parrying.isUsingItem(), "The shield should be down after the parry");
            parrying.rightClick();
            arena.expect(parrying.isUsingItem(), "The shield should go up again right after a parry");
        });
        arena.after(ONLY_BLOCKING + JUST_IN_TIME + 1 + JUST_IN_TIME, () -> {
            second.doHurtTarget(parrying);
            arena.expect(parrying.getHealth() == 20 && second.getHealth() < 40, "The second hit should be parried as well; player health " + parrying.getHealth() + ", attacker lost " + (40 - second.getHealth()));
            arena.succeed();
        });
    }

    /**
     * WHAT: A parry is shown to the player and to everybody who can see them, once, also a parry of magic or of two hits at once. A hit that is only blocked is not.
     * WHY: GS-12 (Decision).
     * HOW: One player parries the hits of two husks in the same moment, one parries evoker fangs, another one raised the shield too early and only blocks, and a fourth one looks on.
     * The movement itself exists only in the players' own games and is covered by unit tests; here all four must be told about each parry exactly once, and nobody about the block.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_everybodySeesAParry(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer parrying = arena.player("parrying", -3, 0, 0);
        TestPlayer blocking = arena.player("blocking", 3, 0, 0);
        TestPlayer bewitched = arena.player("bewitched", 0, 0, 0);
        TestPlayer onlooker = arena.player("onlooker", 0, 0, -4);
        Husk first = arena.dummy(-3, 0, 1.5, 40);
        Husk atOnce = arena.dummy(-2, 0, 1.5, 40);
        Husk other = arena.dummy(3, 0, 1.5, 40);
        Mob evoker = arena.passive(EntityType.EVOKER, 0, 0, 3);
        raise(blocking, DRItems.GUARDIAN_SHIELD.get());
        arena.after(ONLY_BLOCKING + 8 - JUST_IN_TIME, () -> raise(parrying, DRItems.GUARDIAN_SHIELD.get()));
        arena.after(ONLY_BLOCKING, () -> {
            Vec3 pos = arena.at(0, 0, 0.6);
            arena.add(new EvokerFangs(arena.level(), pos.x, pos.y, pos.z, 0, 0, evoker));
        });
        arena.after(ONLY_BLOCKING + 4, () -> raise(bewitched, DRItems.GUARDIAN_SHIELD.get())); // the fangs bite 8 ticks after they appeared
        arena.after(ONLY_BLOCKING + 8, () -> {
            first.doHurtTarget(parrying);
            atOnce.doHurtTarget(parrying);
            other.doHurtTarget(blocking);
            arena.expect(first.getHealth() < 40 && atOnce.getHealth() < 40 && other.getHealth() == 40, "Set-up: the first two hits should be parried, the third one not");
        });
        arena.after(ONLY_BLOCKING + 16, () -> {
            arena.expect(evoker.getHealth() < evoker.getMaxHealth(), "Set-up: the fangs should be parried as well");
            List<Integer> all = Stream.of(parrying.getId(), bewitched.getId()).sorted().toList();
            List<TestPlayer> four = List.of(parrying, blocking, bewitched, onlooker);
            List<Integer> here = four.stream().map(TestPlayer::getId).toList(); // they can also see somebody parry in the arena next door
            for (TestPlayer player : four) {
                List<Integer> parries = player.messages(ShieldParryS2CPacket.class).stream().map(ShieldParryS2CPacket::playerId).filter(here::contains).sorted().toList();
                arena.expect(parries.equals(all), player.getScoreboardName() + " should be told once about the parries of the players " + all + ", but was told about " + parries);
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Everybody who sees the player is told once that an axe has broken their guard. Nobody is told that about an ordinary hit, a parry or an ordinary shield.
     * WHY: GS-14 (Decision).
     * HOW: Husks with axes strike a Guardian Shield that was raised long ago, one that parries, and an ordinary shield; a husk without anything strikes a fourth one. Minecraft lets
     * an axe disable a shield, so the first player cannot raise it any more. The movement itself is covered by unit tests.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_everybodySeesABrokenGuard(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer broken = arena.player("broken", -4.5, 0, 0);
        TestPlayer parrying = arena.player("parrying", -1.5, 0, 0);
        TestPlayer ordinary = arena.player("ordinary", 1.5, 0, 0);
        TestPlayer blocking = arena.player("blocking", 4.5, 0, 0);
        List<TestPlayer> four = List.of(broken, parrying, ordinary, blocking);
        List<Husk> husks = four.stream().map(player -> arena.dummy(arena.relative(player.position()).x, 0, 1.5, 40)).toList();
        husks.subList(0, 3).forEach(husk -> husk.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE)));
        raise(broken, DRItems.GUARDIAN_SHIELD.get());
        raise(ordinary, Items.SHIELD);
        raise(blocking, DRItems.GUARDIAN_SHIELD.get());
        arena.after(ONLY_BLOCKING - JUST_IN_TIME, () -> raise(parrying, DRItems.GUARDIAN_SHIELD.get()));
        arena.after(ONLY_BLOCKING, () -> {
            for (int i = 0; i < 4; i++) {
                husks.get(i).doHurtTarget(four.get(i));
                arena.expect(four.get(i).getHealth() == 20, "Set-up: " + four.get(i).getScoreboardName() + " should not be hurt");
            }
        });
        arena.after(ONLY_BLOCKING + 3, () -> {
            arena.expect(broken.getCooldowns().isOnCooldown(DRItems.GUARDIAN_SHIELD.get()) && husks.get(1).getHealth() < 40 && blocking.isBlocking(), "Set-up: an axe, a parry and an ordinary hit");
            List<Integer> here = four.stream().map(TestPlayer::getId).toList();
            for (TestPlayer player : four) {
                List<GuardBreakS2CPacket> told = player.messages(GuardBreakS2CPacket.class).stream().filter(message -> here.contains(message.playerId())).toList();
                arena.expect(told.size() == 1 && told.get(0).playerId() == broken.getId() && told.get(0).way() == BrokenGuard.DOWN, player.getScoreboardName() + " was told about "
                        + told.stream().map(message -> message.playerId() + " " + message.way()).toList() + " instead of " + broken.getId() + " DOWN");
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: Attacks that go through every shield break the guard too: one from the front pushes the shield back, lightning beats it down. One from behind only lowers it.
     * WHY: GS-14 (Decision).
     * HOW: Three players look to the south and hold the shield up. A shockwave of Thor meets one from the front and one from behind, his lightning strikes the third one.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void guardianShield_isStruckThrough(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        record Hit(TestPlayer player, ThorAttackState attack, double from, List<BrokenGuard> ways) {
        }
        List<Hit> hits = List.of(new Hit(arena.player("front", -4, 0, 0), ThorAttackState.SHOCKWAVE, 2.0D, List.of(BrokenGuard.BACK)),
                new Hit(arena.player("behind", 0, 0, 0), ThorAttackState.SHOCKWAVE, -2.0D, List.of()), new Hit(arena.player("lightning", 4, 0, 0), ThorAttackState.LIGHTNING_ATTACK, -0.5D, List.of(BrokenGuard.DOWN)));
        Husk attacker = arena.dummy(0, 0, -5, 40);
        hits.forEach(hit -> raise(hit.player, DRItems.GUARDIAN_SHIELD.get()));
        arena.after(ONLY_BLOCKING, () -> {
            for (Hit hit : hits) {
                String who = hit.player.getScoreboardName();
                ThorShieldKnockback.hurtWithKnockback(hit.player, attacker, hit.player.position().add(0.0D, 0.0D, hit.from), hit.attack, 0.0D, () -> hit.player.hurt(new RedAttackDamage(attacker, attacker), 2.0F));
                List<BrokenGuard> ways = hit.player.messages(GuardBreakS2CPacket.class).stream().filter(message -> message.playerId() == hit.player.getId()).map(GuardBreakS2CPacket::way).toList();
                arena.expect(hit.player.getHealth() < 20 && !hit.player.isUsingItem(), who + " should be hurt and the shield forced down");
                arena.expect(ways.equals(hit.ways), who + ": the shield should be pushed " + hit.ways + ", but was pushed " + ways);
            }
            arena.succeed();
        });
    }

    /**
     * WHAT: The Guardian Shield protects from the moment of the right-click, an ordinary shield only after a few ticks.
     * WHY: GS-8 (Guide, Decision). "Unleash the shield in a heartbeat".
     * HOW: For 0 to 8 ticks after raising, measures whether a mob's hit still hurts, side by side with an ordinary shield. The first tick with full protection
     * counts.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void guardianShield_protectsFromTheClickOn(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        int[] firstSafe = {99, 99}; // ordinary, Guardian
        for (int delay = 0; delay <= 8; delay++) {
            int ticks = delay;
            for (int kind = 0; kind < 2; kind++) {
                int shield = kind;
                double x = -16 + 4 * delay;
                double z = kind == 0 ? -8 : 8;
                TestPlayer player = arena.player("p" + ticks, x, 0, z);
                Husk attacker = arena.dummy(x, 0, z + 1.5, 100);
                arena.after(3, () -> raise(player, shield == 0 ? Items.SHIELD : DRItems.GUARDIAN_SHIELD.get()));
                arena.after(3 + ticks, () -> {
                    attacker.doHurtTarget(player);
                    if (player.getHealth() == 20) {
                        firstSafe[shield] = Math.min(firstSafe[shield], ticks);
                    }
                });
            }
        }
        arena.after(13, () -> {
            arena.expect(firstSafe[0] > 1 && firstSafe[0] <= 8, "Set-up: an ordinary shield should need a few ticks, needed " + firstSafe[0]);
            arena.expect(firstSafe[1] == 0, "The Guardian Shield should protect at once, but only does so after " + firstSafe[1] + " ticks, an ordinary shield after " + firstSafe[0]);
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- falling

    /**
     * WHAT: Falling with the raised shield does no damage while looking down, no matter how high. Looking ahead, or without the
     * shield, the fall hurts as always.
     * WHY: GS-6 (Guide). "When descending from great heights, direct the shield towards the ground and open it".
     * HOW: One player falls 100 blocks and opens the shield only shortly before landing; one falls 12 blocks with the shield
     * open all the way, looking down but not quite vertically. Two others fall 12 blocks too: one with the shield but looking ahead, one looking down without a shield.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH, timeoutTicks = 200)
    public static void guardianShield_absorbsFallsWhenLookingDown(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer high = arena.player("high", -4, 100, 0);
        TestPlayer low = arena.player("low", -1, 12, 0);
        TestPlayer ahead = arena.player("ahead", 2, 12, 0);
        TestPlayer bare = arena.player("bare", 5, 12, 0);
        high.look(0, 90);
        low.look(0, 75);
        bare.look(0, 90);
        high.hold(DRItems.GUARDIAN_SHIELD.get());
        raise(low, DRItems.GUARDIAN_SHIELD.get());
        raise(ahead, DRItems.GUARDIAN_SHIELD.get());
        // at this speed about half a second before the ground
        arena.when(() -> arena.relative(high.position()).y < 28, high::rightClick);
        boolean[] othersChecked = {false};
        arena.after(5, () -> arena.when(() -> low.isOnGround() && ahead.isOnGround() && bare.isOnGround(), () -> {
            arena.expect(bare.getHealth() < 15, "Set-up: a fall from 12 blocks should hurt without a shield, health is " + bare.getHealth());
            arena.expect(ahead.getHealth() < 15, "Looking ahead, the shield should not soften the fall, health is " + ahead.getHealth());
            arena.expect(low.getHealth() == 20, "Looking down with the shield, a fall from 12 blocks should do no damage, health is " + low.getHealth());
            othersChecked[0] = true;
        }));
        arena.after(6, () -> arena.when(high::isOnGround, () -> {
            arena.expect(high.getHealth() == 20, "Looking down with the shield, a fall from 100 blocks should do no damage, health is " + high.getHealth());
            arena.expect(othersChecked[0], "Set-up: the three who fell only 12 blocks should have landed before");
            arena.after(20, arena::succeed);
        }));
    }

    // ---------------------------------------------------------------- off hand

    /**
     * WHAT: With Mjölnir, the Leviathan Axe or the Draupnir Spear in the main hand, both an ordinary shield and the Guardian
     * Shield in the off hand can be raised and protect.
     * WHY: GS-9 (Changes, Text). "Use Offhand Shield with Relic Weapon".
     * HOW: The key itself exists only in the player's own game and is covered by a unit test. What the server receives from
     * it is "use the off hand item"; all six combinations do that here. A mob's hit must be blocked, and must hurt after the
     * shield was lowered.
     */
    @GameTest(template = Arena.LARGE, batch = BATCH)
    public static void offhandShield_protectsNextToARelicWeapon(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        Item[] weapons = {DRItems.MJOLNIR.get(), DRItems.LEVIATHAN_AXE.get(), DRItems.DRAUPNIR_SPEAR.get()};
        Item[] shields = {Items.SHIELD, DRItems.GUARDIAN_SHIELD.get()};
        for (int i = 0; i < 6; i++) {
            Item weapon = weapons[i % 3];
            Item shield = shields[i / 3];
            String what = shield + " next to " + weapon + ": ";
            double x = -15 + 6 * i;
            TestPlayer player = arena.player("p" + i, x, 0, 0);
            Husk attacker = arena.dummy(x, 0, 1.5, 40);
            player.hold(weapon);
            player.holdOffhand(shield);
            arena.after(2, () -> player.rightClick(InteractionHand.OFF_HAND));
            arena.after(2 + ONLY_BLOCKING, () -> {
                attacker.doHurtTarget(player);
                arena.expect(player.getHealth() == 20, what + "the hit should be blocked, health is " + player.getHealth());
                player.release();
            });
            // hits within half a second of each other do not count in Minecraft
            arena.after(2 + ONLY_BLOCKING + 25, () -> {
                attacker.doHurtTarget(player);
                arena.expect(player.getHealth() < 20, what + "after lowering the shield the hit should hurt");
            });
        }
        arena.after(60, arena::succeed);
    }

    /**
     * WHAT: The Guardian Shield in the off hand also absorbs a fall while the main hand holds the Leviathan Axe or the spear.
     * WHY: GS-6, GS-9 (Guide, Changes). "Falling from any height while looking down with the shield raised".
     * HOW: Players with these weapons fall 12 blocks, looking down, with the off hand shield raised. One more player does the same
     * without raising it and must be hurt.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void offhandShield_absorbsFallsNextToAxeAndSpear(GameTestHelper helper) {
        fallWithOffhandShield(helper, DRItems.LEVIATHAN_AXE.get(), DRItems.DRAUPNIR_SPEAR.get());
    }

    /**
     * WHAT: The Guardian Shield in the off hand also absorbs a fall while the main hand holds Mjölnir.
     * WHY: GS-6, GS-9 (Guide, Changes). "Falling from any height while looking down with the shield raised".
     * HOW: A player holding Mjölnir falls 12 blocks (without having flown with it), looking down, with the off hand shield raised.
     * One more player does the same without raising it and must be hurt.
     */
    @GameTest(template = Arena.SMALL, batch = BATCH)
    public static void offhandShield_absorbsFallsNextToMjolnir(GameTestHelper helper) {
        fallWithOffhandShield(helper, DRItems.MJOLNIR.get());
    }

    private static void fallWithOffhandShield(GameTestHelper helper, Item... weapons) {
        Arena arena = Arena.of(helper);
        TestPlayer closed = arena.player("closed", 5, 12, 0);
        closed.hold(weapons[0]);
        closed.holdOffhand(DRItems.GUARDIAN_SHIELD.get());
        closed.look(0, 90);
        for (int i = 0; i < weapons.length; i++) {
            Item weapon = weapons[i];
            TestPlayer player = arena.player("faller" + i, -4 + 4 * i, 12, 0);
            player.hold(weapon);
            player.holdOffhand(DRItems.GUARDIAN_SHIELD.get());
            player.look(0, 90);
            player.rightClick(InteractionHand.OFF_HAND);
            float[] lowest = {20};
            arena.everyTick(() -> lowest[0] = Math.min(lowest[0], player.getHealth()));
            arena.after(60, () -> {
                arena.expect(player.isOnGround() && player.isUsingItem(), "Set-up: the player should have landed with the shield raised");
                arena.expect(lowest[0] == 20, "With " + weapon + " in the main hand and the shield raised the fall should do no damage, but it cost " + (20 - lowest[0]) + " health");
            });
        }
        arena.after(61, () -> {
            arena.expect(closed.getHealth() < 15, "Set-up: without raising the shield the fall should hurt, health is " + closed.getHealth());
            arena.succeed();
        });
    }

    // ---------------------------------------------------------------- helpers

    private static void raise(TestPlayer player, Item shield) {
        player.hold(shield);
        player.rightClick();
    }

    /** GS-3 only says "stunned". What that means is taken from Motosignir (MO-1): slowness, weakness and nausea, all three. */
    private static boolean isStunned(LivingEntity entity) {
        return entity.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && entity.hasEffect(MobEffects.WEAKNESS) && entity.hasEffect(MobEffects.CONFUSION);
    }

    /** An arrow that flies north towards a player in this column, from z. */
    private static void shootArrow(Arena arena, double x, double z) {
        shootArrow(arena, arena.passive(EntityType.SKELETON, x, 0, z + 1), x, z);
    }

    private static void shootArrow(Arena arena, LivingEntity archer, double x, double z) {
        Vec3 pos = arena.at(x, 1.3, z);
        Arrow arrow = new Arrow(arena.level(), archer);
        arrow.setPos(pos);
        arrow.shoot(0, 0, -1, 1.6F, 0);
        arena.add(arrow);
    }

    /** How many blocked hits the player's client heard (Minecraft announces them with message 29). */
    private static long blockedHits(TestPlayer player) {
        return player.packets(ClientboundEntityEventPacket.class).stream()
                .filter(packet -> packet.getEventId() == 29 && packet.getEntity(player.level) == player).count();
    }
}
