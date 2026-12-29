package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfLooks;
import com.deriys.divinerelics.boss.hrolf.HrolfMoves;
import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;

import java.util.List;

/**
 * Draws King Hrolf Kraki. After his wrath he is another one, but the bones of both are in one model: only those of the one that he is are shown, with pictures of their own.
 */
public class HrolfRenderer extends MiniBossRenderer<Hrolf> {
    private static final float SCALE = (float) Hrolf.SCALE;
    private static final ResourceLocation LATE = picture("hrolf_late");
    /** The ticks of his death at which the first pixels go and the last ones are gone. */
    private static final int DISSOLVES_FROM = 85;
    private static final int DISSOLVES_UNTIL = 130;
    /** From these parts of that time on nothing of his chest is left that a spear could stick in, and nothing that could throw a shadow. */
    private static final double CHEST_GONE = 0.6D;
    private static final double BODY_GONE = 0.9D;

    public HrolfRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.HROLF.get(), "hrolf", SCALE, 0.7F, HrolfShow::new);
        this.glows("hrolf_glow", hrolf -> HrolfGlow.isLate(hrolf) ? 0.0D : 1.0D);
        this.glows("hrolf_glow_blaze", hrolf -> HrolfGlow.isLate(hrolf) ? 0.0D : HrolfGlow.blaze(hrolf));
        this.glows("hrolf_late_glow", hrolf -> HrolfGlow.isLate(hrolf) ? HrolfGlow.fire(hrolf) : 0.0D);
        this.glows("hrolf_late_glow_embers", hrolf -> HrolfGlow.isLate(hrolf) ? HrolfGlow.runes(hrolf) : 0.0D);
        this.glows("hrolf_late_glow_blaze", hrolf -> HrolfGlow.isLate(hrolf) ? HrolfGlow.blaze(hrolf) : 0.0D);
        this.dissolves("hrolf_dissolve", DISSOLVES_FROM, DISSOLVES_UNTIL, CHEST_GONE, BODY_GONE);
    }

    @Override
    public ResourceLocation getTextureLocation(Hrolf hrolf) {
        return HrolfGlow.isLate(hrolf) ? LATE : super.getTextureLocation(hrolf);
    }

    @Override
    public void render(Hrolf hrolf, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        if (HrolfMoves.isSmokeFall(hrolf.getMove()) && hrolf.comesAsSmoke() && hrolf.isOutOfReach() && hrolf.getMoveTick(partialTick) < HrolfMoves.GONE) {
            return; // he was smoke before this movement began. Later in it his animation makes him vanish
        }
        if (!hrolf.isIntroduced() && hrolf.getMove() == null) {
            return; // he has only just come into the world, and is about to rise out of the smoke
        }
        GeoModel model = this.modelProvider.getModel(this.modelProvider.getModelResource(hrolf));
        boolean isLate = HrolfGlow.isLate(hrolf);
        show(model, HrolfLooks.ONLY_EARLY, !isLate); // all of his kind share the bones, so it is said each time
        show(model, HrolfLooks.ONLY_LATE, isLate);
        super.render(hrolf, yaw, partialTick, poseStack, buffers, packedLight);
        if (hrolf.getShow() instanceof HrolfShow show && show.takesImage(partialTick)) {
            show.imageTaken(this.takeImage(hrolf, model, partialTick), hrolf.getPosition(partialTick));
        }
    }

    private static void show(GeoModel model, List<String> bones, boolean isShown) {
        for (String name : bones) {
            model.getBone(name).ifPresent(bone -> bone.setHidden(!isShown, !isShown));
        }
    }

    /** All of him as he stands there in this picture. */
    private AfterImages takeImage(Hrolf hrolf, GeoModel model, float partialTick) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, hrolf.yBodyRotO, hrolf.yBodyRot)));
        pose.scale(SCALE, SCALE, SCALE);
        AfterImages image = new AfterImages();
        for (GeoBone bone : model.topLevelBones) {
            this.renderRecursively(bone, pose, image, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        return image;
    }
}
