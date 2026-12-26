package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.blades.BladesAction;
import com.deriys.divinerelics.blades.BladesServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player begins or breaks off an attack with the Blades of Chaos. */
public class BladesActionC2SPacket {
    private final BladesAction action;

    public BladesActionC2SPacket(BladesAction action) {
        this.action = action;
    }

    public BladesActionC2SPacket(FriendlyByteBuf buf) {
        this(BladesAction.read(buf));
    }

    public void toBytes(FriendlyByteBuf buf) {
        this.action.write(buf);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                BladesServer.handle(player, this.action);
            }
        });
        return true;
    }
}
