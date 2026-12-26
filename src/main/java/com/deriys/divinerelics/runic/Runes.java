package com.deriys.divinerelics.runic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** Which light and which heavy runic attack a weapon has. It is written down in the weapon itself; one that nobody has changed has the first ones. */
public final class Runes {
    private static final String LIGHT = "LightRune";
    private static final String HEAVY = "HeavyRune";

    private Runes() {
    }

    /** The attack in this weapon, or {@code null} if it is no relic with runic attacks. */
    @Nullable
    public static RunicAttack in(ItemStack stack, boolean heavy) {
        RunicAttack.Weapon weapon = RunicAttack.Weapon.of(stack);
        if (weapon == null) {
            return null;
        }
        List<RunicAttack> attacks = weapon.attacks(heavy);
        CompoundTag tag = stack.getTag();
        String written = tag == null ? "" : tag.getString(heavy ? HEAVY : LIGHT);
        return attacks.stream().filter(attack -> attack.id().equals(written)).findFirst().orElse(attacks.get(0));
    }

    /** The other one of the same kind, for whoever wants to change. */
    @Nullable
    public static RunicAttack after(ItemStack stack, boolean heavy) {
        RunicAttack now = in(stack, heavy);
        if (now == null) {
            return null;
        }
        List<RunicAttack> attacks = now.weapon.attacks(heavy);
        return attacks.get((attacks.indexOf(now) + 1) % attacks.size());
    }

    /** @return whether this attack belongs to this weapon */
    public static boolean put(ItemStack stack, RunicAttack attack) {
        if (RunicAttack.Weapon.of(stack) != attack.weapon) {
            return false;
        }
        stack.getOrCreateTag().putString(attack.heavy ? HEAVY : LIGHT, attack.id());
        return true;
    }
}
