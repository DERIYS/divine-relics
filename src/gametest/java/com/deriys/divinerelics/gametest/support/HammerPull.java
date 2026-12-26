package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Brings players up into the sky the way they get there in the game: they throw Mjölnir and let it pull them. */
public final class HammerPull {
    private static final int FULL_CHARGE = 15;

    private HammerPull() {
    }

    /**
     * The player throws the hammer straight up and is pulled after it. A throw is never quite straight, so after the catch they are put back
     * above the place where they started.
     *
     * @param afterCatch called high up in the air, when the player has caught the hammer. In creative mode the hand is empty then.
     */
    public static void up(Arena arena, TestPlayer player, Runnable afterCatch) {
        Vec3 start = player.position();
        if (!player.getMainHandItem().is(DRItems.MJOLNIR.get())) {
            player.hold(DRItems.MJOLNIR.get());
        }
        player.look(0, -90);
        player.holdRightClickFor(FULL_CHARGE, () -> {
            List<ThrownMjolnir> own = arena.find(ThrownMjolnir.class).stream().filter(hammer -> hammer.getOwner() == player).toList();
            arena.expect(own.size() == 1, "Set-up: one hammer of " + player.getName().getString() + " should be flying, but there are " + own.size());
            arena.after(6, () -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // creative players still hold theirs
                player.setShiftKeyDown(true);
                player.rightClickWithEmptyHand();
                player.setShiftKeyDown(false);
                arena.when(() -> own.get(0).isRemoved(), () -> {
                    player.setPos(start.x, player.getY(), start.z);
                    player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                    afterCatch.run();
                });
            });
        });
    }

    /** Waits until the player begins to fall, and then puts a floor under them so that they fall only {@code blocks} blocks deep. */
    public static void fallOnly(Arena arena, TestPlayer player, int blocks, Runnable whenTheFloorIsThere) {
        arena.when(() -> player.getDeltaMovement().y < 0, () -> {
            Vec3 middle = arena.relative(player.position());
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    arena.setBlock((int) Math.floor(middle.x) + x, (int) Math.floor(middle.y) - blocks - 1, (int) Math.floor(middle.z) + z, Blocks.STONE);
                }
            }
            whenTheFloorIsThere.run();
        });
    }
}
