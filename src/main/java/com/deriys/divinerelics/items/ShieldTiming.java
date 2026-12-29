package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * From when on the Guardian Shield protects, and how long it parries. Both begin with the click, so that raising it just before the impact is enough. Minecraft
 * lets a shield do nothing at all for the first quarter of a second.
 */
public final class ShieldTiming {
    /** Minecraft lets a shield protect once it has been raised for so many ticks. The Guardian Shield gets them as a head start. */
    private static final int HEAD_START = 5;
    /** So many ticks the shield needs to fold. Until then it cannot be opened anew, or clicking quickly would parry everything. */
    private static final int FOLDS_IN = 6;

    /**
     * When players last held the shield up, in the time of the world. Their own age would not do: after a death the game takes the new player for the old one,
     * but counts the age anew. Only touched on the server thread.
     */
    private static final Map<Player, Long> LAST_UP = new WeakHashMap<>();

    private ShieldTiming() {
    }

    /** Somebody starts to use an item. */
    public static void onRaise(LivingEntityUseItemEvent.Start event) {
        if (event.getItem().getItem() instanceof GuardianShield) {
            boolean tooSoon = event.getEntity() instanceof Player player && !player.level.isClientSide && isFolding(player);
            // Raised again too soon, it counts as raised so long ago that it only blocks.
            event.setDuration(event.getDuration() - HEAD_START - (tooSoon ? DivineRelicsCommonConfig.GUARDIAN_SHIELD_PARRY_WINDOW.get() + 1 : 0));
        }
    }

    private static boolean isFolding(Player player) {
        Long lastUp = LAST_UP.get(player);
        return lastUp != null && player.level.getGameTime() - lastUp < FOLDS_IN;
    }

    /** Whether somebody who holds the shield up has raised it recently enough for a parry. */
    static boolean isJustRaised(Player player) {
        return player.getTicksUsingItem() - HEAD_START <= DivineRelicsCommonConfig.GUARDIAN_SHIELD_PARRY_WINDOW.get();
    }

    /** Once per tick, on the server. */
    public static void track(Player player) {
        if (GuardianShield.isHeldUp(player)) {
            LAST_UP.put(player, player.level.getGameTime());
        }
    }

    /** The shield was taken down by a parry or a heavy blow, not by its owner: it is ready for the next parry right away. */
    static void makeReady(Player player) {
        LAST_UP.remove(player);
    }
}
