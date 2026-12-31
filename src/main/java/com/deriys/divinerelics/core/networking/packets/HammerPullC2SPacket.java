package com.deriys.divinerelics.core.networking.packets;

import com.deriys.divinerelics.flight.HammerFlight;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** A player's own game has moved them on by one step of their flight with Mjölnir. It comes right before Minecraft's message about where they are now. */
public class HammerPullC2SPacket {
    /** The longest way through a mountain has about half as many blocks. Minecraft does not take messages that are much larger. */
    private static final int MOST_BLOCKS = 2000;

    private final int hammerId;
    @Nullable
    private final Vec3 way;
    private final long[] cleared;

    private HammerPullC2SPacket(int hammerId, @Nullable Vec3 way, long[] cleared) {
        this.hammerId = hammerId;
        this.way = way;
        this.cleared = cleared;
    }

    /** The hammer pulls them. @param way on which that game has taken all blocks away, from where the player was */
    public static HammerPullC2SPacket step(int hammerId, Vec3 way) {
        return new HammerPullC2SPacket(hammerId, way, new long[0]);
    }

    /** The hammer does not pull them, or not any more. @param cleared all blocks that game has taken away, once at the end of the pull */
    public static HammerPullC2SPacket free(int hammerId, LongSet cleared) {
        return new HammerPullC2SPacket(hammerId, null, cleared.longStream().limit(MOST_BLOCKS).toArray());
    }

    public HammerPullC2SPacket(FriendlyByteBuf buf) {
        this.hammerId = buf.readVarInt();
        this.way = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
        this.cleared = this.way == null ? buf.readLongArray(null, MOST_BLOCKS) : new long[0];
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeVarInt(this.hammerId);
        buf.writeBoolean(this.way != null);
        if (this.way != null) {
            buf.writeDouble(this.way.x);
            buf.writeDouble(this.way.y);
            buf.writeDouble(this.way.z);
        } else {
            buf.writeLongArray(this.cleared);
        }
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null && this.way != null) {
                HammerFlight.hearStep(player, this.hammerId, this.way);
            } else if (player != null) {
                HammerFlight.hearFreeStep(player, this.hammerId, this.cleared);
            }
        });
        return true;
    }
}
