package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells the others that a player strikes the ground with the Draupnir Spear to make the thrown ones explode. The player's own game knows it already. */
public class SpearStrikeS2CPacket {
    private final int playerId;

    public SpearStrikeS2CPacket(int playerId) {
        this.playerId = playerId;
    }

    public SpearStrikeS2CPacket(FriendlyByteBuf buf) {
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
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleSpearStrike(this.playerId)));
        return true;
    }
}
