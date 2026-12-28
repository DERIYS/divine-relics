package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.entities.client.render.StuckSpearLayer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;

/** Draws the Traveller without the pieces of armour that have broken off him, and lets him dissolve when he dies. */
public class TravellerRenderer extends MiniBossRenderer<Traveller> {
    private static final ResourceLocation EDGES = picture("traveller_glow");
    private static final ResourceLocation RUNES = picture("traveller_glow_attack");
    private static final RenderType WHOLE = Dissolve.whole(picture("traveller_dissolve"));
    private static final RenderType GOING = Dissolve.edge(picture("traveller_dissolve"));
    private static final RenderType GLOWING_EDGES = Dissolve.glow(EDGES);
    private static final RenderType GLOWING_RUNES = Dissolve.glow(RUNES);

    public TravellerRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.TRAVELLER.get(), "traveller", 0.7F, 0.7F, TravellerShow::new);
        this.glows("traveller_glow", traveller -> Dissolve.part(traveller) > 0.0F ? 0.0D : TravellerGlow.edges(traveller));
        this.glows("traveller_glow_attack", traveller -> Dissolve.part(traveller) > 0.0F ? 0.0D : TravellerGlow.runes(traveller));
    }

    @Override
    public void render(Traveller traveller, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        GeoModel model = this.modelProvider.getModel(this.modelProvider.getModelResource(traveller));
        for (int i = 0; i < TravellerArmor.BREAKS_OFF.size(); i++) { // all of his kind share the bones, so it is said each time
            boolean gone = traveller.getBroken() > i;
            for (String name : TravellerArmor.BREAKS_OFF.get(i)) {
                model.getBone(name).ifPresent(bone -> bone.setHidden(gone, gone));
            }
        }
        this.shadowStrength = Dissolve.shadow(traveller);
        super.render(traveller, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    protected void renderLayer(PoseStack poseStack, MultiBufferSource buffers, int packedLight, Traveller traveller, float limbSwing, float limbSwingAmount, float partialTick,
                               float rotation, float headYaw, float headPitch, MultiBufferSource source, GeoLayerRenderer<Traveller> layer) {
        if (!(layer instanceof StuckSpearLayer) || Dissolve.holdsSpears(traveller)) {
            super.renderLayer(poseStack, buffers, packedLight, traveller, limbSwing, limbSwingAmount, partialTick, rotation, headYaw, headPitch, source, layer);
        }
    }

    @Override
    public void render(GeoModel model, Traveller traveller, float partialTick, RenderType type, PoseStack poseStack, @Nullable MultiBufferSource buffers,
                       @Nullable VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        float gone = Dissolve.part(traveller);
        if (gone <= 0.0F || buffers == null) {
            super.render(model, traveller, partialTick, type, poseStack, buffers, buffer, light, overlay, red, green, blue, alpha);
            return;
        }
        // One after the other, each is drawn as soon as the next one asks for its buffer.
        super.render(model, traveller, partialTick, WHOLE, poseStack, buffers, null, light, overlay, 1.0F, 1.0F, 1.0F, Math.min(1.0F, gone + Dissolve.EDGE));
        super.render(model, traveller, partialTick, RenderType.entityDecal(this.getTextureLocation(traveller)), poseStack, buffers, null, light, overlay, red, green, blue, 1.0F);
        super.render(model, traveller, partialTick, GLOWING_EDGES, poseStack, buffers, null, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, (float) TravellerGlow.edges(traveller));
        super.render(model, traveller, partialTick, GLOWING_RUNES, poseStack, buffers, null, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, (float) TravellerGlow.runes(traveller));
        super.render(model, traveller, partialTick, GOING, poseStack, buffers, null, light, overlay, 1.0F, 1.0F, 1.0F, gone);
    }
}
