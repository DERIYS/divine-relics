package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client that somebody has parried with the Guardian Shield. Otherwise it would only see that the shield goes down. */
public class ShieldParryS2CPacket {
    private final int playerId;

    public ShieldParryS2CPacket(int playerId) {
        this.playerId = playerId;
    }

    public ShieldParryS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
    }

    public int playerId() {
        return this.playerId;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleShieldParry(this.playerId)));
        return true;
    }
}
