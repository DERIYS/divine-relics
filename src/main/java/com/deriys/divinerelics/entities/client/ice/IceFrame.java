package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * What the ice is drawn with in one picture.
 *
 * @param game    the game's own buffers, for the bodies in the ice: they are drawn first
 * @param buffers for the ice and the light on it
 * @param light   draws light into them
 */
@OnlyIn(Dist.CLIENT)
record IceFrame(CameraView view, ClientLevel level, float partialTick, MultiBufferSource.BufferSource game, MultiBufferSource buffers, IceBrush brush, Canvas light) {
}
