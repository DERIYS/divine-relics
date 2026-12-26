package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a player for how long each of their runic attacks still has to rest. */
public class RunicRestS2CPacket {
    /** Never trust the length in the message: this is far more than there are. */
    private static final int MOST = 64;

    private final int[] rests;

    public RunicRestS2CPacket(int[] rests) {
        this.rests = rests;
    }

    public RunicRestS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarIntArray(MOST));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarIntArray(this.rests);
    }

    public int[] rests() {
        return this.rests;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleRunicRest(this.rests)));
        return true;
    }
}
