package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.progression.Bag;
import com.deriys.divinerelics.util.PlayerMemory;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Which runes a player has ever had, on a stone or in a weapon. So a boss does not give one again only because the weapon is in the air at that moment, or lies at home. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class RuneMemory {
    private static final String HAD = "divinerelics_runes";
    private static final int LOOKS = 20;

    private RuneMemory() {
    }

    private static void note(Player player, RunicAttack attack) {
        CompoundTag had = PlayerMemory.of(player).getCompound(HAD);
        if (!had.getBoolean(attack.id())) {
            had.putBoolean(attack.id(), true);
            PlayerMemory.of(player).put(HAD, had);
        }
    }

    /** Looks at what they carry. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % LOOKS == 0) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                RunicAttack onStone = RuneStone.on(stack);
                RunicAttack.Weapon weapon = RunicAttack.Weapon.of(stack);
                if (onStone != null) {
                    note(player, onStone);
                } else if (weapon != null) {
                    for (boolean heavy : new boolean[]{false, true}) {
                        weapon.attacks(heavy).stream().filter(attack -> Runes.knows(stack, attack)).forEach(attack -> note(player, attack));
                    }
                }
            }
        }
    }

    /** Whether a boss would give them this one: they have it neither now nor had it before. Whoever stands there with a new weapon that lacks it, because the old one is lost, gets it again. */
    public static boolean isOpen(Player player, RunicAttack attack) {
        return RuneStone.lacks(player, attack) && (!PlayerMemory.of(player).getCompound(HAD).getBoolean(attack.id()) || Bag.has(player, thing -> RunicAttack.Weapon.of(thing) == attack.weapon));
    }

    /** @return the first of these runes that is open to them, or nothing */
    public static ItemStack give(Player player, List<RunicAttack> runes) {
        for (RunicAttack attack : runes) {
            if (isOpen(player, attack)) {
                note(player, attack);
                return RuneStone.of(attack);
            }
        }
        return ItemStack.EMPTY;
    }
}
