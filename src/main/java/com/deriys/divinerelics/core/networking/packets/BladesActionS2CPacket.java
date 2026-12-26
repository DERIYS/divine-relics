package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client what somebody does with the Blades of Chaos. */
public class BladesActionS2CPacket {
    private final int playerId;
    private final BladesAction action;

    public BladesActionS2CPacket(int playerId, BladesAction action) {
        this.playerId = playerId;
        this.action = action;
    }

    public BladesActionS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), BladesAction.read(buf));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        this.action.write(buf);
    }

    public int playerId() {
        return this.playerId;
    }

    public BladesAction action() {
        return this.action;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleBladesAction(this.playerId, this.action)));
        return true;
    }
}
