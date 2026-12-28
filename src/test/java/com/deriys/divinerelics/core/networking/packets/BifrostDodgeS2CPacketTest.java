package com.deriys.divinerelics.core.networking.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BifrostDodgeS2CPacketTest {
    @Test
    void arrivesAsItWasSent() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        new BifrostDodgeS2CPacket(4711, new Vec3(12.5D, -61.0625D, 30000000.25D), new Vec3(0.0D, 0.0D, -3.0D)).toBytes(buffer);
        BifrostDodgeS2CPacket arrived = new BifrostDodgeS2CPacket(buffer);
        assertEquals(4711, arrived.entityId());
        assertEquals(new Vec3(12.5D, -61.0625D, 30000000.25D), arrived.to());
        assertEquals(new Vec3(0.0D, 0.0D, -1.0D), arrived.blow());
        assertEquals(0, buffer.readableBytes());
    }
}
