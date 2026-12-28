package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws the Draupnir Spear item: the solid spear, and the loose end of its cloth strip by strip, each moved by the wind.
 * Where the item sits (hand, slot, ground) comes from {@code draupnir_spear.json} and {@code draupnir_spear_throwing.json},
 * as for any other item.
 */
@OnlyIn(Dist.CLIENT)
public final class DraupnirSpearItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation SPEAR = new ResourceLocation(DivineRelics.MODID, "item/draupnir_spear/spear");
    static final ResourceLocation[] CLOTH = new ResourceLocation[SpearCloth.STRIPS];
    /** Longest step of the wind between two pictures, so the cloth does not jump after a pause. */
    private static final long MAX_STEP_MILLIS = 100L;

    static {
        for (int i = 0; i < CLOTH.length; i++) {
            CLOTH[i] = new ResourceLocation(DivineRelics.MODID, "item/draupnir_spear/cloth_" + i);
        }
    }

    private static DraupnirSpearItemRenderer instance;

    private double windSeconds;
    private long lastMillis;

    private DraupnirSpearItemRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
    }

    public static DraupnirSpearItemRenderer instance() {
        if (instance == null) {
            instance = new DraupnirSpearItemRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemTransforms.TransformType transformType, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        double seconds = this.windSeconds();
        poseStack.pushPose();
        // The item renderer has moved to the corner of the model and will do so again for every part.
        poseStack.translate(0.5D, 0.5D, 0.5D);
        draw(SPEAR, stack, poseStack, buffer, packedLight, packedOverlay);
        for (int i = 0; i < CLOTH.length; i++) {
            float[] offset = SpearCloth.offset(i, seconds);
            poseStack.pushPose();
            poseStack.translate(0.0D, offset[0] / 16.0D, offset[1] / 16.0D);
            draw(CLOTH[i], stack, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** One part of an item that draws itself. */
    public static void draw(ResourceLocation model, ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getItemRenderer().render(stack, ItemTransforms.TransformType.NONE, false, poseStack, buffer, packedLight, packedOverlay, minecraft.getModelManager().getModel(model));
    }

    /** The clock of everything that moves in the wind: the game's time jumps when the server corrects it, and the wind rests while the game is paused. */
    public double windSeconds() {
        long now = Util.getMillis();
        if (!Minecraft.getInstance().isPaused()) {
            this.windSeconds += Math.min(now - this.lastMillis, MAX_STEP_MILLIS) / 1000.0D;
        }
        this.lastMillis = now;
        return this.windSeconds;
    }

    /** No item uses these models by name, so the game has to be told to load them. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        private Models() {
        }

        @SubscribeEvent
        public static void register(ModelEvent.RegisterAdditional event) {
            event.register(SPEAR);
            for (ResourceLocation strip : CLOTH) {
                event.register(strip);
            }
            for (ResourceLocation part : ThrownSpearDrawing.PARTS) {
                event.register(part);
            }
        }
    }
}
