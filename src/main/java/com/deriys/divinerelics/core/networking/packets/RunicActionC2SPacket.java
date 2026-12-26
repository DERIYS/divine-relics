package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.runic.RunicAction;
import com.deriys.divinerelics.runic.RunicServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player begins a runic attack, or lets go of the button that held it. */
public class RunicActionC2SPacket {
    private final RunicAction action;

    public RunicActionC2SPacket(RunicAction action) {
        this.action = action;
    }

    public RunicActionC2SPacket(FriendlyByteBuf buf) {
        this(RunicAction.read(buf));
    }

    public void toBytes(FriendlyByteBuf buf) {
        this.action.write(buf);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                RunicServer.handle(player, this.action);
            }
        });
        return true;
    }
}
