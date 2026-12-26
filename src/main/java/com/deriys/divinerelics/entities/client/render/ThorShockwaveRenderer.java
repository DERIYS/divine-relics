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
    private static final int GLOW = 0x2B8FE0;
    private static final int LIGHT = 0xBFE9FF;
    private static final int COLUMNS = ThorShockwave.COLUMNS;
    /** Its height in the middle, and how much of that is left at its sides. */
    private static final double HEIGHT = 2.9D;
    private static final double SIDES = 0.5D;
    /** The middle runs ahead of the sides, and the top ahead of the foot. */
    private static final double BEND = 0.9D;
    private static final double LEAN = 0.7D;
    private static final int SHEETS = 3;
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
        Vec3[] feet = new Vec3[COLUMNS];
        Vec3[] tops = new Vec3[COLUMNS];
        for (int i = 0; i < COLUMNS; i++) {
            double aside = wave.aside(i);
            double outside = Math.abs(aside) / ThorShockwave.HALF_WIDTH;
            double ahead = BEND * (0.5D - outside * outside);
            double height = HEIGHT * (1.0D - (1.0D - SIDES) * outside * outside) * (0.65D + 0.5D * random.nextDouble()) * strength;
            feet[i] = new Vec3(forward.x * ahead - forward.z * aside, wave.groundAt(i, partialTick) - middle.y + 0.04D, forward.z * ahead + forward.x * aside);
            tops[i] = feet[i].add(forward.x * LEAN, height, forward.z * LEAN);
        }
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        for (int i = 0; i < COLUMNS - 1; i++) {
            // Several sheets one behind the other, the farther back the lower: together they look like a solid wave.
            for (int sheet = SHEETS - 1; sheet >= 0; sheet--) {
                double back = -0.34D * sheet;
                double part = 1.0D - 0.22D * sheet;
                this.curtain(buffer, matrix, feet[i].add(forward.scale(back)), tops[i].add(forward.scale(back)), feet[i + 1].add(forward.scale(back)), tops[i + 1].add(forward.scale(back)), part, GLOW, 0.60F * strength);
            }
            this.curtain(buffer, matrix, feet[i], tops[i], feet[i + 1], tops[i + 1], 0.62D, LIGHT, 0.95F * strength);
        }

        List<LightningArc.Piece> pieces = new ArrayList<>();
        for (int i = 0; i < COLUMNS; i++) {
            jagged(pieces, random, feet[i], tops[i], 6, 0.17D, 0.042D, strength);
            if (i > 0) {
                jagged(pieces, random, feet[i - 1].add(0.0D, 0.1D, 0.0D), feet[i].add(0.0D, 0.1D + 0.5D * random.nextDouble(), 0.0D), 3, 0.10D, 0.032D, strength);
            }
        }
        this.cracks(pieces, wave, middle, strength);
        LightningArc.drawGlow(buffer, matrix, pieces, 3.0D, GLOW, 0.32F);
        LightningArc.drawCore(buffer, matrix, pieces);
    }

    /** One piece of the wall of light: bright at the ground, and gone at the top. */
    private void curtain(VertexConsumer buffer, Matrix4f matrix, Vec3 foot, Vec3 top, Vec3 nextFoot, Vec3 nextTop, double part, int color, float alpha) {
        vertex(buffer, matrix, foot, color, alpha);
        vertex(buffer, matrix, foot.lerp(top, part), color, 0.0F);
        vertex(buffer, matrix, nextFoot.lerp(nextTop, part), color, 0.0F);
        vertex(buffer, matrix, nextFoot, color, alpha);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, float alpha) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * alpha)).endVertex();
    }

    private static void jagged(List<LightningArc.Piece> pieces, Random random, Vec3 from, Vec3 to, int parts, double wild, double width, float alpha) {
        Vec3 last = from;
        for (int i = 1; i <= parts; i++) {
            double part = (double) i / parts;
            Vec3 next = from.lerp(to, part);
            if (i < parts) {
                next = next.add(wild * random.nextGaussian(), 0.5D * wild * random.nextGaussian(), wild * random.nextGaussian());
            }
            pieces.add(new LightningArc.Piece(last, next, width * (1.0D - 0.6D * (part - 1.0D / parts)), width * (1.0D - 0.6D * part), alpha, i % 3 == 0));
            last = next;
        }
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
