package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;

import javax.annotation.Nullable;

/** The model of Mjölnir, held in another way by somebody who has just caught it in the air or dives with it, see {@link HammerFlightView}. */
@OnlyIn(Dist.CLIENT)
public final class HammerInHandModel extends BakedModelWrapper<BakedModel> {
    private final ItemOverrides overrides = new ItemOverrides() {
        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            BakedModel chosen = HammerInHandModel.this.originalModel.getOverrides().resolve(HammerInHandModel.this.originalModel, stack, level, holder, seed);
            HammerFlightView view = chosen != null && holder instanceof Player player ? HammerFlightView.ofHammerIn(player) : null;
            return view == null ? chosen : new Held(chosen, view, holder.getMainArm());
        }
    };

    public HammerInHandModel(BakedModel model) {
        super(model);
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.overrides;
    }

    private static final class Held extends BakedModelWrapper<BakedModel> {
        private final HammerFlightView view;
        private final HumanoidArm arm;

        private Held(BakedModel model, HammerFlightView view, HumanoidArm arm) {
            super(model);
            this.view = view;
            this.arm = arm;
        }

        @Override
        public BakedModel applyTransform(TransformType type, PoseStack poseStack, boolean leftHand) {
            boolean right = this.arm == HumanoidArm.RIGHT;
            if (type == (right ? TransformType.THIRD_PERSON_RIGHT_HAND : TransformType.THIRD_PERSON_LEFT_HAND)) {
                this.view.transformInHand(poseStack);
                return this.originalModel;
            }
            if (type == (right ? TransformType.FIRST_PERSON_RIGHT_HAND : TransformType.FIRST_PERSON_LEFT_HAND) && this.view.isLedByHammer()) {
                this.view.transformInFront(poseStack, right ? 1.0F : -1.0F, this.originalModel.getTransforms().getTransform(type));
                return this.originalModel;
            }
            return super.applyTransform(type, poseStack, leftHand);
        }
    }
}
