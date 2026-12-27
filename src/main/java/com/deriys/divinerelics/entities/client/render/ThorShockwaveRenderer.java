package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThorShockwave;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Thor's shockwave: a crest of lightning that leans forward while it runs, and the glowing cracks it leaves in the ground. */
public class ThorShockwaveRenderer extends EntityRenderer<ThorShockwave> {
    private static final int CRACKS = 3;

    public ThorShockwaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ThorShockwave wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        float strength = wave.strength(partialTick);
        if (wave.trail().isEmpty() || strength <= 0.0F) {
            return;
        }
        Vec3 middle = wave.getPosition(partialTick);
        Vec3 forward = wave.direction();
        // Another shape in every tick, like all of the relics' lightning.
        Random random = new Random(wave.getId() * 341873L + wave.tickCount * 7919L);
        double[] heights = wave.groundAt(partialTick);
        for (int i = 0; i < heights.length; i++) {
            heights[i] -= middle.y;
        }
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        List<LightningArc.Piece> pieces = new ArrayList<>();
        LightningCrest.grow(buffer, matrix, pieces, random, forward, ThorShockwave.HALF_WIDTH, heights, strength);
        this.cracks(pieces, wave, middle, strength);
        LightningCrest.finish(buffer, matrix, pieces);
    }

    /** What is left of it in the ground where it was. The cracks stay where they are and slowly go out. */
    private void cracks(List<LightningArc.Piece> pieces, ThorShockwave wave, Vec3 middle, float strength) {
        Vec3 forward = wave.direction();
        int length = wave.trail().size();
        for (int crack = 0; crack < CRACKS; crack++) {
            Vec3 last = null;
            int age = 0;
            for (Iterator<Vec3> places = wave.trail().iterator(); places.hasNext(); age++) {
                Vec3 place = places.next();
                // The same place always gets the same kink.
                Random kink = new Random(Double.doubleToLongBits(place.x * 31.0D + place.z) + crack * 104729L);
                double aside = (crack - 1) * 0.8D + 0.5D * (kink.nextDouble() - 0.5D);
                Vec3 next = new Vec3(place.x - forward.z * aside - middle.x, place.y - middle.y + 0.05D, place.z + forward.x * aside - middle.z);
                if (last != null) {
                    float alpha = strength * (1.0F - (float) age / length);
                    pieces.add(new LightningArc.Piece(last, next, 0.042D * alpha, 0.042D * alpha, alpha, age > 3));
                }
                last = next;
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ThorShockwave wave) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
