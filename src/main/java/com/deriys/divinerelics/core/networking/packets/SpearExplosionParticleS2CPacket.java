package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.core.networking.DRClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Shows the burst of a Draupnir Spear, or one of its smaller relatives. */
public class SpearExplosionParticleS2CPacket {
    public enum Kind {
        /** A spear bursts. */
        BLAST,
        /** The wielder strikes the ground to make the spears burst. */
        STRIKE,
        /** A spear goes into a creature. */
        HIT
    }

    private final Kind kind;
    private final Vec3 place;
    private final Vec3 direction;

    /** @param direction the way the spear flew; only matters for {@link Kind#HIT} */
    public SpearExplosionParticleS2CPacket(Kind kind, Vec3 place, Vec3 direction) {
        this.kind = kind;
        this.place = place;
        this.direction = direction;
    }

    public SpearExplosionParticleS2CPacket(FriendlyByteBuf buf) {
        kind = buf.readEnum(Kind.class);
        place = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        direction = new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeEnum(kind);
        buf.writeDouble(place.x);
        buf.writeDouble(place.y);
        buf.writeDouble(place.z);
        buf.writeFloat((float) direction.x);
        buf.writeFloat((float) direction.y);
        buf.writeFloat((float) direction.z);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                DRClientPacketHandler.handleSpearExplosion(kind, place, direction)));
        return true;
    }
}
