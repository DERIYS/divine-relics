package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.entity.ThorLightningTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import static com.deriys.divinerelics.entities.entity.ThorLightningTrap.CORNERS;
import static com.deriys.divinerelics.entities.entity.ThorLightningTrap.RINGS;

/** The red circle on the ground. It fills from the middle; when it is full, lightning strikes. */
public class ThorLightningTrapRenderer extends EntityRenderer<ThorLightningTrap> {
    private static final int RED = 0xE0241F;
    private static final int BRIGHT_RED = 0xFF5A48;
    /** Above the ground, so the two do not flicker through each other. */
    private static final float LIFT = 0.05F;
    private static final float RIM = 0.06F;

    public ThorLightningTrapRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ThorLightningTrap trap, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        float progress = trap.progress(partialTick);
        if (progress >= 1.0F) {
            return;
        }
        float size = Mth.clamp((trap.tickCount + partialTick) / 3.0F, 0.0F, 1.0F);
        float pulse = 0.5F + 0.5F * Mth.sin((trap.tickCount + partialTick) * 0.7F);
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        for (int ring = 0; ring < RINGS; ring++) { // in rings, so it lies on the ground even over a step
            this.band(buffer, matrix, trap, size * ring / RINGS, size * (ring + 1) / RINGS, RED, 0.24F + 0.12F * pulse, 0.30F + 0.14F * pulse);
        }
        float full = size * progress;
        this.band(buffer, matrix, trap, full * 0.6F, full, BRIGHT_RED, 0.0F, 0.55F);
        this.band(buffer, matrix, trap, size * (1.0F - RIM), size, BRIGHT_RED, 0.95F, 0.95F);
        this.band(buffer, matrix, trap, size, size * (1.0F + 2.0F * RIM), BRIGHT_RED, 0.35F, 0.0F);
    }

    /** A ring between two distances from the middle, as parts of the radius. */
    private void band(VertexConsumer buffer, Matrix4f matrix, ThorLightningTrap trap, float inner, float outer, int color, float innerAlpha, float outerAlpha) {
        for (int corner = 0; corner < CORNERS; corner++) {
            this.vertex(buffer, matrix, trap, corner, inner, color, innerAlpha);
            this.vertex(buffer, matrix, trap, corner, outer, color, outerAlpha);
            this.vertex(buffer, matrix, trap, corner + 1, outer, color, outerAlpha);
            this.vertex(buffer, matrix, trap, corner + 1, inner, color, innerAlpha);
        }
    }

    private void vertex(VertexConsumer buffer, Matrix4f matrix, ThorLightningTrap trap, int corner, float part, int color, float alpha) {
        float angle = Mth.TWO_PI * corner / CORNERS;
        float distance = trap.radius() * part;
        buffer.vertex(matrix, Mth.cos(angle) * distance, height(trap.heights(), corner % CORNERS, part) + LIFT, Mth.sin(angle) * distance)
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
    }

    private static float height(float[] heights, int corner, float part) {
        float ring = Math.min(RINGS, part * RINGS);
        int inside = Math.min(RINGS - 1, (int) ring);
        float low = inside == 0 ? heights[0] : heights[1 + (inside - 1) * CORNERS + corner];
        return Mth.lerp(ring - inside, low, heights[1 + inside * CORNERS + corner]);
    }

    @Override
    public ResourceLocation getTextureLocation(ThorLightningTrap trap) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
