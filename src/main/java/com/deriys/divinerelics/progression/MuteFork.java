package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.init.DRItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

/**
 * A tuning fork that has no tone yet. It takes one from every kind of mini boss that its bearer beats from now on, and with all four it becomes Motosignir. It writes down how many each player had beaten when they
 * took it, so that it also hears a victory of which they only learn when they are back from the dead.
 */
public class MuteFork extends Gathering {
    private static final String BEFORE = "Before";

    public MuteFork(Properties properties) {
        super(properties, BossKind.values().length);
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity holder, int slot, boolean isSelected) {
        super.inventoryTick(stack, level, holder, slot, isSelected); // two with different tones become one
        if (level.isClientSide || !(holder instanceof Player player) || holder.tickCount % 10 != 0 || stack.isEmpty()) {
            return;
        }
        CompoundTag before = stack.getOrCreateTagElement(BEFORE);
        String bearer = player.getUUID().toString();
        if (!before.contains(bearer)) {
            before.putIntArray(bearer, Arrays.stream(BossKind.values()).mapToInt(kind -> Deeds.beaten(player, kind)).toArray());
        }
        int[] beaten = before.getIntArray(bearer);
        for (BossKind kind : BossKind.values()) {
            if (kind.ordinal() < beaten.length && Deeds.beaten(player, kind) > beaten[kind.ordinal()] && !has(stack, kind.ordinal())) {
                add(stack, 1 << kind.ordinal());
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.6F + 0.2F * kind.ordinal());
            }
        }
        if (isWhole(stack, this)) {
            this.wakes(stack, player);
        }
    }

    private void wakes(ItemStack stack, Player player) {
        Inventory bag = player.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            if (bag.getItem(i) == stack) {
                bag.setItem(i, new ItemStack(DRItems.MOTOSIGNIR.get()));
                player.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
                player.sendSystemMessage(Component.translatable("item.divinerelics.mute_fork.wakes").withStyle(ChatFormatting.GOLD));
                return;
            }
        }
    }
}
