package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import com.deriys.divinerelics.items.BrokenGuard;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client that a hard hit has broken somebody's guard, and which way it pushed the Guardian Shield. Otherwise it would only see that the shield goes down. */
public class GuardBreakS2CPacket {
    private final int playerId;
    private final BrokenGuard way;

    public GuardBreakS2CPacket(int playerId, BrokenGuard way) {
        this.playerId = playerId;
        this.way = way;
    }

    public GuardBreakS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readEnum(BrokenGuard.class));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        buf.writeEnum(this.way);
    }

    public int playerId() {
        return this.playerId;
    }

    public BrokenGuard way() {
        return this.way;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleGuardBreak(this.playerId, this.way)));
        return true;
    }
}
