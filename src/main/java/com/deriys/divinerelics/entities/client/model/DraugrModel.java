package com.deriys.divinerelics.entities.client.model;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.DraugrEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class DraugrModel extends AnimatedGeoModel<DraugrEntity> {
	// Asked for on every drawn frame, so created once instead of each time.
	private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/draugr.geo.json");
	private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/draugr.png");
	private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/draugr.animation.json");

	@Override
	public ResourceLocation getModelResource(DraugrEntity draugrEntity) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(DraugrEntity draugrEntity) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(DraugrEntity draugrEntity) {
		return ANIMATIONS;
	}
}