package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.entities.client.render.Hold;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.QuadTransformers;
import net.minecraftforge.client.model.data.ModelData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** The model of the Guardian Shield. On the arm of a player who moves it, it is put together from its parts, see {@link ShieldParts}. Everywhere else it stays as it is. */
@OnlyIn(Dist.CLIENT)
public final class ShieldModel extends BakedModelWrapper<BakedModel> {
    private final ItemOverrides overrides = new ItemOverrides() {
        @Nullable
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
            BakedModel usual = ShieldModel.this.originalModel.getOverrides().resolve(ShieldModel.this.originalModel, stack, level, holder, seed);
            ShieldView view = usual != null && holder instanceof Player player ? ShieldClient.viewOf(player) : null;
            return view == null ? usual : new Worn(usual, view);
        }
    };

    public ShieldModel(BakedModel folded) {
        super(folded);
    }

    @Override
    public ItemOverrides getOverrides() {
        return this.overrides;
    }

    private static BakedModel openModel() {
        return Minecraft.getInstance().getModelManager().getModel(ShieldParts.OPEN);
    }

    /** How the open shield is held in front of one's own eyes. */
    static ItemTransform inFront(boolean right) {
        return openModel().getTransforms().getTransform(right ? TransformType.FIRST_PERSON_RIGHT_HAND : TransformType.FIRST_PERSON_LEFT_HAND);
    }

    /** The shield as far as it is open, wherever the pose stack is. */
    BakedModel opened(double open) {
        return open >= 1.0D ? openModel() : open <= 0.0D ? this.originalModel : new Opening(this.originalModel, open);
    }

    /** The shield of a player who moves it. Which hand it is drawn in only becomes known with its place. */
    private final class Worn extends BakedModelWrapper<BakedModel> {
        private final ShieldView view;

        private Worn(BakedModel usual, ShieldView view) {
            super(usual);
            this.view = view;
        }

        @Override
        public BakedModel applyTransform(TransformType type, PoseStack poseStack, boolean leftHand) {
            if (type != (this.view.isRightArm() ? TransformType.THIRD_PERSON_RIGHT_HAND : TransformType.THIRD_PERSON_LEFT_HAND)) {
                return super.applyTransform(type, poseStack, leftHand);
            }
            float side = this.view.isRightArm() ? 1.0F : -1.0F;
            Hold folded = Hold.inHand(ShieldModel.this.originalModel.getTransforms().getTransform(type), side);
            this.view.onArm(folded, Hold.inHand(openModel().getTransforms().getTransform(type), side)).apply(poseStack);
            return ShieldModel.this.opened(this.view.open());
        }
    }

    /** Neither folded nor open. */
    private static final class Opening extends BakedModelWrapper<BakedModel> {
        private final double open;

        private Opening(BakedModel folded, double open) {
            super(folded);
            this.open = open;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(TransformType type, PoseStack poseStack, boolean leftHand) {
            return this;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
            return this.getQuads(state, side, random);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            if (side != null) {
                return List.of(); // no part hides behind a neighbouring block
            }
            ModelManager models = Minecraft.getInstance().getModelManager();
            List<BakedQuad> quads = new ArrayList<>();
            for (ShieldParts.Part part : ShieldParts.ALL) {
                PoseStack place = new PoseStack();
                place.translate(0.5D, 0.5D, 0.5D);
                if (part.put(place, this.open)) {
                    place.translate(-0.5D, -0.5D, -0.5D);
                    quads.addAll(QuadTransformers.applying(new Transformation(place.last().pose())).process(models.getModel(part.model()).getQuads(null, null, random)));
                }
            }
            return quads;
        }
    }
}
