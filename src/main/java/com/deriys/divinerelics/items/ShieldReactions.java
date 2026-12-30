package com.deriys.divinerelics.items;

import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.GuardBreakS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ShieldParryS2CPacket;
import com.deriys.divinerelics.core.networking.packets.StopShieldUseS2CPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

public final class ShieldReactions {
    private static final Map<Player, Item> PENDING_PARRY_RELEASES = new WeakHashMap<>();
    /** Whose shield has just blocked an axe, with that shield. Whether the axe disables it is up to Minecraft, which does that right afterwards and tells nobody. */
    private static final Map<Player, Item> STRUCK_BY_AXE = new WeakHashMap<>();
    private static final int SHIELD_DISABLE_TICKS = 100;

    private ShieldReactions() {
    }

    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.getUseAnimation() == UseAnim.BLOCK;
    }

    public static boolean canUseOffhandShield(Player player) {
        Item weapon = player.getMainHandItem().getItem();
        return isShield(player.getOffhandItem())
                && (weapon instanceof LeviathanAxe || weapon instanceof DraupnirSpear || weapon instanceof Mjolnir || weapon instanceof BladesOfChaos)
                && BladesOfChaos.allows(player, player.getOffhandItem())
                && !player.getCooldowns().isOnCooldown(player.getOffhandItem().getItem());
    }

    public static void queueParryRelease(Player player) {
        if (player.level.isClientSide) {
            return;
        }
        boolean first = PENDING_PARRY_RELEASES.put(player, player.getUseItem().getItem()) == null; // several attacks in one tick are one parry
        if (first && player instanceof ServerPlayer) {
            DRMessages.sendToTrackingEntityAndSelf(new ShieldParryS2CPacket(player.getId()), player);
        }
    }

    /** Runs after damage processing so lowering the shield cannot undo the hit's block or parry detection. */
    public static void finishParry(Player player) {
        Item shield = PENDING_PARRY_RELEASES.remove(player);
        if (shield != null) {
            clearParriedShieldCooldown(player, shield);
            if (isShield(player.getUseItem()) || !player.isUsingItem()) {
                interruptBlocking(player);
            }
        }
    }

    public static void releaseParry(Player player, Item shield) {
        clearParriedShieldCooldown(player, shield);
        interruptBlocking(player);
    }

    private static void clearParriedShieldCooldown(Player player, Item shield) {
        // Vanilla axe blocking may have disabled the shield while hurt() was still processing the parry.
        if (player.getCooldowns().isOnCooldown(shield)) {
            player.getCooldowns().removeCooldown(shield);
        }
    }

    public static void interruptBlocking(Player player) {
        PENDING_PARRY_RELEASES.remove(player);
        ShieldTiming.makeReady(player);
        player.stopUsingItem();
        if (player instanceof ServerPlayer serverPlayer) {
            DRMessages.sendToPlayer(new StopShieldUseS2CPacket(), serverPlayer);
        }
    }

    /**
     * A hard hit forces the shield down.
     *
     * @param weapon the way the weapon goes
     */
    public static void breakGuard(Player player, Vec3 weapon) {
        if (player.getUseItem().getItem() instanceof GuardianShield) {
            showBroken(player, BrokenGuard.of(player, weapon));
        }
        interruptBlocking(player);
    }

    /**
     * Something hits somebody through their shield, which goes down as well. That only looks like a broken guard if the shield was in the way.
     *
     * @param from where the hit comes from
     */
    public static void strikeThrough(Player player, Vec3 from, Vec3 weapon) {
        if (GuardianShield.isInFront(player, from)) {
            breakGuard(player, weapon);
        } else {
            interruptBlocking(player);
        }
    }

    private static void showBroken(Player player, BrokenGuard way) {
        if (player instanceof ServerPlayer) {
            DRMessages.sendToTrackingEntityAndSelf(new GuardBreakS2CPacket(player.getId(), way), player);
        }
    }

    /** The shield has blocked this attack, and it was no parry. */
    public static void onBlocked(Player player, DamageSource attack) {
        ItemStack shield = player.getUseItem();
        if (shield.getItem() instanceof GuardianShield && attack.getDirectEntity() instanceof LivingEntity attacker
                && attacker.getMainHandItem().canDisableShield(shield, player, attacker)) {
            STRUCK_BY_AXE.put(player, shield.getItem());
        }
    }

    /** An axe comes down from above. Runs after damage processing, like {@link #finishParry}. */
    public static void finishAxe(Player player) {
        Item shield = STRUCK_BY_AXE.remove(player);
        if (shield != null && player.getCooldowns().isOnCooldown(shield)) {
            showBroken(player, BrokenGuard.DOWN);
        }
    }

    /** It also cannot be used for a while. */
    public static void disableBlocking(Player player, Item shield, Vec3 weapon) {
        player.getCooldowns().addCooldown(shield, SHIELD_DISABLE_TICKS);
        breakGuard(player, weapon);
        player.level.broadcastEntityEvent(player, (byte) 30); // the sound of a broken shield
    }
}
