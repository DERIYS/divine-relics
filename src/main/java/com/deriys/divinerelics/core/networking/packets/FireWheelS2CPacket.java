package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Tells a client that a fire wheel has hit the ground. It works out all explosions by itself: the big one at the first place, the small ones at the others. */
public class FireWheelS2CPacket {
    private final int playerId;
    private final boolean charged;
    private final Vec3 direction;
    private final List<Vec3> places;

    public FireWheelS2CPacket(int playerId, boolean charged, Vec3 direction, List<Vec3> places) {
        this.playerId = playerId;
        this.charged = charged;
        this.direction = direction;
        this.places = places;
    }

    public FireWheelS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readBoolean(), readPlace(buf), buf.readList(FireWheelS2CPacket::readPlace));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        buf.writeBoolean(this.charged);
        writePlace(buf, this.direction);
        buf.writeCollection(this.places, FireWheelS2CPacket::writePlace);
    }

    private static Vec3 readPlace(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    private static void writePlace(FriendlyByteBuf buf, Vec3 place) {
        buf.writeDouble(place.x);
        buf.writeDouble(place.y);
        buf.writeDouble(place.z);
    }

    public boolean isCharged() {
        return this.charged;
    }

    public List<Vec3> places() {
        return this.places;
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DRClientPacketHandler.handleFireWheel(this.playerId, this.charged, this.direction, this.places)));
        return true;
    }
}
