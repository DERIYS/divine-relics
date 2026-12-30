package com.deriys.divinerelics.leviathan;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Players whose legs a charged throw has frozen to the ground (LA-21), on the server: they stand where they are, but can do everything else for which one does not need them. Players are moved by their own game,
 * so that has to hold them as well, see {@link com.deriys.divinerelics.entities.client.ice.FrozenLegs}.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class IcedLegs {
    private static final UUID STANDS_STILL = UUID.fromString("7d1c3c52-3f0a-4a4f-9c1b-6f7b2f0f9a31");
    /** Whoever gets so many blocks away all the same, with a hammer or an ender pearl for example, has torn themselves loose. */
    public static final double TEARS = 1.5D;
    private static final Map<UUID, IcedLegs> ALL = new HashMap<>();

    /** The player as this one: after dying it is a new one. */
    private final int id;
    private final int until;
    private final Vec3 place;
    private boolean holds = true;

    private IcedLegs(Player player, int until) {
        this.id = player.getId();
        this.until = until;
        this.place = player.position();
    }

    private static int now(Player player) {
        return player.level.getServer() == null ? 0 : player.level.getServer().getTickCount();
    }

    /** @return for how many ticks their legs are frozen now; 0 if they had only just come free */
    static int freeze(Player player) {
        int ticks = DivineRelicsCommonConfig.CHARGED_LEVIATHAN_LEGS_TIME.get();
        IcedLegs last = ALL.get(player.getUUID());
        if (ticks == 0 || !player.isAlive() || last != null && now(player) < last.until + DivineRelicsCommonConfig.CHARGED_LEVIATHAN_LEGS_REST.get()) {
            return 0;
        }
        player.stopRiding();
        player.stopFallFlying();
        ALL.put(player.getUUID(), new IcedLegs(player, now(player) + ticks));
        change(player, Attributes.MOVEMENT_SPEED, -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        change(player, Attributes.KNOCKBACK_RESISTANCE, 1.0D, AttributeModifier.Operation.ADDITION);
        player.setDeltaMovement(0.0D, Math.min(0.0D, player.getDeltaMovement().y), 0.0D);
        player.hurtMarked = true;
        return ticks;
    }

    /** Whether the ice holds the legs of this one right now. Only the server knows. */
    public static boolean hold(LivingEntity somebody) {
        IcedLegs legs = ALL.isEmpty() || somebody.level.isClientSide ? null : ALL.get(somebody.getUUID());
        return legs != null && legs.holds && legs.id == somebody.getId();
    }

    private static void change(Player player, Attribute what, double by, AttributeModifier.Operation how) {
        AttributeInstance attribute = player.getAttribute(what);
        if (attribute != null) {
            attribute.removeModifier(STANDS_STILL);
            if (by != 0.0D) {
                attribute.addTransientModifier(new AttributeModifier(STANDS_STILL, "Legs frozen to the ground", by, how));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ALL.isEmpty() || event.player.level.isClientSide) {
            return;
        }
        IcedLegs legs = ALL.get(event.player.getUUID());
        if (legs == null || !legs.holds) {
            return;
        }
        if (now(event.player) >= legs.until || !event.player.isAlive() || legs.id != event.player.getId() || legs.place.subtract(event.player.position()).horizontalDistance() > TEARS) {
            legs.holds = false;
            change(event.player, Attributes.MOVEMENT_SPEED, 0.0D, AttributeModifier.Operation.ADDITION);
            change(event.player, Attributes.KNOCKBACK_RESISTANCE, 0.0D, AttributeModifier.Operation.ADDITION);
            return;
        }
        Vec3 movement = event.player.getDeltaMovement();
        event.player.setDeltaMovement(0.0D, Math.min(0.0D, movement.y), 0.0D);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ALL.clear();
    }
}
