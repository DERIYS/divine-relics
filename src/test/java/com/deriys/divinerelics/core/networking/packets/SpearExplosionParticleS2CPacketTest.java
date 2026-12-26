package com.deriys.divinerelics.core.networking.packets;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SpearExplosionParticleS2CPacketTest {
    /** What the client reads is what the server wrote: written again, it gives the same bytes. */
    @ParameterizedTest
    @EnumSource(SpearExplosionParticleS2CPacket.Kind.class)
    void survivesTheWayToTheClient(SpearExplosionParticleS2CPacket.Kind kind) {
        FriendlyByteBuf sent = new FriendlyByteBuf(Unpooled.buffer());
        new SpearExplosionParticleS2CPacket(kind, new Vec3(-12.25D, 71.5D, 1.0E6D), new Vec3(0.0D, -0.6D, 0.8D)).toBytes(sent);
        byte[] expected = new byte[sent.readableBytes()];
        sent.getBytes(0, expected);

        FriendlyByteBuf again = new FriendlyByteBuf(Unpooled.buffer());
        new SpearExplosionParticleS2CPacket(sent).toBytes(again);
        assertEquals(0, sent.readableBytes(), "the client leaves a part of the message unread");
        byte[] actual = new byte[again.readableBytes()];
        again.getBytes(0, actual);
        assertArrayEquals(expected, actual);
    }
}
