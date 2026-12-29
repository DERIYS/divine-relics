package com.deriys.divinerelics.entities.client.yggdrasil;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.render.DraupnirSpearItemRenderer;
import com.deriys.divinerelics.init.DRItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws the Yggdrasil Branch: the wood, the clouds of leaves, each moved by the wind, and the mushrooms that shine by themselves. Where it sits (hand, slot, ground)
 * comes from {@code yggdrasil_branch.json}, as for any other item.
 */
@OnlyIn(Dist.CLIENT)
public final class BranchItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WOOD = part("wood");
    private static final ResourceLocation LIGHTS = part("lights");
    private static final ResourceLocation[] LEAVES = {part("leaves_top"), part("leaves_low"), part("leaves_mid"), part("leaves_back"), part("leaves_front"), part("leaves_small")};

    private static BranchItemRenderer instance;

    private BranchItemRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
    }

    public static BranchItemRenderer instance() {
        if (instance == null) {
            instance = new BranchItemRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    private static ResourceLocation part(String name) {
        return new ResourceLocation(DivineRelics.MODID, "item/yggdrasil_branch/" + name);
    }

    @Override
    public void renderByItem(ItemStack stack, TransformType transformType, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        double seconds = seconds();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D); // the item renderer has moved to the corner of the model and will do so again for every part
        DraupnirSpearItemRenderer.draw(WOOD, stack, poseStack, buffer, light, overlay);
        for (int i = 0; i < LEAVES.length; i++) {
            float[] offset = LeafWind.offset(i, seconds);
            poseStack.pushPose();
            poseStack.translate(offset[0] / 16.0D, offset[1] / 16.0D, offset[2] / 16.0D);
            DraupnirSpearItemRenderer.draw(LEAVES[i], stack, poseStack, buffer, light, overlay);
            poseStack.popPose();
        }
        DraupnirSpearItemRenderer.draw(LIGHTS, stack, poseStack, buffer, light, overlay);
        poseStack.popPose();
    }

    /** The clock of the wind, which rests while the game is paused. */
    private static double seconds() {
        return DraupnirSpearItemRenderer.instance().windSeconds();
    }

    /** What the game has to be told when it starts. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class BranchModels {
        private BranchModels() {
        }

        /** No item uses these models by name. */
        @SubscribeEvent
        public static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
            event.register(WOOD);
            event.register(LIGHTS);
            for (ResourceLocation cloud : LEAVES) {
                event.register(cloud);
            }
        }

        @SubscribeEvent
        public static void onItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, index) -> MushroomGlow.tint(index, seconds()), DRItems.YGGDRASIL_BRANCH.get());
        }
    }
}
