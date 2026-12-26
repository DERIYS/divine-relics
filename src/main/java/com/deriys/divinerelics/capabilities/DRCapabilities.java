package com.deriys.divinerelics.capabilities;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.leviathan.LeviathanBinding;
import com.deriys.divinerelics.capabilities.leviathan.LeviathanBindingProvider;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBinding;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpears;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.capabilities.teammates.Teammates;
import com.deriys.divinerelics.capabilities.teammates.TeammatesProvider;
import com.deriys.divinerelics.capabilities.thor.FightsThor;
import com.deriys.divinerelics.capabilities.thor.FightsThorProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;

import java.util.function.BiConsumer;

/** The data this mod keeps on players and creatures. */
public final class DRCapabilities {
    private DRCapabilities() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.register(MjolnirBinding.class);
        event.register(Teammates.class);
        event.register(LeviathanBinding.class);
        event.register(StuckSpears.class);
        event.register(FightsThor.class);
    }

    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof LivingEntity livingEntity) {
            if (!livingEntity.getCapability(StuckSpearsProvider.STUCK_SPEARS).isPresent()) {
                event.addCapability(new ResourceLocation(DivineRelics.MODID, "stuck_spears"), new StuckSpearsProvider());
            }
        }

        if (event.getObject() instanceof Player player) {
            if (!player.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).isPresent()) {
                event.addCapability(new ResourceLocation(DivineRelics.MODID, "mjolnirbinding"), new MjolnirBindingProvider());
            }
            if (!player.getCapability(TeammatesProvider.TEAMMATES).isPresent()) {
                event.addCapability(new ResourceLocation(DivineRelics.MODID, "drteammates"), new TeammatesProvider());
            }
            if (!player.getCapability(LeviathanBindingProvider.LEVIATHAN_BINDING).isPresent()) {
                event.addCapability(new ResourceLocation(DivineRelics.MODID, "leviathanbinding"), new LeviathanBindingProvider());
            }
            if (!player.getCapability(FightsThorProvider.FIGHTS_THOR).isPresent()) {
                event.addCapability(new ResourceLocation(DivineRelics.MODID, "fightsthor"), new FightsThorProvider());
            }
        }
    }

    /**
     * A new player object is made after a death, but also when a player leaves the End. The data goes along in both cases; before, coming
     * back from the End wiped teammates and weapon bindings.
     */
    public static void carryOver(Player original, Player player) {
        // The Forge pattern for reading the removed player's capabilities; revive() would also bring back the dead entity itself.
        original.reviveCaps();
        try {
            copy(original, player, MjolnirBindingProvider.MJOLNIR_BINDING, MjolnirBinding::copyFrom);
            copy(original, player, TeammatesProvider.TEAMMATES, Teammates::copyFrom);
            copy(original, player, LeviathanBindingProvider.LEVIATHAN_BINDING, LeviathanBinding::copyFrom);
            copy(original, player, FightsThorProvider.FIGHTS_THOR, FightsThor::copyFrom);
        } finally {
            original.invalidateCaps();
        }
    }

    private static <T> void copy(Player from, Player to, Capability<T> capability, BiConsumer<T, T> copyFrom) {
        from.getCapability(capability).ifPresent(old -> to.getCapability(capability).ifPresent(fresh -> copyFrom.accept(fresh, old)));
    }
}
