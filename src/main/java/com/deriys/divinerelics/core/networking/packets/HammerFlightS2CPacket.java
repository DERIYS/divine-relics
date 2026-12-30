package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import com.deriys.divinerelics.flight.HammerFlight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells a client that Mjölnir begins to pull a player, or that the pull is over. */
public class HammerFlightS2CPacket {
    private final int playerId;
    private final int kind;
    private final int duration;
    private final Vec3 heading;
    private final int hammerId;
    private final Vec3 hammerPlace;
    private final Vec3 hammerMotion;

    /**
     * @param duration     in ticks; when a pull is over, 1 if the hammer stuck in a block and 0 if it was in the air
     * @param hammerMotion how it flies on, for games that do not know the hammer, because it is too far away
     */
    public HammerFlightS2CPacket(int playerId, HammerFlight.Kind kind, int duration, Vec3 heading, int hammerId, Vec3 hammerPlace, Vec3 hammerMotion) {
        this(playerId, kind.ordinal(), duration, heading, hammerId, hammerPlace, hammerMotion);
    }

    private HammerFlightS2CPacket(int playerId, int kind, int duration, Vec3 heading, int hammerId, Vec3 hammerPlace, Vec3 hammerMotion) {
        this.playerId = playerId;
        this.kind = kind;
        this.duration = duration;
        this.heading = heading;
        this.hammerId = hammerId;
        this.hammerPlace = hammerPlace;
        this.hammerMotion = hammerMotion;
    }

    public HammerFlightS2CPacket(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readByte(), buf.readVarInt(), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readVarInt(),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.playerId);
        buf.writeByte(this.kind);
        buf.writeVarInt(this.duration);
        buf.writeFloat((float) this.heading.x);
        buf.writeFloat((float) this.heading.y);
        buf.writeFloat((float) this.heading.z);
        buf.writeVarInt(this.hammerId);
        buf.writeDouble(this.hammerPlace.x);
        buf.writeDouble(this.hammerPlace.y);
        buf.writeDouble(this.hammerPlace.z);
        buf.writeDouble(this.hammerMotion.x);
        buf.writeDouble(this.hammerMotion.y);
        buf.writeDouble(this.hammerMotion.z);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                DRClientPacketHandler.handleHammerFlight(this.playerId, HammerFlight.Kind.values()[this.kind], this.duration, this.heading, this.hammerId, this.hammerPlace, this.hammerMotion)));
        return true;
    }
}
