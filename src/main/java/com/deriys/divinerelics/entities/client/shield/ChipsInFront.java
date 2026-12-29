package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.entities.client.render.Hold;
import com.deriys.divinerelics.items.BrokenGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/** The chips that a hard hit knocks off one's own shield, right in front of the eyes. They are drawn together with the hand, or the shield would hide them. */
@OnlyIn(Dist.CLIENT)
final class ChipsInFront {
    private static final double SLOWER = 0.8D;
    private static final int LONGEST = 17;

    private final List<FlyingChip> chips;
    private final float[] lives;
    private final float size;
    private int age;

    /** @param raised where the shield was held up when the hit came */
    ChipsInFront(RandomSource random, Hold raised, BrokenGuard way) {
        Vec3 push = FlyingChip.push(way);
        FlyingChip.Disc disc = new FlyingChip.Disc(raised.place(), raised.direction(1.0D, 0.0D, 0.0D).scale(raised.scale()), raised.direction(0.0D, 1.0D, 0.0D).scale(raised.scale()),
                raised.direction(0.0D, 0.0D, 1.0D).scale(raised.scale()));
        // Here the left is on the left, and ahead is away from the eyes. They do not fly into one's face.
        this.chips = FlyingChip.of(random, disc, way, new Vec3(-push.x, push.y, -0.3D), SLOWER);
        this.lives = new float[this.chips.size()];
        for (int i = 0; i < this.lives.length; i++) {
            this.lives[i] = 8.0F + (LONGEST - 8.0F) * random.nextFloat();
        }
        this.size = raised.scale();
    }

    /** @return whether there is still something to be seen */
    boolean tick() {
        return ++this.age < LONGEST;
    }

    void draw(PoseStack poseStack, MultiBufferSource buffers, float partialTick, int light) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        float time = this.age + partialTick;
        for (int i = 0; i < this.lives.length; i++) {
            if (time >= this.lives[i]) {
                continue;
            }
            FlyingChip chip = this.chips.get(i);
            float size = this.size * ShieldChipParticle.left(time / this.lives[i]);
            Vec3 place = chip.from().add(chip.speed().scale(time * (1.0D - 0.018D * time))).add(0.0D, -0.5D * SLOWER * FlyingChip.GRAVITY * time * time, 0.0D);
            poseStack.pushPose();
            poseStack.translate(place.x, place.y, place.z);
            poseStack.mulPose(chip.turned(time));
            poseStack.scale(size, size, size);
            PoseStack.Pose pose = poseStack.last();
            chip.chip().draw((x, y, z, u, v, normal) -> buffer.vertex(pose.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(pose.normal(), normal.x(), normal.y(), normal.z()).endVertex());
            poseStack.popPose();
        }
    }
}
