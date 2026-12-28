package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;

/** The files of a mini boss, all called after it. */
public class MiniBossModel<T extends MiniBoss> extends AnimatedGeoModel<T> {
    // Asked for on every drawn frame, so created once instead of each time.
    private final ResourceLocation model;
    private final ResourceLocation texture;
    private final ResourceLocation animations;

    public MiniBossModel(String name) {
        this.model = new ResourceLocation(DivineRelics.MODID, "geo/" + name + ".geo.json");
        this.texture = new ResourceLocation(DivineRelics.MODID, "textures/entity/" + name + ".png");
        this.animations = new ResourceLocation(DivineRelics.MODID, "animations/" + name + ".animation.json");
    }

    @Override
    public ResourceLocation getModelResource(T boss) {
        return this.model;
    }

    @Override
    public ResourceLocation getTextureResource(T boss) {
        return this.texture;
    }

    @Override
    public ResourceLocation getAnimationResource(T boss) {
        return this.animations;
    }
}
