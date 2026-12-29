package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerArmor;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib3.geo.render.built.GeoModel;

/** Draws the Traveller without the pieces of armour that have broken off him, and lets him dissolve when he dies. */
public class TravellerRenderer extends MiniBossRenderer<Traveller> {
    /** From these parts of the time on nothing of his chest is left that a spear could stick in, and nothing that could throw a shadow. */
    private static final double CHEST_GONE = 0.5D;
    private static final double BODY_GONE = 0.74D;

    public TravellerRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.TRAVELLER.get(), "traveller", 0.7F, 0.7F, TravellerShow::new);
        this.glows("traveller_glow", TravellerGlow::edges);
        this.glows("traveller_glow_attack", TravellerGlow::runes);
        this.dissolves("traveller_dissolve", 0, TravellerMoves.DEATH.getDuration(), CHEST_GONE, BODY_GONE);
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
        super.render(traveller, yaw, partialTick, poseStack, buffers, packedLight);
    }
}
