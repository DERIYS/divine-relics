package com.deriys.divinerelics.core.networking.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpearStrikeS2CPacketTest {
    @Test
    void survivesTheWayToTheClient() {
        FriendlyByteBuf sent = new FriendlyByteBuf(Unpooled.buffer());
        new SpearStrikeS2CPacket(1_234_567).toBytes(sent);
        assertEquals(1_234_567, new SpearStrikeS2CPacket(sent).playerId());
        assertEquals(0, sent.readableBytes(), "Something is left over");
    }
}
