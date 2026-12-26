package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import com.deriys.divinerelics.runic.RunicAction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client which runic attack somebody begins. */
public class RunicActionS2CPacket {
    private final int playerId;
    private final RunicAction action;

    public RunicActionS2CPacket(int playerId, RunicAction action) {
        this.playerId = playerId;
        this.action = action;
    }

    public RunicActionS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), RunicAction.read(buf));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        this.action.write(buf);
    }

    public int playerId() {
        return this.playerId;
    }

    public RunicAction action() {
        return this.action;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleRunicAction(this.playerId, this.action)));
        return true;
    }
}
