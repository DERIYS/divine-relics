package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells everybody near that King Hrolf's ship begins to rise, to sink or to lose its ice. The blocks come from the server one by one, this is for the snow, the splinters and the trembling. */
public record HrolfShipS2CPacket(BlockPos middle, Direction looks, int way, int tick) {
    public HrolfShipS2CPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readEnum(Direction.class), buf.readVarInt(), buf.readVarInt());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.middle);
        buf.writeEnum(this.looks);
        buf.writeVarInt(this.way);
        buf.writeVarInt(this.tick);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleHrolfShip(this.middle, this.looks, this.way, this.tick)));
        return true;
    }
}
