package com.deriys.divinerelics.entities.client.model;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.HelWalkerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class HelWalkerModel extends AnimatedGeoModel<HelWalkerEntity> {
	// Asked for on every drawn frame, so created once instead of each time.
	private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/hel_walker.geo.json");
	private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/hel_walker.png");
	private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/hel_walker.animation.json");

	@Override
	public ResourceLocation getModelResource(HelWalkerEntity helWalker) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(HelWalkerEntity helWalker) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(HelWalkerEntity helWalker) {
		return ANIMATIONS;
	}
}