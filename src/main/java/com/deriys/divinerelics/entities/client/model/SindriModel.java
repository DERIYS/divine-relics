package com.deriys.divinerelics.entities.client.model;


import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.SindriEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class SindriModel extends AnimatedGeoModel<SindriEntity> {
	// Asked for on every drawn frame, so created once instead of each time.
	private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/sindri.geo.json");
	private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/sindri.png");
	private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/sindri.animation.json");

	@Override
	public ResourceLocation getModelResource(SindriEntity sindriEntity) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(SindriEntity sindriEntity) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(SindriEntity sindriEntity) {
		return ANIMATIONS;
	}
}