package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.render.DraupnirSpearItemRenderer;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * Draws Motosignir: its prongs tremble against each other after a strike, its runes and its gem shine by themselves. Where it sits (hand, slot, ground) comes from
 * {@code motosignir.json}, as for any other item.
 */
@OnlyIn(Dist.CLIENT)
public final class ForkItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation HANDLE = part("handle");
    private static final ResourceLocation RIGHT_PRONG = part("prong_right");
    private static final ResourceLocation LEFT_PRONG = part("prong_left");
    private static final ResourceLocation GEM = part("gem");
    private static final ResourceLocation BRIGHT_GEM = part("gem_bright");
    private static final ResourceLocation HANDLE_RUNE = part("handle_rune");
    private static final ResourceLocation RIGHT_RUNE = part("prong_right_rune");
    private static final ResourceLocation LEFT_RUNE = part("prong_left_rune");
    private static final ResourceLocation[] PARTS = {HANDLE, RIGHT_PRONG, LEFT_PRONG, GEM, BRIGHT_GEM, HANDLE_RUNE, RIGHT_RUNE, LEFT_RUNE};
    /** The tint index of the bright gem. Smaller ones belong to the runes. */
    private static final int GEM_TINT = 100;
    /** With less light of its own the gem looks like everything else. */
    private static final double LEAST = 0.02D;

    private static ForkItemRenderer instance;
    /** What the fork that is drawn right now looks like, for the colours that are asked for meanwhile. */
    private static ForkGlow glow = ForkGlow.READY;
    private static int gemTint = 0xFFFFFF;

    private ForkItemRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
    }

    public static ForkItemRenderer instance() {
        if (instance == null) {
            instance = new ForkItemRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    private static ResourceLocation part(String name) {
        return new ResourceLocation(DivineRelics.MODID, "item/motosignir/" + name);
    }

    @Override
    public void renderByItem(ItemStack stack, TransformType transformType, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        boolean shines = glow.gem() > LEAST;
        if (shines) {
            gemTint = glow.gemTint(around(light), seconds());
        }
        double swing = glow.swing();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D); // the item renderer has moved to the corner of the model and will do so again for every part
        draw(HANDLE, 0.0D, stack, poseStack, buffer, light, overlay);
        draw(RIGHT_PRONG, -swing, stack, poseStack, buffer, light, overlay);
        draw(LEFT_PRONG, swing, stack, poseStack, buffer, light, overlay);
        if (!shines) {
            draw(GEM, 0.0D, stack, poseStack, buffer, light, overlay);
        }
        draw(HANDLE_RUNE, 0.0D, stack, poseStack, buffer, light, overlay);
        draw(RIGHT_RUNE, -swing, stack, poseStack, buffer, light, overlay);
        draw(LEFT_RUNE, swing, stack, poseStack, buffer, light, overlay);
        if (shines) {
            draw(BRIGHT_GEM, 0.0D, stack, poseStack, buffer, light, overlay);
        }
        poseStack.popPose();
    }

    private static void draw(ResourceLocation part, double aside, ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        poseStack.pushPose();
        poseStack.translate(aside, 0.0D, 0.0D);
        DraupnirSpearItemRenderer.draw(part, stack, poseStack, buffer, light, overlay);
        poseStack.popPose();
    }

    private static double seconds() {
        return BladesFire.now(Minecraft.getInstance().getPartialTick()) / 20.0D;
    }

    /** How bright it is around the fork, from 0 to 1. */
    private static double around(int light) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return 1.0D;
        }
        return Math.max(LightTexture.getBrightness(level.dimensionType(), LightTexture.block(light)), LightTexture.getBrightness(level.dimensionType(), LightTexture.sky(light)) * level.getSkyDarken(1.0F));
    }

    private static int tint(int index) {
        return index == GEM_TINT ? gemTint : glow.tint(index, seconds());
    }

    /** An item is drawn without knowing who holds it. But right before that the game asks its model for that very moment, and then it does know. */
    private static final class AskedModel extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides = new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
                glow = MotosignirClient.glowOf(holder);
                return AskedModel.this;
            }
        };

        private AskedModel(BakedModel model) {
            super(model);
        }

        @Override
        public ItemOverrides getOverrides() {
            return this.overrides;
        }
    }

    /** What the game has to be told when it starts. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ForkModels {
        private ForkModels() {
        }

        /** No item uses these models by name. */
        @SubscribeEvent
        public static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
            for (ResourceLocation part : PARTS) {
                event.register(part);
            }
        }

        @SubscribeEvent
        public static void onModelsBaked(ModelEvent.BakingCompleted event) {
            event.getModels().computeIfPresent(new ModelResourceLocation(DRItems.MOTOSIGNIR.getId(), "inventory"), (name, model) -> new AskedModel(model));
        }

        @SubscribeEvent
        public static void onItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, index) -> tint(index), DRItems.MOTOSIGNIR.get());
        }
    }
}
