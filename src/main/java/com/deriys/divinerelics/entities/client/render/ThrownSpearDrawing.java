package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a thrown Draupnir Spear. It flies at full length with its cloth whirling around it. When it hits, the lower half slides
 * into the ring under the cloth, and what is left is the {@code thrown_draupnir_spear_item} model.
 * <p>
 * The parts that slide are cut off at the ring, not squeezed: the pixels keep their size.
 */
@OnlyIn(Dist.CLIENT)
public final class ThrownSpearDrawing {
    /** The parts of the full-length spear; no item uses them by name, see {@link DraupnirSpearItemRenderer.Models}. */
    private static final ResourceLocation UPPER_HALF = part("thrown");
    private static final ResourceLocation RING_GLOW = part("thrown_glow");
    private static final ResourceLocation SHAFT = part("thrown_shaft");
    private static final ResourceLocation SHAFT_GLOW = part("thrown_shaft_glow");
    static final ResourceLocation[] PARTS = {UPPER_HALF, RING_GLOW, SHAFT, SHAFT_GLOW};

    /** How long the spear takes to become short after it has hit something. */
    static final double SLIDE_SECONDS = 0.2D;
    /** How far the end of the spear moves meanwhile, in model units. */
    static final float SLIDE = 25.5F;
    /** The upper half stands on the ground of its model, but was cut out of the whole spear at this height. */
    private static final float RING_HEIGHT = 11.0F;
    /** The glowing ring of the lower half reaches the ring under the cloth this much before the end. */
    private static final float RING_ARRIVES = SLIDE - 0.5F;
    /** Where the strips of the cloth begin in their models, and the middle of their thickness. */
    private static final float CLOTH_X = 8.75F;
    private static final float CLOTH_Z = 7.5F;

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final int VERTEX_SIZE = 8;

    /** Created once: creating an ItemStack per spear per frame also fires a capability event. */
    private static ItemStack stack;

    private ThrownSpearDrawing() {
    }

    private static ResourceLocation part(String name) {
        return new ResourceLocation(DivineRelics.MODID, "item/draupnir_spear/" + name);
    }

    /** How far the lower half has slid in, 0 to 1: starts and ends gently. */
    static double slidIn(double secondsSinceHit) {
        double part = Math.max(0.0D, Math.min(1.0D, secondsSinceHit / SLIDE_SECONDS));
        return part * part * (3.0D - 2.0D * part);
    }

    /**
     * @param poseStack       at the centre of the short spear's model, whose tip points up
     * @param secondsSinceHit less than 0 while it flies
     */
    public static void draw(PoseStack poseStack, MultiBufferSource buffer, int packedLight, double secondsSinceHit) {
        if (stack == null) {
            stack = new ItemStack(DRItems.THROWN_DRAUPNIR_SPEAR.get());
        }
        Minecraft minecraft = Minecraft.getInstance();
        double slidIn = slidIn(secondsSinceHit);
        if (slidIn >= 1.0D) {
            minecraft.getItemRenderer().renderStatic(null, stack, ItemTransforms.TransformType.NONE, false, poseStack, buffer, minecraft.level, packedLight, OverlayTexture.NO_OVERLAY, 0);
            return;
        }
        DraupnirSpearItemRenderer.draw(UPPER_HALF, stack, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        float slide = (float) (SLIDE * slidIn);
        if (slide >= RING_ARRIVES) {
            DraupnirSpearItemRenderer.draw(RING_GLOW, stack, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        }
        drawBelowRing(SHAFT, slide, poseStack, buffer, packedLight);
        drawBelowRing(SHAFT_GLOW, slide, poseStack, buffer, packedLight);
        drawCloth(slidIn, poseStack, buffer, packedLight);
    }

    private static void drawCloth(double slidIn, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        SpearWhirl.Strip[] strips = SpearWhirl.strips(DraupnirSpearItemRenderer.instance().windSeconds(), SpearWhirl.LENGTH * slidIn);
        for (int i = 0; i < strips.length; i++) {
            SpearWhirl.Strip strip = strips[i];
            if (strip == null) {
                continue;
            }
            poseStack.pushPose();
            // From the centre of the model to the edge of the strip, and from there as if that edge were where it is in the model.
            poseStack.translate(strip.x() / 16.0D, (strip.up() - RING_HEIGHT) / 16.0D, strip.z() / 16.0D);
            poseStack.mulPose(Vector3f.YP.rotation((float) -strip.angle()));
            poseStack.translate((8.0F - CLOTH_X - i) / 16.0D, 0.0D, (8.0F - CLOTH_Z) / 16.0D);
            DraupnirSpearItemRenderer.draw(DraupnirSpearItemRenderer.CLOTH[i], stack, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    /** Draws a model of the lower half, moved up by {@code slide}, without what is above the ring. */
    private static void drawBelowRing(ResourceLocation name, float slide, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(name);
        RandomSource random = RandomSource.create();
        poseStack.pushPose();
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            for (RenderType renderType : pass.getRenderTypes(stack, true)) {
                VertexConsumer consumer = buffer.getBuffer(renderType);
                for (Direction side : SIDES) {
                    random.setSeed(42L);
                    for (BakedQuad quad : pass.getQuads(null, side, random)) {
                        int[] vertices = cut(quad.getVertices(), (slide - RING_HEIGHT) / 16.0F, 0.0F);
                        if (vertices != null) {
                            consumer.putBulkData(poseStack.last(), new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade()),
                                    1.0F, 1.0F, 1.0F, 1.0F, packedLight, OverlayTexture.NO_OVERLAY, true);
                        }
                    }
                }
            }
        }
        poseStack.popPose();
    }

    /**
     * The corners of an upright or level face after moving it up by {@code shift} and cutting off, together with its picture,
     * what is above {@code limit}. Null if nothing is left.
     */
    @Nullable
    static int[] cut(int[] vertices, float shift, float limit) {
        float lowest = Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            lowest = Math.min(lowest, value(vertices, i, 1) + shift);
        }
        if (lowest >= limit - 1.0E-5F) {
            return null;
        }
        int[] result = vertices.clone();
        for (int i = 0; i < 4; i++) {
            float y = value(vertices, i, 1) + shift;
            if (y > limit) {
                // The corner below this one is one of its two neighbours.
                int next = (i + 1) % 4;
                int below = value(vertices, next, 1) + shift < limit ? next : (i + 3) % 4;
                float belowY = value(vertices, below, 1) + shift;
                float part = (limit - belowY) / (y - belowY);
                for (int picture = 4; picture <= 5; picture++) {
                    float from = value(vertices, below, picture);
                    set(result, i, picture, from + (value(vertices, i, picture) - from) * part);
                }
                y = limit;
            }
            set(result, i, 1, y);
        }
        return result;
    }

    private static float value(int[] vertices, int corner, int index) {
        return Float.intBitsToFloat(vertices[corner * VERTEX_SIZE + index]);
    }

    private static void set(int[] vertices, int corner, int index, float value) {
        vertices[corner * VERTEX_SIZE + index] = Float.floatToRawIntBits(value);
    }
}
