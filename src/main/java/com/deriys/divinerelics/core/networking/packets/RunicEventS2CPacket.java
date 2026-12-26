package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import com.deriys.divinerelics.runic.RunicEvent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client what a runic attack has done, so that it can be seen and heard. */
public class RunicEventS2CPacket {
    private final int playerId;
    private final RunicEvent event;

    public RunicEventS2CPacket(int playerId, RunicEvent event) {
        this.playerId = playerId;
        this.event = event;
    }

    public RunicEventS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), RunicEvent.read(buf));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        this.event.write(buf);
    }

    public RunicEvent event() {
        return this.event;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleRunicEvent(this.playerId, this.event)));
        return true;
    }
}
