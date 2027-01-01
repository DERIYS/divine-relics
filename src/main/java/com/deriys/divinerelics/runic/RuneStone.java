package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.progression.Bag;
import com.deriys.divinerelics.progression.Treasure;
import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A stone with one of the runic attacks. A right-click with it puts the rune into the weapon it belongs to, for good. */
public class RuneStone extends Treasure {
    private static final String RUNE = "Rune";
    /** So that the dwarves can ask for any light one, or for any heavy one. */
    private static final String HEAVY = "Heavy";
    private static final String GIVEN = "divinerelics_boss_runes";

    public RuneStone(Properties properties) {
        super(properties);
    }

    public static ItemStack of(RunicAttack attack) {
        ItemStack stone = any(attack.heavy);
        stone.getOrCreateTag().putString(RUNE, attack.id());
        return stone;
    }

    /** What the dwarves ask for: whichever light one, or whichever heavy one. */
    public static ItemStack any(boolean heavy) {
        ItemStack stone = new ItemStack(DRItems.RUNE_STONE.get());
        stone.getOrCreateTag().putBoolean(HEAVY, heavy);
        return stone;
    }

    /** Which attack is on this stone, or null. */
    @Nullable
    public static RunicAttack on(ItemStack stone) {
        String written = stone.getTag() == null || !(stone.getItem() instanceof RuneStone) ? "" : stone.getTag().getString(RUNE);
        return Arrays.stream(RunicAttack.values()).filter(attack -> attack.id().equals(written)).findFirst().orElse(null);
    }

    public static boolean isHeavy(ItemStack stone) {
        return stone.getTag() != null && stone.getTag().getBoolean(HEAVY);
    }

    /** Whether a player has this attack neither on a stone nor in a weapon that they carry or keep in their ender chest. */
    public static boolean lacks(Player player, RunicAttack attack) {
        return !Bag.has(player, thing -> on(thing) == attack || Runes.knows(thing, attack));
    }

    /** Whether a boss has given them this one before. It may be in a weapon that lies somewhere else, or is in the air. */
    public static boolean wasGiven(Player player, RunicAttack attack) {
        return PlayerMemory.of(player).getCompound(GIVEN).getBoolean(attack.id());
    }

    /**
     * What a boss gives: the first of its runes that the player has neither now nor has been given before. Whoever stands there with a new weapon, because the old one is lost, gets its runes again.
     *
     * @return nothing if there is none left for them
     */
    public static ItemStack give(Player player, List<RunicAttack> runes) {
        for (RunicAttack attack : runes) {
            if (lacks(player, attack) && (!wasGiven(player, attack) || Bag.has(player, thing -> RunicAttack.Weapon.of(thing) == attack.weapon))) {
                CompoundTag given = PlayerMemory.of(player).getCompound(GIVEN);
                given.putBoolean(attack.id(), true);
                PlayerMemory.of(player).put(GIVEN, given);
                return of(attack);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stone = player.getItemInHand(hand);
        RunicAttack attack = on(stone);
        if (attack == null) {
            return InteractionResultHolder.pass(stone);
        }
        if (!level.isClientSide) {
            List<ItemStack> weapons = new ArrayList<>(player.getInventory().items);
            weapons.addAll(player.getInventory().offhand);
            weapons.removeIf(weapon -> RunicAttack.Weapon.of(weapon) != attack.weapon);
            ItemStack learns = weapons.stream().filter(weapon -> !Runes.knows(weapon, attack)).findFirst().orElse(null);
            if (learns != null) {
                Runes.learn(learns, attack);
                stone.shrink(1);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, attack.heavy ? 0.7F : 1.1F);
            }
            String says = learns != null ? "learned" : weapons.isEmpty() ? "no_weapon" : "known";
            player.displayClientMessage(Component.translatable("item.divinerelics.rune_stone." + says, attack.title(), attack.weapon.title()), true);
        }
        return InteractionResultHolder.sidedSuccess(stone, level.isClientSide);
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stone) {
        RunicAttack attack = on(stone);
        return attack == null ? Component.translatable("item.divinerelics.rune_stone." + (isHeavy(stone) ? "heavy" : "light")) : Component.translatable("item.divinerelics.rune_stone.with", attack.title());
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stone, @Nullable Level level, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        RunicAttack attack = on(stone);
        if (attack != null) {
            lines.add(Component.translatable("item.divinerelics.rune_stone.for_" + (attack.heavy ? "heavy" : "light"), attack.weapon.title()).withStyle(ChatFormatting.GRAY));
            super.appendHoverText(stone, level, lines, flag);
        }
    }

    /** Which picture it has: one for each weapon and weight. */
    public static float picture(ItemStack stone) {
        RunicAttack attack = on(stone);
        return attack == null ? isHeavy(stone) ? 1.0F : 0.0F : attack.weapon.ordinal() * 2 + (attack.heavy ? 1.0F : 0.0F);
    }
}
