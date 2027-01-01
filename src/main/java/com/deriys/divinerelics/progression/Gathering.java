package com.deriys.divinerelics.progression;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Something that is only whole with all its parts, such as the pieces of the seed. It remembers which ones it has, so all of them need only one place in the bag: several of them join there by themselves, as far as their parts are different. */
public class Gathering extends Treasure {
    /** One bit for each part. */
    private static final String PARTS = "Parts";
    private static final int JOINS_EVERY = 10;

    private final int parts;

    /** @param parts how many it needs */
    public Gathering(Properties properties, int parts) {
        super(properties.stacksTo(1));
        this.parts = parts;
    }

    public static int getParts(ItemStack stack) {
        return stack.getTag() == null ? 0 : stack.getTag().getInt(PARTS);
    }

    private static boolean isWhole(ItemStack stack) {
        return stack.getItem() instanceof Gathering thing && getParts(stack) == thing.all();
    }

    /** Whether this is such a thing with all its parts. */
    public static boolean isWhole(ItemStack stack, Item thing) {
        return stack.is(thing) && isWhole(stack);
    }

    private int all() {
        return (1 << this.parts) - 1;
    }

    /** One with only this part, counted from 0. */
    public static ItemStack of(Item thing, int part) {
        ItemStack stack = new ItemStack(thing);
        add(stack, 1 << part);
        return stack;
    }

    public static ItemStack whole(Item thing) {
        ItemStack stack = new ItemStack(thing);
        add(stack, ((Gathering) thing).all());
        return stack;
    }

    public static boolean has(ItemStack stack, int part) {
        return (getParts(stack) >> part & 1) != 0;
    }

    static void add(ItemStack stack, int parts) {
        if ((getParts(stack) | parts) != getParts(stack)) {
            stack.getOrCreateTag().putInt(PARTS, getParts(stack) | parts);
        }
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity holder, int slot, boolean isSelected) {
        if (level.isClientSide || getParts(stack) == 0 || holder.tickCount % JOINS_EVERY != 0 || !(holder instanceof Player player)) {
            return;
        }
        boolean isBehind = false;
        for (ItemStack other : player.getInventory().items) { // the first one in the bag takes what it lacks from all behind it, and leaves them what it has already
            if (other == stack) {
                isBehind = true;
            } else if (isBehind && other.is(this) && (getParts(other) & ~getParts(stack)) != 0) {
                int both = getParts(other) & getParts(stack);
                add(stack, getParts(other));
                if (both == 0) {
                    other.shrink(1);
                } else {
                    other.getOrCreateTag().putInt(PARTS, both);
                }
            }
        }
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return isWhole(stack);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        for (int part = 0; part < this.parts; part++) {
            boolean has = has(stack, part);
            lines.add(Component.literal(has ? "✔ " : "- ").append(Component.translatable(this.getDescriptionId() + ".part." + part)).withStyle(has ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        }
    }
}
