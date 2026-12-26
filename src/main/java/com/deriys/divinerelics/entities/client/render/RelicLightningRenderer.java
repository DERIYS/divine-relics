package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.RelicLightning;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Random;

/**
 * The lightning of the relics and of Thor: three thin strands that wind around each other and meet where they strike, in a small ring of light. Minecraft's own is a white
 * beam, more than a block wide, in which nothing else can be seen.
 */
public class RelicLightningRenderer extends EntityRenderer<LightningBolt> {
    private static final int STRANDS = 3;
    private static final int GLOW = 0x96D7FF;
    /** How high it reaches into the sky, in blocks. */
    private static final double HEIGHT = 110.0D;
    /** The length of the lowest piece between two kinks. They get longer towards the sky, where nobody looks closely. */
    private static final double KINK = 0.9D;
    /** How far a kink may be off the straight line. */
    private static final double WILD = 0.21D;
    /** Half the thickness of the strand in the middle. */
    private static final double WIDTH = 0.028D;
    /** How far the outer strands are from the middle one, on the ground and above. */
    private static final double FOOT = 0.12D;
    private static final double SPREAD = 0.31D;
    /** From this distance on it grows with the distance, or it could not be seen any more. */
    private static final double NEAR = 14.0D;
    /** The ring of light on the ground: how long it lasts in ticks, and how wide it gets, in blocks. */
    private static final double RING_TIME = 7.0D;
    private static final double RING_START = 0.35D;
    private static final double RING_END = 1.35D;
    private static final int RING_PARTS = 24;

    public RelicLightningRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightningBolt bolt, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        double distance = Math.sqrt(this.entityRenderDispatcher.distanceToSqr(bolt));
        double size = Mth.clamp(distance / NEAR, 1.0D, 7.0D);
        double thickness = WIDTH * size * Mth.clamp(distance / 6.0D, 0.35D, 1.0D); // thinner right in front of the eyes
        OptionalDouble surface = bolt instanceof RelicLightning lightning ? lightning.ground() : OptionalDouble.empty();
        double ground = surface.orElse(bolt.getY()) - bolt.getY();
        double time = (bolt.tickCount + partialTick) / RING_TIME;
        if (surface.isPresent() && time < 1.0D) {
            ring(buffers.getBuffer(UnshadedRenderType.LIGHTNING), poseStack.last().pose(), ground + 0.03D, time);
        }
        List<LightningArc.Piece> pieces = new ArrayList<>();
        for (int strand = 0; strand < STRANDS; strand++) {
            // Another shape in every tick.
            Random random = new Random(bolt.seed + bolt.tickCount * 7919L + strand * 104729L);
            double direction = Math.PI * 2.0D * strand / (STRANDS - 1) + bolt.seed % 7;
            double aside = strand == 0 ? 0.0D : 1.0D;
            double width = strand == 0 ? thickness : thickness * 0.7D;
            Vec3 last = place(direction, aside * FOOT * size, ground);
            double step = KINK * size;
            for (double height = 0.0D; height < HEIGHT; step = Math.min(step * 1.045D, 7.0D * size)) {
                height += step;
                double wild = WILD * step / KINK;
                Vec3 next = place(direction, aside * Math.min(1.0D, 0.4D + height / 6.0D) * SPREAD * step / KINK, ground + height)
                        .add(wild * (2.0D * random.nextDouble() - 1.0D), 0.0D, wild * (2.0D * random.nextDouble() - 1.0D));
                pieces.add(new LightningArc.Piece(last, next, width, width, 1.0F, false));
                last = next;
            }
        }
        // The glow has to be finished before the core gets its buffer: the core is drawn on top of it.
        LightningArc.drawGlow(buffers.getBuffer(UnshadedRenderType.LIGHTNING), poseStack.last().pose(), pieces, 3.0D, GLOW, 0.42F);
        LightningArc.drawCore(buffers.getBuffer(UnshadedRenderType.LIGHTNING_CORE), poseStack.last().pose(), pieces);
    }

    /** A light blue disc that goes out while a ring runs outwards from it. */
    private static void ring(VertexConsumer buffer, Matrix4f matrix, double height, double time) {
        double spread = 1.0D - (1.0D - time) * (1.0D - time);
        double outer = Mth.lerp(spread, RING_START, RING_END);
        double inner = outer - 0.14D * (1.0D - 0.5D * time);
        float alpha = (float) (1.0D - time);
        for (int i = 0; i < RING_PARTS; i++) {
            double from = Math.PI * 2.0D * i / RING_PARTS;
            double to = Math.PI * 2.0D * (i + 1) / RING_PARTS;
            flat(buffer, matrix, from, to, 0.0D, inner, height, 0.32F * alpha * alpha);
            flat(buffer, matrix, from, to, inner, outer, height, 0.85F * alpha);
        }
    }

    private static void flat(VertexConsumer buffer, Matrix4f matrix, double from, double to, double inner, double outer, double height, float alpha) {
        double[][] corners = {{from, inner}, {from, outer}, {to, outer}, {to, inner}};
        for (double[] corner : corners) {
            buffer.vertex(matrix, (float) (Math.cos(corner[0]) * corner[1]), (float) height, (float) (Math.sin(corner[0]) * corner[1]))
                    .color(GLOW >> 16 & 255, GLOW >> 8 & 255, GLOW & 255, (int) (alpha * 255.0F)).endVertex();
        }
    }

    private static Vec3 place(double direction, double aside, double height) {
        return new Vec3(Math.cos(direction) * aside, height, Math.sin(direction) * aside);
    }

    @Override
    public ResourceLocation getTextureLocation(LightningBolt bolt) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
