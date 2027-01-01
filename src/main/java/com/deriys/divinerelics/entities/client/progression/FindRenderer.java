package com.deriys.divinerelics.entities.client.progression;

import com.deriys.divinerelics.progression.find.Find;
import com.deriys.divinerelics.progression.find.FindEntity;
import com.deriys.divinerelics.progression.find.FindPlace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.level.block.state.BlockState;

/** Shows what lies in a {@link Find} to everybody who has not taken theirs yet. */
public class FindRenderer implements BlockEntityRenderer<FindEntity> {
    /** So far over the ground or away from the wall, so that its back does not flicker. */
    private static final double CLEAR = 0.05D;

    private final ItemRenderer items;

    public FindRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(FindEntity find, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (Minecraft.getInstance().player == null || find.isTakenBy(Minecraft.getInstance().player)) {
            return;
        }
        BlockState state = find.getBlockState();
        FindPlace place = state.getValue(Find.PLACE);
        pose.pushPose();
        pose.translate(0.5D, 0.5D, 0.5D);
        pose.mulPose(Vector3f.YP.rotationDegrees(-state.getValue(Find.FACING).toYRot()));
        switch (place) {
            case HANGING -> pose.translate(0.0D, 0.0D, CLEAR - 0.5D);
            case FROZEN -> pose.scale(0.85F, 0.85F, 0.85F);
            case LYING, SUNK -> {
                pose.translate(0.0D, CLEAR - 0.5D, 0.0D);
                pose.mulPose(Vector3f.XP.rotationDegrees(-90.0F));
                pose.mulPose(Vector3f.ZP.rotationDegrees(25.0F)); // it was dropped, not laid down
                pose.scale(0.8F, 0.8F, 0.8F);
            }
        }
        this.items.renderStatic(find.getThing(), ItemTransforms.TransformType.FIXED, light, overlay, pose, buffers, (int) find.getBlockPos().asLong());
        pose.popPose();
    }
}
