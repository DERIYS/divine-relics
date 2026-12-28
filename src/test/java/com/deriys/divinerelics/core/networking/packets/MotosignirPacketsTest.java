package com.deriys.divinerelics.core.networking.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What the clients read is what the server wrote. */
class MotosignirPacketsTest {
    @Test
    void theStrikeSurvivesTheWayToTheClient() {
        MotosignirStrikeS2CPacket sent = new MotosignirStrikeS2CPacket(812, true, 12.5F, 400);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sent.toBytes(buf);
        assertEquals(sent, new MotosignirStrikeS2CPacket(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void theStunSurvivesTheWayToTheClient() {
        MotosignirStunS2CPacket sent = new MotosignirStunS2CPacket(99, 20);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sent.toBytes(buf);
        assertEquals(sent, new MotosignirStunS2CPacket(buf));
        assertEquals(0, buf.readableBytes());
    }
}
