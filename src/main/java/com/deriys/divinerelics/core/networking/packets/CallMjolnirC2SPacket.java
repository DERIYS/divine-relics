package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** A player calls the hammers they have thrown. */
public class CallMjolnirC2SPacket {
    /** Whether the player wants to go to the hammer, instead of the hammer coming to the player. */
    private final boolean pull;

    public CallMjolnirC2SPacket(boolean pull) {
        this.pull = pull;
    }

    public CallMjolnirC2SPacket(FriendlyByteBuf buf) {
        this(buf.readBoolean());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBoolean(this.pull);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            ServerLevel serverLevel = player.getLevel();
            if (this.pull ? HammerFlight.pullToHammer(player) : HammerFlight.hasJustBeenPulled(player)) {
                return;
            }

            player.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).ifPresent(binding -> {
                for (String id : List.copyOf(binding.getAll())) {
                    if (serverLevel.getEntity(UUID.fromString(id)) instanceof ThrownMjolnir hammer) {
                        hammer.call();
                    }
                }
            });
        });
        return true;
    }
}
