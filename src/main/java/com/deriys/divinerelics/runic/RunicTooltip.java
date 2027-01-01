package com.deriys.divinerelics.runic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** What a weapon tells about the runic attacks in it. */
public final class RunicTooltip {
    private RunicTooltip() {
    }

    public static void add(ItemStack stack, List<Component> components) {
        for (boolean heavy : new boolean[]{false, true}) {
            RunicAttack attack = Runes.in(stack, heavy);
            if (attack != null) {
                components.add(Component.literal(heavy ? "Heavy rune: " : "Light rune: ").append(attack.title()).withStyle(ChatFormatting.GRAY));
            } else if (RunicAttack.Weapon.of(stack) != null) {
                components.add(Component.literal(heavy ? "Heavy rune: none yet" : "Light rune: none yet").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }
}
