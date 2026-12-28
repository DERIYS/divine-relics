package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * A player strikes Motosignir.
 *
 * @param radius   how far its wave will reach, from the server's settings
 * @param cooldown in so many ticks it can be used again
 */
public record MotosignirStrikeS2CPacket(int playerId, boolean offHand, float radius, int cooldown) {
    public MotosignirStrikeS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readVarInt());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        buf.writeBoolean(this.offHand);
        buf.writeFloat(this.radius);
        buf.writeVarInt(this.cooldown);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        supplier.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleMotosignirStrike(this)));
        return true;
    }
}
