package com.deriys.divinerelics.entities.client.model;


import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.BrokEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class BrokModel extends AnimatedGeoModel<BrokEntity> {
	// Asked for on every drawn frame, so created once instead of each time.
	private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/brok.geo.json");
	private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/brok.png");
	private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/brok.animation.json");

	@Override
	public ResourceLocation getModelResource(BrokEntity sindriEntity) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(BrokEntity sindriEntity) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(BrokEntity sindriEntity) {
		return ANIMATIONS;
	}
}