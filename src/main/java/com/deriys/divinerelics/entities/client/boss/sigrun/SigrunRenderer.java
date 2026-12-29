package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.SigrunBody;
import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;

/** Draws Sigrun: not while she is still behind the sky, a little above the ground while she flies after somebody, and as ash that is blown away when she has died. */
public class SigrunRenderer extends MiniBossRenderer<Sigrun> {
    private static final float SHADOW = 0.7F;
    /** So high she flies. */
    static final double FLIES = 0.7D;
    /** Her ash is blown away from one tick of her death to the other. From these parts of that time on nothing is left that a spear could stick in, and nothing that throws a shadow. */
    private static final int BLOWN_FROM = 74;
    private static final int BLOWN_UNTIL = 96;
    private static final double CHEST_GONE = 0.5D;
    private static final double BODY_GONE = 0.8D;

    private final ResourceLocation ash = picture("sigrun_ash");

    public SigrunRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.SIGRUN.get(), "sigrun", SigrunBody.SCALE, SHADOW, SigrunShow::new);
        this.glows("sigrun_glow", SigrunGlow::calm);
        this.glows("sigrun_glow_rage", SigrunGlow::edges);
        this.dissolves("sigrun_dissolve", BLOWN_FROM, BLOWN_UNTIL, CHEST_GONE, BODY_GONE);
    }

    @Override
    public void render(Sigrun sigrun, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        this.shadowRadius = sigrun.isHidden() ? 0.0F : SHADOW;
        if (!sigrun.isHidden()) {
            super.render(sigrun, yaw, partialTick, poseStack, buffers, packedLight);
        }
    }

    @Override
    public Vec3 getRenderOffset(Sigrun sigrun, float partialTick) {
        return super.getRenderOffset(sigrun, partialTick).add(0.0D, FLIES * sigrun.getLift(partialTick), 0.0D);
    }

    /** Once all of her is grey that is her texture, so it dissolves as ash. */
    @Override
    public ResourceLocation getTextureLocation(Sigrun sigrun) {
        return SigrunGlow.ash(sigrun) >= 1.0D ? this.ash : super.getTextureLocation(sigrun);
    }

    @Override
    public void render(GeoModel model, Sigrun sigrun, float partialTick, RenderType type, PoseStack poseStack, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        super.render(model, sigrun, partialTick, type, poseStack, buffers, buffer, light, overlay, red, green, blue, alpha);
        double grey = SigrunGlow.ash(sigrun);
        if (buffers != null && grey > 0.0D && grey < 1.0D) {
            super.render(model, sigrun, partialTick, RenderType.entityTranslucent(this.ash), poseStack, buffers, null, light, OverlayTexture.NO_OVERLAY, red, green, blue, (float) grey);
        }
    }
}
