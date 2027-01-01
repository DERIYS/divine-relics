package com.deriys.divinerelics.progression;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Something that one does not get a second time so easily: whatever happens to it on the ground, it lies there until somebody picks it up. It says what it is good for. */
public class Treasure extends Item {
    public Treasure(Properties properties) {
        super(properties.fireResistant());
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    /** No cactus and no explosion breaks it, only the void does. */
    @Override
    public boolean canBeHurtBy(@NotNull DamageSource source) {
        return source.isBypassInvul();
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        lines.add(Component.translatable(this.getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
    }
}
