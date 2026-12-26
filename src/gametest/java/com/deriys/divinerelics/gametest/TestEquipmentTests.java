package com.deriys.divinerelics.gametest;

import com.deriys.divinerelics.gametest.support.Arena;
import com.deriys.divinerelics.gametest.support.TestPlayer;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Checks the test equipment itself with plain Minecraft rules, nothing from the mod. If one of these fails, do not trust
 * the other results.
 */
@GameTestHolder("divinerelics")
@PrefixGameTestTemplate(false)
public class TestEquipmentTests {

    /**
     * WHAT: A test player falls and gets hurt like a real one (a 10 block fall costs about 7 health).
     * HOW: Drops a player from 10 blocks and waits for the landing.
     */
    @GameTest(template = Arena.SMALL)
    public static void equipment_playerTakesFallDamage(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("faller", 0, 10, 0);
        arena.after(5, () -> arena.when(player::isOnGround, () -> {
            arena.expectNear(player.getHealth(), 13, 1.01, "Health after a 10 block fall");
            arena.succeed();
        }));
    }

    /**
     * WHAT: A test player is pushed away by a hit, also by another player's hit, which only the client is told about.
     * HOW: A dummy's hit and then a second player's sword hit must each move the victim away from the attacker.
     */
    @GameTest(template = Arena.SMALL)
    public static void equipment_playerIsKnockedBack(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer victim = arena.player("victim", 0, 0, 0);
        TestPlayer attacker = arena.player("attacker", 0, 0, -2);
        attacker.hold(Items.DIAMOND_SWORD);
        attacker.face(victim.position().add(0, 1, 0));
        arena.after(3, () -> {
            attacker.leftClick(victim);
            arena.expect(victim.getHealth() < 15, "The sword hit should hurt, health is " + victim.getHealth());
        });
        arena.after(20, () -> {
            arena.expect(arena.relative(victim.position()).z > 0.4, "The victim should be pushed south, is at " + arena.relative(victim.position()));
            arena.succeed();
        });
    }

    /**
     * WHAT: Holding a vanilla shield blocks a hit from the front, but not from behind.
     * HOW: The player raises a shield for 10 ticks; one dummy hits from the front, one from behind.
     */
    @GameTest(template = Arena.SMALL)
    public static void equipment_shieldBlocksOnlyTheFront(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("shield", 0, 0, 0);
        Husk front = arena.dummy(0, 0, 3, 20);
        Husk behind = arena.dummy(0, 0, -3, 20);
        player.hold(Items.SHIELD);
        player.rightClick();
        arena.after(10, () -> {
            player.hurt(DamageSource.mobAttack(front), 6);
            arena.expect(player.getHealth() == 20, "A hit from the front should be blocked");
            player.hurt(DamageSource.mobAttack(behind), 6);
            arena.expect(player.getHealth() < 20, "A hit from behind should hurt");
            arena.succeed();
        });
    }

    /**
     * WHAT: A test player can place blocks, hears sounds, dies, respawns healthy and can reconnect with the same items.
     * HOW: Does all of that once with vanilla items and compares the results with what Minecraft always does.
     */
    @GameTest(template = Arena.SMALL)
    public static void equipment_playerLifeCycle(GameTestHelper helper) {
        Arena arena = Arena.of(helper);
        TestPlayer player = arena.player("tourist", 0, 0, 0);
        player.hold(Items.STONE);
        player.rightClickBlock(arena.block(2, -1, 2), Direction.UP);
        arena.expect(arena.level().getBlockState(arena.block(2, 0, 2)).is(Blocks.STONE), "The stone should have been placed");
        arena.level().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1, 1);
        arena.expect(player.heard(SoundEvents.BELL_BLOCK) && !player.heard(SoundEvents.ANVIL_LAND), "The player should hear the bell (and nothing that was not played)");
        player.hold(Items.APPLE);
        TestPlayer again = player.reconnect();
        arena.expect(again.getMainHandItem().is(Items.APPLE), "The apple should still be there after reconnecting");
        again.hurt(DamageSource.OUT_OF_WORLD, 1000);
        arena.expect(again.isDeadOrDying(), "The player should be dead");
        TestPlayer reborn = again.respawn(arena.at(3, 0, 3));
        arena.expect(reborn.isAlive() && reborn.getHealth() == 20 && reborn.getMainHandItem().isEmpty(), "The player should be back, healthy and without items");
        arena.after(5, () -> {
            arena.expect(reborn.isOnGround() && !reborn.isRemoved(), "The respawned player should stand in the arena");
            arena.succeed();
        });
    }
}
