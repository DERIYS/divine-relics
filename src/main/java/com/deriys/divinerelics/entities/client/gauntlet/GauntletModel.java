package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/** The model of the gauntlet: the left arm wears a mirrored one, and its light burns as it does for whoever wears it. */
@OnlyIn(Dist.CLIENT)
final class GauntletModel extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation LEFT = new ResourceLocation(DivineRelics.MODID, "item/heimdall_gauntlet/whole_left");
    /** An item is drawn without knowing who wears it. But right before that the game asks its model for that very moment, and then it does know. */
    private static GauntletGlow glow = GauntletGlow.READY;

    private final BakedModel left;
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            glow = GauntletClient.glowOf(holder);
            return GauntletModel.this;
        }
    };

    private GauntletModel(BakedModel right, BakedModel left) {
        super(right);
        this.left = left;
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.overrides;
    }

    @Override
    public BakedModel applyTransform(TransformType type, PoseStack poseStack, boolean leftHand) {
        BakedModel right = super.applyTransform(type, poseStack, leftHand);
        return type == TransformType.THIRD_PERSON_LEFT_HAND || type == TransformType.FIRST_PERSON_LEFT_HAND ? this.left : right;
    }

    /** What the game has to be told when it starts. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class GauntletSetup {
        private GauntletSetup() {
        }

        /** No item uses this model by name. */
        @SubscribeEvent
        public static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
            event.register(LEFT);
        }

        @SubscribeEvent
        public static void onModelsBaked(ModelEvent.BakingCompleted event) {
            BakedModel left = event.getModels().get(LEFT);
            event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.HEIMDALL_GAUNTLET.getId(), "inventory"), (name, model) -> new GauntletModel(model, left));
            LightPictures.forget(); // skins and armor may have changed as well
        }

        @SubscribeEvent
        public static void onItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, number) -> glow.tint(number, GauntletClient.now() / 20.0D), DRItems.HEIMDALL_GAUNTLET.get());
        }

        @SubscribeEvent
        public static void onLayers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                PlayerRenderer renderer = event.getSkin(skin);
                if (renderer != null) {
                    renderer.addLayer(new FigureLayer(renderer, event.getEntityModels(), "slim".equals(skin)));
                }
            }
        }
    }
}
