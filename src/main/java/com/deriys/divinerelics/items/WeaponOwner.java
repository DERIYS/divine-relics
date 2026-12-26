package com.deriys.divinerelics.items;

import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownLeviathanAxe;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;

/**
 * The relic weapons belong to whoever holds them first: only their owner can pick them up, and they never hurt their owner's teammates
 * when they are thrown.
 */
public final class WeaponOwner {
    private WeaponOwner() {
    }

    public static boolean canHaveOne(Item item) {
        return item instanceof Mjolnir || item instanceof DraupnirSpear || item instanceof LeviathanAxe;
    }

    public static void bind(Entity entity, ItemStack itemStack) {
        CompoundTag nbt = itemStack.getOrCreateTag();
        nbt.putString("OwnerUUID", entity.getUUID().toString());
        nbt.putString("OwnerNickname", entity.getDisplayName().getString());
    }

    /** The UUID of the owner, or nothing if the weapon is free. */
    public static String of(ItemStack itemStack) {
        // getTag(), not getOrCreateTag(): this is called for every item picked up by any player, and creating an
        // empty tag made every picked-up stack incompatible (non-stackable) with the same untagged item.
        CompoundTag nbt = itemStack == null ? null : itemStack.getTag();
        return nbt == null ? "" : nbt.getString("OwnerUUID");
    }

    /** Whether the player may pick this up. A weapon without an owner belongs to them from now on. */
    public static boolean claim(Player player, ItemStack itemStack) {
        String owner = of(itemStack);
        if (canHaveOne(itemStack.getItem()) && owner.isEmpty()) {
            bind(player, itemStack);
            return true;
        }
        return owner.isEmpty() || owner.equals(player.getUUID().toString());
    }

    public static boolean isThrownWeapon(Entity entity) {
        return entity instanceof ThrownMjolnir || entity instanceof ThrownDraupnirSpear || entity instanceof ThrownLeviathanAxe;
    }

    /** Whether a thrown weapon leaves this creature alone: Mjölnir its own thrower, all of them the thrower's teammates. */
    public static boolean spares(LivingEntity target, @Nullable Entity attacker, @Nullable Entity weapon) {
        return weapon instanceof ThrownMjolnir hammer && hammer.getOwner() == target
                || attacker instanceof Player player && isThrownWeapon(weapon) && hasTeammate(player, target);
    }
}
