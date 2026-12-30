package com.deriys.divinerelics.entities.client.model;
import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.thor.DefeatPose;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.model.AnimatedGeoModel;

public class ThorModel extends AnimatedGeoModel<ThorEntity> {
    // Asked for on every drawn frame, so created once instead of each time.
    private static final ResourceLocation MODEL = new ResourceLocation(DivineRelics.MODID, "geo/thor.geo.json");
    private static final ResourceLocation MODEL_WITHOUT_MJOLNIR = new ResourceLocation(DivineRelics.MODID, "geo/thor_no_mjolnir.geo.json");
    private static final ResourceLocation MODEL_MJOLNIR_PUT_AWAY = new ResourceLocation(DivineRelics.MODID, "geo/thor_w_mjolnir.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(DivineRelics.MODID, "textures/entity/thor.png");
    private static final ResourceLocation ANIMATIONS = new ResourceLocation(DivineRelics.MODID, "animations/thor.animation.json");

    @Override
    public ResourceLocation getModelResource(ThorEntity thorEntity) {
        if (thorEntity.hasMjolnirInHands()) {
            return MODEL;
        }
        if (thorEntity.waitsForMjolnir()) {
            return MODEL_WITHOUT_MJOLNIR;
        }
        return MODEL_MJOLNIR_PUT_AWAY;
    }

    /** Once the pose of this moment is there: a beaten Thor turns to whoever he talks to. While the game is paused GeckoLib leaves him as he is, and he would turn a little farther with every picture. */
    @Override
    @SuppressWarnings("rawtypes")
    public void setCustomAnimations(ThorEntity thor, int instanceId, AnimationEvent event) {
        super.setCustomAnimations(thor, instanceId, event);
        if (thor.defeat().isOn() && !Minecraft.getInstance().isPaused()) {
            DefeatPose.bend(this.getModel(this.getModelResource(thor)), thor, event.getPartialTick());
        }
    }

    @Override
    public ResourceLocation getTextureResource(ThorEntity thorEntity) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ThorEntity thorEntity) {
        return ANIMATIONS;
    }
}
