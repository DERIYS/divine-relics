package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client how far the fire has climbed up somebody's Blades of Chaos. */
public class BladesChargeS2CPacket {
    private final int playerId;
    private final float charge;
    private final boolean full;

    public BladesChargeS2CPacket(int playerId, float charge, boolean full) {
        this.playerId = playerId;
        this.charge = charge;
        this.full = full;
    }

    public BladesChargeS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readFloat(), buf.readBoolean());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        buf.writeFloat(this.charge);
        buf.writeBoolean(this.full);
    }

    public float charge() {
        return this.charge;
    }

    public boolean isFull() {
        return this.full;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleBladesCharge(this.playerId, this.charge, this.full)));
        return true;
    }
}
