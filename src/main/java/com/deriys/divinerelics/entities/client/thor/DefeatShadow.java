package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.thor.ThorDefeat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Minecraft's own shadow stays where Thor is for the game. When he walks away beaten, this one goes with him, and it fades as he shoots up. */
@OnlyIn(Dist.CLIENT)
public final class DefeatShadow {
    private static final RenderType SHADOW = RenderType.entityShadow(new ResourceLocation("textures/misc/shadow.png"));
    private static final double SIZE = 1.0D;
    /** A little above the ground, or the two would flicker. */
    private static final double ABOVE = 0.02D;
    /** After so many ticks in the air nothing is left of it. */
    private static final double FADES = 4.0D;

    private DefeatShadow() {
    }

    /** @param poseStack where he is for the game */
    public static void render(ThorEntity thor, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        ThorDefeat defeat = thor.defeat();
        double flying = Math.max(0.0D, defeat.ticksSinceLeaving(partialTick)) / FADES;
        if (flying >= 1.0D || defeat.wayAt(partialTick) == ThorDefeat.Way.FALLING || thor.isInvisible() || !Minecraft.getInstance().options.entityShadows().get()) {
            return;
        }
        Vec3 feet = thor.getPosition(partialTick);
        Vec3 body = defeat.stance().body(Math.max(0.0D, defeat.seconds(partialTick)), feet).subtract(feet);
        double y = defeat.stance().shift(partialTick).y + ABOVE;
        VertexConsumer buffer = buffers.getBuffer(SHADOW);
        float dark = 0.5F * (float) (1.0D - flying);
        corner(buffer, poseStack, body.x - SIZE, y, body.z - SIZE, 0.0F, 0.0F, dark);
        corner(buffer, poseStack, body.x - SIZE, y, body.z + SIZE, 0.0F, 1.0F, dark);
        corner(buffer, poseStack, body.x + SIZE, y, body.z + SIZE, 1.0F, 1.0F, dark);
        corner(buffer, poseStack, body.x + SIZE, y, body.z - SIZE, 1.0F, 0.0F, dark);
    }

    private static void corner(VertexConsumer buffer, PoseStack poseStack, double x, double y, double z, float u, float v, float dark) {
        buffer.vertex(poseStack.last().pose(), (float) x, (float) y, (float) z).color(1.0F, 1.0F, 1.0F, dark).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(poseStack.last().normal(), 0.0F, 1.0F, 0.0F).endVertex();
    }
}
