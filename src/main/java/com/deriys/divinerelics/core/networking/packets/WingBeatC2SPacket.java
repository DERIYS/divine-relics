package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.progression.reward.ValkyrieWings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** The Valkyrie Wings of a player have beaten. */
public class WingBeatC2SPacket {
    public WingBeatC2SPacket() {
    }

    public WingBeatC2SPacket(FriendlyByteBuf buf) {
    }

    public void toBytes(FriendlyByteBuf buf) {
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> ValkyrieWings.beat(context.getSender()));
        return true;
    }
}
