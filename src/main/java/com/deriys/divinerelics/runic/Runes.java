package com.deriys.divinerelics.runic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Which runic attacks a weapon knows, and which light and which heavy one is chosen. It is written down in the weapon itself. One that the dwarves have just made knows a single light one; the others come from
 * {@link RuneStone}s. One without any list was made before there were stones, or comes from the creative menu: it knows all of them.
 */
public final class Runes {
    private static final String LIGHT = "LightRune";
    private static final String HEAVY = "HeavyRune";
    private static final String KNOWN = "KnownRunes";

    private Runes() {
    }

    /** A relic as it comes from the anvil. */
    public static ItemStack forged(Item relic) {
        ItemStack stack = new ItemStack(relic);
        RunicAttack.Weapon weapon = RunicAttack.Weapon.of(stack);
        if (weapon != null) {
            ListTag known = new ListTag();
            known.add(StringTag.valueOf(first(weapon).id()));
            stack.getOrCreateTag().put(KNOWN, known);
        }
        return stack;
    }

    /** What every weapon knows from the beginning. */
    public static RunicAttack first(RunicAttack.Weapon weapon) {
        return switch (weapon) {
            case LEVIATHAN_AXE -> RunicAttack.STRIKE_OF_THE_UTGARD;
            case DRAUPNIR_SPEAR -> RunicAttack.HULDRA_CHARGE;
            case BLADES_OF_CHAOS -> RunicAttack.CYCLONE_OF_CHAOS;
            case MJOLNIR -> RunicAttack.THUNDERS_DRUM;
        };
    }

    public static boolean knows(ItemStack stack, RunicAttack attack) {
        if (RunicAttack.Weapon.of(stack) != attack.weapon) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(KNOWN, Tag.TAG_LIST) || tag.getList(KNOWN, Tag.TAG_STRING).contains(StringTag.valueOf(attack.id()));
    }

    /** From now on the weapon knows this one too, and has it chosen. */
    static void learn(ItemStack stack, RunicAttack attack) {
        if (!knows(stack, attack)) {
            stack.getOrCreateTag().getList(KNOWN, Tag.TAG_STRING).add(StringTag.valueOf(attack.id()));
            put(stack, attack);
        }
    }

    private static List<RunicAttack> known(ItemStack stack, boolean heavy) {
        RunicAttack.Weapon weapon = RunicAttack.Weapon.of(stack);
        return weapon == null ? List.of() : weapon.attacks(heavy).stream().filter(attack -> knows(stack, attack)).toList();
    }

    /** The attack in this weapon, or {@code null} if it is no relic with runic attacks or knows none of this kind yet. */
    @Nullable
    public static RunicAttack in(ItemStack stack, boolean heavy) {
        List<RunicAttack> attacks = known(stack, heavy);
        CompoundTag tag = stack.getTag();
        String written = tag == null ? "" : tag.getString(heavy ? HEAVY : LIGHT);
        return attacks.stream().filter(attack -> attack.id().equals(written)).findFirst().orElse(attacks.isEmpty() ? null : attacks.get(0));
    }

    /** The next one of the same kind that it knows, for whoever wants to change. */
    @Nullable
    public static RunicAttack after(ItemStack stack, boolean heavy) {
        RunicAttack now = in(stack, heavy);
        if (now == null) {
            return null;
        }
        List<RunicAttack> attacks = known(stack, heavy);
        return attacks.get((attacks.indexOf(now) + 1) % attacks.size());
    }

    /** @return whether this weapon knows this attack */
    public static boolean put(ItemStack stack, RunicAttack attack) {
        if (!knows(stack, attack)) {
            return false;
        }
        stack.getOrCreateTag().putString(attack.heavy ? HEAVY : LIGHT, attack.id());
        return true;
    }
}
