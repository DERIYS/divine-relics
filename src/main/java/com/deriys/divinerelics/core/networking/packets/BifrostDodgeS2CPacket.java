package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client that somebody with Bifrost Protection dodges a blow. Where they are drawn right now is where they come from. */
public class BifrostDodgeS2CPacket {
    private final int entityId;
    private final Vec3 to;
    private final Vec3 blow;

    /** @param blow where the blow goes */
    public BifrostDodgeS2CPacket(int entityId, Vec3 to, Vec3 blow) {
        this.entityId = entityId;
        this.to = to;
        this.blow = blow.normalize();
    }

    public BifrostDodgeS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeDouble(this.to.x);
        buf.writeDouble(this.to.y);
        buf.writeDouble(this.to.z);
        buf.writeFloat((float) this.blow.x);
        buf.writeFloat((float) this.blow.y);
        buf.writeFloat((float) this.blow.z);
    }

    public int entityId() {
        return this.entityId;
    }

    public Vec3 to() {
        return this.to;
    }

    /** One block long. */
    public Vec3 blow() {
        return this.blow;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleBifrostDodge(this.entityId, this.to, this.blow)));
        return true;
    }
}
