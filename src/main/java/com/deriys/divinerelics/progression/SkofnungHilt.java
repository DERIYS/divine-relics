package com.deriys.divinerelics.progression;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** What is left of King Hrolf's sword: the key to his grave. It is asleep. Each kind of mini boss that whoever carries it has beaten, now or long ago, lights one of its four runes. */
public class SkofnungHilt extends Gathering {
    public SkofnungHilt(Properties properties) {
        super(properties, BossKind.values().length);
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity holder, int slot, boolean isSelected) {
        if (!level.isClientSide && holder instanceof Player player && holder.tickCount % 10 == 0) {
            for (BossKind kind : BossKind.values()) {
                if (Deeds.isVeteran(player, kind)) {
                    add(stack, 1 << kind.ordinal());
                }
            }
        }
    }
}
